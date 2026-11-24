package com.facturas.importacion;

import com.facturas.dominio.Textos;

import java.math.BigDecimal;
import java.util.Locale;

/** Cómo se interpretan las celdas de texto que escribe una persona. */
final class Celdas {
    private Celdas() {
    }

    /**
     * Un importe escrito de cualquier forma razonable: "21.03", "21,03 €",
     * "1.234,56", "1,234.56". Devuelve null si está vacío o no es un número.
     */
    static BigDecimal importe(String texto) {
        String valor = Textos.limpio(texto)
                .replace(" ", "")
                .replace(" ", "")
                .replace("€", "")
                .replace("â‚¬", "");
        if (valor.contains(",") && valor.contains(".")) {
            if (valor.lastIndexOf(',') > valor.lastIndexOf('.')) {
                valor = valor.replace(".", "").replace(",", ".");
            } else {
                valor = valor.replace(",", "");
            }
        } else if (valor.contains(",")) {
            valor = valor.replace(".", "").replace(",", ".");
        }
        try {
            return valor.isEmpty() ? null : new BigDecimal(valor);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Para reconocer cabeceras: "Nº", "N.º" y "no" son lo mismo. */
    static String cabecera(String texto) {
        return Textos.sinTildes(Textos.limpio(texto).toLowerCase(Locale.ROOT).replace("º", "o"))
                .replaceAll("[^a-z0-9]", "");
    }
}
