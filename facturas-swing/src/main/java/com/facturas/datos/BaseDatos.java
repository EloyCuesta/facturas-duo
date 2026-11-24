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
 * La conexión con MySQL. Se configura con variables de entorno o propiedades
 * de Java (las mismas de siempre):
 * <pre>
 *   FACTURAS_DB_URL       / facturas.db.url
 *   FACTURAS_DB_USER      / facturas.db.user       (por defecto root)
 *   FACTURAS_DB_PASSWORD  / facturas.db.password   (por defecto mysql)
 * </pre>
 * Cada operación abre su conexión y la cierra: es una app de escritorio de una
 * sola persona y así no hay conexiones caducadas que gestionar.
 */
public final class BaseDatos {
    static final String URL_POR_DEFECTO = "jdbc:mysql://localhost:3306/facturas_app"
            + "?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true&createDatabaseIfNotExist=true";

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
        public static Configuracion desdeEntorno() {
            return new Configuracion(
                    valor("FACTURAS_DB_URL", "facturas.db.url", URL_POR_DEFECTO),
                    valor("FACTURAS_DB_USER", "facturas.db.user", "root"),
                    valor("FACTURAS_DB_PASSWORD", "facturas.db.password", "mysql"));
        }

        /** Para mostrar en pantalla: sin la contraseña y sin los parámetros. */
        public String descripcion() {
            int interrogacion = url.indexOf('?');
            return (interrogacion < 0 ? url : url.substring(0, interrogacion)) + " (usuario " + usuario + ")";
        }

        private static String valor(String variable, String propiedad, String porDefecto) {
            String valor = System.getenv(variable);
            if (valor != null && !valor.isBlank()) {
                return valor;
            }
            return System.getProperty(propiedad, porDefecto);
        }
    }

    @FunctionalInterface
    public interface Trabajo<T> {
        T hacer(Connection conexion) throws SQLException;
    }

    private final Configuracion configuracion;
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
        return DriverManager.getConnection(configuracion.url(), configuracion.usuario(), configuracion.contrasena());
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
