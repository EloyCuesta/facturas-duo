package com.facturas.vista;

import com.facturas.dominio.FacturaGuardada;
import com.facturas.dominio.FormaPago;
import com.facturas.servicio.Facturacion.Eliminada;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Lo que se lee antes y después de eliminar facturas del historial. */
class PantallaHistorialTest {
    @Test
    void antesDeEliminarUnaDiceCualEsYQuePasaConSuPdf() {
        String pregunta = PantallaHistorial.preguntaEliminar(List.of(factura(269)));
        assertTrue(pregunta.startsWith("¿Eliminar esta factura?\n\nNº 269  ·  Ana Prueba Gómez  ·  25,45 €\n"), pregunta);
        assertTrue(pregunta.contains("su PDF se guarda aparte, en la carpeta «Eliminadas»"), pregunta);
        assertTrue(pregunta.endsWith("Después se puede volver a generar desde «Facturar el mes»."), pregunta);
    }

    @Test
    void siSonMuchasNombraDiezYCuentaElResto() {
        String pregunta = PantallaHistorial.preguntaEliminar(IntStream.range(300, 312)
                .mapToObj(PantallaHistorialTest::factura).toList());
        assertTrue(pregunta.startsWith("¿Eliminar estas 12 facturas?"), pregunta);
        assertTrue(pregunta.contains("Nº 309"), pregunta);
        assertFalse(pregunta.contains("Nº 310"), pregunta);
        assertTrue(pregunta.contains("\n… y 2 más\n"), pregunta);
    }

    @Test
    void despuesDiceDondeEstanLosPdfYComoRehacerlas() {
        Eliminada conPdf = new Eliminada(factura(269), Path.of("Eliminadas", "factura_269.pdf"), null);
        Eliminada sinPdf = new Eliminada(factura(270), null, null);

        assertEquals("Eliminadas 2 facturas. Su PDF está en la carpeta «Eliminadas».<br>Para volver a generarlas, "
                        + "corrige y guarda el Excel y ve a «Facturar el mes»: solo se generarán esas.",
                PantallaHistorial.avisoEliminadas(List.of(conPdf, sinPdf)));
        assertEquals("Eliminada la factura 270.<br>Para volver a generarla, "
                        + "corrige y guarda el Excel y ve a «Facturar el mes»: solo se generará esa.",
                PantallaHistorial.avisoEliminadas(List.of(sinPdf)));
    }

    private static FacturaGuardada factura(int numero) {
        return new FacturaGuardada(numero, String.valueOf(numero), LocalDate.of(2024, 1, 25), 1, "Ana Prueba Gómez",
                "Limpieza de cristales", new BigDecimal("21.03"), new BigDecimal("4.42"), new BigDecimal("25.45"),
                Path.of("factura_" + numero + ".pdf"), FormaPago.METALICO, null);
    }
}
