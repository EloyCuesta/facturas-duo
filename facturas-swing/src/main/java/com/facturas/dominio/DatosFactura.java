package com.facturas.dominio;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Todo lo que se pinta en una factura, aparte de los datos de la empresa. */
public record DatosFactura(
        String numero,
        LocalDate fecha,
        Cliente cliente,
        BigDecimal base,
        BigDecimal iva,
        BigDecimal total,
        FormaPago formaPago
) {
    public DatosFactura {
        numero = Textos.limpio(numero);
        base = Reglas.centimos(base);
        iva = Reglas.centimos(iva);
        total = Reglas.centimos(total);
    }

    public static DatosFactura desde(FilaFactura fila, Cliente cliente, LocalDate fecha, FormaPago formaPago) {
        return new DatosFactura(fila.numero(), fecha, cliente, fila.base(), fila.iva(), fila.total(), formaPago);
    }

    public String concepto() {
        return Reglas.conceptoPara(cliente);
    }

    public String nombreArchivo() {
        return nombreArchivo(numero);
    }

    public static String nombreArchivo(String numero) {
        String limpio = Textos.limpio(numero);
        return "factura_" + (limpio.isEmpty() ? "sin_numero" : limpio.replaceAll("[^a-zA-Z0-9._-]", "_")) + ".pdf";
    }
}
