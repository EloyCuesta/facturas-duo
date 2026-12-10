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
     * El concepto de la factura: «Limpieza de comunidad» o «Limpieza de cristales»
     * (ver {@link #esComunidad}) y, si la fila de la hoja trae descripción (por
     * ejemplo «abril mayo junio» en una trimestral), esa descripción entre paréntesis.
     */
    public static String concepto(Cliente cliente, String tarifa, String descripcion) {
        String concepto = esComunidad(cliente, tarifa) ? LIMPIEZA_DE_COMUNIDAD : LIMPIEZA_DE_CRISTALES;
        String extra = Textos.limpio(descripcion);
        return extra.isEmpty() ? concepto : concepto + " (" + extra + ")";
    }

    /** El concepto solo con lo que se sabe del cliente (sin tarifa ni descripción de la hoja). */
    public static String conceptoPara(Cliente cliente) {
        return concepto(cliente, "", "");
    }

    /**
     * Es una comunidad si la columna Tarifa de la hoja dice «Comunidad», si el CIF
     * del cliente empieza por H (la letra de las comunidades de propietarios) o si
     * su nombre comercial o su razón social dicen «portal», «comunidad» o
     * «comunidades». En el Excel de siempre las comunidades se llaman por su calle
     * («C/ Mayor 12»), así que solo la regla del nombre no bastaba.
     */
    public static boolean esComunidad(Cliente cliente, String tarifa) {
        if (Textos.sinTildes(tarifa).matches(".*\\bcomunidad(es)?\\b.*")) {
            return true;
        }
        if (cliente == null) {
            return false;
        }
        if (normalizarNif(cliente.nif()).startsWith("H")) {
            return true;
        }
        String nombres = Textos.sinTildes(cliente.nombreComercial() + " " + cliente.razonSocial());
        return nombres.matches(".*\\b(portal|comunidad|comunidades)\\b.*");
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

    private static final String LETRAS_DNI = "TRWAGMYFPDXBNJZSQVHLCKE";
    private static final String LETRAS_CONTROL_CIF = "JABCDEFGHI";

    /**
     * Si el NIF tiene la forma de un DNI, un NIE o un CIF españoles y su letra o
     * dígito de control cuadra. Solo sirve para avisar de una errata al importar:
     * un NIF que no cuadra se guarda igual, porque puede ser de otro país.
     */
    public static boolean nifValido(String nif) {
        String valor = normalizarNif(nif);
        if (valor.matches("\\d{8}[A-Z]")) {
            return letraDni(Integer.parseInt(valor.substring(0, 8))) == valor.charAt(8);
        }
        if (valor.matches("[XYZ]\\d{7}[A-Z]")) {
            int numero = Integer.parseInt("XYZ".indexOf(valor.charAt(0)) + valor.substring(1, 8));
            return letraDni(numero) == valor.charAt(8);
        }
        if (valor.matches("[ABCDEFGHJNPQRSUVW]\\d{7}[0-9A-J]")) {
            int suma = 0;
            for (int i = 0; i < 7; i++) {
                int cifra = valor.charAt(i + 1) - '0';
                if (i % 2 == 0) {
                    int doble = cifra * 2;
                    suma += doble / 10 + doble % 10;
                } else {
                    suma += cifra;
                }
            }
            int control = (10 - suma % 10) % 10;
            char ultimo = valor.charAt(8);
            return ultimo == (char) ('0' + control) || ultimo == LETRAS_CONTROL_CIF.charAt(control);
        }
        return false;
    }

    private static char letraDni(int numero) {
        return LETRAS_DNI.charAt(numero % 23);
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

    /**
     * Para ayudar con las erratas de la hoja («bar el puertoo»): el nombre de
     * cliente más parecido, si se diferencia en pocas letras. Solo es una
     * sugerencia; la factura no se genera hasta que el nombre coincide.
     *
     * @return el nombre comercial o la razón social más parecidos, o null
     */
    public static String clienteParecido(String buscado, java.util.Collection<Cliente> clientes) {
        String clave = claveNombre(buscado);
        if (clave.length() < 4) {
            return null;
        }
        int margen = Math.max(1, Math.min(3, clave.length() / 5));
        String mejor = null;
        int mejorDistancia = Integer.MAX_VALUE;
        for (Cliente cliente : clientes) {
            for (String nombre : new String[]{cliente.nombreComercial(), cliente.razonSocial()}) {
                int distancia = distancia(clave, claveNombre(nombre));
                if (distancia <= margen && distancia < mejorDistancia) {
                    mejor = nombre;
                    mejorDistancia = distancia;
                }
            }
        }
        return mejor;
    }

    /** Cuántas letras hay que cambiar, añadir o quitar para pasar de un texto a otro. */
    static int distancia(String a, String b) {
        int[] anterior = new int[b.length() + 1];
        int[] actual = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            anterior[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            actual[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cambio = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                actual[j] = Math.min(Math.min(actual[j - 1] + 1, anterior[j] + 1), anterior[j - 1] + cambio);
            }
            int[] cambioDeFila = anterior;
            anterior = actual;
            actual = cambioDeFila;
        }
        return anterior[b.length()];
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
