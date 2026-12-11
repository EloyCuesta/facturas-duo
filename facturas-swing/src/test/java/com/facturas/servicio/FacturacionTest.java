package com.facturas.servicio;

import com.facturas.Ejemplos;
import com.facturas.datos.BaseDePrueba;
import com.facturas.datos.ClienteRepositorio;
import com.facturas.datos.EmpresaRepositorio;
import com.facturas.datos.FacturaRepositorio;
import com.facturas.dominio.Cliente;
import com.facturas.dominio.FacturaGuardada;
import com.facturas.dominio.FilaFactura;
import com.facturas.dominio.FormaPago;
import com.facturas.pdf.GeneradorPdf;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static com.facturas.Ejemplos.fila;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FacturacionTest extends BaseDePrueba {
    private static final LocalDate FEBRERO = LocalDate.of(2024, 2, 29);

    @TempDir
    Path carpeta;

    private Facturacion facturacion;
    private FacturaRepositorio facturas;
    private ClienteRepositorio clientes;

    @BeforeEach
    void preparar() throws SQLException {
        facturacion = new Facturacion(db, new GeneradorPdf());
        facturas = new FacturaRepositorio(db);
        clientes = new ClienteRepositorio(db);
        new EmpresaRepositorio(db).guardar(Ejemplos.empresa().conId(0));
        clientes.guardar(Ejemplos.comercio().conId(0));
        clientes.guardar(Ejemplos.comunidad().conId(0));
    }

    @Test
    void generaLasListasYExplicaLasQueNo() throws Exception {
        List<int[]> avances = new ArrayList<>();
        List<Facturacion.Resultado> resultados = facturacion.generar(List.of(
                        fila("269", "El salon vintage", "21.03", "4.42", "25.45"),
                        fila("270", "Portal La Luz", "100", "21", "121"),
                        fila("271", "Desconocido", "10", "2.1", "12.1")),
                FEBRERO, FormaPago.CARGO_A_CUENTA, carpeta, false, (hechas, total) -> avances.add(new int[]{hechas, total}));

        assertTrue(resultados.get(0).generada());
        assertTrue(resultados.get(1).generada());
        assertFalse(resultados.get(2).generada());
        assertEquals("Cliente no encontrado", resultados.get(2).mensaje());
        assertEquals(2, avances.size());
        assertArrayEquals(new int[]{2, 2}, avances.get(1));

        assertTrue(Files.exists(carpeta.resolve("factura_269_El_salón_vintage.pdf")));
        assertTrue(Files.exists(carpeta.resolve("factura_270_Portal_La_Luz.pdf")));
        try (var restos = Files.list(carpeta)) {
            assertEquals(2, restos.count(), "no quedan temporales");
        }

        List<FacturaGuardada> historial = facturas.buscar("", "", "");
        assertEquals(2, historial.size());
        FacturaGuardada comunidad = historial.stream().filter(f -> f.numero().equals("270")).findFirst().orElseThrow();
        assertEquals("Limpieza de comunidad", comunidad.concepto());
        assertEquals(FEBRERO, comunidad.fecha());
        assertEquals(FormaPago.CARGO_A_CUENTA, comunidad.formaPago());
        assertTrue(texto(carpeta.resolve("factura_270_Portal_La_Luz.pdf")).contains("Torrelavega, 29/02/2024"));
    }

    @Test
    void lasYaGeneradasSoloSeRepitenSiSePide() throws Exception {
        List<FilaFactura> filas = List.of(fila("269", "El salon vintage", "21.03", "4.42", "25.45"));
        facturacion.generar(filas, FEBRERO, FormaPago.METALICO, carpeta, false, null);
        byte[] primera = Files.readAllBytes(carpeta.resolve("factura_269_El_salón_vintage.pdf"));

        Facturacion.Resultado sinSustituir = facturacion.generar(filas, LocalDate.of(2024, 3, 1),
                FormaPago.METALICO, carpeta, false, null).get(0);
        assertFalse(sinSustituir.generada());
        assertEquals("Ya generada: no se ha tocado", sinSustituir.mensaje());
        assertArrayEquals(primera, Files.readAllBytes(carpeta.resolve("factura_269_El_salón_vintage.pdf")));

        Facturacion.Resultado sustituyendo = facturacion.generar(filas, LocalDate.of(2024, 3, 1),
                FormaPago.METALICO, carpeta, true, null).get(0);
        assertTrue(sustituyendo.generada());
        assertEquals(1, facturas.contar(), "sigue habiendo una sola factura 269");
        try (var pdfs = Files.list(carpeta)) {
            assertEquals(1, pdfs.count(), "y un solo PDF");
        }
        assertEquals(LocalDate.of(2024, 3, 1), facturas.buscar("", "", "").get(0).fecha());
    }

    @Test
    void unPdfQueYaEstaEnLaCarpetaPeroNoEnElHistorialNoSePisa() throws Exception {
        // Como una factura de la 2.x: el PDF sigue en la carpeta, pero la 3.0 empezó con el historial vacío.
        Path antigua = carpeta.resolve("factura_269.pdf");
        Files.writeString(antigua, "la factura que ya se emitió");
        List<FilaFactura> filas = List.of(fila("269", "El salon vintage", "21.03", "4.42", "25.45"));

        Facturacion.Resultado sinSustituir = facturacion.generar(filas, FEBRERO, FormaPago.METALICO, carpeta,
                false, null).get(0);
        assertFalse(sinSustituir.generada());
        assertTrue(sinSustituir.mensaje().startsWith("Ya existe factura_269.pdf"), sinSustituir.mensaje());
        assertEquals("la factura que ya se emitió", Files.readString(antigua));
        assertEquals(0, facturas.contar());

        Facturacion.Resultado sustituyendo = facturacion.generar(filas, FEBRERO, FormaPago.METALICO, carpeta,
                true, null).get(0);
        assertTrue(sustituyendo.generada());
        assertEquals(antigua.toAbsolutePath().normalize(), sustituyendo.pdf(), "se sustituye el PDF antiguo en vez de dejar dos");
        assertEquals(1, facturas.contar());
    }

    @Test
    void unaFacturaDelHistorialConElNombreAntiguoSeSustituyeEnSuSitio() throws Exception {
        List<FilaFactura> filas = List.of(fila("269", "El salon vintage", "21.03", "4.42", "25.45"));
        facturacion.generar(filas, FEBRERO, FormaPago.METALICO, carpeta, false, null);
        // Como si se hubiera generado con una versión anterior: el historial apunta a factura_269.pdf.
        Path antigua = carpeta.resolve("factura_269.pdf");
        Files.move(carpeta.resolve("factura_269_El_salón_vintage.pdf"), antigua);
        FacturaGuardada guardada = facturas.buscar("", "", "").get(0);
        db.enTransaccion(conexion -> facturas.sustituir(conexion, new FacturaGuardada(0, guardada.numero(),
                guardada.fecha(), guardada.clienteId(), guardada.clienteNombre(), guardada.concepto(),
                guardada.base(), guardada.iva(), guardada.total(), antigua, guardada.formaPago(), null)));

        Facturacion.Resultado sustituyendo = facturacion.generar(filas, FEBRERO, FormaPago.METALICO, carpeta,
                true, null).get(0);

        assertTrue(sustituyendo.generada());
        assertEquals(antigua.toAbsolutePath().normalize(), sustituyendo.pdf());
        try (var pdfs = Files.list(carpeta)) {
            assertEquals(1, pdfs.count(), "no quedan dos PDF de la misma factura");
        }
    }

    @Test
    void elNombreDelPdfLlevaElNumeroYElCliente() throws Exception {
        Cliente sociedad = new Cliente(0, "Limpiezas Norte, S.L.", "Limpiezas Norte, S.L.", "B39111117",
                "C/ Mar 1", "39300", "Torrelavega", "", "");
        Cliente sinComercial = new Cliente(0, "", "Ana Prueba Gómez", "12345678Z", "", "", "", "", "");
        Cliente raro = new Cliente(0, "  Bar «A/B»: ¿sí?  ", "", "12345678Z", "", "", "", "", "");

        assertEquals("factura_7_Limpiezas_Norte,_S.L.pdf",
                Ejemplos.factura("7", sociedad, "1", "0", "1", FormaPago.METALICO).nombreArchivo());
        assertEquals("factura_8_Ana_Prueba_Gómez.pdf",
                Ejemplos.factura("8", sinComercial, "1", "0", "1", FormaPago.METALICO).nombreArchivo());
        assertEquals("factura_9_Bar_«A_B»_¿sí.pdf",
                Ejemplos.factura("9", raro, "1", "0", "1", FormaPago.METALICO).nombreArchivo());
    }

    @Test
    void siLaBaseDeDatosFallaElPdfAnteriorVuelveASuSitio() throws Exception {
        Path destino = carpeta.resolve("factura_9.pdf");
        Files.writeString(destino, "el PDF de antes");
        Cliente cliente = clientes.todos().get(0);

        assertThrows(SQLException.class, () -> facturacion.escribirYGuardar(
                Ejemplos.factura("9", cliente, "1", "0", "1", FormaPago.METALICO), Ejemplos.empresa(), destino,
                () -> {
                    throw new SQLException("se cayó la conexión");
                }));

        assertEquals("el PDF de antes", Files.readString(destino));
        try (var restos = Files.list(carpeta)) {
            assertEquals(1, restos.count(), "ni temporales ni copias");
        }
    }

    @Test
    void siLaBaseDeDatosFallaConUnaFacturaNuevaNoQuedaPdf() throws Exception {
        Path destino = carpeta.resolve("factura_10.pdf");
        Cliente cliente = clientes.todos().get(0);

        assertThrows(SQLException.class, () -> facturacion.escribirYGuardar(
                Ejemplos.factura("10", cliente, "1", "0", "1", FormaPago.METALICO), Ejemplos.empresa(), destino,
                () -> {
                    throw new SQLException("se cayó la conexión");
                }));

        assertFalse(Files.exists(destino));
    }

    @Test
    void regenerarUsaLosDatosActualesDelClienteYConservaFechaEImportes() throws Exception {
        facturacion.generar(List.of(fila("269", "El salon vintage", "21.03", "4.42", "25.45")),
                FEBRERO, FormaPago.METALICO, carpeta, false, null);
        Cliente cliente = clientes.todos().stream()
                .filter(c -> c.nombreComercial().equals("El salón vintage")).findFirst().orElseThrow();
        clientes.guardar(new Cliente(cliente.id(), cliente.nombreComercial(), cliente.razonSocial(), cliente.nif(),
                "C/ Corregida 7", cliente.codigoPostal(), cliente.localidad(), "", ""));

        FacturaGuardada original = facturas.buscar("", "", "").get(0);
        FacturaGuardada regenerada = facturacion.regenerar(original, FormaPago.TRANSFERENCIA, carpeta);

        assertEquals(FEBRERO, regenerada.fecha());
        assertEquals(FormaPago.TRANSFERENCIA, facturas.porId(original.id()).orElseThrow().formaPago());
        String texto = texto(regenerada.pdf());
        assertTrue(texto.contains("C/ Corregida 7"));
        assertTrue(texto.contains("29/02/2024"));
        assertTrue(texto.contains("25,45 €"));
    }

    @Test
    void laDescripcionDeLaHojaLlegaAlPdfYSeConservaAlRegenerar() throws Exception {
        FilaFactura trimestral = new FilaFactura(5, "275", "El salon vintage", new java.math.BigDecimal("63.09"),
                new java.math.BigDecimal("13.25"), new java.math.BigDecimal("76.34"), "", "abril mayo junio");
        facturacion.generar(List.of(trimestral), FEBRERO, FormaPago.METALICO, carpeta, false, null);
        FacturaGuardada guardada = facturas.buscar("", "275", "").get(0);
        assertEquals("Limpieza de cristales (abril mayo junio)", guardada.concepto());
        assertTrue(texto(guardada.pdf()).contains("Limpieza de cristales (abril mayo junio)"));

        FacturaGuardada regenerada = facturacion.regenerar(guardada, FormaPago.METALICO, carpeta);
        assertEquals("Limpieza de cristales (abril mayo junio)", regenerada.concepto());
        assertTrue(texto(regenerada.pdf()).contains("(abril mayo junio)"));
    }

    @Test
    void noSePuedeRegenerarSiElClienteSeBorro() throws Exception {
        facturacion.generar(List.of(fila("269", "El salon vintage", "21.03", "4.42", "25.45")),
                FEBRERO, FormaPago.METALICO, carpeta, false, null);
        FacturaGuardada guardada = facturas.buscar("", "", "").get(0);
        clientes.eliminar(guardada.clienteId());
        FacturaGuardada huerfana = facturas.porId(guardada.id()).orElseThrow();
        assertNull(huerfana.clienteId());

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> facturacion.regenerar(huerfana, FormaPago.METALICO, carpeta));
        assertEquals("El cliente de esta factura se borró: no se puede regenerar.", error.getMessage());
    }

    private static String texto(Path pdf) throws Exception {
        PdfReader reader = new PdfReader(pdf.toString());
        try {
            return new PdfTextExtractor(reader).getTextFromPage(1);
        } finally {
            reader.close();
        }
    }
}
