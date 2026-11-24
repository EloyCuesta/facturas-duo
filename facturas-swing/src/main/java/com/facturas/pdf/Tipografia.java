package com.facturas.pdf;

import com.lowagie.text.pdf.BaseFont;

import java.awt.Font;
import java.awt.FontFormatException;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * La letra de la plantilla. El modelo vintage está hecho con Calibri; si no está
 * instalada se usa Carlito, que tiene exactamente las mismas medidas (Linux), y
 * en último caso Helvetica.
 *
 * <p>Las medidas (ancho y ascenso) salen siempre de la fuente del PDF, también en
 * la vista previa: así las dos colocan cada texto en el mismo sitio.
 */
public final class Tipografia {
    private static Tipografia cargada;

    private final String nombre;
    private final BaseFont regular;
    private final BaseFont negrita;
    private final Font awtRegular;
    private final Font awtNegrita;

    private Tipografia(String nombre, BaseFont regular, BaseFont negrita, Font awtRegular, Font awtNegrita) {
        this.nombre = nombre;
        this.regular = regular;
        this.negrita = negrita;
        this.awtRegular = awtRegular;
        this.awtNegrita = awtNegrita;
    }

    public static synchronized Tipografia cargar() {
        if (cargada == null) {
            cargada = buscar();
        }
        return cargada;
    }

    private static Tipografia buscar() {
        for (String[] familia : candidatas()) {
            File regular = new File(familia[1]);
            File negrita = new File(familia[2]);
            if (!regular.isFile() || !negrita.isFile()) {
                continue;
            }
            try {
                return new Tipografia(familia[0],
                        BaseFont.createFont(regular.getPath(), BaseFont.IDENTITY_H, BaseFont.EMBEDDED),
                        BaseFont.createFont(negrita.getPath(), BaseFont.IDENTITY_H, BaseFont.EMBEDDED),
                        Font.createFont(Font.TRUETYPE_FONT, regular),
                        Font.createFont(Font.TRUETYPE_FONT, negrita));
            } catch (IOException | FontFormatException | RuntimeException e) {
                System.err.println("No se pudo cargar la fuente " + familia[0] + ": " + e.getMessage());
            }
        }
        try {
            return new Tipografia("Helvetica",
                    BaseFont.createFont(BaseFont.HELVETICA, BaseFont.WINANSI, BaseFont.NOT_EMBEDDED),
                    BaseFont.createFont(BaseFont.HELVETICA_BOLD, BaseFont.WINANSI, BaseFont.NOT_EMBEDDED),
                    new Font(Font.SANS_SERIF, Font.PLAIN, 1),
                    new Font(Font.SANS_SERIF, Font.BOLD, 1));
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo cargar ninguna fuente", e);
        }
    }

    /** {nombre, regular, negrita}, en orden de preferencia. */
    private static List<String[]> candidatas() {
        List<String[]> familias = new ArrayList<>();
        String windows = System.getenv().getOrDefault("WINDIR", "C:/Windows");
        familias.add(new String[]{"Calibri", windows + "/Fonts/calibri.ttf", windows + "/Fonts/calibrib.ttf"});
        String local = System.getenv("LOCALAPPDATA");
        if (local != null) {
            String fuentes = local + "/Microsoft/Windows/Fonts/";
            familias.add(new String[]{"Calibri", fuentes + "calibri.ttf", fuentes + "calibrib.ttf"});
        }
        String casa = System.getProperty("user.home");
        familias.add(new String[]{"Calibri", "/Library/Fonts/Calibri.ttf", "/Library/Fonts/Calibri Bold.ttf"});
        familias.add(new String[]{"Calibri", casa + "/Library/Fonts/Calibri.ttf", casa + "/Library/Fonts/Calibri Bold.ttf"});
        for (String carpeta : List.of("/usr/share/fonts/truetype/crosextra", "/usr/share/fonts/crosextra",
                "/usr/share/fonts/google-carlito-fonts", "/usr/share/fonts/truetype/carlito",
                "/usr/share/fonts/carlito", casa + "/.local/share/fonts")) {
            familias.add(new String[]{"Carlito", carpeta + "/Carlito-Regular.ttf", carpeta + "/Carlito-Bold.ttf"});
        }
        return familias;
    }

    public String nombre() {
        return nombre;
    }

    BaseFont pdf(boolean enNegrita) {
        return enNegrita ? negrita : regular;
    }

    Font awt(boolean enNegrita, float tamano) {
        return (enNegrita ? awtNegrita : awtRegular).deriveFont(tamano);
    }

    public float ancho(String texto, boolean enNegrita, float tamano) {
        return pdf(enNegrita).getWidthPoint(texto, tamano);
    }

    public float ascenso(boolean enNegrita, float tamano) {
        return pdf(enNegrita).getFontDescriptor(BaseFont.ASCENT, tamano);
    }
}
