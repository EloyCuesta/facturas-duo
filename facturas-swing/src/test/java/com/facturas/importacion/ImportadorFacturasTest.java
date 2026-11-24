package com.facturas.importacion;

import com.facturas.dominio.FilaFactura;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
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
        assertEquals("El archivo no tiene la hoja «ejemplo».", error.getMessage());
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
