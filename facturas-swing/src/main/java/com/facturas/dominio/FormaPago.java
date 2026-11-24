package com.facturas.dominio;

/**
 * Las formas de pago que se pueden elegir. La plantilla vintage solo tiene dos
 * casillas, «Metálico» y «Cargo a cuenta»: con transferencia quedan las dos vacías.
 */
public enum FormaPago {
    METALICO("Metálico"),
    CARGO_A_CUENTA("Cargo a cuenta"),
    TRANSFERENCIA("Transferencia");

    private final String etiqueta;

    FormaPago(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String etiqueta() {
        return etiqueta;
    }

    @Override
    public String toString() {
        return etiqueta;
    }

    /**
     * Interpreta lo que se haya guardado o escrito: el nombre de la constante, la
     * etiqueta o palabras sueltas como «efectivo» o «domiciliación».
     * Devuelve null si no reconoce nada.
     */
    public static FormaPago desde(String texto) {
        String t = Textos.sinTildes(texto);
        if (t.isEmpty()) {
            return null;
        }
        for (FormaPago forma : values()) {
            if (forma.name().equalsIgnoreCase(t) || Textos.sinTildes(forma.etiqueta).equals(t)) {
                return forma;
            }
        }
        if (t.matches(".*\\b(metalico|efectivo)\\b.*")) {
            return METALICO;
        }
        if (t.matches(".*\\b(cargo|cuenta|domiciliacion)\\b.*")) {
            return CARGO_A_CUENTA;
        }
        if (t.matches(".*\\btransferencia\\b.*")) {
            return TRANSFERENCIA;
        }
        return null;
    }
}
