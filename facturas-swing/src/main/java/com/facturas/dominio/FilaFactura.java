package com.facturas.dominio;

import java.math.BigDecimal;

/**
 * Una fila de la hoja de facturas del mes («ejemplo» o la de «Nº» y «Cliente»).
 * Los importes se copian tal cual (redondeados a
 * céntimos): la app no calcula el IVA ni el total.
 *
 * @param filaHoja número de fila en la hoja de cálculo (empieza en 1), para los mensajes
 * @param cliente     el nombre escrito en la columna B
 * @param tarifa      la columna E: en las comunidades pone «Comunidad»
 * @param descripcion la columna I: casi siempre vacía; «abril mayo junio» en una trimestral
 */
public record FilaFactura(
        int filaHoja,
        String numero,
        String cliente,
        BigDecimal base,
        BigDecimal iva,
        BigDecimal total,
        String tarifa,
        String descripcion
) {
    public FilaFactura {
        numero = Reglas.normalizarNumero(numero);
        cliente = Textos.limpio(cliente);
        base = Reglas.centimos(base);
        iva = Reglas.centimos(iva);
        total = Reglas.centimos(total);
        tarifa = Textos.limpio(tarifa);
        descripcion = Textos.limpio(descripcion);
    }

    public FilaFactura(int filaHoja, String numero, String cliente, BigDecimal base, BigDecimal iva, BigDecimal total) {
        this(filaHoja, numero, cliente, base, iva, total, "", "");
    }

    /** El concepto que llevará la factura con este cliente. */
    public String concepto(Cliente clienteEncontrado) {
        return Reglas.concepto(clienteEncontrado, tarifa, descripcion);
    }
}
