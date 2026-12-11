package com.facturas.dominio;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Todo lo que se pinta en una factura, aparte de los datos de la empresa.
 *
 * @param concepto si llega vacío, el que corresponde al cliente
 */
public record DatosFactura(
        String numero,
        LocalDate fecha,
        Cliente cliente,
        String concepto,
        BigDecimal base,
        BigDecimal iva,
        BigDecimal total,
        FormaPago formaPago
) {
    public DatosFactura {
        numero = Textos.limpio(numero);
        concepto = Textos.vacio(concepto) ? Reglas.conceptoPara(cliente) : Textos.limpio(concepto);
        base = Reglas.centimos(base);
        iva = Reglas.centimos(iva);
        total = Reglas.centimos(total);
    }

    /** Con el concepto que corresponde al cliente. */
    public DatosFactura(String numero, LocalDate fecha, Cliente cliente, BigDecimal base, BigDecimal iva,
                        BigDecimal total, FormaPago formaPago) {
        this(numero, fecha, cliente, "", base, iva, total, formaPago);
    }

    public static DatosFactura desde(FilaFactura fila, Cliente cliente, LocalDate fecha, FormaPago formaPago) {
        return new DatosFactura(fila.numero(), fecha, cliente, fila.concepto(cliente), fila.base(), fila.iva(),
                fila.total(), formaPago);
    }

    /**
     * {@code factura_<número>_<cliente>.pdf}, con barras bajas en vez de espacios. El cliente es
     * el nombre comercial; en las sociedades, que se importan con el nombre comercial igual a la
     * razón social, es la razón social. Si no hay nombre que poner, {@code factura_<número>.pdf}.
     */
    public String nombreArchivo() {
        String nombre = nombreParaArchivo(cliente);
        return nombre.isEmpty() ? nombreArchivo(numero) : "factura_" + numeroParaArchivo(numero) + "_" + nombre + ".pdf";
    }

    /** {@code factura_<número>.pdf}: el nombre que tenían los PDF hasta ahora. */
    public static String nombreArchivo(String numero) {
        return "factura_" + numeroParaArchivo(numero) + ".pdf";
    }

    private static String numeroParaArchivo(String numero) {
        String limpio = Textos.limpio(numero);
        return limpio.isEmpty() ? "sin_numero" : limpio.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    /**
     * El nombre del cliente con sus tildes, con barras bajas en vez de espacios y sin los
     * caracteres que Windows no admite en un nombre de archivo.
     */
    static String nombreParaArchivo(Cliente cliente) {
        if (cliente == null) {
            return "";
        }
        String nombre = cliente.nombreComercial().isEmpty() ? cliente.razonSocial() : cliente.nombreComercial();
        nombre = nombre.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}\\s]+", "_");
        if (nombre.length() > MAXIMO_NOMBRE) {
            nombre = nombre.substring(0, MAXIMO_NOMBRE);
        }
        return nombre.replaceAll("^[._]+|[._]+$", "");
    }

    /** Para que la ruta entera no pase de lo que admite Windows. */
    private static final int MAXIMO_NOMBRE = 80;
}
