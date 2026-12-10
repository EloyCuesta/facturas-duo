package com.facturas.datos;

import com.facturas.dominio.Cliente;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** La base de datos dentro del programa: se crea sola, sin servidor. */
class BaseDatosTest {
    @TempDir
    Path carpeta;
    private BaseDatos db;

    @AfterEach
    void cerrar() {
        if (db != null) {
            db.cerrar();
        }
        System.clearProperty(Carpetas.PROPIEDAD);
    }

    @Test
    void laPrimeraVezCreaElArchivoYLasTablas() throws Exception {
        Path datos = carpeta.resolve("no existe aún");
        db = new BaseDatos(datos);
        db.prepararEsquema();
        assertTrue(Files.exists(db.archivo()), "crea la carpeta y facturas.mv.db");
        assertEquals(datos.resolve("facturas.mv.db"), db.archivo());
        try (Connection conexion = db.conexion()) {
            assertEquals(List.of("CLIENTES", "EMPRESA", "ESQUEMA", "FACTURAS"), tablas(conexion));
            assertEquals(BaseDatos.VERSION, BaseDatos.versionDe(conexion));
        }
    }

    @Test
    void elEsquemaSePuedeRepetirYLosDatosSeQuedan() throws Exception {
        db = new BaseDatos(carpeta);
        new ClienteRepositorio(db).guardar(new Cliente(0, "Bar Uno", "", "B1", "", "", "", "", ""));
        db.cerrar();

        db = new BaseDatos(carpeta);
        db.prepararEsquema();
        db.prepararEsquema();
        assertEquals(1, new ClienteRepositorio(db).contar());
    }

    @Test
    void ordenaLosClientesSinMirarMayusculasNiTildes() throws Exception {
        db = new BaseDatos(carpeta);
        ClienteRepositorio clientes = new ClienteRepositorio(db);
        for (String[] cliente : new String[][]{{"zapatería", "1"}, {"Álvarez", "2"}, {"barra", "3"}, {"Ñandú", "4"}, {"nube", "5"}}) {
            clientes.guardar(new Cliente(0, cliente[0], "", cliente[1], "", "", "", "", ""));
        }
        assertEquals(List.of("Álvarez", "barra", "nube", "Ñandú", "zapatería"),
                clientes.todos().stream().map(Cliente::nombreComercial).toList());
    }

    @Test
    void unaBaseDeUnaVersionMasNuevaNoSeAbre() throws Exception {
        db = new BaseDatos(carpeta);
        try (Connection conexion = db.conexion(); Statement sentencia = conexion.createStatement()) {
            sentencia.execute("UPDATE esquema SET version = " + (BaseDatos.VERSION + 1));
        }
        db.cerrar();

        db = new BaseDatos(carpeta);
        SQLException error = assertThrows(SQLException.class, db::prepararEsquema);
        assertTrue(error.getMessage().contains("versión más nueva"), error.getMessage());
    }

    @Test
    void apartarRenombraElArchivoSinBorrarlo() throws Exception {
        db = new BaseDatos(carpeta);
        db.prepararEsquema();
        Path apartado = db.apartar();
        assertNotNull(apartado);
        assertTrue(Files.exists(apartado));
        assertFalse(Files.exists(db.archivo()));
        db.prepararEsquema();
        assertTrue(Files.exists(db.archivo()), "se vuelve a crear vacía");
    }

    @Test
    void elEsquemaNoTieneNadaDeMySql() {
        List<String> sentencias = BaseDatos.sentenciasDelEsquema();
        assertEquals(5, sentencias.size(), sentencias::toString);
        assertTrue(sentencias.stream().noneMatch(s -> s.contains("AUTO_INCREMENT") || s.startsWith("USE ")));
    }

    @Test
    void laCarpetaDeDatosSePuedeCambiarConUnaPropiedad() {
        assumeTrue(System.getenv(Carpetas.VARIABLE) == null, "hay FACTURAS_DATOS en este equipo");
        System.setProperty(Carpetas.PROPIEDAD, carpeta.resolve("portatil").toString());
        assertEquals(carpeta.resolve("portatil"), Carpetas.datos());
        System.clearProperty(Carpetas.PROPIEDAD);
        assertTrue(Carpetas.datos().endsWith(Carpetas.NOMBRE) || Carpetas.datos().toString().contains("facturas-duo"));
        assertTrue(Carpetas.copias().endsWith(Path.of("Facturas", "Copias")));
    }

    private static List<String> tablas(Connection conexion) throws SQLException {
        try (Statement s = conexion.createStatement();
             ResultSet filas = s.executeQuery("SELECT TABLE_NAME FROM INFORMATION_SCHEMA.TABLES"
                     + " WHERE TABLE_SCHEMA = 'PUBLIC' ORDER BY TABLE_NAME")) {
            List<String> nombres = new java.util.ArrayList<>();
            while (filas.next()) {
                nombres.add(filas.getString(1));
            }
            return nombres;
        }
    }
}
