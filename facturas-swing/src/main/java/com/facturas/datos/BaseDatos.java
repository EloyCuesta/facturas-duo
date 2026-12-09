package com.facturas.datos;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * La base de datos de la app: un archivo H2 ({@code facturas.mv.db}) en la
 * carpeta de datos (ver {@link Carpetas}). No hay servidor que instalar ni
 * conexión que configurar: la base va dentro del programa.
 * <p>
 * Cada operación pide su conexión y la cierra; la base sigue abierta mientras
 * dure la app ({@code DB_CLOSE_DELAY=-1}) y se cierra con {@link #cerrar()}.
 * Mientras está abierta, otra ventana de la app no puede usarla
 * ({@link BaseEnUso}).
 */
public final class BaseDatos {
    static final String ARCHIVO = "facturas";
    /** Versión del esquema que entiende esta versión de la app. */
    static final int VERSION = 1;
    private static final int H2_BASE_EN_USO = 90020;
    private static final String USUARIO = "sa";

    @FunctionalInterface
    public interface Trabajo<T> {
        T hacer(Connection conexion) throws SQLException;
    }

    private final Path carpeta;
    private final String url;
    private volatile boolean esquemaListo;
    private volatile boolean abierta;

    public BaseDatos(Path carpeta) {
        this.carpeta = carpeta.toAbsolutePath();
        this.url = urlDe(this.carpeta.resolve(ARCHIVO)) + ";DB_CLOSE_DELAY=-1";
    }

    /** La carpeta donde están los datos. */
    public Path carpeta() {
        return carpeta;
    }

    /** El archivo de la base, para enseñarlo en pantalla. */
    public Path archivo() {
        return carpeta.resolve(ARCHIVO + ".mv.db");
    }

    public Connection conexion() throws SQLException {
        Connection conexion = abrir();
        if (!esquemaListo) {
            try {
                prepararEsquema(conexion);
            } catch (SQLException | RuntimeException e) {
                conexion.close();
                throw e;
            }
        }
        return conexion;
    }

    /** Ejecuta el trabajo en una transacción: o se guarda todo o nada. */
    public <T> T enTransaccion(Trabajo<T> trabajo) throws SQLException {
        try (Connection conexion = conexion()) {
            conexion.setAutoCommit(false);
            try {
                T resultado = trabajo.hacer(conexion);
                conexion.commit();
                return resultado;
            } catch (SQLException | RuntimeException e) {
                conexion.rollback();
                throw e;
            }
        }
    }

    /** Abre la base (la crea si es la primera vez) y deja las tablas listas. Se puede repetir sin miedo. */
    public void prepararEsquema() throws SQLException {
        try (Connection conexion = abrir()) {
            prepararEsquema(conexion);
        }
    }

    /** Cierra la base del todo (escribe lo pendiente y suelta el archivo). Se puede volver a abrir. */
    public synchronized void cerrar() {
        if (!abierta) {
            return;
        }
        try (Connection conexion = DriverManager.getConnection(url, USUARIO, "");
             Statement sentencia = conexion.createStatement()) {
            sentencia.execute("SHUTDOWN");
        } catch (SQLException e) {
            // Al cerrar la app no hay nada más que hacer: H2 también se cierra solo al salir.
        } finally {
            abierta = false;
            esquemaListo = false;
        }
    }

    /**
     * Todos los datos como sentencias SQL de texto (lo que hace {@code SCRIPT} de
     * H2). Sirve de copia de seguridad: no depende de la versión de H2.
     */
    public List<String> volcado() throws SQLException {
        try (Connection conexion = conexion();
             Statement sentencia = conexion.createStatement();
             ResultSet filas = sentencia.executeQuery("SCRIPT")) {
            List<String> lineas = new ArrayList<>();
            while (filas.next()) {
                lineas.add(filas.getString(1));
            }
            return lineas;
        }
    }

    /**
     * Comprueba que un volcado se puede cargar y es de esta app, en una base de
     * prueba en memoria: así un archivo dañado no llega a tocar los datos.
     */
    public static void comprobarVolcado(Path volcado) throws SQLException {
        String memoria = "jdbc:h2:mem:comprobar-" + UUID.randomUUID();
        try (Connection conexion = DriverManager.getConnection(memoria, USUARIO, "");
             Statement sentencia = conexion.createStatement()) {
            sentencia.execute("RUNSCRIPT FROM " + literal(volcado) + " CHARSET 'UTF-8'");
            int version = versionDe(conexion);
            for (String tabla : List.of("CLIENTES", "EMPRESA", "FACTURAS")) {
                if (!existeTabla(conexion, tabla)) {
                    throw new SQLException("La copia no es de Facturas Dúo: le falta la tabla " + tabla.toLowerCase() + ".");
                }
            }
            if (version > VERSION) {
                throw new SQLException("La copia es de una versión más nueva de Facturas Dúo. Instala la última versión.");
            }
        }
    }

    /**
     * Sustituye todos los datos por los de un volcado. Comprobarlo antes con
     * {@link #comprobarVolcado(Path)}: si esto falla a medias, la base queda vacía.
     */
    public synchronized void cargarVolcado(Path volcado) throws SQLException {
        try (Connection conexion = abrir(); Statement sentencia = conexion.createStatement()) {
            sentencia.execute("DROP ALL OBJECTS");
            esquemaListo = false;
            sentencia.execute("RUNSCRIPT FROM " + literal(volcado) + " CHARSET 'UTF-8'");
            prepararEsquema(conexion);
        }
    }

    /**
     * Cuando el archivo de la base no se puede abrir: lo cierra y lo renombra
     * (no lo borra) para empezar con uno nuevo o restaurar una copia.
     *
     * @return dónde ha quedado el archivo apartado, o null si no había
     */
    public synchronized Path apartar() throws IOException {
        cerrar();
        Path archivo = archivo();
        if (!Files.exists(archivo)) {
            return null;
        }
        Path apartado = archivo.resolveSibling(archivo.getFileName() + ".apartado-" + System.currentTimeMillis());
        Files.move(archivo, apartado);
        return apartado;
    }

    private synchronized void prepararEsquema(Connection conexion) throws SQLException {
        if (esquemaListo) {
            return;
        }
        int version = versionDe(conexion);
        if (version > VERSION) {
            throw new SQLException("Estos datos son de una versión más nueva de Facturas Dúo. Instala la última versión.");
        }
        if (version == 0) {
            crearDesdeCero(conexion);
        }
        // Cuando haya versión 2: aquí irán los pasos para pasar de «version» a VERSION.
        esquemaListo = true;
    }

    private static void crearDesdeCero(Connection conexion) throws SQLException {
        boolean vacia = !hayTablas(conexion);
        try (Statement sentencia = conexion.createStatement()) {
            if (vacia) {
                // Ordena y compara sin distinguir mayúsculas ni tildes («Álvarez» junto a «alvarez»).
                // Solo se puede poner con la base vacía.
                sentencia.execute("SET COLLATION SPANISH STRENGTH PRIMARY");
            }
            for (String sql : sentenciasDelEsquema()) {
                sentencia.execute(sql);
            }
            sentencia.execute("CREATE TABLE IF NOT EXISTS esquema (version INT NOT NULL)");
            sentencia.execute("DELETE FROM esquema");
        }
        try (PreparedStatement sentencia = conexion.prepareStatement("INSERT INTO esquema (version) VALUES (?)")) {
            sentencia.setInt(1, VERSION);
            sentencia.executeUpdate();
        }
    }

    private synchronized Connection abrir() throws SQLException {
        try {
            Files.createDirectories(carpeta);
        } catch (IOException e) {
            throw new SQLException("No se puede crear la carpeta de los datos " + carpeta + ": " + e.getMessage(), e);
        }
        try {
            Connection conexion = DriverManager.getConnection(url, USUARIO, "");
            abierta = true;
            return conexion;
        } catch (SQLException e) {
            if (e.getErrorCode() == H2_BASE_EN_USO) {
                throw new BaseEnUso(carpeta, e);
            }
            throw e;
        }
    }

    /** Las sentencias de schema.sql, sin comentarios. */
    static List<String> sentenciasDelEsquema() {
        String esquema;
        try (InputStream entrada = BaseDatos.class.getResourceAsStream("/schema.sql")) {
            if (entrada == null) {
                throw new IllegalStateException("Falta schema.sql en la aplicación");
            }
            esquema = new String(entrada.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        StringBuilder sinComentarios = new StringBuilder();
        for (String linea : esquema.split("\\R")) {
            int comentario = linea.indexOf("--");
            sinComentarios.append(comentario >= 0 ? linea.substring(0, comentario) : linea).append('\n');
        }
        List<String> sentencias = new ArrayList<>();
        for (String sentencia : sinComentarios.toString().split(";")) {
            String limpia = sentencia.trim();
            if (!limpia.isEmpty()) {
                sentencias.add(limpia);
            }
        }
        return sentencias;
    }

    /** 0 si la base no tiene aún el esquema de la app. */
    static int versionDe(Connection conexion) throws SQLException {
        if (!existeTabla(conexion, "ESQUEMA")) {
            return 0;
        }
        try (Statement sentencia = conexion.createStatement();
             ResultSet fila = sentencia.executeQuery("SELECT MAX(version) FROM esquema")) {
            return fila.next() ? fila.getInt(1) : 0;
        }
    }

    private static boolean hayTablas(Connection conexion) throws SQLException {
        try (Statement sentencia = conexion.createStatement();
             ResultSet fila = sentencia.executeQuery(
                     "SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_SCHEMA = 'PUBLIC'")) {
            return fila.next() && fila.getInt(1) > 0;
        }
    }

    private static boolean existeTabla(Connection conexion, String tabla) throws SQLException {
        try (PreparedStatement sentencia = conexion.prepareStatement(
                "SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_SCHEMA = 'PUBLIC' AND TABLE_NAME = ?")) {
            sentencia.setString(1, tabla);
            try (ResultSet fila = sentencia.executeQuery()) {
                return fila.next() && fila.getInt(1) > 0;
            }
        }
    }

    private static String urlDe(Path base) {
        return "jdbc:h2:file:" + base.toString().replace('\\', '/');
    }

    /** Una ruta como texto SQL entre comillas simples. */
    private static String literal(Path ruta) {
        return "'" + ruta.toAbsolutePath().toString().replace('\\', '/').replace("'", "''") + "'";
    }
}
