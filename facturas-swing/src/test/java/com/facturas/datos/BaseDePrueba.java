package com.facturas.datos;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;

/**
 * Para los tests que usan la base de datos: cada test tiene la suya, vacía, en
 * una carpeta temporal. No hace falta instalar nada ni toca los datos de la app.
 */
public abstract class BaseDePrueba {
    @TempDir
    protected Path carpetaDeLaBase;
    protected BaseDatos db;

    @BeforeEach
    protected void crearBase() throws SQLException {
        db = new BaseDatos(carpetaDeLaBase);
        db.prepararEsquema();
    }

    @AfterEach
    protected void cerrarBase() {
        db.cerrar();
    }

    protected Connection directa() throws SQLException {
        return db.conexion();
    }
}
