package com.facturas.importacion;

import com.facturas.dominio.FilaFactura;
import com.facturas.importacion.LectorHojas.Fila;
import com.facturas.importacion.LectorHojas.Hoja;

import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Lee las facturas del mes de la hoja «ejemplo» (solo de esa hoja).
 *
 * <pre>
 *   A  Nº           número de factura
 *   B  Cliente      nombre comercial o razón social, tal cual está en Clientes
 *   C  Base         base imponible
 *   D  IVA          cuota de IVA
 *   E  Tarifa       no se usa
 *   F  Total        total a cobrar
 *   G, H...         no se usan
 * </pre>
 *
 * Los importes se copian tal cual: no se calcula el IVA ni se comprueba que
 * base + IVA sea el total.
 */
public final class ImportadorFacturas {
    public static final String HOJA = "ejemplo";
    private static final Set<String> CABECERA_NUMERO = Set.of("n", "no", "numero", "nfactura", "numerofactura");

    public List<FilaFactura> leer(File archivo) throws IOException {
        if (LectorHojas.esCsv(archivo)) {
            throw new IOException("Las facturas se importan desde un Excel (.xlsx, .xls) o un .ods con la hoja «"
                    + HOJA + "», no desde un CSV.");
        }
        Hoja hoja = LectorHojas.leer(archivo).hoja(HOJA)
                .orElseThrow(() -> new IOException("El archivo no tiene la hoja «" + HOJA + "»."));
        return leer(hoja);
    }

    List<FilaFactura> leer(Hoja hoja) {
        List<Fila> filas = hoja.filas();
        int cabecera = indiceCabecera(filas);
        // Sin cabecera reconocible, la primera fila con datos se da por cabecera.
        int inicio = cabecera >= 0 ? cabecera + 1 : 1;

        List<FilaFactura> facturas = new ArrayList<>();
        for (int i = inicio; i < filas.size(); i++) {
            Fila fila = filas.get(i);
            String numero = fila.celda(0);
            String cliente = fila.celda(1);
            BigDecimal base = Celdas.importe(fila.celda(2));
            BigDecimal iva = Celdas.importe(fila.celda(3));
            BigDecimal total = Celdas.importe(fila.celda(5));

            // Las filas sin ningún importe (totales a cero, notas, separadores) no son facturas.
            boolean tieneImportes = positivo(base) || positivo(iva) || positivo(total);
            if (!tieneImportes || (numero.isEmpty() && cliente.isEmpty())) {
                continue;
            }
            facturas.add(new FilaFactura(fila.numero(), numero, cliente, base, iva, total));
        }
        return facturas;
    }

    private static int indiceCabecera(List<Fila> filas) {
        for (int i = 0; i < filas.size(); i++) {
            if (CABECERA_NUMERO.contains(Celdas.cabecera(filas.get(i).celda(0)))
                    && Celdas.cabecera(filas.get(i).celda(1)).equals("cliente")) {
                return i;
            }
        }
        return -1;
    }

    private static boolean positivo(BigDecimal importe) {
        return importe != null && importe.signum() > 0;
    }
}
