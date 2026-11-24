package com.facturas.pdf;

import com.facturas.dominio.DatosFactura;
import com.facturas.dominio.Empresa;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfWriter;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Escribe facturas en PDF y las dibuja para la vista previa, con la misma plantilla. */
public final class GeneradorPdf {
    private final Tipografia tipografia;
    private final Plantilla plantilla;

    public GeneradorPdf() {
        this(Tipografia.cargar());
    }

    public GeneradorPdf(Tipografia tipografia) {
        this.tipografia = tipografia;
        this.plantilla = new Plantilla(tipografia);
    }

    public Tipografia tipografia() {
        return tipografia;
    }

    /** Escribe el PDF en {@code destino}, que se crea o se sobrescribe. */
    public void escribir(DatosFactura factura, Empresa empresa, Path destino) throws IOException {
        comprobar(factura, empresa);
        Logo logo = Logo.cargar(empresa.logo()).orElse(null);
        Files.createDirectories(destino.toAbsolutePath().getParent());

        Document documento = new Document(new Rectangle(Lienzo.ANCHO_A4, Lienzo.ALTO_A4), 0, 0, 0, 0);
        try (OutputStream salida = Files.newOutputStream(destino)) {
            PdfWriter writer = PdfWriter.getInstance(documento, salida);
            documento.addTitle("Factura " + factura.numero());
            documento.addAuthor(empresa.nombre());
            documento.addCreator("Facturas Dúo");
            documento.open();
            try {
                plantilla.dibujar(new LienzoPdf(writer.getDirectContent(), tipografia), factura, empresa, logo);
            } finally {
                documento.close();
            }
        } catch (DocumentException e) {
            throw new IOException("No se pudo escribir el PDF: " + e.getMessage(), e);
        } catch (UncheckedIOException e) {
            throw e.getCause();
        }
    }

    /**
     * La factura dibujada en una imagen, tal como saldrá en el PDF.
     *
     * @param escala píxeles por punto (1 = 72 ppp)
     */
    public BufferedImage dibujar(DatosFactura factura, Empresa empresa, double escala) throws IOException {
        Logo logo = Logo.cargar(empresa.logo()).orElse(null);
        int ancho = (int) Math.ceil(Lienzo.ANCHO_A4 * escala);
        int alto = (int) Math.ceil(Lienzo.ALTO_A4 * escala);
        BufferedImage imagen = new BufferedImage(ancho, alto, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = imagen.createGraphics();
        try {
            g.scale(escala, escala);
            dibujar(g, factura, empresa, logo);
        } finally {
            g.dispose();
        }
        return imagen;
    }

    /** Dibuja sobre un Graphics2D que ya cuenta en puntos de la hoja. */
    public void dibujar(Graphics2D g, DatosFactura factura, Empresa empresa, Logo logo) {
        plantilla.dibujar(new LienzoGrafico(g, tipografia), factura, empresa, logo);
    }

    private static void comprobar(DatosFactura factura, Empresa empresa) {
        if (factura == null || empresa == null) {
            throw new IllegalArgumentException("Faltan la factura o los datos de la empresa");
        }
        if (factura.cliente() == null) {
            throw new IllegalArgumentException("La factura " + factura.numero() + " no tiene cliente");
        }
        if (factura.base() == null || factura.base().signum() <= 0) {
            throw new IllegalArgumentException("La base imponible tiene que ser mayor que cero");
        }
        if (!empresa.estaCompleta()) {
            throw new IllegalArgumentException("Faltan datos de tu empresa: " + String.join(", ", empresa.datosQueFaltan()));
        }
    }
}
