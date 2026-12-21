package com.facturas.vista;

import com.facturas.dominio.DatosFactura;
import com.facturas.dominio.Empresa;
import com.facturas.dominio.FilaFactura;
import com.facturas.dominio.FormaPago;
import com.facturas.dominio.Revision;
import com.facturas.dominio.ClienteLeido;
import com.facturas.dominio.ComprobacionClientes;
import com.facturas.importacion.ImportadorClientes;
import com.facturas.importacion.ImportadorFacturas;
import com.facturas.importacion.LectorHojas;
import com.facturas.pdf.Logo;
import com.facturas.servicio.Facturacion;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.event.KeyEvent;
import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Lo que antes eran tres pantallas (importar, validar y generar) en una: se
 * elige el Excel, se ve al momento qué filas están listas y por qué no lo están
 * las demás, y se generan los PDF.
 */
final class PantallaFacturar implements Pantalla {
    private static final DateTimeFormatter[] FORMATOS_FECHA = {
            DateTimeFormatter.ofPattern("d/M/uuuu"),
            DateTimeFormatter.ofPattern("d-M-uuuu"),
            DateTimeFormatter.ISO_LOCAL_DATE,
    };

    /** Una fila de la tabla: la revisión y, si ya se intentó generar, lo que pasó. */
    record FilaVista(Revision revision, Facturacion.Resultado resultado) {
        String estado() {
            return resultado != null ? resultado.mensaje() : Correccion.estado(revision);
        }

        /** Al pasar el ratón por la fila: qué le pasa y qué hacer. */
        String explicacion() {
            if (resultado != null) {
                return resultado.generada() ? "Factura " + revision.fila().numero() + " creada: " + resultado.pdf()
                        : resultado.mensaje();
            }
            return switch (revision.estado()) {
                case LISTA -> "Se generará la factura " + revision.fila().numero() + " para «"
                        + revision.cliente().nombreFiscal() + "»: «" + revision.fila().concepto(revision.cliente())
                        + "». Doble clic o Intro: vista previa.";
                case YA_GENERADA -> "La factura " + revision.fila().numero() + " ya está en el historial y no se toca. "
                        + "Para rehacer solo esta, elimínala antes en «Facturas generadas».";
                case ERROR -> Correccion.estado(revision) + ". " + Correccion.queHacer(revision);
            };
        }

        Color fondo() {
            if (resultado != null) {
                return resultado.generada() ? Tema.FONDO_BIEN
                        : resultado.yaEstabaEnLaCarpeta() ? Tema.FONDO_AVISO
                        : Tema.FONDO_ERROR;
            }
            return switch (revision.estado()) {
                case ERROR -> Tema.FONDO_ERROR;
                case YA_GENERADA -> Tema.FONDO_AVISO;
                case LISTA -> null;
            };
        }
    }

    private final Contexto contexto;
    private final JPanel raiz = Tema.pantalla();
    private final JLabel archivoElegido = Tema.seccion("Aún no has elegido el Excel del mes");
    private final JButton elegir = Tema.primario("Elegir el Excel del mes…");
    private final JButton releer = Tema.secundario("Volver a leer");
    private final JButton formato = Tema.secundario("Formato de las hojas");
    private final JButton importarClientes = Tema.secundario("Importar clientes…");
    private final JLabel franja = Tema.franja();
    private final ModeloTabla<FilaVista> modelo = new ModeloTabla<FilaVista>()
            .columna("Fila", Integer.class, f -> f.revision().fila().filaHoja(), 44)
            .columna("Nº", String.class, f -> f.revision().fila().numero(), 54, 48)
            .columna("Cliente en la hoja", String.class, f -> f.revision().fila().cliente(), 160, 100)
            // El estado va junto al cliente: es lo que se lee al revisar y lo último que se recorta.
            .columna("Estado", String.class, FilaVista::estado, 270, 190)
            .columna("Cliente encontrado", String.class, f -> Correccion.clienteEncontrado(f.revision()), 150)
            .prescindible()
            .columna("Concepto", String.class,
                    f -> f.revision().cliente() == null ? "" : f.revision().fila().concepto(f.revision().cliente()), 140)
            .prescindible()
            .columna("Base", BigDecimal.class, f -> f.revision().fila().base(), 80)
            .columna("IVA", BigDecimal.class, f -> f.revision().fila().iva(), 74)
            .columna("Total", BigDecimal.class, f -> f.revision().fila().total(), 84)
            .ayuda(FilaVista::explicacion);
    private final JTable tabla = modelo.crearTabla(FilaVista::fondo);
    private final JLabel resumen = Tema.ayuda(" ");
    private final JTextField fecha = Tema.campo(10);
    private final JComboBox<FormaPago> formaPago = new JComboBox<>(FormaPago.values());
    private final SelectorCarpeta carpeta;
    private final JCheckBox sustituir = new JCheckBox("Volver a generar también las que ya están en el historial");
    private final JProgressBar progreso = new JProgressBar();
    private final JButton vistaPrevia = Tema.secundario("Vista previa");
    private final JButton generar = Tema.primario("Generar facturas");

    private File archivo;
    /** Cuándo se había guardado el Excel que se leyó, para saber si se ha corregido después. */
    private FileTime guardado;
    private List<FilaFactura> filas = List.of();
    private List<Revision> revisiones = List.of();
    /** Las hojas de clientes del mismo Excel, o null si no las trae. */
    private ImportadorClientes.ClientesLeidos clientesArchivo;
    /** Clientes del archivo que se crearían o cambiarían al importarlos. */
    private long clientesPendientes;
    private List<String> avisosFormato = List.of();
    private Map<Integer, Facturacion.Resultado> resultados = Map.of();
    private boolean ocupado;

    PantallaFacturar(Contexto contexto) {
        this.contexto = contexto;
        this.carpeta = new SelectorCarpeta(contexto.ajustes, false);
        raiz.add(Tema.cabecera("Facturar el mes",
                "Elige el Excel u .ods del mes: se revisa cada fila antes de generar.", formato),
                BorderLayout.NORTH);

        JPanel archivoPanel = Tema.tarjeta();
        archivoPanel.setLayout(new BorderLayout(12, 0));
        archivoPanel.add(archivoElegido, BorderLayout.CENTER);
        archivoPanel.add(Tema.fila(FlowLayout.RIGHT, importarClientes, releer, elegir), BorderLayout.EAST);

        // Debajo de la tabla, el recuento y, mientras se lee o se genera, el progreso.
        JPanel pieTabla = new JPanel(new BorderLayout(12, 0));
        pieTabla.setOpaque(false);
        pieTabla.add(resumen, BorderLayout.CENTER);
        pieTabla.add(progreso, BorderLayout.EAST);

        JPanel arriba = new JPanel(new BorderLayout(0, 10));
        arriba.setOpaque(false);
        arriba.add(archivoPanel, BorderLayout.NORTH);
        arriba.add(franja, BorderLayout.SOUTH);

        JPanel centro = new JPanel(new BorderLayout(0, 8));
        centro.setOpaque(false);
        centro.add(arriba, BorderLayout.NORTH);
        centro.add(new JScrollPane(tabla), BorderLayout.CENTER);
        centro.add(pieTabla, BorderLayout.SOUTH);
        raiz.add(centro, BorderLayout.CENTER);
        raiz.add(opciones(), BorderLayout.SOUTH);
        tabla.getAccessibleContext().setAccessibleName("Filas del Excel del mes");

        // La fecha no se propone: se escribe cada mes, para que no salgan facturas con la
        // fecha del día en que se generan sin haberlo decidido.
        fecha.setToolTipText("La fecha que llevarán las facturas, como 30/06/2026.");
        formaPago.setSelectedItem(contexto.ajustes.formaPago());
        formaPago.setToolTipText("Con transferencia, las casillas «Metálico» y «Cargo a cuenta» quedan vacías.");
        sustituir.setOpaque(false);
        sustituir.setToolTipText("Se reemplaza el PDF y el registro con la fecha y la forma de pago de ahora.");
        progreso.setStringPainted(true);
        progreso.setVisible(false);
        progreso.setPreferredSize(new Dimension(260, progreso.getPreferredSize().height));
        progreso.getAccessibleContext().setAccessibleName("Progreso");

        elegir.addActionListener(evento -> elegirArchivo());
        releer.addActionListener(evento -> leerYRevisar());
        formato.addActionListener(evento -> DialogoFormato.mostrar(raiz, contexto.ajustes));
        formato.setToolTipText("Qué columnas tiene que tener cada hoja, y una plantilla de Excel para descargar.");
        importarClientes.addActionListener(evento -> importarClientesDelArchivo());
        importarClientes.setToolTipText("Este Excel trae también las hojas «comercios» o «sociedades»: "
                + "enseña qué cambiaría y, si se confirma, los da de alta o los actualiza.");
        importarClientes.setVisible(false);
        sustituir.addActionListener(evento -> refrescar());
        vistaPrevia.addActionListener(evento -> vistaPrevia(tabla.getSelectedRow()));
        vistaPrevia.setToolTipText("Las facturas tal como saldrán, empezando por la fila elegida.");
        generar.addActionListener(evento -> generar());
        Tema.alAbrirFila(tabla, () -> vistaPrevia(tabla.getSelectedRow()));
        refrescar();
    }

    private JPanel opciones() {
        JPanel tarjeta = Tema.tarjeta();
        tarjeta.setLayout(new BorderLayout(10, 10));

        // La carpeta va en su propia línea: al lado de la fecha y la forma de pago no cabía
        // en una ventana estrecha y se quedaba en un botón cortado.
        JPanel lineaCarpeta = new JPanel(new BorderLayout(10, 0));
        lineaCarpeta.setOpaque(false);
        JLabel seGuardan = new JLabel("Se guardan en");
        seGuardan.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 0)); // como la fila de la fecha
        lineaCarpeta.add(seGuardan, BorderLayout.WEST);
        lineaCarpeta.add(carpeta, BorderLayout.CENTER);
        JPanel campos = new JPanel(new BorderLayout(0, 8));
        campos.setOpaque(false);
        campos.add(Tema.fila(FlowLayout.LEFT, Tema.rotulo("Fecha de las facturas", fecha, KeyEvent.VK_F), fecha,
                Tema.ayuda("dd/mm/aaaa"), Tema.rotuloSeparado("Forma de pago", formaPago, KeyEvent.VK_P), formaPago),
                BorderLayout.NORTH);
        campos.add(lineaCarpeta, BorderLayout.CENTER);

        JPanel acciones = new JPanel(new BorderLayout(12, 0));
        acciones.setOpaque(false);
        acciones.add(sustituir, BorderLayout.WEST);
        acciones.add(progreso, BorderLayout.CENTER);
        acciones.add(Tema.fila(FlowLayout.RIGHT, vistaPrevia, generar), BorderLayout.EAST);

        tarjeta.add(campos, BorderLayout.NORTH);
        tarjeta.add(acciones, BorderLayout.SOUTH);
        return tarjeta;
    }

    @Override
    public JComponent componente() {
        return raiz;
    }

    @Override
    public void alMostrar() {
        carpeta.refrescar();
        if (ocupado) {
            return;
        }
        if (haCambiado(archivo, guardado)) {
            leerYRevisar(); // se ha corregido el Excel: con lo que se leyó saldrían los importes de antes
            return;
        }
        if (filas.isEmpty()) {
            refrescar();
            return;
        }
        // Al volver de Clientes o de Mi empresa, la revisión tiene que verlo.
        try {
            revisiones = contexto.facturacion.revisar(filas, delArchivo());
            clientesPendientes = pendientes(clientesArchivo);
            resultados = Map.of();
            refrescar();
        } catch (SQLException e) {
            Tema.avisar(franja, "No se puede leer la base de datos: " + e.getMessage(), Tema.FONDO_ERROR,
                    Tema.TEXTO_ERROR);
        }
    }

    private List<ClienteLeido> delArchivo() {
        return clientesArchivo == null ? List.of() : clientesArchivo.leidos();
    }

    private long pendientes(ImportadorClientes.ClientesLeidos leidos) throws SQLException {
        if (leidos == null) {
            return 0;
        }
        return contexto.clientes.comprobar(leidos.leidos()).stream()
                .filter(ComprobacionClientes.Resultado::seGuarda).count();
    }

    // ---- elegir y revisar ----------------------------------------------------

    private void elegirArchivo() {
        JFileChooser selector = new JFileChooser();
        Path ultima = contexto.ajustes.ultimaCarpetaHojas();
        if (ultima != null) {
            selector.setCurrentDirectory(ultima.toFile());
        }
        selector.setDialogTitle("El Excel del mes");
        selector.setFileFilter(new FileNameExtensionFilter("Hojas de cálculo (*.xlsx, *.xls, *.ods)",
                "xlsx", "xls", "ods"));
        if (selector.showOpenDialog(raiz) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File anterior = archivo;
        archivo = selector.getSelectedFile();
        contexto.ajustes.ultimaCarpetaHojas(archivo.toPath().getParent());
        formaPago.setSelectedItem(contexto.ajustes.formaPago());
        if (!archivo.equals(anterior)) {
            fecha.setText(""); // otro Excel, otro mes: la fecha se vuelve a pedir
        }
        leerYRevisar();
    }

    private void leerYRevisar() {
        if (archivo == null) {
            return;
        }
        ocupar(true);
        File elegido = archivo;
        FileTime momento = guardadoEn(elegido);
        progreso.setIndeterminate(true);
        progreso.setString("Leyendo " + elegido.getName() + "…");
        progreso.setVisible(true);
        // Si la lectura falla, la tabla vacía lo dice; si va bien, se cambia por el de la hoja leída.
        modelo.vacia("No se ha podido leer " + elegido.getName() + ". Corrígelo y pulsa «Volver a leer», o elige otro.");
        EnSegundoPlano.hacer(raiz, "No se pudo leer " + elegido.getName(), () -> {
            LectorHojas.Libro libro = ImportadorFacturas.abrir(elegido);
            ImportadorFacturas.Leidas leidas = new ImportadorFacturas().leerConHoja(libro);
            ImportadorClientes.ClientesLeidos clientes = ImportadorClientes.tieneClientes(libro)
                    ? new ImportadorClientes().leer(libro) : null;
            List<ClienteLeido> delArchivo = clientes == null ? List.of() : clientes.leidos();
            return new Leido(leidas.hoja(), leidas.filas(), leidas.avisos(), clientes, pendientes(clientes),
                    contexto.facturacion.revisar(leidas.filas(), delArchivo));
        }, leido -> {
            guardado = momento;
            filas = leido.filas();
            revisiones = leido.revisiones();
            avisosFormato = leido.avisos();
            clientesArchivo = leido.clientes();
            clientesPendientes = leido.pendientes();
            resultados = Map.of();
            archivoElegido.setText(elegido.getName() + "  ·  hoja «" + leido.hoja() + "»"
                    + (leido.clientes() == null ? "" : "  ·  con hojas de clientes"));
            archivoElegido.setToolTipText(elegido.getAbsolutePath());
            modelo.vacia("La hoja «" + leido.hoja() + "» no tiene ninguna fila con número, cliente e importes.");
        }, () -> {
            ocupar(false);
            refrescar();
        });
    }

    private record Leido(String hoja, List<FilaFactura> filas, List<String> avisos,
                         ImportadorClientes.ClientesLeidos clientes, long pendientes, List<Revision> revisiones) {
    }

    /** Si el archivo se ha guardado otra vez después de leerlo. Si ya no está, vale lo que se leyó. */
    static boolean haCambiado(File archivo, FileTime alLeerlo) {
        FileTime ahora = archivo == null ? null : guardadoEn(archivo);
        return alLeerlo != null && ahora != null && !ahora.equals(alLeerlo);
    }

    /** @return null si no se puede saber */
    static FileTime guardadoEn(File archivo) {
        try {
            return Files.getLastModifiedTime(archivo.toPath());
        } catch (IOException e) {
            return null;
        }
    }

    /** Importa las hojas «comercios» y «sociedades» del Excel del mes y vuelve a revisar. */
    private void importarClientesDelArchivo() {
        if (clientesArchivo == null) {
            return;
        }
        ImportadorClientes.ClientesLeidos leidos = clientesArchivo;
        String nombre = archivo.getName();
        EnSegundoPlano.hacer(raiz, "No se pudieron comprobar los clientes de " + nombre + ".",
                () -> new PantallaClientes.Comprobado(leidos, contexto.clientes.comprobar(leidos.leidos())),
                comprobado -> PantallaClientes.confirmarEImportar(raiz, contexto, nombre, comprobado, hecho -> {
                    Avisos.info(raiz, PantallaClientes.resumenImportacion(hecho));
                    alMostrar();
                }), null);
    }

    private void refrescar() {
        if (archivo == null) {
            modelo.vacia("Pulsa «Elegir el Excel del mes…»: aquí verás cada fila y si está lista.");
        }
        List<FilaVista> vistas = new ArrayList<>();
        for (Revision revision : revisiones) {
            vistas.add(new FilaVista(revision, resultados.get(revision.fila().filaHoja())));
        }
        modelo.filas(vistas);

        long listas = revisiones.stream().filter(r -> r.estado() == Revision.Estado.LISTA).count();
        long yaGeneradas = revisiones.stream().filter(r -> r.estado() == Revision.Estado.YA_GENERADA).count();
        long errores = revisiones.stream().filter(Revision::esError).count();
        long creadas = resultados.values().stream().filter(Facturacion.Resultado::generada).count();
        long respetadas = resultados.values().stream().filter(Facturacion.Resultado::yaEstabaEnLaCarpeta).count();
        long fallidas = resultados.size() - creadas - respetadas;
        if (archivo == null) {
            resumen.setText(" ");
        } else if (resultados.isEmpty()) {
            resumen.setText(revisiones.size() + " filas con importes  ·  " + listas + " listas  ·  " + yaGeneradas
                    + " ya generadas  ·  " + errores + " con errores");
        } else {
            resumen.setText(revisiones.size() + " filas con importes  ·  " + creadas + " PDF creados ahora"
                    + (respetadas > 0 ? "  ·  " + respetadas + " ya estaban en la carpeta" : "")
                    + (fallidas > 0 ? "  ·  " + fallidas + " fallidas" : "")
                    + "  ·  " + (revisiones.size() - resultados.size()) + " sin generar (ya generadas o con errores)");
        }

        int aGenerar = aGenerar();
        generar.setText(aGenerar == 0 ? "Generar facturas"
                : aGenerar == 1 ? "Generar 1 factura" : "Generar " + aGenerar + " facturas");
        generar.setEnabled(!ocupado && aGenerar > 0);
        // Con un Excel ya leído, lo siguiente es generar: elegir otro pasa a ser secundario.
        elegir.setText(archivo == null ? "Elegir el Excel del mes…" : "Elegir otro Excel…");
        Tema.colorear(elegir, archivo == null ? Tema.PRIMARIO : Tema.SECUNDARIO,
                archivo == null ? Color.WHITE : Tema.TEXTO);
        vistaPrevia.setEnabled(!ocupado && revisiones.stream().anyMatch(r -> !r.esError()));
        releer.setEnabled(!ocupado && archivo != null);
        importarClientes.setVisible(clientesArchivo != null);
        importarClientes.setEnabled(!ocupado && clientesArchivo != null);
        importarClientes.setText(clientesPendientes > 0
                ? "Importar clientes (" + clientesPendientes + ")…"
                : "Importar clientes…");
        avisos(errores);
    }

    private int aGenerar() {
        if (!resultados.isEmpty()) {
            return 0;
        }
        return (int) revisiones.stream().filter(r -> r.seGenera(sustituir.isSelected())).count();
    }

    private void avisos(long errores) {
        Empresa datos;
        try {
            Optional<Empresa> empresa = contexto.empresas.obtener();
            if (empresa.isEmpty() || !empresa.get().estaCompleta()) {
                String faltan = empresa.map(e -> String.join(", ", e.datosQueFaltan())).orElse("todos");
                Tema.avisar(franja, "Faltan datos de tu empresa (" + faltan + "). Complétalos en «Mi empresa»: "
                        + "sin ellos no se puede generar ninguna factura.", Tema.FONDO_ERROR, Tema.TEXTO_ERROR);
                return;
            }
            datos = empresa.get();
        } catch (SQLException e) {
            Tema.avisar(franja, "No se puede leer la base de datos: " + Tema.html(e.getMessage()), Tema.FONDO_ERROR,
                    Tema.TEXTO_ERROR);
            return;
        }
        List<String> avisos = new ArrayList<>();
        if (Logo.falta(datos.logo())) {
            avisos.add(Tema.avisoLogoPerdido(datos.logo()));
        }
        for (String aviso : avisosFormato) {
            avisos.add(Tema.html(aviso));
        }
        if (clientesPendientes > 0) {
            avisos.add("Este Excel trae también hojas de clientes con " + clientesPendientes
                    + (clientesPendientes == 1 ? " cliente nuevo o con cambios" : " clientes nuevos o con cambios")
                    + " sin importar. Pulsa «Importar clientes…» para ver cuáles y darlos de alta.");
        }
        long sinCliente = revisiones.stream().filter(Revision::sinCliente).count();
        if (sinCliente > 0) {
            boolean uno = sinCliente == 1;
            avisos.add(sinCliente + (uno ? " fila tiene un cliente que no aparece" : " filas tienen clientes que no aparecen")
                    + " en «Clientes» con ese nombre comercial o razón social. " + (clientesPendientes > 0
                    ? "Si " + (uno ? "está" : "están") + " en las hojas de clientes de este archivo, impórtalas; si no, "
                            + (uno ? "dalo" : "dalos") + " de alta en «Clientes»."
                    : (uno ? "Dalo" : "Dalos") + " de alta en «Clientes» y vuelve: se revisa solo."));
        } else if (errores > 0) {
            avisos.add("Las filas en rojo no se generarán. La columna «Estado» dice qué falta y en qué celda: "
                    + "corrige el Excel y pulsa «Volver a leer».");
        }
        Tema.avisar(franja, avisos.isEmpty() ? null : String.join("<br>", avisos), Tema.FONDO_AVISO,
                Tema.TEXTO_AVISO);
    }

    // ---- opciones ------------------------------------------------------------

    static Optional<LocalDate> leerFecha(String texto) {
        String limpio = texto == null ? "" : texto.trim();
        for (DateTimeFormatter formato : FORMATOS_FECHA) {
            try {
                return Optional.of(LocalDate.parse(limpio, formato));
            } catch (DateTimeParseException ignorada) {
                // Se prueba el siguiente formato.
            }
        }
        return Optional.empty();
    }

    // ---- vista previa y generar ----------------------------------------------

    private void vistaPrevia(int filaSeleccionada) {
        try {
            Optional<Empresa> empresa = contexto.empresas.obtener();
            if (empresa.isEmpty() || !empresa.get().estaCompleta()) {
                Avisos.atencion(raiz, "Antes completa los datos de tu empresa en «Mi empresa».");
                return;
            }
            LocalDate dia = leerFecha(fecha.getText()).orElse(LocalDate.now());
            FormaPago forma = (FormaPago) formaPago.getSelectedItem();
            List<DatosFactura> facturas = new ArrayList<>();
            Map<Integer, Integer> posicion = new HashMap<>();
            for (int i = 0; i < revisiones.size(); i++) {
                Revision revision = revisiones.get(i);
                if (!revision.esError()) {
                    posicion.put(i, facturas.size());
                    facturas.add(DatosFactura.desde(revision.fila(), revision.cliente(), dia, forma));
                }
            }
            if (facturas.isEmpty()) {
                Avisos.info(raiz, "No hay ninguna fila lista para ver.");
                return;
            }
            int inicial = 0;
            if (filaSeleccionada >= 0) {
                Revision elegida = modelo.fila(tabla.convertRowIndexToModel(filaSeleccionada)).revision();
                inicial = posicion.getOrDefault(revisiones.indexOf(elegida), 0);
            }
            new VistaPrevia(SwingUtilities.getWindowAncestor(raiz), contexto.facturacion.generador(),
                    empresa.get(), facturas, inicial).setVisible(true);
        } catch (Exception e) {
            Avisos.error(raiz, "No se pudo preparar la vista previa.", e);
        }
    }

    private void generar() {
        if (haCambiado(archivo, guardado)) {
            Avisos.atencion(raiz, "Se han guardado cambios en " + archivo.getName() + " después de leerlo.\n"
                    + "Se vuelve a leer: revisa las filas y pulsa otra vez «Generar».");
            leerYRevisar();
            return;
        }
        if (fecha.getText().isBlank()) {
            Avisos.atencion(raiz, "Escribe la fecha que llevarán las facturas, por ejemplo 30/06/2026.");
            fecha.requestFocus();
            return;
        }
        Optional<LocalDate> dia = leerFecha(fecha.getText());
        if (dia.isEmpty()) {
            Avisos.atencion(raiz, "La fecha tiene que ser como 30/06/2026.");
            fecha.requestFocus();
            return;
        }
        int cuantas = aGenerar();
        Path destino = contexto.ajustes.carpetaFacturas();
        FormaPago forma = (FormaPago) formaPago.getSelectedItem();
        String pregunta = (cuantas == 1 ? "Se va a generar 1 factura" : "Se van a generar " + cuantas + " facturas")
                + " con fecha " + dia.get().format(ModeloTabla.FECHA) + " y forma de pago «" + forma + "».\n"
                + "Se guardarán en " + destino + ".";
        if (!Avisos.confirmarSeguir(raiz, pregunta, "Generar")) {
            return;
        }

        ocupar(true);
        progreso.setIndeterminate(false);
        progreso.setVisible(true);
        progreso.setValue(0);
        progreso.setMaximum(Math.max(1, cuantas));
        progreso.setString("0 de " + cuantas);
        List<FilaFactura> aMandar = filas;
        boolean conSustitucion = sustituir.isSelected();
        EnSegundoPlano.hacer(raiz, "No se pudieron generar las facturas.",
                () -> {
                    List<Facturacion.Resultado> hechos = contexto.facturacion.generar(aMandar, dia.get(), forma,
                            destino, conSustitucion, (hechas, total) -> SwingUtilities.invokeLater(() -> {
                                progreso.setMaximum(Math.max(1, total));
                                progreso.setValue(hechas);
                                progreso.setString(hechas + " de " + total);
                            }));
                    copiaTrasGenerar(hechos);
                    return hechos;
                },
                hechos -> terminar(hechos, destino, conSustitucion),
                () -> {
                    ocupar(false);
                    refrescar();
                });
    }

    /**
     * Una copia de seguridad en cuanto hay facturas nuevas, sin esperar a cerrar la
     * app (si Windows se apaga con la app abierta, la de al cerrar no llega a hacerse).
     * Si falla no estropea la generación: la de al cerrar lo volverá a intentar.
     */
    private void copiaTrasGenerar(List<Facturacion.Resultado> hechos) {
        if (hechos.stream().noneMatch(Facturacion.Resultado::generada)) {
            return;
        }
        try {
            contexto.copias.automatica();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /** @param conSustitucion lo que estaba marcado al pulsar «Generar», no lo que esté marcado ahora */
    private void terminar(List<Facturacion.Resultado> hechos, Path destino, boolean conSustitucion) {
        Map<Integer, Facturacion.Resultado> porFila = new HashMap<>();
        List<Revision> nuevas = new ArrayList<>();
        for (Facturacion.Resultado resultado : hechos) {
            nuevas.add(resultado.revision());
            if (resultado.generada() || resultado.revision().seGenera(conSustitucion)) {
                porFila.put(resultado.revision().fila().filaHoja(), resultado);
            }
        }
        revisiones = nuevas;
        resultados = porFila;

        long creadas = hechos.stream().filter(Facturacion.Resultado::generada).count();
        long respetadas = hechos.stream().filter(Facturacion.Resultado::yaEstabaEnLaCarpeta).count();
        long fallidas = porFila.size() - creadas - respetadas;
        String mensaje = creadas == 1 ? "Se ha creado 1 factura" : "Se han creado " + creadas + " facturas";
        mensaje += " en\n" + destino + ".";
        if (respetadas > 0) {
            mensaje += "\n\n" + (respetadas == 1 ? "1 ya estaba" : respetadas + " ya estaban")
                    + " en la carpeta y no se " + (respetadas == 1 ? "ha" : "han") + " tocado (en amarillo). "
                    + "Para sustituirlas, marca «Volver a generar…».";
        }
        if (fallidas > 0) {
            mensaje += "\n\n" + fallidas + (fallidas == 1 ? " no se ha podido crear" : " no se han podido crear")
                    + ": la columna Estado dice por qué.";
        }
        if (fallidas > 0) {
            Avisos.atencion(raiz, mensaje);
        } else {
            Avisos.info(raiz, mensaje);
        }
        if (creadas > 0 && contexto.ajustes.abrirCarpetaAlTerminar()) {
            Avisos.abrir(raiz, destino);
        }
    }

    /** Mientras se lee o se genera no se puede cambiar nada de lo que se usa para generar. */
    private void ocupar(boolean siNo) {
        ocupado = siNo;
        elegir.setEnabled(!siNo);
        releer.setEnabled(!siNo && archivo != null);
        importarClientes.setEnabled(!siNo && clientesArchivo != null);
        carpeta.setEnabled(!siNo);
        fecha.setEnabled(!siNo);
        formaPago.setEnabled(!siNo);
        sustituir.setEnabled(!siNo);
        generar.setEnabled(!siNo);
        vistaPrevia.setEnabled(!siNo);
        if (!siNo) {
            progreso.setVisible(false);
            progreso.setIndeterminate(false);
        }
    }
}
