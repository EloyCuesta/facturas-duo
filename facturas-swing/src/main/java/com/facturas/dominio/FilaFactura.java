package com.facturas.dominio;

import java.math.BigDecimal;

/**
 * Una fila de la hoja «ejemplo». Los importes se copian tal cual (redondeados a
 * céntimos): la app no calcula el IVA ni el total.
 *
 * @param filaHoja número de fila en la hoja de cálculo (empieza en 1), para los mensajes
 * @param cliente  el nombre escrito en la columna B
 */
public record FilaFactura(
        int filaHoja,
        String numero,
        String cliente,
        BigDecimal base,
        BigDecimal iva,
        BigDecimal total
) {
    public FilaFactura {
        numero = Reglas.normalizarNumero(numero);
        cliente = Textos.limpio(cliente);
        base = Reglas.centimos(base);
        iva = Reglas.centimos(iva);
        total = Reglas.centimos(total);
    }
}
