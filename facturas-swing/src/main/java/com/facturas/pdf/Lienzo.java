package com.facturas.pdf;

import java.awt.Color;

/**
 * Donde se dibuja la plantilla: el PDF o la pantalla. Todas las medidas son
 * puntos de una hoja A4 contados desde la esquina superior izquierda, como en el
 * PDF modelo del que salen las coordenadas.
 */
public interface Lienzo {
    /** El A4 de OpenPDF ({@code PageSize.A4}), el mismo con el que se midió el modelo. */
    float ANCHO_A4 = 595f;
    float ALTO_A4 = 842f;

    void rectangulo(float x, float arriba, float ancho, float alto, Color color);

    void casilla(float x, float arriba, float lado, boolean marcada);

    /** Texto alineado a la izquierda en {@code x}, con la línea base en {@code lineaBase}. */
    void texto(String texto, float x, float lineaBase, boolean negrita, float tamano, Color color);

    void imagen(Logo logo, float x, float arriba, float ancho, float alto);
}
