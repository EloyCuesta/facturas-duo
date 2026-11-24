package com.facturas;

import com.facturas.dominio.Cliente;
import com.facturas.dominio.DatosFactura;
import com.facturas.dominio.Empresa;
import com.facturas.dominio.FilaFactura;
import com.facturas.dominio.FormaPago;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Datos inventados para los tests. Nada de aquí es de un cliente real. */
public final class Ejemplos {
    private Ejemplos() {
    }

    public static Empresa empresa() {
        return new Empresa(1, "Pedro Ejemplo Ruiz", "00000000-T", "C/ Mayor 1, 2º B", "39300",
                "Torrelavega", "600000000", "limpiezas@example.com", "");
    }

    public static Cliente comercio() {
        return new Cliente(10, "El salón vintage", "Ana Prueba Gómez", "12345678Z",
                "C/ Ancha 42, bajo", "39300", "Torrelavega", "", "");
    }

    public static Cliente comunidad() {
        return new Cliente(11, "Portal La Luz", "Comunidad de propietarios La Luz", "H39000000",
                "C/ Luz 2", "39300", "Torrelavega", "", "");
    }

    public static FilaFactura fila(String numero, String cliente, String base, String iva, String total) {
        return new FilaFactura(2, numero, cliente, dinero(base), dinero(iva), dinero(total));
    }

    public static DatosFactura factura(String numero, Cliente cliente, String base, String iva, String total,
                                       FormaPago formaPago) {
        return new DatosFactura(numero, LocalDate.of(2024, 1, 25), cliente,
                dinero(base), dinero(iva), dinero(total), formaPago);
    }

    public static BigDecimal dinero(String importe) {
        return importe == null ? null : new BigDecimal(importe);
    }
}
