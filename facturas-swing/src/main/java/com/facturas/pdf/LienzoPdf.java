package com.facturas.pdf;

import com.lowagie.text.Image;
import com.lowagie.text.pdf.PdfContentByte;

import java.awt.Color;
import java.io.IOException;
import java.io.UncheckedIOException;

/** Dibuja la plantilla en una página de OpenPDF, que cuenta la altura desde abajo. */
final class LienzoPdf implements Lienzo {
    private final PdfContentByte cb;
    private final Tipografia tipografia;

    LienzoPdf(PdfContentByte cb, Tipografia tipografia) {
        this.cb = cb;
        this.tipografia = tipografia;
    }

    @Override
    public void rectangulo(float x, float arriba, float ancho, float alto, Color color) {
        cb.saveState();
        cb.setColorFill(color);
        cb.rectangle(x, ALTO_A4 - arriba - alto, ancho, alto);
        cb.fill();
        cb.restoreState();
    }

    @Override
    public void casilla(float x, float arriba, float lado, boolean marcada) {
        float abajo = ALTO_A4 - arriba - lado;
        cb.saveState();
        cb.setColorStroke(Color.BLACK);
        cb.setLineWidth(Plantilla.GROSOR_CASILLA);
        cb.rectangle(x, abajo, lado, lado);
        if (marcada) {
            float m = Plantilla.MARGEN_ASPA;
            cb.moveTo(x + m, abajo + m);
            cb.lineTo(x + lado - m, abajo + lado - m);
            cb.moveTo(x + m, abajo + lado - m);
            cb.lineTo(x + lado - m, abajo + m);
        }
        cb.stroke();
        cb.restoreState();
    }

    @Override
    public void texto(String texto, float x, float lineaBase, boolean negrita, float tamano, Color color) {
        cb.saveState();
        cb.beginText();
        cb.setColorFill(color);
        cb.setFontAndSize(tipografia.pdf(negrita), tamano);
        cb.setTextMatrix(x, ALTO_A4 - lineaBase);
        cb.showText(texto);
        cb.endText();
        cb.restoreState();
    }

    @Override
    public void imagen(Logo logo, float x, float arriba, float ancho, float alto) {
        try {
            Image imagen = Image.getInstance(logo.png());
            imagen.scaleAbsolute(ancho, alto);
            imagen.setAbsolutePosition(x, ALTO_A4 - arriba - alto);
            cb.addImage(imagen);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (com.lowagie.text.DocumentException e) {
            throw new IllegalStateException("No se pudo poner el logo en el PDF", e);
        }
    }
}
