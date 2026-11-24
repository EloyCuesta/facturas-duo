package com.facturas.datos;

import com.facturas.Ejemplos;
import com.facturas.dominio.Cliente;
import com.facturas.dominio.DatosFactura;
import com.facturas.dominio.Empresa;
import com.facturas.dominio.FacturaGuardada;
import com.facturas.dominio.FormaPago;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TimeZone;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RepositoriosTest extends BaseDePrueba {

    @Test
    void elEsquemaSeCreaYSePuedeRepetir() throws Exception {
        db.prepararEsquema();
        new BaseDatos(db.configuracion()).prepararEsquema();
        assertEquals(0, new ClienteRepositorio(db).contar());
        assertEquals(0, new FacturaRepositorio(db).contar());
        assertEquals(List.of("clientes", "empresa", "facturas"), tablas());
    }

    @Test
    void actualizaUnaBaseDeLaPrimeraVersion() throws Exception {
        try (Connection conexion = directa(); Statement sentencia = conexion.createStatement()) {
            sentencia.execute("CREATE TABLE clientes (id INT AUTO_INCREMENT PRIMARY KEY, nombre VARCHAR(120) NOT NULL,"
                    + " nif VARCHAR(20) NOT NULL UNIQUE)");
            sentencia.execute("CREATE TABLE empresa (id INT AUTO_INCREMENT PRIMARY KEY, nombre VARCHAR(160) NOT NULL,"
                    + " nif VARCHAR(20) NOT NULL)");
            sentencia.execute("CREATE TABLE facturas (id INT AUTO_INCREMENT PRIMARY KEY, numero VARCHAR(80) NOT NULL)");
            sentencia.execute("INSERT INTO clientes (nombre, nif) VALUES ('Bar Viejo', 'B1')");
        }

        db.prepararEsquema();

        Cliente viejo = new ClienteRepositorio(db).todos().get(0);
        assertEquals("Bar Viejo", viejo.nombreComercial());
        assertEquals("", viejo.razonSocial());
        FacturaRepositorio facturas = new FacturaRepositorio(db);
        db.enTransaccion(c -> facturas.sustituir(c, factura("1", viejo)));
        assertEquals(FormaPago.METALICO, facturas.buscar("", "", "").get(0).formaPago());
    }

    @Test
    void guardaEditaYBorraClientes() throws Exception {
        ClienteRepositorio clientes = new ClienteRepositorio(db);
        Cliente guardado = clientes.guardar(Ejemplos.comercio().conId(0));
        assertTrue(guardado.id() > 0);

        Cliente editado = new Cliente(guardado.id(), "El salón vintage", "Ana Prueba Gómez", "12345678Z",
                "C/ Nueva 1", "39300", "Torrelavega", "600000001", "");
        clientes.guardar(editado);
        assertEquals(editado, clientes.porId(guardado.id()).orElseThrow());

        DatoRepetido repetido = assertThrows(DatoRepetido.class,
                () -> clientes.guardar(Ejemplos.comunidad().conId(0).conNif("12345678Z")));
        assertEquals("Ya hay otro cliente con el NIF 12345678Z.", repetido.getMessage());

        clientes.eliminar(guardado.id());
        assertEquals(0, clientes.contar());
    }

    @Test
    void importarActualizaPorNifSinContarGuionesNiEspacios() throws Exception {
        ClienteRepositorio clientes = new ClienteRepositorio(db);
        Cliente existente = clientes.guardar(new Cliente(0, "Bar Uno", "", "12345678-Z", "C/ Vieja", "", "", "", ""));

        ClienteRepositorio.Importacion resultado = clientes.importar(List.of(
                new Cliente(0, "Bar Uno", "Ana Prueba", "12345678 z", "C/ Nueva", "39300", "Torrelavega", "", ""),
                Ejemplos.comunidad().conId(0)), 2);

        assertEquals(new ClienteRepositorio.Importacion(1, 1, 2), resultado);
        Cliente actualizado = clientes.porId(existente.id()).orElseThrow();
        assertEquals("C/ Nueva", actualizado.direccion());
        assertEquals("12345678Z", actualizado.nif());
        assertEquals(2, clientes.contar());
    }

    @Test
    void laEmpresaEsUnaSolaFila() throws Exception {
        EmpresaRepositorio empresas = new EmpresaRepositorio(db);
        assertEquals(Optional.empty(), empresas.obtener());
        empresas.guardar(Ejemplos.empresa().conId(0));
        Empresa sinId = new Empresa(0, "Otro nombre", "00000000-T", "C/ Mayor 1", "39300", "Torrelavega",
                "600000000", "a@example.com", "");
        empresas.guardar(sinId);
        assertEquals("Otro nombre", empresas.obtener().orElseThrow().nombre());
        try (Connection conexion = directa(); Statement s = conexion.createStatement();
             ResultSet filas = s.executeQuery("SELECT COUNT(*) FROM empresa")) {
            filas.next();
            assertEquals(1, filas.getInt(1));
        }
    }

    @Test
    void sustituirDejaUnaSolaFacturaPorNumero() throws Exception {
        Cliente cliente = new ClienteRepositorio(db).guardar(Ejemplos.comercio().conId(0));
        FacturaRepositorio facturas = new FacturaRepositorio(db);
        db.enTransaccion(c -> facturas.sustituir(c, factura("269", cliente)));
        db.enTransaccion(c -> facturas.sustituir(c, factura("269", cliente)));
        db.enTransaccion(c -> facturas.sustituir(c, factura("270", cliente)));

        assertEquals(2, facturas.contar());
        assertEquals(Set.of("269", "270"), facturas.numeros());
        assertEquals(Optional.of(270L), facturas.ultimoNumero());
    }

    @Test
    void buscaPorClienteNumeroYFecha() throws Exception {
        Cliente cliente = new ClienteRepositorio(db).guardar(Ejemplos.comercio().conId(0));
        FacturaRepositorio facturas = new FacturaRepositorio(db);
        db.enTransaccion(c -> facturas.sustituir(c, factura("269", cliente)));

        assertEquals(1, facturas.buscar("prueba", "", "").size());
        assertEquals(1, facturas.buscar("", "69", "").size());
        assertEquals(1, facturas.buscar("", "", "25/01/2024").size());
        assertEquals(1, facturas.buscar("", "", "2024-01").size());
        assertEquals(0, facturas.buscar("", "", "%").size(), "un % se busca como texto");
        assertEquals(0, facturas.buscar("otro", "", "").size());
    }

    @Test
    void laFechaNoSeMueveConLaZonaHoraria() throws Exception {
        TimeZone original = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Kiritimati"));
            Cliente cliente = new ClienteRepositorio(db).guardar(Ejemplos.comercio().conId(0));
            FacturaRepositorio facturas = new FacturaRepositorio(db);
            FacturaGuardada guardada = db.enTransaccion(c -> facturas.sustituir(c, factura("1", cliente)));
            assertEquals(LocalDate.of(2024, 1, 25), guardada.fecha());
        } finally {
            TimeZone.setDefault(original);
        }
    }

    @Test
    void borrarUnClienteConservaSusFacturas() throws Exception {
        ClienteRepositorio clientes = new ClienteRepositorio(db);
        Cliente cliente = clientes.guardar(Ejemplos.comercio().conId(0));
        FacturaRepositorio facturas = new FacturaRepositorio(db);
        db.enTransaccion(c -> facturas.sustituir(c, factura("1", cliente)));

        clientes.eliminar(cliente.id());

        FacturaGuardada huerfana = facturas.buscar("", "", "").get(0);
        assertNull(huerfana.clienteId());
        assertEquals("Ana Prueba Gómez", huerfana.clienteNombre());
        assertEquals(new BigDecimal("25.45"), huerfana.total());
    }

    private static FacturaGuardada factura(String numero, Cliente cliente) {
        DatosFactura datos = Ejemplos.factura(numero, cliente, "21.03", "4.42", "25.45", FormaPago.METALICO);
        return FacturaGuardada.nueva(datos, Path.of("factura_" + numero + ".pdf"));
    }

    private List<String> tablas() throws Exception {
        try (Connection conexion = directa(); Statement s = conexion.createStatement();
             ResultSet filas = s.executeQuery("SHOW TABLES")) {
            List<String> nombres = new java.util.ArrayList<>();
            while (filas.next()) {
                nombres.add(filas.getString(1));
            }
            return nombres;
        }
    }
}
