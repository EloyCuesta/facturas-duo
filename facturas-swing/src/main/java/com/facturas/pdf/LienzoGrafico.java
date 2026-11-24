package com.facturas.pdf;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;

/**
 * Dibuja la plantilla en pantalla (la vista previa). Espera un Graphics2D ya
 * escalado para que una unidad sea un punto de la hoja.
 */
public final class LienzoGrafico implements Lienzo {
    private final Graphics2D g;
    private final Tipografia tipografia;

    public LienzoGrafico(Graphics2D g, Tipografia tipografia) {
        this.g = g;
        this.tipografia = tipografia;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
    }

    @Override
    public void rectangulo(float x, float arriba, float ancho, float alto, Color color) {
        g.setColor(color);
        g.fill(new Rectangle2D.Float(x, arriba, ancho, alto));
    }

    @Override
    public void casilla(float x, float arriba, float lado, boolean marcada) {
        g.setColor(Color.BLACK);
        g.setStroke(new BasicStroke(Plantilla.GROSOR_CASILLA));
        g.draw(new Rectangle2D.Float(x, arriba, lado, lado));
        if (marcada) {
            float m = Plantilla.MARGEN_ASPA;
            g.draw(new Line2D.Float(x + m, arriba + m, x + lado - m, arriba + lado - m));
            g.draw(new Line2D.Float(x + m, arriba + lado - m, x + lado - m, arriba + m));
        }
    }

    @Override
    public void texto(String texto, float x, float lineaBase, boolean negrita, float tamano, Color color) {
        g.setColor(color);
        g.setFont(tipografia.awt(negrita, tamano));
        g.drawString(texto, x, lineaBase);
    }

    @Override
    public void imagen(Logo logo, float x, float arriba, float ancho, float alto) {
        BufferedImage imagen = logo.imagen();
        AffineTransform colocar = new AffineTransform(
                ancho / imagen.getWidth(), 0, 0, alto / imagen.getHeight(), x, arriba);
        g.drawImage(imagen, colocar, null);
    }
}
