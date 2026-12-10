package com.facturas.importacion;

import com.facturas.dominio.FilaFactura;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ImportadorFacturasTest {
    @TempDir
    Path carpeta;

    private final ImportadorFacturas importador = new ImportadorFacturas();

    private HojasDePrueba mes() {
        return new HojasDePrueba()
                .hoja("Hoja3", new Object[]{"Esta hoja no se debe leer"})
                .hoja("ejemplo",
                        new Object[]{"Facturas de enero"},
                        new Object[]{"Nº", "Cliente", "Base imponible", "IVA", "Tarifa", "Total", "", "Cobro"},
                        new Object[]{"269", "El salon vintage", "21,03 €", "4,42 €", "99,99 €", "25,45 €", "", "Metálico"},
                        null,
                        new Object[]{270, "Portal La Luz", 100, 21, 90, 121},
                        new Object[]{"", "TOTAL", 0, 0, 0, 0});
    }

    @Test
    void leeSoloLaHojaEjemploYCopiaLosImportesSinCalcular() throws Exception {
        List<FilaFactura> filas = importador.leer(mes().xlsx(carpeta, "enero.xlsx").toFile());

        assertEquals(2, filas.size());
        FilaFactura primera = filas.get(0);
        assertEquals("269", primera.numero());
        assertEquals("El salon vintage", primera.cliente());
        assertEquals(new BigDecimal("21.03"), primera.base());
        assertEquals(new BigDecimal("4.42"), primera.iva());
        assertEquals(new BigDecimal("25.45"), primera.total(), "la tarifa de la columna E no se usa");
        assertEquals(3, primera.filaHoja());

        FilaFactura segunda = filas.get(1);
        assertEquals("270", segunda.numero(), "un número de celda numérica no lleva decimales");
        assertEquals(new BigDecimal("121.00"), segunda.total());
        assertEquals(5, segunda.filaHoja());
    }

    @Test
    void leeLoMismoDeUnOds() throws Exception {
        List<FilaFactura> xlsx = importador.leer(mes().xlsx(carpeta, "enero.xlsx").toFile());
        List<FilaFactura> ods = importador.leer(mes().ods(carpeta, "enero.ods").toFile());

        assertEquals(xlsx.size(), ods.size());
        for (int i = 0; i < xlsx.size(); i++) {
            assertEquals(xlsx.get(i).numero(), ods.get(i).numero());
            assertEquals(xlsx.get(i).cliente(), ods.get(i).cliente());
            assertEquals(xlsx.get(i).base(), ods.get(i).base());
            assertEquals(xlsx.get(i).iva(), ods.get(i).iva());
            assertEquals(xlsx.get(i).total(), ods.get(i).total());
        }
        assertEquals(6, ods.get(1).filaHoja(), "las filas repetidas vacías cuentan para el número de fila");
    }

    @Test
    void leeLoMismoDeUnXls() throws Exception {
        List<FilaFactura> xlsx = importador.leer(mes().xlsx(carpeta, "enero.xlsx").toFile());
        List<FilaFactura> xls = importador.leer(mes().xls(carpeta, "enero.xls").toFile());
        assertEquals(xlsx, xls);
    }

    @Test
    void unaCeldaNumericaConservaLosCentimosAunqueSeMuestreSinDecimales() throws Exception {
        Path archivo = new HojasDePrueba().hoja("ejemplo",
                new Object[]{"N", "Cliente", "Base", "IVA", "", "Total"},
                new Object[]{1, "Bar", 21.03, 4.4163, "", 25.4463}).xlsx(carpeta, "x.xlsx");

        FilaFactura fila = importador.leer(archivo.toFile()).get(0);
        assertEquals(new BigDecimal("4.42"), fila.iva());
        assertEquals(new BigDecimal("25.45"), fila.total());
    }

    @Test
    void sinCabeceraReconocibleSaltaLaPrimeraFila() throws Exception {
        Path archivo = new HojasDePrueba().hoja("Ejemplo",
                new Object[]{"Factura", "Quién", "Base", "IVA", "", "Total"},
                new Object[]{12, "Bar", 10, 2.1, "", 12.1}).xlsx(carpeta, "x.xlsx");

        List<FilaFactura> filas = importador.leer(archivo.toFile());
        assertEquals(1, filas.size());
        assertEquals("12", filas.get(0).numero());
    }

    @Test
    void rechazaCsvYLibrosSinHojaEjemplo() throws Exception {
        Path csv = carpeta.resolve("facturas.csv");
        Files.writeString(csv, "numero;cliente;base\n1;Bar;10\n", StandardCharsets.UTF_8);
        IOException errorCsv = assertThrows(IOException.class, () -> importador.leer(csv.toFile()));
        assertTrue(errorCsv.getMessage().contains("CSV"));

        Path sinEjemplo = new HojasDePrueba().hoja("Hoja3", new Object[]{"x"}).xlsx(carpeta, "sin.xlsx");
        IOException error = assertThrows(IOException.class, () -> importador.leer(sinEjemplo.toFile()));
        assertEquals("No se encuentra la hoja de facturas. Tiene que llamarse «ejemplo» o tener una fila con «Nº» "
                + "en la columna A y «Cliente» en la B. El archivo tiene la hoja «Hoja3».", error.getMessage());
    }

    @Test
    void avisaSiLasColumnasDeImportesNoSonLasQueTocan() throws Exception {
        Path archivo = new HojasDePrueba().hoja("ejemplo",
                        new Object[]{"Nº", "Cliente", "Base imponible", "Fecha", "IVA", "Tarifa", "Total"},
                        new Object[]{1, "Bar Uno", 10, "01/06", 2.1, "", 12.1})
                .xlsx(carpeta, "movida.xlsx");

        ImportadorFacturas.Leidas leidas = importador.leerConHoja(archivo.toFile());

        assertEquals(List.of("La columna D se titula «Fecha» y ahí se espera el IVA: comprueba que no se ha "
                + "movido ninguna columna.", "La columna F se titula «Tarifa» y ahí se espera el total: comprueba "
                + "que no se ha movido ninguna columna."), leidas.avisos());
    }

    /**
     * Como el Excel de siempre (con datos inventados): sin hoja «ejemplo», las
     * facturas en «Hoja3» con título, filas de sección, fórmulas y totales al final,
     * y las hojas de clientes al lado.
     */
    @Test
    void leeLaHoja3DelExcelDeSiempre() throws Exception {
        Path archivo = carpeta.resolve("junio.xlsx");
        try (XSSFWorkbook libro = new XSSFWorkbook()) {
            libro.createSheet("comercios").createRow(0).createCell(0).setCellValue("Cliente");
            libro.createSheet("sociedades").createRow(0).createCell(0).setCellValue("Cliente");
            Sheet hoja = libro.createSheet("Hoja3");
            hoja.createRow(0).createCell(0).setCellValue("FACTURAS EMITIDAS Junio");
            Row cabecera = hoja.createRow(1);
            String[] titulos = {"Nº", "Cliente", "Base imponible", "IVA", "Tarifa", "Total", "CP", "Cobro", "Descripción"};
            for (int i = 0; i < titulos.length; i++) {
                cabecera.createCell(i).setCellValue(titulos[i]);
            }
            hoja.createRow(2).createCell(0).setCellValue("Comercios");
            factura(hoja, 3, 269, "Salon vintage", 21.03, null);
            factura(hoja, 4, 270, "Bar Uno", 14.46, null);
            hoja.getRow(4).createCell(8).setCellValue("abril mayo junio");
            hoja.createRow(5).createCell(4).setCellValue("Comunidades");
            factura(hoja, 6, 271, "C/ Mayor 12", 150, "Comunidad");
            Row iva = hoja.createRow(8);
            iva.createCell(4).setCellValue("IVA");
            iva.createCell(5).setCellFormula("SUM(D4:D7)");
            Row subtotal = hoja.createRow(9);
            subtotal.createCell(4).setCellValue("Subtotal");
            subtotal.createCell(5).setCellFormula("SUM(F4:F7)");
            try (OutputStream salida = Files.newOutputStream(archivo)) {
                libro.write(salida);
            }
        }

        ImportadorFacturas.Leidas leidas = importador.leerConHoja(archivo.toFile());

        assertEquals("Hoja3", leidas.hoja());
        assertEquals(List.of(), leidas.avisos(), "las columnas están en su sitio");
        List<FilaFactura> filas = leidas.filas();
        assertEquals(List.of("269", "270", "271"), filas.stream().map(FilaFactura::numero).toList());
        assertEquals(new BigDecimal("4.42"), filas.get(0).iva(), "21,03 × 0,21 = 4,4163");
        assertEquals(new BigDecimal("25.45"), filas.get(0).total());
        assertEquals(new BigDecimal("3.04"), filas.get(1).iva());
        assertEquals(new BigDecimal("17.50"), filas.get(1).total());
        assertEquals("abril mayo junio", filas.get(1).descripcion());
        assertEquals("C/ Mayor 12", filas.get(2).cliente());
        assertEquals("Comunidad", filas.get(2).tarifa());
        assertEquals("Limpieza de comunidad", filas.get(2).concepto(null));
        assertEquals(new BigDecimal("181.50"), filas.get(2).total());
    }

    private static void factura(Sheet hoja, int fila, int numero, String cliente, double base, String tarifa) {
        Row r = hoja.createRow(fila);
        int excel = fila + 1;
        r.createCell(0).setCellValue(numero);
        r.createCell(1).setCellValue(cliente);
        r.createCell(2).setCellValue(base);
        r.createCell(3).setCellFormula("C" + excel + "*0.21");
        if (tarifa != null) {
            r.createCell(4).setCellValue(tarifa);
        }
        r.createCell(5).setCellFormula("C" + excel + "+D" + excel);
        r.createCell(7).setCellValue("emitidas");
    }

    @Test
    void unArchivoQueNoEsUnaHojaDaUnErrorClaro() throws Exception {
        Path falso = carpeta.resolve("falso.xlsx");
        Files.writeString(falso, "no soy un excel");
        assertThrows(IOException.class, () -> importador.leer(falso.toFile()));
    }

    @Test
    void entiendeImportesEscritosComoTexto() {
        assertEquals(new BigDecimal("1234.56"), Celdas.importe("1.234,56 €"));
        assertEquals(new BigDecimal("1234.56"), Celdas.importe("1,234.56"));
        assertEquals(new BigDecimal("21.03"), Celdas.importe("21,03"));
        assertEquals(new BigDecimal("21.03"), Celdas.importe("21.03"));
        assertEquals(null, Celdas.importe("—"));
        assertEquals(null, Celdas.importe(""));
    }
}
