package com.facturas.dominio;

/**
 * Un cliente leído de una hoja de cálculo, con el sitio del que sale para
 * poder decir «hoja comercios, fila 12» en los avisos.
 *
 * @param hoja «comercios» o «sociedades» (vacío si no viene de una hoja)
 * @param fila número de fila en la hoja, empezando en 1 (0 si no viene de una hoja)
 */
public record ClienteLeido(String hoja, int fila, Cliente cliente) {
    public ClienteLeido {
        hoja = Textos.limpio(hoja);
    }

    /** «hoja «comercios», fila 12», para los mensajes. */
    public String donde() {
        if (hoja.isEmpty()) {
            return fila > 0 ? "fila " + fila : "";
        }
        return "hoja «" + hoja + "», fila " + fila;
    }
}
