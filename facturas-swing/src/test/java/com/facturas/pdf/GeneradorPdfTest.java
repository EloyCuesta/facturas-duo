package com.facturas.pdf;

import com.facturas.Ejemplos;
import com.facturas.dominio.DatosFactura;
import com.facturas.dominio.Empresa;
import com.facturas.dominio.FormaPago;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GeneradorPdfTest {
    @TempDir
    Path carpeta;

    private final GeneradorPdf generador = new GeneradorPdf();

    @Test
    void generaUnA4DeUnaPaginaConElEstiloVintageYSinRetenciones() throws Exception {
        DatosFactura factura = Ejemplos.factura("1", Ejemplos.comercio(), "22.00", "4.62", "26.62", FormaPago.METALICO);
        Path pdf = carpeta.resolve(factura.nombreArchivo());
        generador.escribir(factura, Ejemplos.empresa(), pdf);

        PdfReader reader = new PdfReader(pdf.toString());
        try {
            assertEquals(1, reader.getNumberOfPages());
            assertEquals(595, Math.round(reader.getPageSize(1).getWidth()));
            assertEquals(842, Math.round(reader.getPageSize(1).getHeight()));
            String texto = new PdfTextExtractor(reader).getTextFromPage(1);
            assertTrue(texto.contains("PEDRO EJEMPLO RUIZ"), texto);
            assertTrue(texto.contains("El salón vintage"));
            assertTrue(texto.contains("Ana"));
            assertTrue(texto.contains("Prueba Gómez"));
            assertTrue(texto.contains("12345678-Z"));
            assertTrue(texto.contains("Torrelavega, 25/01/2024"));
            // Etiqueta y número van en columnas, como en el modelo, del que OpenPDF
            // también extrae «Nº Factura:1» sin espacio.
            assertTrue(texto.matches("(?s).*Nº Factura: ?1\\b.*"), texto);
            assertTrue(texto.contains("Limpieza de cristales"));
            assertTrue(texto.contains("TOTAL A COBRAR"));
            assertTrue(texto.contains("26,62 €"));
            assertTrue(texto.contains(Plantilla.MARCA));
            assertFalse(texto.toLowerCase().contains("retenci"));
        } finally {
            reader.close();
        }
        assertEquals("factura_1_El_salón_vintage.pdf", pdf.getFileName().toString());
    }

    @Test
    void copiaLosImportesTalCualAunqueNoCuadren() throws Exception {
        DatosFactura factura = Ejemplos.factura("269", Ejemplos.comercio(), "21.03", "99.99", "1.00", FormaPago.METALICO);
        String texto = textoDe(factura);

        assertTrue(texto.contains("IVA 21%"));
        assertTrue(texto.contains("21,03 €"));
        assertTrue(texto.contains("99,99 €"));
        assertTrue(texto.contains("1,00 €"));
    }

    /** Medidas sacadas de 1-vintage.pdf; los datos son los ficticios de Ejemplos. */
    @Test
    void colocaComoElModeloElIvaLaFechaElCorreoYLasCasillas() {
        Tipografia t = generador.tipografia();
        Apuntes hoja = new Apuntes();
        new Plantilla(t).dibujar(hoja, Ejemplos.factura("7", Ejemplos.comercio(), "22.00", "4.62", "26.62",
                FormaPago.CARGO_A_CUENTA), Ejemplos.empresa(), null);

        assertEquals(130.92f, hoja.x("IVA"), .01f);
        assertEquals(194.52f, hoja.x("21%"), .01f, "el porcentaje va en la columna de los datos");
        assertEquals(458.16f, hoja.x("Torrelavega,") + t.ancho("Torrelavega,", true, 11.04f), .01f,
                "la localidad acaba en el borde de los importes");
        assertEquals(462.01f, hoja.x("25/01/2024"), .01f);
        assertEquals(462.01f, hoja.x("7"), .01f, "el número empieza donde la fecha");
        assertEquals(t.ancho("limpiezas@example.com", false, 11.04f), hoja.subrayadoAzul, .01f,
                "el subrayado mide lo que el correo");
        assertEquals(11.04f, hoja.tamano("Cargo a cuenta"), .001f, "cabe sin encogerse");
        assertEquals(List.of("335.92 4.68 no", "452.43 4.68 sí"), hoja.casillas);
    }

    @Test
    void unPortalEsLimpiezaDeComunidad() throws Exception {
        String texto = textoDe(Ejemplos.factura("270", Ejemplos.comunidad(), "100", "21", "121",
                FormaPago.CARGO_A_CUENTA));
        assertTrue(texto.contains("Limpieza de comunidad"));
        assertFalse(texto.contains("Limpieza de cristales"));
    }

    @Test
    void noGeneraSiFaltanDatosDeLaEmpresa() {
        Empresa sinEmail = new Empresa(1, "Pedro", "00000000-T", "C/ Mayor 1", "39300", "Torrelavega",
                "600000000", "", "");
        DatosFactura factura = Ejemplos.factura("1", Ejemplos.comercio(), "1", "0", "1", FormaPago.METALICO);
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> generador.escribir(factura, sinEmail, carpeta.resolve("x.pdf")));
        assertEquals("Faltan datos de tu empresa: email", error.getMessage());
    }

    @Test
    void unTextoLargoSeEncogeYSiNoCabeSeCorta() {
        Plantilla plantilla = new Plantilla(generador.tipografia());
        Plantilla.Ajuste corto = plantilla.ajustar("Bar", false, 11.04f, 100f);
        assertEquals("Bar", corto.texto());
        assertEquals(11.04f, corto.tamano());

        Plantilla.Ajuste largo = plantilla.ajustar("Nombre comercial larguísimo que no cabe de ninguna manera",
                false, 11.04f, 100f);
        // Como en el original: baja de 0,25 en 0,25 mientras esté por encima de 8 (11,04 → 7,79).
        assertEquals(7.79f, largo.tamano(), 0.001f);
        assertTrue(largo.texto().endsWith("..."));
        assertTrue(generador.tipografia().ancho(largo.texto(), false, largo.tamano()) <= 100f);
    }

    @Test
    void elLogoSeReduceYPesaPoco() throws Exception {
        BufferedImage grande = new BufferedImage(1254, 1254, BufferedImage.TYPE_INT_RGB);
        java.awt.Graphics2D g = grande.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, 1254, 1254);
        g.setColor(new Color(255, 192, 0));
        g.fillOval(200, 200, 854, 854);
        g.dispose();
        Path png = carpeta.resolve("logo.png");
        ImageIO.write(grande, "png", png.toFile());

        Empresa empresa = conLogo(png);
        Path pdf = carpeta.resolve("con-logo.pdf");
        generador.escribir(Ejemplos.factura("2", Ejemplos.comercio(), "1", "0", "1", FormaPago.METALICO), empresa, pdf);

        Logo logo = Logo.cargar(png.toString()).orElseThrow();
        assertEquals(Logo.LADO_MAXIMO, logo.imagen().getWidth());
        assertEquals(0, logo.imagen().getRGB(0, 0) >>> 24, "el fondo blanco queda transparente");
        assertTrue(Files.size(pdf) < 200_000, "pesa " + Files.size(pdf));
    }

    @Test
    void unLogoQueNoEsImagenDaUnErrorClaro() throws Exception {
        Path falso = carpeta.resolve("logo.png");
        Files.writeString(falso, "no soy una imagen");
        Exception error = assertThrows(java.io.IOException.class, () -> generador.escribir(
                Ejemplos.factura("3", Ejemplos.comercio(), "1", "0", "1", FormaPago.METALICO), conLogo(falso),
                carpeta.resolve("x.pdf")));
        assertTrue(error.getMessage().startsWith("El logo no es una imagen"));
    }

    @Test
    void avisaSiElArchivoDelLogoYaNoEsta() throws Exception {
        Path logo = carpeta.resolve("logo.png");
        Files.writeString(logo, "x");
        assertFalse(Logo.falta(""), "sin logo elegido no falta nada");
        assertFalse(Logo.falta(logo.toString()));
        Files.delete(logo);
        assertTrue(Logo.falta(logo.toString()));
    }

    @Test
    void eliminaRectanguloYSombraDelLogoSinBorrarSuInterior() {
        BufferedImage logo = new BufferedImage(9, 9, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 9; y++) {
            for (int x = 0; x < 9; x++) {
                logo.setRGB(x, y, Color.WHITE.getRGB());
            }
        }
        for (int y = 2; y <= 7; y++) {
            for (int x = 2; x <= 7; x++) {
                logo.setRGB(x, y, new Color(170, 170, 170).getRGB());
            }
        }
        for (int y = 2; y <= 5; y++) {
            for (int x = 2; x <= 5; x++) {
                logo.setRGB(x, y, Color.BLACK.getRGB());
            }
        }
        logo.setRGB(3, 3, Color.WHITE.getRGB());

        BufferedImage limpio = Logo.limpiarFondo(logo);

        assertEquals(0, limpio.getRGB(0, 0) >>> 24);
        assertEquals(0, limpio.getRGB(7, 7) >>> 24);
        assertEquals(255, limpio.getRGB(2, 2) >>> 24);
        assertEquals(255, limpio.getRGB(3, 3) >>> 24);
    }

    @Test
    void laVistaPreviaPintaLaMismaHoja() throws Exception {
        DatosFactura factura = Ejemplos.factura("1", Ejemplos.comercio(), "22.00", "4.62", "26.62", FormaPago.METALICO);
        BufferedImage hoja = generador.dibujar(factura, Ejemplos.empresa(), 1.0);

        assertEquals(595, hoja.getWidth());
        assertEquals(842, hoja.getHeight());
        assertEquals(Color.WHITE.getRGB(), hoja.getRGB(10, 10));
        // La franja gris del total y el marco negro de la empresa, en su sitio.
        assertEquals(new Color(191, 191, 191).getRGB(), hoja.getRGB(400, 680));
        assertEquals(Color.BLACK.getRGB(), hoja.getRGB(103, 120));
    }

    /** Un lienzo que solo apunta dónde se dibuja cada cosa. */
    private static final class Apuntes implements Lienzo {
        final Map<String, float[]> textos = new HashMap<>();
        final List<String> casillas = new ArrayList<>();
        float subrayadoAzul;

        @Override
        public void rectangulo(float x, float arriba, float ancho, float alto, Color color) {
            if (Color.BLUE.equals(color)) {
                subrayadoAzul = ancho;
            }
        }

        @Override
        public void casilla(float x, float arriba, float lado, boolean marcada) {
            casillas.add(String.format(Locale.ROOT, "%.2f %.2f %s", x, lado, marcada ? "sí" : "no"));
        }

        @Override
        public void texto(String texto, float x, float lineaBase, boolean negrita, float tamano, Color color) {
            textos.put(texto, new float[]{x, tamano});
        }

        @Override
        public void imagen(Logo logo, float x, float arriba, float ancho, float alto) {
        }

        float x(String texto) {
            assertTrue(textos.containsKey(texto), "no se dibujó «" + texto + "»");
            return textos.get(texto)[0];
        }

        float tamano(String texto) {
            assertTrue(textos.containsKey(texto), "no se dibujó «" + texto + "»");
            return textos.get(texto)[1];
        }
    }

    private Empresa conLogo(Path logo) {
        Empresa e = Ejemplos.empresa();
        return new Empresa(e.id(), e.nombre(), e.nif(), e.direccion(), e.codigoPostal(), e.localidad(),
                e.telefono(), e.email(), logo.toString());
    }

    private String textoDe(DatosFactura factura) throws Exception {
        Path pdf = carpeta.resolve(factura.nombreArchivo());
        generador.escribir(factura, Ejemplos.empresa(), pdf);
        PdfReader reader = new PdfReader(pdf.toString());
        try {
            return new PdfTextExtractor(reader).getTextFromPage(1);
        } finally {
            reader.close();
        }
    }
}
