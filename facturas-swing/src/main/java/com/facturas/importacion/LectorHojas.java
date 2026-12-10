package com.facturas.importacion;

import com.facturas.dominio.Textos;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.CellValue;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Lee un libro de Excel (.xlsx, .xls) o de LibreOffice (.ods) como texto.
 *
 * <p>Apache POI no abre .ods, así que ese formato se lee directamente del
 * {@code content.xml} que lleva dentro. En los dos casos, una celda numérica se
 * devuelve con su valor real ("21.03"), no con el texto que muestra la hoja,
 * para que un formato sin decimales no recorte importes.
 */
public final class LectorHojas {
    private static final String TABLE_NS = "urn:oasis:names:tc:opendocument:xmlns:table:1.0";
    private static final String TEXT_NS = "urn:oasis:names:tc:opendocument:xmlns:text:1.0";
    private static final String OFFICE_NS = "urn:oasis:names:tc:opendocument:xmlns:office:1.0";
    private static final int MAX_COLUMNAS = 32;
    private static final int MAX_REPETICIONES_FILA = 200;

    /** Una fila con contenido. {@code numero} es el de la hoja, empezando en 1. */
    public record Fila(int numero, List<String> celdas) {
        public String celda(int columna) {
            return columna < celdas.size() ? Textos.limpio(celdas.get(columna)) : "";
        }
    }

    /** Una hoja, solo con las filas que tienen algo escrito. */
    public record Hoja(String nombre, List<Fila> filas) {
    }

    /** Las hojas del libro, por nombre. */
    public record Libro(Map<String, Hoja> hojas) {
        public Optional<Hoja> hoja(String nombre) {
            return hojas.values().stream()
                    .filter(hoja -> hoja.nombre().trim().equalsIgnoreCase(nombre))
                    .findFirst();
        }
    }

    private LectorHojas() {
    }

    /** «Hoja1», «Hoja2» y «Hoja3», para decir qué hojas tiene un archivo. */
    public static String nombres(Libro libro) {
        if (libro.hojas().isEmpty()) {
            return "ninguna hoja";
        }
        List<String> nombres = libro.hojas().keySet().stream().map(nombre -> "«" + nombre + "»").toList();
        String lista = nombres.size() == 1 ? nombres.get(0)
                : String.join(", ", nombres.subList(0, nombres.size() - 1)) + " y " + nombres.get(nombres.size() - 1);
        return (nombres.size() == 1 ? "la hoja " : "las hojas ") + lista;
    }

    public static boolean esCsv(File archivo) {
        return extension(archivo).equals("csv");
    }

    public static Libro leer(File archivo) throws IOException {
        if (archivo == null || !archivo.isFile()) {
            throw new IOException("No se encuentra el archivo.");
        }
        return extension(archivo).equals("ods") ? leerOds(archivo) : leerExcel(archivo);
    }

    // ---- Excel ---------------------------------------------------------------

    private static Libro leerExcel(File archivo) throws IOException {
        try (InputStream entrada = Files.newInputStream(archivo.toPath());
             Workbook libro = WorkbookFactory.create(entrada)) {
            FormulaEvaluator evaluador = libro.getCreationHelper().createFormulaEvaluator();
            DataFormatter formato = new DataFormatter(Locale.forLanguageTag("es-ES"));
            Map<String, Hoja> hojas = new LinkedHashMap<>();
            for (Sheet hoja : libro) {
                List<Fila> filas = new ArrayList<>();
                for (Row fila : hoja) {
                    List<String> celdas = new ArrayList<>();
                    int ultima = Math.min(Math.max(fila.getLastCellNum(), 0), MAX_COLUMNAS);
                    for (int columna = 0; columna < ultima; columna++) {
                        celdas.add(texto(fila.getCell(columna), evaluador, formato));
                    }
                    agregarSiTieneDatos(filas, fila.getRowNum() + 1, celdas);
                }
                hojas.put(hoja.getSheetName(), new Hoja(hoja.getSheetName(), filas));
            }
            return new Libro(hojas);
        } catch (IOException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new IOException("El archivo no parece un Excel válido.", e);
        }
    }

    private static String texto(Cell celda, FormulaEvaluator evaluador, DataFormatter formato) {
        if (celda == null) {
            return "";
        }
        CellType tipo = celda.getCellType();
        if (tipo == CellType.FORMULA) {
            try {
                CellValue valor = evaluador.evaluate(celda);
                return switch (valor.getCellType()) {
                    case NUMERIC -> DateUtil.isCellDateFormatted(celda)
                            ? DateUtil.getLocalDateTime(valor.getNumberValue()).toLocalDate().toString()
                            : numero(valor.getNumberValue());
                    case STRING -> valor.getStringValue();
                    case BOOLEAN -> String.valueOf(valor.getBooleanValue());
                    default -> "";
                };
            } catch (RuntimeException e) {
                // Si la fórmula no se puede evaluar se usa el resultado que guardó Excel.
                tipo = celda.getCachedFormulaResultType();
            }
        }
        return switch (tipo) {
            case NUMERIC -> DateUtil.isCellDateFormatted(celda)
                    ? celda.getLocalDateTimeCellValue().toLocalDate().toString()
                    : numero(celda.getNumericCellValue());
            case STRING -> celda.getStringCellValue();
            case BOOLEAN -> String.valueOf(celda.getBooleanCellValue());
            default -> formato.formatCellValue(celda);
        };
    }

    private static String numero(double valor) {
        return BigDecimal.valueOf(valor).stripTrailingZeros().toPlainString();
    }

    // ---- ODS -----------------------------------------------------------------

    private static Libro leerOds(File archivo) throws IOException {
        try (ZipFile zip = new ZipFile(archivo)) {
            ZipEntry contenido = zip.getEntry("content.xml");
            if (contenido == null) {
                throw new IOException("El archivo .ods no tiene content.xml.");
            }
            try (InputStream entrada = zip.getInputStream(contenido)) {
                Document documento = constructorSeguro().newDocumentBuilder().parse(entrada);
                NodeList tablas = documento.getElementsByTagNameNS(TABLE_NS, "table");
                Map<String, Hoja> hojas = new LinkedHashMap<>();
                for (int i = 0; i < tablas.getLength(); i++) {
                    Element tabla = (Element) tablas.item(i);
                    String nombre = tabla.getAttributeNS(TABLE_NS, "name");
                    hojas.put(nombre, new Hoja(nombre, filasOds(tabla)));
                }
                return new Libro(hojas);
            }
        } catch (ParserConfigurationException | SAXException e) {
            throw new IOException("No se pudo leer el contenido del .ods.", e);
        } catch (java.util.zip.ZipException e) {
            throw new IOException("El archivo no parece un .ods válido.", e);
        }
    }

    /** Un .ods es un XML de fuera: no se resuelven DTD ni entidades externas. */
    private static DocumentBuilderFactory constructorSeguro() throws ParserConfigurationException {
        DocumentBuilderFactory factoria = DocumentBuilderFactory.newInstance();
        factoria.setNamespaceAware(true);
        factoria.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factoria.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factoria.setXIncludeAware(false);
        factoria.setExpandEntityReferences(false);
        return factoria;
    }

    private static List<Fila> filasOds(Element tabla) {
        List<Fila> filas = new ArrayList<>();
        int numero = 1;
        for (Element fila : filasDe(tabla)) {
            int repeticiones = repeticiones(fila, "number-rows-repeated");
            List<String> celdas = celdasOds(fila);
            boolean conDatos = celdas.stream().anyMatch(celda -> !celda.isBlank());
            if (conDatos) {
                for (int i = 0; i < Math.min(repeticiones, MAX_REPETICIONES_FILA); i++) {
                    filas.add(new Fila(numero + i, celdas));
                }
            }
            numero += repeticiones;
        }
        return filas;
    }

    /** Las filas pueden ir sueltas o dentro de grupos de cabecera o de filas. */
    private static List<Element> filasDe(Element padre) {
        List<Element> filas = new ArrayList<>();
        NodeList hijos = padre.getChildNodes();
        for (int i = 0; i < hijos.getLength(); i++) {
            Node nodo = hijos.item(i);
            if (!(nodo instanceof Element elemento) || !TABLE_NS.equals(elemento.getNamespaceURI())) {
                continue;
            }
            switch (elemento.getLocalName()) {
                case "table-row" -> filas.add(elemento);
                case "table-header-rows", "table-rows", "table-row-group" -> filas.addAll(filasDe(elemento));
                default -> {
                }
            }
        }
        return filas;
    }

    private static List<String> celdasOds(Element fila) {
        List<String> celdas = new ArrayList<>();
        NodeList hijos = fila.getChildNodes();
        for (int i = 0; i < hijos.getLength() && celdas.size() < MAX_COLUMNAS; i++) {
            Node nodo = hijos.item(i);
            if (!(nodo instanceof Element celda) || !TABLE_NS.equals(celda.getNamespaceURI())
                    || !(celda.getLocalName().equals("table-cell") || celda.getLocalName().equals("covered-table-cell"))) {
                continue;
            }
            String valor = valorOds(celda);
            int repeticiones = repeticiones(celda, "number-columns-repeated");
            for (int j = 0; j < repeticiones && celdas.size() < MAX_COLUMNAS; j++) {
                celdas.add(valor);
            }
        }
        return celdas;
    }

    private static String valorOds(Element celda) {
        String fecha = celda.getAttributeNS(OFFICE_NS, "date-value");
        if (!fecha.isBlank()) {
            return fecha.length() >= 10 ? fecha.substring(0, 10) : fecha;
        }
        String valor = celda.getAttributeNS(OFFICE_NS, "value");
        if (!valor.isBlank()) {
            return valor.trim();
        }
        NodeList parrafos = celda.getElementsByTagNameNS(TEXT_NS, "p");
        List<String> partes = new ArrayList<>();
        for (int i = 0; i < parrafos.getLength(); i++) {
            String texto = parrafos.item(i).getTextContent().trim();
            if (!texto.isEmpty()) {
                partes.add(texto);
            }
        }
        return String.join(" ", partes);
    }

    private static int repeticiones(Element elemento, String atributo) {
        try {
            return Math.max(1, Integer.parseInt(elemento.getAttributeNS(TABLE_NS, atributo)));
        } catch (NumberFormatException e) {
            return 1;
        }
    }

    // ---- común ---------------------------------------------------------------

    private static void agregarSiTieneDatos(List<Fila> filas, int numero, List<String> celdas) {
        if (celdas.stream().anyMatch(celda -> !celda.isBlank())) {
            filas.add(new Fila(numero, celdas));
        }
    }

    private static String extension(File archivo) {
        String nombre = archivo == null ? "" : archivo.getName().toLowerCase(Locale.ROOT);
        int punto = nombre.lastIndexOf('.');
        return punto < 0 ? "" : nombre.substring(punto + 1);
    }
}
