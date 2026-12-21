package com.facturas.vista;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.JComponent;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Las casillas para marcar varias filas a la vez («Eliminar varias…» en el historial). */
class ModeloTablaTest {
    private record Factura(int id, String numero) {
    }

    private static final Factura UNO = new Factura(1, "9");
    private static final Factura DOS = new Factura(2, "10");
    private static final Factura TRES = new Factura(3, "11");

    private final ModeloTabla<Factura> modelo = new ModeloTabla<Factura>()
            .casillas("Eliminar", Factura::id)
            .columna("Nº", String.class, Factura::numero, 50);
    private final JTable tabla = modelo.crearTabla();

    @BeforeEach
    void llenar() {
        tabla.setSize(200, 200);
        modelo.filas(List.of(UNO, DOS, TRES));
    }

    @Test
    void lasCasillasSoloSeVenAlMarcarYVanLasPrimeras() {
        assertEquals(List.of("Nº"), columnas());
        clic(0, 1);
        assertEquals(List.of(), modelo.marcadas(), "sin casillas, un clic solo elige la fila");

        modelo.marcando(true);
        assertEquals(List.of("Eliminar", "Nº"), columnas());

        modelo.marcando(false);
        assertEquals(List.of("Nº"), columnas());
    }

    @Test
    void unClicEnLaFilaLaMarcaYOtroLaDesmarca() {
        AtomicInteger cambios = new AtomicInteger();
        modelo.marcando(true);
        modelo.alMarcar(cambios::incrementAndGet);

        clic(1, 1);
        assertEquals(List.of(DOS), modelo.marcadas());
        assertEquals(true, tabla.getValueAt(1, 0));
        assertEquals(1, tabla.getSelectedRow(), "marcar no pierde la fila elegida");

        clic(1, 1);
        assertEquals(List.of(), modelo.marcadas());
        assertEquals(2, cambios.get());
    }

    @Test
    void unDobleClicTambienLaDejaMarcada() {
        modelo.marcando(true);
        clic(2, 1);
        clic(2, 2);
        assertEquals(List.of(TRES), modelo.marcadas());
    }

    @Test
    void laBarraEspaciadoraMarcaLaFilaElegida() {
        modelo.marcando(true);
        espacio();
        assertEquals(List.of(), modelo.marcadas(), "sin fila elegida no hace nada");
        tabla.setRowSelectionInterval(0, 0);
        espacio();
        assertEquals(List.of(UNO), modelo.marcadas());
    }

    @Test
    void conLaTablaOrdenadaSeMarcaLaFilaQueSeVe() {
        modelo.marcando(true);
        tabla.getRowSorter().toggleSortOrder(1);
        tabla.getRowSorter().toggleSortOrder(1); // de mayor a menor: 11, 10, 9
        clic(0, 1);
        assertEquals(List.of(TRES), modelo.marcadas());
    }

    @Test
    void loQueEscondeUnFiltroSigueMarcadoYMarcarTodasNoLoToca() {
        modelo.marcando(true);
        clic(0, 1);
        modelo.filas(List.of(new Factura(2, "10"), new Factura(3, "11")));
        assertEquals(List.of(UNO), modelo.marcadas());
        assertFalse(modelo.todasMarcadas());

        modelo.marcarTodas(true);
        assertTrue(modelo.todasMarcadas());
        assertEquals(List.of(1, 2, 3), modelo.marcadas().stream().map(Factura::id).toList());

        modelo.marcarTodas(false);
        assertEquals(List.of(UNO), modelo.marcadas(), "desmarcar todas solo quita las que se ven");
    }

    @Test
    void alSalirSeOlvidaLoMarcado() {
        modelo.marcando(true);
        modelo.marcarTodas(true);
        modelo.marcando(false);
        modelo.marcando(true);
        assertEquals(List.of(), modelo.marcadas());
    }

    private List<String> columnas() {
        return IntStream.range(0, tabla.getColumnCount()).mapToObj(tabla::getColumnName).toList();
    }

    /** Llama solo al oyente de la app: el de Swing necesita una pantalla, y en la CI no la hay. */
    private void clic(int fila, int veces) {
        Rectangle celda = tabla.getCellRect(fila, 0, false);
        MouseEvent evento = new MouseEvent(tabla, MouseEvent.MOUSE_PRESSED, 0, InputEvent.BUTTON1_DOWN_MASK,
                celda.x + 5, celda.y + 5, veces, false, MouseEvent.BUTTON1);
        tabla.setRowSelectionInterval(fila, fila);
        for (MouseListener oyente : tabla.getMouseListeners()) {
            if (oyente.getClass().getName().startsWith("com.facturas.")) {
                oyente.mousePressed(evento);
            }
        }
    }

    private void espacio() {
        Object accion = tabla.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
                .get(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0));
        tabla.getActionMap().get(accion).actionPerformed(new ActionEvent(tabla, 0, ""));
    }
}
