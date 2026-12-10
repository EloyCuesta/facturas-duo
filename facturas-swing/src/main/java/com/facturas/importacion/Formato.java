package com.facturas.importacion;

import java.util.List;

/**
 * Cómo tienen que ser las hojas que lee la app, en un solo sitio: lo usan la
 * ayuda «Formato de las hojas», la plantilla de Excel y los avisos de columnas
 * de los importadores. Si cambia una columna, cambia aquí y en el importador.
 */
public final class Formato {
    /**
     * @param letra      la columna de la hoja («A»)
     * @param cabecera   el título que lleva en la plantilla
     * @param contenido  qué se escribe, explicado para quien rellena la hoja
     * @param obligatoria sin ella la fila no se usa
     */
    public record Columna(String letra, String cabecera, String contenido, boolean obligatoria) {
    }

    /** Una hoja: su nombre, para qué sirve y sus columnas en orden. */
    public record Hoja(String nombre, String explicacion, List<Columna> columnas) {
    }

    public static final Hoja FACTURAS = new Hoja(ImportadorFacturas.HOJA,
            "Las facturas del mes. Se lee la hoja «ejemplo» o, si no hay, la primera que tenga una fila de "
                    + "cabecera con «Nº» en la columna A y «Cliente» en la B (en el Excel de siempre, «Hoja3»). "
                    + "Las filas sin número ni cliente (secciones, totales) y las que no tienen importes no cuentan.",
            List.of(
                    new Columna("A", "Nº", "Número de factura, solo cifras. «-------» = no se factura.", true),
                    new Columna("B", "Cliente", "Nombre comercial o razón social, entero y como está en Clientes "
                            + "(da igual tildes y mayúsculas).", true),
                    new Columna("C", "Base imponible", "Importe sin IVA. Se copia tal cual.", true),
                    new Columna("D", "IVA", "Cuota de IVA (por ejemplo, la fórmula =C2*0,21). Se copia tal cual; "
                            + "puede ser 0.", true),
                    new Columna("E", "Tarifa", "Si dice «Comunidad», el concepto es «Limpieza de comunidad».", false),
                    new Columna("F", "Total", "Base + IVA (por ejemplo, =C2+D2). Se copia tal cual.", true),
                    new Columna("G", "CP", "No se usa.", false),
                    new Columna("H", "Cobro", "No se usa.", false),
                    new Columna("I", "Descripción", "Si trae algo, va entre paréntesis detrás del concepto: "
                            + "«Limpieza de cristales (abril mayo junio)».", false)));

    public static final Hoja COMERCIOS = new Hoja(ImportadorClientes.HOJA_COMERCIOS,
            "Clientes que son personas o negocios. La primera fila es la cabecera. La razón social de la "
                    + "factura es «nombre apellidos».",
            List.of(
                    new Columna("A", "Nombre comercial", "El rótulo del negocio. Es el nombre que se escribe en "
                            + "la hoja del mes.", true),
                    new Columna("B", "Nombre", "Nombre del titular.", false),
                    new Columna("C", "Apellidos", "Apellidos del titular.", false),
                    new Columna("D", "NIF", "DNI, NIE o CIF. Si ya existe un cliente con ese NIF, se actualiza.",
                            true),
                    new Columna("E", "Dirección", "Calle y número. Sin ella no se puede facturar.", false),
                    new Columna("F", "Población", "«39300, Torrelavega», «39300 Torrelavega» o «Torrelavega, "
                            + "39300»: el código postal son las 5 cifras.", false),
                    new Columna("G", "Teléfono", "", false),
                    new Columna("H", "Email", "«-» o vacío = sin email.", false)));

    public static final Hoja SOCIEDADES = new Hoja(ImportadorClientes.HOJA_SOCIEDADES,
            "Empresas y comunidades de propietarios (las comunidades, con su calle como nombre y CIF que "
                    + "empieza por H). La primera fila es la cabecera.",
            List.of(
                    new Columna("A", "Razón social", "Nombre de la empresa o de la comunidad. Es el nombre que se "
                            + "escribe en la hoja del mes.", true),
                    new Columna("B", "NIF", "CIF. Si ya existe un cliente con ese NIF, se actualiza.", true),
                    new Columna("C", "Dirección", "Calle y número. Sin ella no se puede facturar.", false),
                    new Columna("D", "Población", "Como en «comercios».", false),
                    new Columna("E", "Teléfono", "", false),
                    new Columna("F", "Email", "«-» o vacío = sin email.", false)));

    public static final List<Hoja> TODAS = List.of(FACTURAS, COMERCIOS, SOCIEDADES);

    /** Lo que se aplica a todas las hojas. */
    public static final List<String> REGLAS_GENERALES = List.of(
            "Archivos .xlsx, .xls u .ods (no CSV). Facturas y clientes pueden ir en el mismo archivo.",
            "Cuenta la posición de la columna, no su título: no insertes ni muevas columnas.",
            "Los importes pueden ser números o fórmulas; se usa el resultado redondeado a céntimos.",
            "Al importar clientes, una celda vacía no borra lo que ya tenía el cliente.");

    private Formato() {
    }

    /** Si el título de una columna parece el que se espera (para avisar de columnas movidas). */
    static boolean pareceCabecera(String titulo, String... palabras) {
        String normal = Celdas.cabecera(titulo);
        if (normal.isEmpty()) {
            return true; // sin título no se puede saber: no se avisa
        }
        for (String palabra : palabras) {
            if (normal.contains(palabra)) {
                return true;
            }
        }
        return false;
    }
}
