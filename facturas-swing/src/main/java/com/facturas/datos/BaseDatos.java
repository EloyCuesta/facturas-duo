package com.facturas.datos;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * La conexión con MySQL. Cada dato sale de lo primero que haya de esto:
 * <ol>
 *   <li>la variable de entorno o la propiedad de Java (las de siempre):
 *   <pre>
 *     FACTURAS_DB_URL       / facturas.db.url
 *     FACTURAS_DB_USER      / facturas.db.user
 *     FACTURAS_DB_PASSWORD  / facturas.db.password
 *   </pre></li>
 *   <li>lo que se guardó en la app («Cambiar conexión…», al arrancar o en Ajustes);</li>
 *   <li>el valor por defecto: {@code localhost:3306}, usuario root, contraseña mysql.</li>
 * </ol>
 * Cada operación abre su conexión y la cierra: es una app de escritorio de una
 * sola persona y así no hay conexiones caducadas que gestionar.
 */
public final class BaseDatos {
    static final String SERVIDOR_POR_DEFECTO = "localhost:3306";
    static final String BASE = "facturas_app";
    /** connectTimeout: si MySQL no contesta, el aviso sale en 5 segundos y no en 20. */
    static final String PARAMETROS = "useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true"
            + "&createDatabaseIfNotExist=true&connectTimeout=5000";
    static final String URL_POR_DEFECTO = "jdbc:mysql://" + SERVIDOR_POR_DEFECTO + "/" + BASE + "?" + PARAMETROS;

    private static final String[][] VARIABLES = {
            {"FACTURAS_DB_URL", "facturas.db.url"},
            {"FACTURAS_DB_USER", "facturas.db.user"},
            {"FACTURAS_DB_PASSWORD", "facturas.db.password"},
    };

    /** Columnas que se añadieron después de la primera versión: {tabla, columna, definición}. */
    private static final String[][] COLUMNAS_NUEVAS = {
            {"clientes", "razon_social", "VARCHAR(160) AFTER nombre"},
            {"clientes", "direccion", "VARCHAR(220) AFTER nif"},
            {"clientes", "codigo_postal", "VARCHAR(12) AFTER direccion"},
            {"clientes", "localidad", "VARCHAR(120) AFTER codigo_postal"},
            {"clientes", "telefono", "VARCHAR(40) AFTER localidad"},
            {"clientes", "email", "VARCHAR(160) AFTER telefono"},
            {"empresa", "direccion", "VARCHAR(220) AFTER nif"},
            {"empresa", "codigo_postal", "VARCHAR(12) AFTER direccion"},
            {"empresa", "localidad", "VARCHAR(120) AFTER codigo_postal"},
            {"empresa", "telefono", "VARCHAR(40) AFTER localidad"},
            {"empresa", "email", "VARCHAR(160) AFTER telefono"},
            {"empresa", "logo_path", "VARCHAR(500) AFTER email"},
            {"facturas", "fecha", "DATE NOT NULL AFTER numero"},
            {"facturas", "cliente_id", "INT AFTER fecha"},
            {"facturas", "cliente_nombre", "VARCHAR(160) NOT NULL AFTER cliente_id"},
            {"facturas", "concepto", "VARCHAR(255) AFTER cliente_nombre"},
            {"facturas", "base_imponible", "DECIMAL(12, 2) NOT NULL AFTER concepto"},
            {"facturas", "iva", "DECIMAL(12, 2) NOT NULL AFTER base_imponible"},
            {"facturas", "total", "DECIMAL(12, 2) NOT NULL AFTER iva"},
            {"facturas", "pdf_path", "VARCHAR(600) NOT NULL AFTER total"},
            {"facturas", "forma_pago", "VARCHAR(20) AFTER pdf_path"},
            {"facturas", "created_at", "TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP AFTER forma_pago"},
    };

    public record Configuracion(String url, String usuario, String contrasena) {
        public Configuracion {
            url = url == null ? "" : url.trim();
            usuario = usuario == null ? "" : usuario.trim();
            contrasena = contrasena == null ? "" : contrasena;
        }

        public static Configuracion desdeEntorno() {
            return desdeEntorno(null);
        }

        /** @param guardada la que se guardó en la app, o null */
        public static Configuracion desdeEntorno(Configuracion guardada) {
            return new Configuracion(
                    valor(VARIABLES[0], guardada == null ? null : guardada.url(), URL_POR_DEFECTO),
                    valor(VARIABLES[1], guardada == null ? null : guardada.usuario(), "root"),
                    valor(VARIABLES[2], guardada == null ? null : guardada.contrasena(), "mysql"));
        }

        /** Una conexión a la base {@code facturas_app} de un servidor («localhost:3306»). */
        public static Configuracion local(String servidor, String usuario, String contrasena) {
            String limpio = servidor == null || servidor.isBlank() ? SERVIDOR_POR_DEFECTO : servidor.trim();
            return new Configuracion("jdbc:mysql://" + limpio + "/" + BASE + "?" + PARAMETROS, usuario, contrasena);
        }

        /** El «servidor:puerto» de la URL, o el de por defecto si la URL no se entiende. */
        public String servidor() {
            String prefijo = "jdbc:mysql://";
            if (!url.startsWith(prefijo)) {
                return SERVIDOR_POR_DEFECTO;
            }
            String resto = url.substring(prefijo.length());
            int fin = resto.length();
            for (char separador : new char[]{'/', '?'}) {
                int posicion = resto.indexOf(separador);
                if (posicion >= 0) {
                    fin = Math.min(fin, posicion);
                }
            }
            String servidor = resto.substring(0, fin);
            return servidor.isBlank() ? SERVIDOR_POR_DEFECTO : servidor;
        }

        /** Para mostrar en pantalla: sin la contraseña y sin los parámetros. */
        public String descripcion() {
            int interrogacion = url.indexOf('?');
            return (interrogacion < 0 ? url : url.substring(0, interrogacion)) + " (usuario " + usuario + ")";
        }

        /**
         * Las variables de entorno o propiedades de Java que están puestas: mandan
         * sobre lo que se guarde en la app. Vacía si no hay ninguna.
         */
        public static List<String> variablesQueMandan() {
            List<String> puestas = new ArrayList<>();
            for (String[] variable : VARIABLES) {
                if (!vacio(System.getenv(variable[0]))) {
                    puestas.add(variable[0]);
                } else if (!vacio(System.getProperty(variable[1]))) {
                    puestas.add(variable[1]);
                }
            }
            return puestas;
        }

        private static String valor(String[] variable, String guardado, String porDefecto) {
            String entorno = System.getenv(variable[0]);
            if (!vacio(entorno)) {
                return entorno;
            }
            String propiedad = System.getProperty(variable[1]);
            if (!vacio(propiedad)) {
                return propiedad;
            }
            // Una contraseña vacía guardada es válida (MySQL sin contraseña); una URL o un usuario vacíos, no.
            boolean esContrasena = variable == VARIABLES[2];
            if (guardado != null && (esContrasena || !guardado.isBlank())) {
                return guardado;
            }
            return porDefecto;
        }

        private static boolean vacio(String texto) {
            return texto == null || texto.isBlank();
        }
    }

    @FunctionalInterface
    public interface Trabajo<T> {
        T hacer(Connection conexion) throws SQLException;
    }

    private volatile Configuracion configuracion;
    private volatile boolean esquemaListo;

    public BaseDatos(Configuracion configuracion) {
        this.configuracion = configuracion;
    }

    public static BaseDatos desdeEntorno() {
        return new BaseDatos(Configuracion.desdeEntorno());
    }

    public Configuracion configuracion() {
        return configuracion;
    }

    /**
     * Pasa a usar otra conexión. Todos los repositorios comparten esta BaseDatos,
     * así que el cambio vale al momento; el esquema se vuelve a preparar.
     */
    public synchronized void cambiar(Configuracion nueva) {
        configuracion = nueva;
        esquemaListo = false;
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

    /** Crea las tablas que falten y añade las columnas nuevas. Se puede repetir sin miedo. */
    public void prepararEsquema() throws SQLException {
        try (Connection conexion = abrir()) {
            prepararEsquema(conexion);
        }
    }

    private synchronized void prepararEsquema(Connection conexion) throws SQLException {
        if (esquemaListo) {
            return;
        }
        try (Statement sentencia = conexion.createStatement()) {
            for (String sql : sentenciasDelEsquema()) {
                sentencia.execute(sql);
            }
        }
        for (String[] columna : COLUMNAS_NUEVAS) {
            if (!existeColumna(conexion, columna[0], columna[1])) {
                try (Statement sentencia = conexion.createStatement()) {
                    sentencia.execute("ALTER TABLE " + columna[0] + " ADD COLUMN " + columna[1] + " " + columna[2]);
                }
            }
        }
        esquemaListo = true;
    }

    private Connection abrir() throws SQLException {
        Configuracion actual = configuracion;
        return DriverManager.getConnection(actual.url(), actual.usuario(), actual.contrasena());
    }

    /** Las sentencias de schema.sql sin crear ni elegir base: esa es la de la URL. */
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
            String mayusculas = limpia.toUpperCase();
            if (!limpia.isEmpty() && !mayusculas.startsWith("CREATE DATABASE") && !mayusculas.startsWith("USE ")) {
                sentencias.add(limpia);
            }
        }
        return sentencias;
    }

    private static boolean existeColumna(Connection conexion, String tabla, String columna) throws SQLException {
        DatabaseMetaData metadatos = conexion.getMetaData();
        try (ResultSet columnas = metadatos.getColumns(conexion.getCatalog(), null, tabla, columna)) {
            return columnas.next();
        }
    }
}
