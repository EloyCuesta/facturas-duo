package com.facturas.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.Set;

/**
 * Las reglas de negocio de Limpiezas Dúo, en un solo sitio. Antes estaban
 * repartidas (y a veces repetidas con diferencias) entre las pantallas, el
 * servicio y el PDF.
 */
public final class Reglas {
    public static final String LIMPIEZA_DE_CRISTALES = "Limpieza de cristales";
    public static final String LIMPIEZA_DE_COMUNIDAD = "Limpieza de comunidad";

    private static final Set<String> PALABRAS_IGNORADAS = Set.of("el", "la", "los", "las", "de", "del");
    private static final Locale ES = Locale.forLanguageTag("es-ES");

    private Reglas() {
    }

    /**
     * El concepto no se lee de la hoja: sale del cliente. Si su nombre comercial o
     * su razón social hablan de un portal o una comunidad, es «Limpieza de
     * comunidad»; si no, «Limpieza de cristales».
     */
    public static String conceptoPara(Cliente cliente) {
        if (cliente == null) {
            return LIMPIEZA_DE_CRISTALES;
        }
        String indicador = Textos.sinTildes(cliente.nombreComercial() + " " + cliente.razonSocial());
        return indicador.matches(".*\\b(portal|comunidad|comunidades)\\b.*")
                ? LIMPIEZA_DE_COMUNIDAD
                : LIMPIEZA_DE_CRISTALES;
    }

    /** Conserva los NIF ya formateados y añade el guion a un DNI de 8 cifras. */
    public static String formatearNif(String nif) {
        String limpio = Textos.limpio(nif).replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
        if (limpio.matches("\\d{8}-?[A-Z]")) {
            String sinGuion = limpio.replace("-", "");
            return sinGuion.substring(0, 8) + "-" + sinGuion.substring(8);
        }
        return limpio;
    }

    /** Solo letras y números, en mayúsculas: así se comparan los NIF. */
    public static String normalizarNif(String nif) {
        return Textos.limpio(nif).replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
    }

    /**
     * La clave con la que se busca a un cliente por el nombre escrito en la hoja:
     * sin tildes, sin signos y sin artículos («El Salón de Ana» → «salon ana»).
     */
    public static String claveNombre(String nombre) {
        String limpio = Textos.sinTildes(nombre).replaceAll("[^a-z0-9]+", " ").trim();
        StringBuilder clave = new StringBuilder();
        for (String palabra : limpio.split("\\s+")) {
            if (palabra.isEmpty() || PALABRAS_IGNORADAS.contains(palabra)) {
                continue;
            }
            if (!clave.isEmpty()) {
                clave.append(' ');
            }
            clave.append(palabra);
        }
        return clave.toString();
    }

    /**
     * El nombre de la hoja tiene que coincidir entero con el nombre comercial o
     * con la razón social: «Farmacia» no encuentra a «Farmacia Central».
     */
    public static boolean coincideNombre(String buscado, Cliente cliente) {
        String clave = claveNombre(buscado);
        if (clave.isEmpty()) {
            return false;
        }
        return clave.equals(claveNombre(cliente.nombreComercial()))
                || clave.equals(claveNombre(cliente.razonSocial()));
    }

    /** «269», «269,0» y «269.00» son la misma factura. */
    public static String normalizarNumero(String numero) {
        String limpio = Textos.limpio(numero).replace(" ", "");
        if (limpio.matches("\\d+[,.]0+")) {
            return limpio.replaceAll("[,.]0+$", "");
        }
        return limpio;
    }

    public static boolean numeroValido(String numero) {
        return numero != null && numero.matches("\\d+");
    }

    /** Los importes se guardan y se pintan con dos decimales, sin recalcular nada. */
    public static BigDecimal centimos(BigDecimal importe) {
        return importe == null ? null : importe.setScale(2, RoundingMode.HALF_UP);
    }

    /** «1.234,56 €», igual en el PDF, la vista previa y las tablas. */
    public static String euros(BigDecimal importe) {
        DecimalFormat formato = new DecimalFormat("#,##0.00", new DecimalFormatSymbols(ES));
        BigDecimal valor = importe == null ? BigDecimal.ZERO : importe;
        return formato.format(valor.setScale(2, RoundingMode.HALF_UP)) + " €";
    }
}
