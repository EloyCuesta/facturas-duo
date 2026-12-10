package com.facturas.importacion;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Un Excel vacío con el formato que lee la app: las hojas «ejemplo», «comercios»
 * y «sociedades» con sus cabeceras y una fila de ejemplo (datos inventados), y una
 * hoja «instrucciones» que explica cada columna. Las columnas salen de
 * {@link Formato}, así que la plantilla y la ayuda no pueden contar cosas distintas.
 *
 * <p>Los ejemplos casan entre sí: importando los clientes de la plantilla, sus dos
 * facturas quedan listas para generar.
 */
public final class PlantillaExcel {
    public static final String NOMBRE_ARCHIVO = "plantilla-facturas-duo.xlsx";
    static final String HOJA_INSTRUCCIONES = "instrucciones";

    private PlantillaExcel() {
    }

    public static void escribir(Path destino) throws IOException {
        try (Workbook libro = new XSSFWorkbook()) {
            CellStyle titulo = estiloTitulo(libro);
            CellStyle euros = libro.createCellStyle();
            euros.setDataFormat(libro.createDataFormat().getFormat("#,##0.00 €"));

            Sheet facturas = hoja(libro, Formato.FACTURAS, titulo);
            fila(facturas, 1, 1, "Bar Ejemplo", 50, null, null);
            fila(facturas, 2, 2, "Comunidad C/ Ejemplo 2", 80, "Comunidad", "abril mayo junio");
            for (int i = 1; i <= 2; i++) {
                for (int columna : new int[]{2, 3, 5}) {
                    facturas.getRow(i).getCell(columna).setCellStyle(euros);
                }
            }

            Sheet comercios = hoja(libro, Formato.COMERCIOS, titulo);
            textos(comercios.createRow(1), "Bar Ejemplo", "Ana", "Ejemplo Prueba", "12345678Z", "C/ Mayor 1",
                    "39300, Torrelavega", "600000000", "-");

            Sheet sociedades = hoja(libro, Formato.SOCIEDADES, titulo);
            textos(sociedades.createRow(1), "Comunidad C/ Ejemplo 2", "H39000005", "C/ Ejemplo 2",
                    "39300 Torrelavega", "", "-");

            instrucciones(libro, titulo);
            libro.setActiveSheet(0);

            Path temporal = Files.createTempFile(destino.toAbsolutePath().getParent(), "plantilla", ".tmp");
            try {
                try (OutputStream salida = Files.newOutputStream(temporal)) {
                    libro.write(salida);
                }
                Files.move(temporal, destino, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(temporal);
            }
        }
    }

    private static Sheet hoja(Workbook libro, Formato.Hoja formato, CellStyle titulo) {
        Sheet hoja = libro.createSheet(formato.nombre());
        Row cabecera = hoja.createRow(0);
        List<Formato.Columna> columnas = formato.columnas();
        for (int i = 0; i < columnas.size(); i++) {
            Cell celda = cabecera.createCell(i);
            celda.setCellValue(columnas.get(i).cabecera());
            celda.setCellStyle(titulo);
            hoja.setColumnWidth(i, Math.max(12, columnas.get(i).cabecera().length() + 4) * 256);
        }
        hoja.setColumnWidth(1, 30 * 256);
        hoja.createFreezePane(0, 1);
        return hoja;
    }

    /** Una factura de ejemplo, con el IVA y el total como fórmulas, igual que en el Excel de siempre. */
    private static void fila(Sheet hoja, int indice, int numero, String cliente, double base, String tarifa,
                             String descripcion) {
        Row fila = hoja.createRow(indice);
        int excel = indice + 1;
        fila.createCell(0).setCellValue(numero);
        fila.createCell(1).setCellValue(cliente);
        fila.createCell(2).setCellValue(base);
        fila.createCell(3).setCellFormula("ROUND(C" + excel + "*0.21,2)");
        fila.createCell(4).setCellValue(tarifa == null ? "" : tarifa);
        fila.createCell(5).setCellFormula("C" + excel + "+D" + excel);
        if (descripcion != null) {
            fila.createCell(8).setCellValue(descripcion);
        }
    }

    private static void textos(Row fila, String... valores) {
        for (int i = 0; i < valores.length; i++) {
            fila.createCell(i).setCellValue(valores[i]);
        }
    }

    private static void instrucciones(Workbook libro, CellStyle titulo) {
        Sheet hoja = libro.createSheet(HOJA_INSTRUCCIONES);
        hoja.setColumnWidth(0, 16 * 256);
        hoja.setColumnWidth(1, 22 * 256);
        hoja.setColumnWidth(2, 100 * 256);
        int indice = 0;
        Cell cabecera = hoja.createRow(indice++).createCell(0);
        cabecera.setCellValue("Cómo rellenar las hojas para Facturas Dúo (borra las filas de ejemplo)");
        cabecera.setCellStyle(titulo);
        for (String regla : Formato.REGLAS_GENERALES) {
            hoja.createRow(indice++).createCell(0).setCellValue("• " + regla);
        }
        for (Formato.Hoja formato : Formato.TODAS) {
            indice++;
            Row nombre = hoja.createRow(indice++);
            nombre.createCell(0).setCellValue("Hoja «" + formato.nombre() + "»");
            nombre.getCell(0).setCellStyle(titulo);
            hoja.createRow(indice++).createCell(0).setCellValue(formato.explicacion());
            for (Formato.Columna columna : formato.columnas()) {
                Row fila = hoja.createRow(indice++);
                fila.createCell(0).setCellValue("Columna " + columna.letra());
                fila.createCell(1).setCellValue(columna.cabecera() + (columna.obligatoria() ? " *" : ""));
                fila.createCell(2).setCellValue(columna.contenido());
            }
        }
        indice++;
        hoja.createRow(indice).createCell(0).setCellValue("* obligatoria: sin ella la fila no se usa.");
    }

    private static CellStyle estiloTitulo(Workbook libro) {
        Font negrita = libro.createFont();
        negrita.setBold(true);
        CellStyle estilo = libro.createCellStyle();
        estilo.setFont(negrita);
        estilo.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        estilo.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        return estilo;
    }
}
