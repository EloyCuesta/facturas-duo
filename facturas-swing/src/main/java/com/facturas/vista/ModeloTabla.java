package com.facturas.vista;

import com.facturas.dominio.Reglas;

import javax.swing.JTable;
import javax.swing.ToolTipManager;
import javax.swing.SwingConstants;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;
import javax.swing.table.TableColumnModel;
import javax.swing.table.TableRowSorter;
import java.awt.Color;
import java.awt.Component;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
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

    /**
     * @param minimo       lo menos que se estrecha al achicar la ventana (0 = lo que haga falta por su tipo)
     * @param prescindible se oculta si la tabla no tiene sitio para las demás columnas
     */
    record Columna<T>(String nombre, Class<?> tipo, Function<T, Object> valor, int ancho, int minimo,
                      boolean prescindible) {
        Columna<T> comoPrescindible() {
            return new Columna<>(nombre, tipo, valor, ancho, minimo, true);
        }
    }

    private final List<Columna<T>> columnas = new ArrayList<>();
    private List<T> filas = List.of();
    private String vacia;
    private Function<T, String> ayuda;
    private JTable tabla;

    ModeloTabla<T> columna(String nombre, Class<?> tipo, Function<T, Object> valor, int ancho) {
        return columna(nombre, tipo, valor, ancho, 0);
    }

    ModeloTabla<T> columna(String nombre, Class<?> tipo, Function<T, Object> valor, int ancho, int minimo) {
        columnas.add(new Columna<>(nombre, tipo, valor, ancho, minimo, false));
        return this;
    }

    /**
     * La última columna añadida se oculta cuando la ventana es tan estrecha que no
     * caben las demás a su ancho: mejor no verla que verla como «C…».
     */
    ModeloTabla<T> prescindible() {
        columnas.set(columnas.size() - 1, columnas.get(columnas.size() - 1).comoPrescindible());
        return this;
    }

    /** Una explicación de la fila entera al pasar el ratón (o null), además del texto recortado de cada celda. */
    ModeloTabla<T> ayuda(Function<T, String> ayuda) {
        this.ayuda = ayuda;
        return this;
    }

    /**
     * Lo que se lee en medio de la tabla cuando no tiene filas («Aún no hay clientes…»),
     * para que no quede un hueco blanco sin explicación.
     */
    void vacia(String texto) {
        vacia = texto;
        if (tabla != null) {
            tabla.getAccessibleContext().setAccessibleDescription(filas.isEmpty() ? texto : null);
            tabla.repaint();
        }
    }

    void filas(List<T> nuevas) {
        filas = List.copyOf(nuevas);
        fireTableDataChanged();
        if (tabla != null) {
            tabla.getAccessibleContext().setAccessibleDescription(filas.isEmpty() ? vacia : null);
        }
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

            /**
             * Si un texto no cabe en su columna, se lee entero al pasar el ratón; si no, la
             * explicación de la fila, si la tabla la tiene.
             */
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
                if (recortado && valor instanceof String texto && !texto.isBlank()) {
                    return texto;
                }
                String explicacion = ayuda == null ? null : ayuda.apply(ModeloTabla.this.fila(convertRowIndexToModel(fila)));
                return explicacion == null || explicacion.isBlank() ? null : explicacion;
            }

            @Override
            protected void paintComponent(Graphics grafico) {
                super.paintComponent(grafico);
                if (getRowCount() == 0 && vacia != null && !vacia.isBlank()) {
                    pintarVacia(this, grafico, vacia);
                }
            }
        };
        this.tabla = tabla;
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
            // Fechas e importes no se recortan nunca («30/11/2…»): en la ventana estrecha
            // ceden sitio las columnas de texto, que se leen enteras al pasar el ratón.
            int minimo = columnas.get(i).minimo() > 0 ? columnas.get(i).minimo() : minimoPorTipo(columnas.get(i).tipo());
            if (minimo > 0) {
                tabla.getColumnModel().getColumn(i).setMinWidth(minimo);
            }
        }
        tabla.setRowSorter(ordenador);
        if (columnas.stream().anyMatch(Columna::prescindible)) {
            ocultarSiNoCaben(tabla);
        }
        return tabla;
    }

    private void ocultarSiNoCaben(JTable tabla) {
        List<TableColumn> prescindibles = new ArrayList<>();
        int necesario = 0;
        for (int i = 0; i < columnas.size(); i++) {
            if (columnas.get(i).prescindible()) {
                prescindibles.add(tabla.getColumnModel().getColumn(i));
            } else {
                necesario += Math.max(columnas.get(i).ancho(), tabla.getColumnModel().getColumn(i).getMinWidth());
            }
        }
        int ancho = necesario;
        tabla.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent evento) {
                boolean ocultar = tabla.getWidth() < ancho;
                TableColumnModel modeloColumnas = tabla.getColumnModel();
                for (TableColumn columna : prescindibles) {
                    boolean visible = posicion(modeloColumnas, columna) >= 0;
                    if (ocultar && visible) {
                        modeloColumnas.removeColumn(columna);
                    } else if (!ocultar && !visible) {
                        modeloColumnas.addColumn(columna);
                        int destino = 0;
                        while (destino < modeloColumnas.getColumnCount() - 1
                                && modeloColumnas.getColumn(destino).getModelIndex() < columna.getModelIndex()) {
                            destino++;
                        }
                        modeloColumnas.moveColumn(modeloColumnas.getColumnCount() - 1, destino);
                    }
                }
            }
        });
    }

    private static int posicion(TableColumnModel modeloColumnas, TableColumn columna) {
        for (int i = 0; i < modeloColumnas.getColumnCount(); i++) {
            if (modeloColumnas.getColumn(i) == columna) {
                return i;
            }
        }
        return -1;
    }

    private static int minimoPorTipo(Class<?> tipo) {
        if (tipo == LocalDate.class) {
            return 86;
        }
        if (tipo == BigDecimal.class) {
            return 66; // «1.250,00 €»
        }
        return tipo == Integer.class ? 44 : 0;
    }

    /** El texto de la tabla vacía, centrado en lo que se ve de ella. */
    private static void pintarVacia(JTable tabla, Graphics grafico, String texto) {
        Graphics2D g = (Graphics2D) grafico.create();
        try {
            if (Toolkit.getDefaultToolkit().getDesktopProperty("awt.font.desktophints") instanceof Map<?, ?> suavizado) {
                g.addRenderingHints(suavizado);
            }
            g.setFont(Tema.LETRA);
            g.setColor(Tema.TEXTO_SUAVE);
            FontMetrics medidas = g.getFontMetrics();
            Rectangle visible = tabla.getVisibleRect();
            int x = visible.x + Math.max(12, (visible.width - medidas.stringWidth(texto)) / 2);
            int y = visible.y + Math.max(medidas.getAscent() + 12, visible.height / 2 - medidas.getHeight() / 2
                    + medidas.getAscent());
            g.drawString(texto, x, y);
        } finally {
            g.dispose();
        }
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
