package com.facturas.servicio;

import com.facturas.datos.BaseDatos;
import com.facturas.datos.ClienteRepositorio;
import com.facturas.datos.EmpresaRepositorio;
import com.facturas.datos.FacturaRepositorio;
import com.facturas.dominio.Cliente;
import com.facturas.dominio.ClienteLeido;
import com.facturas.dominio.DatosFactura;
import com.facturas.dominio.Empresa;
import com.facturas.dominio.FacturaGuardada;
import com.facturas.dominio.FilaFactura;
import com.facturas.dominio.FormaPago;
import com.facturas.dominio.Revision;
import com.facturas.dominio.Revisor;
import com.facturas.pdf.GeneradorPdf;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;

/** Revisar las filas del mes, generar sus PDF y regenerar o eliminar facturas del historial. */
public final class Facturacion {
    /** Dentro de la carpeta de las facturas: ahí pasan los PDF de las que se eliminan. */
    public static final String ELIMINADAS = "Eliminadas";

    /**
     * @param pdf     el PDF creado, o null si no se generó
     * @param mensaje qué pasó, para la tabla
     */
    public record Resultado(Revision revision, boolean generada, Path pdf, String mensaje) {
        /** No se ha generado porque su PDF ya estaba en la carpeta: no es un fallo, se ha respetado. */
        public boolean yaEstabaEnLaCarpeta() {
            return !generada && mensaje.startsWith(YA_EXISTE_PDF);
        }
    }

    /**
     * Qué pasó al eliminar una factura del historial.
     *
     * @param pdf   dónde ha quedado su PDF, o null si ya no estaba en su sitio
     * @param error por qué no se ha eliminado, o null si se eliminó
     */
    public record Eliminada(FacturaGuardada factura, Path pdf, String error) {
        public boolean hecha() {
            return error == null;
        }
    }

    @FunctionalInterface
    interface GuardarEnBase {
        void guardar() throws SQLException;
    }

    static final String YA_EXISTE_PDF = "Ya existe ";

    private final BaseDatos db;
    private final EmpresaRepositorio empresas;
    private final ClienteRepositorio clientes;
    private final FacturaRepositorio facturas;
    private final GeneradorPdf generador;

    public Facturacion(BaseDatos db, GeneradorPdf generador) {
        this.db = db;
        this.empresas = new EmpresaRepositorio(db);
        this.clientes = new ClienteRepositorio(db);
        this.facturas = new FacturaRepositorio(db);
        this.generador = generador;
    }

    public GeneradorPdf generador() {
        return generador;
    }

    /** Revisa las filas con los datos que hay ahora en la base de datos. */
    public List<Revision> revisar(List<FilaFactura> filas) throws SQLException {
        return revisar(filas, List.of());
    }

    /**
     * @param clientesDelArchivo los clientes de las hojas de clientes del mismo Excel,
     *                           para avisar de los que faltan por importar
     */
    public List<Revision> revisar(List<FilaFactura> filas, List<ClienteLeido> clientesDelArchivo)
            throws SQLException {
        Revisor revisor = new Revisor(empresas.obtener().orElse(null), clientes.todos(), facturas.numeros(),
                clientesDelArchivo);
        return revisor.revisar(filas);
    }

    /**
     * Genera una factura por cada fila que esté lista. Se vuelve a revisar todo
     * justo antes, por si los clientes o la empresa cambiaron desde la revisión
     * que se vio en pantalla. Cada factura es independiente: si una falla, las
     * demás siguen.
     *
     * @param sustituir    volver a generar también las que ya están en el historial
     * @param alAvanzar    recibe (hechas, total) después de cada factura
     */
    public List<Resultado> generar(List<FilaFactura> filas, LocalDate fecha, FormaPago formaPago, Path carpeta,
                                   boolean sustituir, BiConsumer<Integer, Integer> alAvanzar)
            throws SQLException, IOException {
        Empresa empresa = empresas.obtener().orElse(null);
        List<Revision> revisiones = revisar(filas);
        Files.createDirectories(carpeta);

        int total = (int) revisiones.stream().filter(r -> r.seGenera(sustituir)).count();
        int hechas = 0;
        List<Resultado> resultados = new ArrayList<>();
        for (Revision revision : revisiones) {
            if (!revision.seGenera(sustituir)) {
                String mensaje = revision.esError() ? revision.mensaje() : "Ya generada: no se ha tocado";
                resultados.add(new Resultado(revision, false, null, mensaje));
                continue;
            }
            DatosFactura datos = DatosFactura.desde(revision.fila(), revision.cliente(), fecha, formaPago);
            Destino elegido = destino(datos, carpeta, revision.estado() == Revision.Estado.YA_GENERADA);
            Path destino = elegido.ruta();
            if (!sustituir && elegido.yaExiste()) {
                resultados.add(new Resultado(revision, false, null, YA_EXISTE_PDF + destino.getFileName()
                        + " (marca «Volver a generar…» para sustituirlo)"));
                hechas++;
                if (alAvanzar != null) {
                    alAvanzar.accept(hechas, total);
                }
                continue;
            }
            try {
                escribirYGuardar(datos, empresa, destino, () -> db.enTransaccion(conexion ->
                        facturas.sustituir(conexion, FacturaGuardada.nueva(datos, destino))));
                resultados.add(new Resultado(revision, true, destino, "PDF creado"));
            } catch (IOException | SQLException | RuntimeException e) {
                resultados.add(new Resultado(revision, false, null, motivo(e)));
            }
            hechas++;
            if (alAvanzar != null) {
                alAvanzar.accept(hechas, total);
            }
        }
        return resultados;
    }

    /**
     * Vuelve a hacer el PDF de una factura del historial con los datos actuales
     * del cliente y de la empresa (por ejemplo, tras corregir una dirección).
     * Conserva el número, la fecha, el concepto y los importes.
     *
     * @param carpetaSiNoExiste dónde dejarlo si la carpeta original ya no existe
     */
    public FacturaGuardada regenerar(FacturaGuardada factura, FormaPago formaPago, Path carpetaSiNoExiste)
            throws SQLException, IOException {
        if (factura.clienteId() == null) {
            throw new IllegalStateException("El cliente de esta factura se borró: no se puede regenerar.");
        }
        Cliente cliente = clientes.porId(factura.clienteId())
                .orElseThrow(() -> new IllegalStateException("El cliente de esta factura ya no existe."));
        Empresa empresa = empresas.obtener()
                .orElseThrow(() -> new IllegalStateException("Faltan los datos de tu empresa."));

        // El concepto es el que se facturó (puede venir de la hoja: comunidad, trimestre...).
        DatosFactura datos = new DatosFactura(factura.numero(), factura.fecha(), cliente, factura.concepto(),
                factura.base(), factura.iva(), factura.total(), formaPago);
        Path destino = Files.isDirectory(factura.pdf().toAbsolutePath().getParent())
                ? factura.pdf().toAbsolutePath()
                : carpetaSiNoExiste.resolve(datos.nombreArchivo()).toAbsolutePath();
        FacturaGuardada actualizada = new FacturaGuardada(factura.id(), factura.numero(), factura.fecha(),
                cliente.id(), cliente.nombreFiscal(), datos.concepto(), factura.base(), factura.iva(),
                factura.total(), destino, formaPago, factura.creada());

        escribirYGuardar(datos, empresa, destino, () -> db.enTransaccion(conexion -> {
            facturas.actualizarTrasRegenerar(conexion, actualizada);
            return null;
        }));
        return actualizada;
    }

    /**
     * Quita facturas del historial y aparta sus PDF en «{@value #ELIMINADAS}», para poder generar
     * otra vez solo esas. Con el PDF en su sitio no se podría: {@link #destino} lo toma por una
     * factura ya emitida y no lo pisa. Cada factura es independiente: si una falla, se queda en el
     * historial y con su PDF, y las demás se eliminan.
     */
    public List<Eliminada> eliminar(List<FacturaGuardada> elegidas) {
        List<Eliminada> resultado = new ArrayList<>();
        for (FacturaGuardada factura : elegidas) {
            try {
                resultado.add(new Eliminada(factura, eliminar(factura), null));
            } catch (IOException | SQLException | RuntimeException e) {
                resultado.add(new Eliminada(factura, null, motivo(e)));
            }
        }
        return resultado;
    }

    /** @return dónde ha quedado su PDF, o null si no estaba */
    private Path eliminar(FacturaGuardada factura) throws IOException, SQLException {
        Path pdf = factura.pdf().toAbsolutePath();
        Path apartado = Files.exists(pdf) ? apartar(pdf) : null;
        try {
            facturas.eliminar(factura.id());
        } catch (SQLException | RuntimeException e) {
            if (apartado != null) {
                mover(apartado, pdf);
            }
            throw e;
        }
        return apartado;
    }

    /** Mueve un PDF a «Eliminadas» sin pisar los que ya hubiera: si el nombre está cogido, acaba en «_2». */
    private static Path apartar(Path pdf) throws IOException {
        String archivo = pdf.getFileName().toString();
        String nombre = archivo.endsWith(".pdf") ? archivo.substring(0, archivo.length() - 4) : archivo;
        Path carpeta = pdf.resolveSibling(ELIMINADAS);
        try {
            Files.createDirectories(carpeta);
            Path destino = carpeta.resolve(archivo);
            for (int i = 2; Files.exists(destino); i++) {
                destino = carpeta.resolve(nombre + "_" + i + ".pdf");
            }
            return Files.move(pdf, destino);
        } catch (java.nio.file.FileSystemException e) {
            throw new IOException("No se puede mover " + archivo + " a «" + ELIMINADAS
                    + "». ¿Está abierto en otro programa?", e);
        }
    }

    /**
     * Dónde va el PDF de una factura que se genera desde el Excel.
     *
     * @param yaExiste ahí hay un PDF de esta factura que no está en el historial: solo se pisa si se pide
     */
    record Destino(Path ruta, boolean yaExiste) {
    }

    /**
     * <ol>
     *   <li>Si la factura ya está en el historial con un PDF en esta carpeta, ese mismo archivo
     *       (aunque tenga el nombre de antes, para no dejar dos PDF de la misma factura).</li>
     *   <li>Si hay un {@code factura_<número>.pdf} (de las versiones anteriores, o de antes de la 3.0, que
     *       empezó con el historial vacío), es esta factura ya emitida: no se pisa sin pedirlo.</li>
     *   <li>Si no, {@code factura_<número>_<cliente>.pdf}.</li>
     * </ol>
     */
    Destino destino(DatosFactura datos, Path carpeta, boolean enElHistorial) throws SQLException {
        Path absoluta = carpeta.toAbsolutePath().normalize();
        if (enElHistorial) {
            Optional<Path> anterior = facturas.pdfDe(datos.numero())
                    .map(pdf -> pdf.toAbsolutePath().normalize())
                    .filter(pdf -> absoluta.equals(pdf.getParent()));
            if (anterior.isPresent()) {
                return new Destino(anterior.get(), false);
            }
        }
        Path porNumero = absoluta.resolve(DatosFactura.nombreArchivo(datos.numero()));
        if (Files.exists(porNumero)) {
            return new Destino(porNumero, !enElHistorial);
        }
        Path nueva = absoluta.resolve(datos.nombreArchivo());
        return new Destino(nueva, Files.exists(nueva) && !enElHistorial);
    }

    /**
     * Escribe el PDF y lo guarda en la base de datos sin dejar las cosas a medias:
     * <ol>
     *   <li>el PDF se escribe en un temporal;</li>
     *   <li>si ya había uno con ese nombre, se aparta (si está abierto en Windows,
     *       falla aquí y no se ha cambiado nada);</li>
     *   <li>el nuevo ocupa su sitio y se guarda en la base de datos;</li>
     *   <li>si la base de datos falla, se quita el nuevo y vuelve el anterior.</li>
     * </ol>
     */
    void escribirYGuardar(DatosFactura datos, Empresa empresa, Path destino, GuardarEnBase guardar)
            throws IOException, SQLException {
        Files.createDirectories(destino.getParent());
        Path temporal = Files.createTempFile(destino.getParent(), "factura_", ".pdf.tmp");
        Path anterior = destino.resolveSibling(destino.getFileName() + ".anterior");
        boolean habiaAnterior = false;
        try {
            generador.escribir(datos, empresa, temporal);
            if (Files.exists(destino)) {
                mover(destino, anterior);
                habiaAnterior = true;
            }
            try {
                mover(temporal, destino);
                guardar.guardar();
            } catch (IOException | SQLException | RuntimeException e) {
                Files.deleteIfExists(destino);
                if (habiaAnterior) {
                    mover(anterior, destino);
                    habiaAnterior = false;
                }
                throw e;
            }
            if (habiaAnterior) {
                Files.deleteIfExists(anterior);
            }
        } finally {
            Files.deleteIfExists(temporal);
        }
    }

    private static void mover(Path origen, Path destino) throws IOException {
        try {
            Files.move(origen, destino, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(origen, destino, StandardCopyOption.REPLACE_EXISTING);
        } catch (java.nio.file.FileSystemException e) {
            throw new IOException("No se puede reemplazar " + destino.getFileName()
                    + ". ¿Está abierto en otro programa? Ciérralo y vuelve a intentarlo.", e);
        }
    }

    /** El mensaje que entiende una persona, sin trazas. */
    public static String motivo(Exception e) {
        if (e instanceof SQLException) {
            return "No se pudo guardar en la base de datos: " + e.getMessage();
        }
        String mensaje = e.getMessage();
        return mensaje == null || mensaje.isBlank() ? "No se pudo generar la factura" : mensaje;
    }
}
