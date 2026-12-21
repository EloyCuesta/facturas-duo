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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Una tabla de solo lectura sobre una lista de objetos. Los importes y las
 * fechas se guardan como tales (para ordenar bien) y se pintan a la española.
 * Puede llevar casillas para marcar varias filas ({@link #casillas}).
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
    /** Lo que distingue a una fila de otra al marcarla, o null si la tabla no tiene casillas. */
    private Function<T, Object> clave;
    private TableColumn casillas;
    private boolean marcando;
    private final Map<Object, T> marcadas = new LinkedHashMap<>();
    private Runnable alMarcar = () -> { };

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
     * Una columna de casillas a la izquierda para marcar varias filas con un clic o con la barra
     * espaciadora. No se ve hasta {@link #marcando(boolean)}.
     *
     * @param clave lo que distingue a una fila de otra (su id): así sigue marcada aunque la tabla
     *              se recargue o un filtro la esconda
     */
    ModeloTabla<T> casillas(String nombre, Function<T, Object> clave) {
        this.clave = clave;
        columnas.add(0, new Columna<>(nombre, Boolean.class, this::marcada, 70, 70, false));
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

    /** Las que se ven, en el orden en que llegaron. */
    List<T> filas() {
        return filas;
    }

    T fila(int indiceModelo) {
        return filas.get(indiceModelo);
    }

    // ---- casillas ------------------------------------------------------------

    /** Enseña las casillas, todas sin marcar, o las esconde y olvida lo marcado. */
    void marcando(boolean siNo) {
        marcando = siNo;
        marcadas.clear();
        mostrar(tabla, casillas, siNo);
        tabla.repaint();
        alMarcar.run();
    }

    boolean marcando() {
        return marcando;
    }

    /** Se llama cada vez que cambia lo marcado. */
    void alMarcar(Runnable accion) {
        alMarcar = accion;
    }

    boolean marcada(T fila) {
        return marcadas.containsKey(clave.apply(fila));
    }

    /** Las marcadas, en el orden en que se marcaron, se vean o no con el filtro de ahora. */
    List<T> marcadas() {
        return List.copyOf(marcadas.values());
    }

    /** Si están marcadas todas las que se ven. */
    boolean todasMarcadas() {
        return !filas.isEmpty() && filas.stream().allMatch(this::marcada);
    }

    /** Marca o desmarca estas filas; las demás se quedan como estaban. */
    void marcar(List<T> cuales, boolean siNo) {
        for (T fila : cuales) {
            if (siNo) {
                marcadas.put(clave.apply(fila), fila);
            } else {
                marcadas.remove(clave.apply(fila));
            }
        }
        if (!filas.isEmpty()) {
            fireTableRowsUpdated(0, filas.size() - 1);
        }
        alMarcar.run();
    }

    /** Marca o desmarca las que se ven: las que esconde un filtro no se tocan. */
    void marcarTodas(boolean siNo) {
        marcar(filas, siNo);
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
        if (clave != null) {
            ordenador.setSortable(0, false);
            casillas = tabla.getColumnModel().getColumn(0);
            mostrar(tabla, casillas, false);
            Tema.alPulsarFila(tabla, vista -> {
                if (marcando) {
                    T fila = fila(tabla.convertRowIndexToModel(vista));
                    marcar(List.of(fila), !marcada(fila));
                }
            });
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
                for (TableColumn columna : prescindibles) {
                    mostrar(tabla, columna, !ocultar);
                }
            }
        });
    }

    /** Esconde una columna o la vuelve a poner en su sitio. */
    private static void mostrar(JTable tabla, TableColumn columna, boolean siNo) {
        TableColumnModel modeloColumnas = tabla.getColumnModel();
        boolean visible = posicion(modeloColumnas, columna) >= 0;
        if (!siNo && visible) {
            modeloColumnas.removeColumn(columna);
        } else if (siNo && !visible) {
            modeloColumnas.addColumn(columna);
            int destino = 0;
            while (destino < modeloColumnas.getColumnCount() - 1
                    && modeloColumnas.getColumn(destino).getModelIndex() < columna.getModelIndex()) {
                destino++;
            }
            modeloColumnas.moveColumn(modeloColumnas.getColumnCount() - 1, destino);
        }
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
