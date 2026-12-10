package com.facturas.datos;

import com.facturas.Ejemplos;
import com.facturas.dominio.Cliente;
import com.facturas.dominio.ClienteLeido;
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
        assertEquals(0, new ClienteRepositorio(db).contar());
        assertEquals(0, new FacturaRepositorio(db).contar());
        assertEquals(Optional.empty(), new FacturaRepositorio(db).ultimoNumero());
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
        Cliente existente = clientes.guardar(new Cliente(0, "Bar Uno", "", "12345678-Z", "C/ Vieja", "", "", "",
                "bar@example.com"));

        ClienteRepositorio.Importacion resultado = clientes.importar(List.of(
                new ClienteLeido("comercios", 2,
                        new Cliente(0, "Bar Uno", "Ana Prueba", "12345678 z", "C/ Nueva", "39300", "Torrelavega", "", "")),
                new ClienteLeido("sociedades", 2, Ejemplos.comunidad().conId(0)),
                new ClienteLeido("sociedades", 3, Ejemplos.comunidad().conId(0))), 2);

        assertEquals(new ClienteRepositorio.Importacion(1, 1, 0, 3), resultado);
        Cliente actualizado = clientes.porId(existente.id()).orElseThrow();
        assertEquals("C/ Nueva", actualizado.direccion());
        assertEquals("12345678Z", actualizado.nif());
        assertEquals("bar@example.com", actualizado.email(), "una celda vacía en la hoja no borra el email");
        assertEquals(2, clientes.contar());

        ClienteRepositorio.Importacion otraVez = clientes.importar(List.of(
                new ClienteLeido("sociedades", 2, Ejemplos.comunidad().conId(0))), 0);
        assertEquals(new ClienteRepositorio.Importacion(0, 0, 1, 0), otraVez);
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
    void elUltimoNumeroSoloMiraLosQueSonCifras() throws Exception {
        Cliente cliente = new ClienteRepositorio(db).guardar(Ejemplos.comercio().conId(0));
        FacturaRepositorio facturas = new FacturaRepositorio(db);
        for (String numero : List.of("9", "1000", "A-2000", "2024/15", "999")) {
            db.enTransaccion(c -> facturas.sustituir(c, factura(numero, cliente)));
        }
        assertEquals(Optional.of(1000L), facturas.ultimoNumero(), "1000 es mayor que 999 aunque como texto no");
    }

    @Test
    void elNifRepetidoNoDistingueMayusculas() throws Exception {
        ClienteRepositorio clientes = new ClienteRepositorio(db);
        clientes.guardar(new Cliente(0, "Bar Uno", "", "b1", "", "", "", "", ""));
        assertThrows(DatoRepetido.class, () -> clientes.guardar(new Cliente(0, "Bar Dos", "", "B1", "", "", "", "", "")));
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
        assertEquals(1, facturas.buscar("", "", "/01/2024").size());
        assertEquals(1, facturas.buscar("", "", "2024-01-25").size());
        assertEquals(0, facturas.buscar("", "", "26/01/2024").size());
        assertEquals(0, facturas.buscar("", "", "%").size(), "un % se busca como texto");
        assertEquals(0, facturas.buscar("", "_", "").size(), "un _ se busca como texto");
        assertEquals(1, facturas.buscar("PRUEBA", "", "").size(), "sin distinguir mayúsculas");
        assertEquals(0, facturas.buscar("otro", "", "").size());
    }

    @Test
    void buscaTextosConPorcentajeYGuionBajo() throws Exception {
        Cliente cliente = new ClienteRepositorio(db).guardar(Ejemplos.comercio().conId(0));
        FacturaRepositorio facturas = new FacturaRepositorio(db);
        db.enTransaccion(c -> facturas.sustituir(c, factura("A_1", cliente)));
        db.enTransaccion(c -> facturas.sustituir(c, factura("AB1", cliente)));
        assertEquals(1, facturas.buscar("", "a_1", "").size());
        assertEquals(2, facturas.buscar("", "1", "").size());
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
}
