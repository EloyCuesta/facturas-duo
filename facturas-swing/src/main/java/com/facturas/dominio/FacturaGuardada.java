package com.facturas.dominio;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Una fila del historial (tabla {@code facturas}).
 *
 * @param clienteId null si el cliente se borró después
 * @param formaPago null en las facturas generadas antes de guardarla
 */
public record FacturaGuardada(
        int id,
        String numero,
        LocalDate fecha,
        Integer clienteId,
        String clienteNombre,
        String concepto,
        BigDecimal base,
        BigDecimal iva,
        BigDecimal total,
        Path pdf,
        FormaPago formaPago,
        LocalDateTime creada
) {
    public FacturaGuardada {
        numero = Textos.limpio(numero);
        clienteNombre = Textos.limpio(clienteNombre);
        concepto = Textos.limpio(concepto);
    }

    public static FacturaGuardada nueva(DatosFactura datos, Path pdf) {
        Cliente cliente = datos.cliente();
        return new FacturaGuardada(0, datos.numero(), datos.fecha(),
                cliente.id() > 0 ? cliente.id() : null, cliente.nombreFiscal(), datos.concepto(),
                datos.base(), datos.iva(), datos.total(), pdf.toAbsolutePath(), datos.formaPago(), null);
    }
}
