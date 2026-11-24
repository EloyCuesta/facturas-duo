package com.facturas.vista;

import com.facturas.dominio.Reglas;

import javax.swing.JTable;
import javax.swing.ToolTipManager;
import javax.swing.SwingConstants;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableRowSorter;
import java.awt.Color;
import java.awt.Component;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

/**
 * Una tabla de solo lectura sobre una lista de objetos. Los importes y las
 * fechas se guardan como tales (para ordenar bien) y se pintan a la española.
 */
final class ModeloTabla<T> extends AbstractTableModel {
    static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** Ordena "9" antes que "10"; lo que no es un número va al final. */
    static final Comparator<String> NUMERICO = Comparator
            .comparing((String texto) -> texto == null || !texto.matches("\\d{1,18}") ? Long.MAX_VALUE : Long.parseLong(texto))
            .thenComparing(Comparator.nullsLast(Comparator.<String>naturalOrder()));

    record Columna<T>(String nombre, Class<?> tipo, Function<T, Object> valor, int ancho) {
    }

    private final List<Columna<T>> columnas = new ArrayList<>();
    private List<T> filas = List.of();

    ModeloTabla<T> columna(String nombre, Function<T, Object> valor) {
        return columna(nombre, String.class, valor, 0);
    }

    ModeloTabla<T> columna(String nombre, Class<?> tipo, Function<T, Object> valor, int ancho) {
        columnas.add(new Columna<>(nombre, tipo, valor, ancho));
        return this;
    }

    void filas(List<T> nuevas) {
        filas = List.copyOf(nuevas);
        fireTableDataChanged();
    }

    List<T> filas() {
        return filas;
    }

    T fila(int indiceModelo) {
        return filas.get(indiceModelo);
    }

    @Override
    public int getRowCount() {
        return filas.size();
    }

    @Override
    public int getColumnCount() {
        return columnas.size();
    }

    @Override
    public String getColumnName(int columna) {
        return columnas.get(columna).nombre();
    }

    @Override
    public Class<?> getColumnClass(int columna) {
        return columnas.get(columna).tipo();
    }

    @Override
    public Object getValueAt(int fila, int columna) {
        return columnas.get(columna).valor().apply(filas.get(fila));
    }

    /** Crea la tabla con ordenación, formatos y anchos. */
    JTable crearTabla() {
        return crearTabla(null);
    }

    /** @param fondo el color de fondo de cada fila (null para el normal) */
    JTable crearTabla(Function<T, Color> fondo) {
        JTable tabla = new JTable(this) {
            @Override
            public Component prepareRenderer(TableCellRenderer renderizador, int fila, int columna) {
                Component celda = super.prepareRenderer(renderizador, fila, columna);
                if (!isRowSelected(fila)) {
                    Color color = fondo == null ? null : fondo.apply(ModeloTabla.this.fila(convertRowIndexToModel(fila)));
                    celda.setBackground(color == null ? getBackground() : color);
                }
                return celda;
            }

            /** Si un texto no cabe en su columna, se lee entero al pasar el ratón. */
            @Override
            public String getToolTipText(MouseEvent evento) {
                int fila = rowAtPoint(evento.getPoint());
                int columna = columnAtPoint(evento.getPoint());
                if (fila < 0 || columna < 0) {
                    return null;
                }
                Object valor = getValueAt(fila, columna);
                Component celda = prepareRenderer(getCellRenderer(fila, columna), fila, columna);
                boolean recortado = celda.getPreferredSize().width > getColumnModel().getColumn(columna).getWidth();
                return recortado && valor instanceof String texto && !texto.isBlank() ? texto : null;
            }
        };
        ToolTipManager.sharedInstance().registerComponent(tabla);
        Tema.tabla(tabla);
        tabla.setDefaultRenderer(BigDecimal.class, new Renderizador(SwingConstants.RIGHT) {
            @Override
            protected void setValue(Object valor) {
                setText(valor == null ? "" : Reglas.euros((BigDecimal) valor));
            }
        });
        tabla.setDefaultRenderer(LocalDate.class, new Renderizador(SwingConstants.LEFT) {
            @Override
            protected void setValue(Object valor) {
                setText(valor == null ? "" : ((LocalDate) valor).format(FECHA));
            }
        });
        TableRowSorter<ModeloTabla<T>> ordenador = new TableRowSorter<>(this);
        for (int i = 0; i < columnas.size(); i++) {
            if (columnas.get(i).nombre().startsWith("Nº")) {
                ordenador.setComparator(i, NUMERICO);
            }
            if (columnas.get(i).ancho() > 0) {
                tabla.getColumnModel().getColumn(i).setPreferredWidth(columnas.get(i).ancho());
            }
        }
        tabla.setRowSorter(ordenador);
        return tabla;
    }

    /** El objeto de la fila seleccionada, o null. */
    T seleccionada(JTable tabla) {
        int vista = tabla.getSelectedRow();
        return vista < 0 ? null : fila(tabla.convertRowIndexToModel(vista));
    }

    static class Renderizador extends DefaultTableCellRenderer {
        Renderizador(int alineacion) {
            setHorizontalAlignment(alineacion);
        }
    }
}
