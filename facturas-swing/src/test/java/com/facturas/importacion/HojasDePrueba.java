package com.facturas.importacion;

import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Crea libros pequeños (.xlsx, .xls u .ods) para los tests: cada celda es un String o un Number. */
final class HojasDePrueba {
    private final Map<String, Object[][]> hojas = new LinkedHashMap<>();

    HojasDePrueba hoja(String nombre, Object[]... filas) {
        hojas.put(nombre, filas);
        return this;
    }

    Path xlsx(Path carpeta, String nombre) throws IOException {
        return excel(new XSSFWorkbook(), carpeta.resolve(nombre));
    }

    /** El formato antiguo de Excel (97-2003), que POI lee con otro lector que el .xlsx. */
    Path xls(Path carpeta, String nombre) throws IOException {
        return excel(new HSSFWorkbook(), carpeta.resolve(nombre));
    }

    private Path excel(Workbook nuevo, Path archivo) throws IOException {
        try (Workbook libro = nuevo) {
            hojas.forEach((nombreHoja, filas) -> {
                Sheet hoja = libro.createSheet(nombreHoja);
                for (int i = 0; i < filas.length; i++) {
                    if (filas[i] == null) {
                        continue;
                    }
                    Row fila = hoja.createRow(i);
                    for (int j = 0; j < filas[i].length; j++) {
                        Object valor = filas[i][j];
                        if (valor instanceof Number numero) {
                            fila.createCell(j).setCellValue(numero.doubleValue());
                        } else if (valor != null) {
                            fila.createCell(j).setCellValue(valor.toString());
                        }
                    }
                }
            });
            try (OutputStream salida = Files.newOutputStream(archivo)) {
                libro.write(salida);
            }
        }
        return archivo;
    }

    Path ods(Path carpeta, String nombre) throws IOException {
        StringBuilder xml = new StringBuilder("""
                <?xml version="1.0" encoding="UTF-8"?>
                <office:document-content
                  xmlns:office="urn:oasis:names:tc:opendocument:xmlns:office:1.0"
                  xmlns:table="urn:oasis:names:tc:opendocument:xmlns:table:1.0"
                  xmlns:text="urn:oasis:names:tc:opendocument:xmlns:text:1.0"><office:body><office:spreadsheet>
                """);
        hojas.forEach((nombreHoja, filas) -> {
            xml.append("<table:table table:name=\"").append(nombreHoja).append("\">");
            for (Object[] fila : filas) {
                if (fila == null) {
                    xml.append("<table:table-row table:number-rows-repeated=\"2\"><table:table-cell/></table:table-row>");
                    continue;
                }
                xml.append("<table:table-row>");
                for (Object valor : fila) {
                    if (valor instanceof Number numero) {
                        xml.append("<table:table-cell office:value-type=\"float\" office:value=\"").append(numero)
                                .append("\"><text:p>").append(numero.toString().replace('.', ','))
                                .append("</text:p></table:table-cell>");
                    } else if (valor == null) {
                        xml.append("<table:table-cell/>");
                    } else {
                        xml.append("<table:table-cell office:value-type=\"string\"><text:p>").append(valor)
                                .append("</text:p></table:table-cell>");
                    }
                }
                xml.append("<table:table-cell table:number-columns-repeated=\"1000\"/></table:table-row>");
            }
            xml.append("<table:table-row table:number-rows-repeated=\"1048000\"><table:table-cell/></table:table-row>");
            xml.append("</table:table>");
        });
        xml.append("</office:spreadsheet></office:body></office:document-content>");

        Path archivo = carpeta.resolve(nombre);
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(archivo))) {
            zip.putNextEntry(new ZipEntry("content.xml"));
            zip.write(xml.toString().getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        return archivo;
    }
}
