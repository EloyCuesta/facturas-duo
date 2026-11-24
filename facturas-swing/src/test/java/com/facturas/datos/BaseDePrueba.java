package com.facturas.datos;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

/**
 * Para los tests que necesitan MySQL. Cada test usa una base nueva
 * {@code facturas_test_xxxxxxxx} que se borra al terminar; nunca toca
 * {@code facturas_app}. Si no hay servidor configurado, el test se salta:
 * <pre>
 *   FACTURAS_TEST_DB_URL=jdbc:mysql://localhost:3306/
 *   FACTURAS_TEST_DB_USER=...   FACTURAS_TEST_DB_PASSWORD=...
 * </pre>
 * El usuario necesita permiso para crear y borrar bases {@code facturas_test_%}.
 */
public abstract class BaseDePrueba {
    protected BaseDatos db;
    private String servidor;
    private String nombre;

    @BeforeEach
    protected void crearBase() throws SQLException {
        servidor = System.getenv("FACTURAS_TEST_DB_URL");
        Assumptions.assumeTrue(servidor != null && !servidor.isBlank(),
                "Sin FACTURAS_TEST_DB_URL: se saltan los tests con MySQL");
        nombre = "facturas_test_" + UUID.randomUUID().toString().substring(0, 8);
        try (Connection conexion = servidor(); Statement sentencia = conexion.createStatement()) {
            sentencia.execute("CREATE DATABASE " + nombre + " CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
        }
        db = new BaseDatos(new BaseDatos.Configuracion(urlDe(nombre), usuario(), contrasena()));
    }

    @AfterEach
    protected void borrarBase() throws SQLException {
        if (nombre == null) {
            return;
        }
        try (Connection conexion = servidor(); Statement sentencia = conexion.createStatement()) {
            sentencia.execute("DROP DATABASE IF EXISTS " + nombre);
        }
    }

    protected Connection directa() throws SQLException {
        return DriverManager.getConnection(urlDe(nombre), usuario(), contrasena());
    }

    private Connection servidor() throws SQLException {
        return DriverManager.getConnection(urlDe(""), usuario(), contrasena());
    }

    private String urlDe(String base) {
        String raiz = servidor.endsWith("/") ? servidor : servidor + "/";
        return raiz + base + "?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true";
    }

    private static String usuario() {
        return System.getenv().getOrDefault("FACTURAS_TEST_DB_USER", "root");
    }

    private static String contrasena() {
        return System.getenv().getOrDefault("FACTURAS_TEST_DB_PASSWORD", "");
    }
}
