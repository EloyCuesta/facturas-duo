package com.facturas.dominio;

import java.text.Normalizer;
import java.util.Locale;

/** Utilidades de texto que comparten la importación, las reglas y el PDF. */
public final class Textos {
    private Textos() {
    }

    /** Nunca devuelve null: los campos vacíos se guardan y se pintan como "". */
    public static String limpio(String texto) {
        return texto == null ? "" : texto.replace(' ', ' ').trim();
    }

    public static boolean vacio(String texto) {
        return limpio(texto).isEmpty();
    }

    /** Minúsculas y sin tildes, para comparar sin que importe cómo se escribió. */
    public static String sinTildes(String texto) {
        return Normalizer.normalize(limpio(texto).toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
    }
}
