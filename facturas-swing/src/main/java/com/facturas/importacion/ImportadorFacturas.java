package com.facturas.importacion;

import com.facturas.dominio.FilaFactura;
import com.facturas.importacion.LectorHojas.Fila;
import com.facturas.importacion.LectorHojas.Hoja;

import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Lee las facturas del mes de una sola hoja: la que se llama «ejemplo» o, si no
 * hay ninguna con ese nombre, la primera cuya cabecera tenga «Nº» y «Cliente»
 * (en el Excel de siempre es «Hoja3», con el título «FACTURAS EMITIDAS …» encima).
 *
 * <pre>
 *   A  Nº           número de factura
 *   B  Cliente      nombre comercial o razón social, tal cual está en Clientes
 *   C  Base         base imponible
 *   D  IVA          cuota de IVA
 *   E  Tarifa       si dice «Comunidad», el concepto es «Limpieza de comunidad»
 *   F  Total        total a cobrar
 *   G, H         -   no se usan (CP, Cobro)
 *   I  Descripción  si trae algo, va entre paréntesis detrás del concepto
 * </pre>
 *
 * Los importes se copian tal cual: no se calcula el IVA ni se comprueba que
 * base + IVA sea el total. En la hoja suelen ser fórmulas (D = C × 0,21 y
 * F = C + D): se usa su resultado, redondeado a céntimos como lo muestra Excel.
 * Las filas de sección («Comercios», «Comunidades») y las de totales del final no
 * tienen número ni cliente, así que no cuentan.
 */
public final class ImportadorFacturas {
    public static final String HOJA = "ejemplo";
    private static final Set<String> CABECERA_NUMERO = Set.of("n", "no", "numero", "nfactura", "numerofactura");

    /**
     * Las facturas, la hoja de la que salen y lo que conviene revisar del formato.
     *
     * @param avisos columnas que no parecen estar en su sitio, cabecera no encontrada…
     */
    public record Leidas(String hoja, List<FilaFactura> filas, List<String> avisos) {
    }

    public List<FilaFactura> leer(File archivo) throws IOException {
        return leerConHoja(archivo).filas();
    }

    public Leidas leerConHoja(File archivo) throws IOException {
        return leerConHoja(abrir(archivo));
    }

    /** Abre el libro del mes (para leer de él las facturas y, si las trae, las hojas de clientes). */
    public static LectorHojas.Libro abrir(File archivo) throws IOException {
        if (LectorHojas.esCsv(archivo)) {
            throw new IOException("Las facturas se importan desde un Excel (.xlsx, .xls) o un .ods, no desde un CSV.");
        }
        return LectorHojas.leer(archivo);
    }

    /** Lee la hoja de facturas de un libro ya abierto. */
    public Leidas leerConHoja(LectorHojas.Libro libro) throws IOException {
        Hoja hoja = hojaDeFacturas(libro)
                .orElseThrow(() -> new IOException("No se encuentra la hoja de facturas. Tiene que llamarse «"
                        + HOJA + "» o tener una fila con «Nº» en la columna A y «Cliente» en la B. El archivo tiene "
                        + LectorHojas.nombres(libro) + "."));
        return new Leidas(hoja.nombre(), leer(hoja), avisos(hoja));
    }

    /**
     * Si los títulos de las columnas de importes no son los esperados, seguramente
     * se ha insertado o movido una columna y se estarían copiando importes que no son.
     */
    static List<String> avisos(Hoja hoja) {
        List<String> avisos = new ArrayList<>();
        int cabecera = indiceCabecera(hoja.filas());
        if (cabecera < 0) {
            if (!hoja.filas().isEmpty()) {
                avisos.add("La hoja «" + hoja.nombre() + "» no tiene una fila con «Nº» y «Cliente»: se ha tomado la "
                        + "fila " + hoja.filas().get(0).numero() + " como cabecera.");
            }
            return avisos;
        }
        Fila titulos = hoja.filas().get(cabecera);
        avisarColumna(titulos, 2, "la base imponible", avisos, "base", "importe", "neto");
        avisarColumna(titulos, 3, "el IVA", avisos, "iva", "cuota", "impuesto");
        avisarColumna(titulos, 5, "el total", avisos, "total");
        return avisos;
    }

    private static void avisarColumna(Fila titulos, int columna, String esperado, List<String> avisos,
                                      String... palabras) {
        String titulo = titulos.celda(columna);
        if (!Formato.pareceCabecera(titulo, palabras)) {
            avisos.add("La columna " + (char) ('A' + columna) + " se titula «" + titulo + "» y ahí se espera "
                    + esperado + ": comprueba que no se ha movido ninguna columna.");
        }
    }

    static Optional<Hoja> hojaDeFacturas(LectorHojas.Libro libro) {
        Optional<Hoja> ejemplo = libro.hoja(HOJA);
        if (ejemplo.isPresent()) {
            return ejemplo;
        }
        return libro.hojas().values().stream()
                .filter(hoja -> indiceCabecera(hoja.filas()) >= 0)
                .findFirst();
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
            facturas.add(new FilaFactura(fila.numero(), numero, cliente, base, iva, total, fila.celda(4),
                    fila.celda(8)));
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
