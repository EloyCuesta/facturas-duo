package com.facturas.servicio;

import com.facturas.datos.BaseDatos;
import com.facturas.datos.EmpresaRepositorio;
import com.facturas.dominio.Empresa;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Copias de seguridad de todos los datos: un {@code .zip} con los datos como SQL
 * de texto ({@value #DATOS}) y el logo. Las automáticas van a una carpeta
 * («Documentos/Facturas/Copias») y se guardan las {@value #CONSERVAR} últimas.
 * <p>
 * Los PDF de las facturas no entran: ya son archivos en su carpeta.
 */
public final class CopiasSeguridad {
    public static final int CONSERVAR = 10;
    static final String DATOS = "datos.sql";
    static final String PREFIJO = "facturas-";
    private static final String CARPETA_LOGO = "logo/";
    private static final DateTimeFormatter NOMBRE = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmmss");

    private final BaseDatos db;
    private final EmpresaRepositorio empresas;
    private final Path carpeta;
    private final Clock reloj;

    public CopiasSeguridad(BaseDatos db, Path carpeta) {
        this(db, carpeta, Clock.systemDefaultZone());
    }

    CopiasSeguridad(BaseDatos db, Path carpeta, Clock reloj) {
        this.db = db;
        this.empresas = new EmpresaRepositorio(db);
        this.carpeta = carpeta.toAbsolutePath();
        this.reloj = reloj;
    }

    /** La carpeta de las copias automáticas. */
    public Path carpeta() {
        return carpeta;
    }

    /** Un nombre de archivo para una copia hecha ahora: {@code facturas-2024-01-25_183000.zip}. */
    public String nombreNuevo() {
        return PREFIJO + LocalDateTime.now(reloj).format(NOMBRE) + ".zip";
    }

    /** Hace una copia en el archivo elegido (lo sustituye si ya existe). */
    public Path hacer(Path zip) throws SQLException, IOException {
        escribir(contenido(), zip);
        return zip;
    }

    /** Hace una copia en la carpeta de copias y borra las que sobren. */
    public Path hacerEnCarpeta() throws SQLException, IOException {
        return guardarEnCarpeta(contenido());
    }

    /**
     * La copia de al cerrar la app: solo si algo cambió desde la última copia de
     * la carpeta, para no llenarla de copias iguales.
     *
     * @return la copia nueva, o vacío si no hacía falta
     */
    public Optional<Path> automatica() throws SQLException, IOException {
        Contenido contenido = contenido();
        Optional<Path> ultima = ultima();
        if (ultima.isPresent() && contenido.huella().equals(huellaDe(ultima.get()))) {
            return Optional.empty();
        }
        return Optional.of(guardarEnCarpeta(contenido));
    }

    /** Las copias de la carpeta, de la más nueva a la más vieja. */
    public List<Path> copias() throws IOException {
        if (!Files.isDirectory(carpeta)) {
            return List.of();
        }
        List<Path> copias = new ArrayList<>();
        try (DirectoryStream<Path> archivos = Files.newDirectoryStream(carpeta, PREFIJO + "*.zip")) {
            archivos.forEach(copias::add);
        }
        // El nombre lleva la fecha: ordenar por nombre es ordenar por fecha.
        copias.sort(Comparator.comparing((Path copia) -> copia.getFileName().toString()).reversed());
        return copias;
    }

    public Optional<Path> ultima() throws IOException {
        return copias().stream().findFirst();
    }

    /**
     * Sustituye todos los datos por los de una copia. Antes comprueba que la copia
     * está bien y guarda lo actual en la carpeta de copias, por si acaso.
     *
     * @return la copia de lo que había antes, o vacío si ya estaba copiado
     */
    public Optional<Path> restaurar(Path zip) throws SQLException, IOException {
        return restaurar(zip, false);
    }

    /**
     * Para cuando los datos actuales no se pueden abrir: aparta el archivo de la
     * base (no lo borra) y carga la copia, sin intentar copiar lo actual.
     */
    public void restaurarApartandoLaActual(Path zip) throws SQLException, IOException {
        restaurar(zip, true);
    }

    private Optional<Path> restaurar(Path zip, boolean apartarLaActual) throws SQLException, IOException {
        Path temporal = Files.createTempDirectory("facturas-restaurar");
        try {
            Path sql = temporal.resolve(DATOS);
            Path logo = null;
            try (ZipFile archivo = new ZipFile(zip.toFile())) {
                ZipEntry datos = archivo.getEntry(DATOS);
                if (datos == null) {
                    throw new IOException("Ese archivo no es una copia de Facturas Dúo (no tiene " + DATOS + ").");
                }
                try (InputStream entrada = archivo.getInputStream(datos)) {
                    Files.copy(entrada, sql);
                }
                ZipEntry entradaLogo = archivo.stream()
                        .filter(e -> !e.isDirectory() && e.getName().startsWith(CARPETA_LOGO))
                        .findFirst().orElse(null);
                if (entradaLogo != null) {
                    logo = temporal.resolve("logo" + LogoEmpresa.extension(Path.of(entradaLogo.getName())));
                    try (InputStream entrada = archivo.getInputStream(entradaLogo)) {
                        Files.copy(entrada, logo);
                    }
                }
            } catch (java.util.zip.ZipException e) {
                throw new IOException("Ese archivo no es una copia de Facturas Dúo o está dañado.", e);
            }

            BaseDatos.comprobarVolcado(sql);
            Optional<Path> anterior;
            Path respaldo = null;
            if (apartarLaActual) {
                db.apartar();
                anterior = Optional.empty();
            } else {
                anterior = automatica();
                // La copia con lo que había justo antes (nueva o, si nada cambió, la última).
                respaldo = anterior.isPresent() ? anterior.get() : ultima().orElse(null);
            }
            try {
                db.cargarVolcado(sql);
            } catch (SQLException e) {
                volverA(respaldo, temporal, e);
                throw e;
            }

            if (logo != null) {
                Path nuevo = LogoEmpresa.copiar(logo, db.carpeta());
                empresas.cambiarLogo(nuevo.toString());
                LogoEmpresa.borrarOtros(db.carpeta(), nuevo.toString());
            }
            return anterior;
        } finally {
            borrar(temporal);
        }
    }

    /** Si cargar una copia falla a medias, vuelve a cargar lo que había antes. */
    private void volverA(Path respaldo, Path temporal, SQLException fallo) {
        if (respaldo == null) {
            return;
        }
        Path sql = temporal.resolve("anterior.sql");
        try (ZipFile archivo = new ZipFile(respaldo.toFile());
             InputStream entrada = archivo.getInputStream(archivo.getEntry(DATOS))) {
            Files.copy(entrada, sql, StandardCopyOption.REPLACE_EXISTING);
            db.cargarVolcado(sql);
        } catch (IOException | SQLException | RuntimeException e) {
            fallo.addSuppressed(e);
        }
    }

    private Path guardarEnCarpeta(Contenido contenido) throws IOException {
        Files.createDirectories(carpeta);
        String nombre = nombreNuevo();
        Path zip = carpeta.resolve(nombre);
        // Dos copias en el mismo segundo: «_2» va detrás de «.zip» al ordenar, así sigue siendo la última.
        for (int i = 2; Files.exists(zip); i++) {
            zip = carpeta.resolve(nombre.replace(".zip", "_" + i + ".zip"));
        }
        escribir(contenido, zip);
        List<Path> copias = copias();
        for (int i = CONSERVAR; i < copias.size(); i++) {
            Files.deleteIfExists(copias.get(i));
        }
        return zip;
    }

    private record Contenido(byte[] sql, Path logo, byte[] bytesLogo, String huella) {
    }

    private Contenido contenido() throws SQLException, IOException {
        byte[] sql = (String.join("\n", db.volcado()) + "\n").getBytes(StandardCharsets.UTF_8);
        Path logo = null;
        byte[] bytesLogo = new byte[0];
        Optional<Empresa> empresa = empresas.obtener();
        if (empresa.isPresent() && !empresa.get().logo().isEmpty()) {
            Path ruta = Path.of(empresa.get().logo());
            if (Files.isRegularFile(ruta)) {
                logo = ruta;
                bytesLogo = Files.readAllBytes(ruta);
            }
        }
        return new Contenido(sql, logo, bytesLogo, huella(sql, bytesLogo));
    }

    /** Se escribe en un temporal y luego se mueve: una copia a medias nunca sustituye a una buena. */
    private static void escribir(Contenido contenido, Path zip) throws IOException {
        Path destino = zip.toAbsolutePath();
        if (destino.getParent() != null) {
            Files.createDirectories(destino.getParent());
        }
        Path temporal = destino.resolveSibling(destino.getFileName() + ".parcial");
        try (OutputStream salida = Files.newOutputStream(temporal);
             ZipOutputStream archivo = new ZipOutputStream(salida)) {
            // La huella va en el comentario del zip: así se sabe si algo cambió sin abrirlo entero.
            archivo.setComment(contenido.huella());
            archivo.putNextEntry(new ZipEntry(DATOS));
            archivo.write(contenido.sql());
            archivo.closeEntry();
            if (contenido.logo() != null) {
                archivo.putNextEntry(new ZipEntry(CARPETA_LOGO + "logo" + LogoEmpresa.extension(contenido.logo())));
                archivo.write(contenido.bytesLogo());
                archivo.closeEntry();
            }
        } catch (IOException e) {
            Files.deleteIfExists(temporal);
            throw e;
        }
        Files.move(temporal, destino, StandardCopyOption.REPLACE_EXISTING);
    }

    private static String huellaDe(Path zip) {
        try (ZipFile archivo = new ZipFile(zip.toFile())) {
            String comentario = archivo.getComment();
            return comentario == null ? "" : comentario;
        } catch (IOException e) {
            return "";
        }
    }

    private static String huella(byte[] sql, byte[] logo) {
        try {
            MessageDigest resumen = MessageDigest.getInstance("SHA-256");
            resumen.update(sql);
            resumen.update(logo);
            return HexFormat.of().formatHex(resumen.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void borrar(Path carpeta) {
        try (Stream<Path> rutas = Files.walk(carpeta)) {
            rutas.sorted(Comparator.reverseOrder()).forEach(ruta -> {
                try {
                    Files.deleteIfExists(ruta);
                } catch (IOException e) {
                    // Un temporal que no se puede borrar no estorba.
                }
            });
        } catch (IOException e) {
            // Igual.
        }
    }
}
