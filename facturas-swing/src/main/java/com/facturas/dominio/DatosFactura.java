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

    public String nombreArchivo() {
        return nombreArchivo(numero);
    }

    public static String nombreArchivo(String numero) {
        String limpio = Textos.limpio(numero);
        return "factura_" + (limpio.isEmpty() ? "sin_numero" : limpio.replaceAll("[^a-zA-Z0-9._-]", "_")) + ".pdf";
    }
}
