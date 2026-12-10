package com.facturas.vista;

import org.junit.jupiter.api.Test;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.table.DefaultTableModel;
import java.awt.AWTKeyStroke;
import java.awt.Color;
import java.awt.Insets;
import java.awt.KeyboardFocusManager;
import java.awt.event.ActionEvent;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.KeyEvent;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Lo que el teclado y la vista necesitan de {@link Tema}: foco visible, Tab, Intro y contraste. */
class TemaTest {
    @Test
    void elFocoSeVeEnLosBotonesYNoLosMueve() {
        for (JButton boton : List.of(Tema.primario("Generar"), Tema.secundario("Vista previa"),
                Tema.peligro("Eliminar"), Tema.navegacion("Clientes"))) {
            Insets sinFoco = boton.getInsets();
            Object bordeSinFoco = boton.getBorder();
            enfocar(boton, true);
            assertNotSame(bordeSinFoco, boton.getBorder(), boton.getText());
            assertEquals(sinFoco, boton.getInsets(), boton.getText());
            enfocar(boton, false);
            assertEquals(bordeSinFoco, boton.getBorder(), boton.getText());
        }
    }

    @Test
    void elFocoSeVeEnLosCamposYNoLosMueve() {
        JTextField campo = Tema.campo(10);
        Insets sinFoco = campo.getInsets();
        Object bordeSinFoco = campo.getBorder();
        enfocar(campo, true);
        assertNotSame(bordeSinFoco, campo.getBorder());
        assertEquals(sinFoco, campo.getInsets());
    }

    @Test
    void tabSaleDeLasTablasEIntroAbreLaFila() {
        JTable tabla = new JTable(new DefaultTableModel(new Object[][]{{"1"}, {"2"}}, new Object[]{"Nº"}));
        Tema.tabla(tabla);
        assertTrue(tabla.getFocusTraversalKeys(KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS)
                .contains(AWTKeyStroke.getAWTKeyStroke(KeyEvent.VK_TAB, 0)));

        AtomicInteger abiertas = new AtomicInteger();
        Tema.alAbrirFila(tabla, abiertas::incrementAndGet);
        Object accion = tabla.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
                .get(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0));
        tabla.getActionMap().get(accion).actionPerformed(new ActionEvent(tabla, 0, ""));
        assertEquals(0, abiertas.get(), "sin fila elegida no hace nada");
        tabla.setRowSelectionInterval(1, 1);
        tabla.getActionMap().get(accion).actionPerformed(new ActionEvent(tabla, 0, ""));
        assertEquals(1, abiertas.get());
    }

    @Test
    void laEtiquetaVaUnidaASuCampo() {
        JTextField fecha = Tema.campo(10);
        var rotulo = Tema.rotulo("Fecha de las facturas", fecha, KeyEvent.VK_F);
        assertEquals(fecha, rotulo.getLabelFor());
        assertEquals(KeyEvent.VK_F, rotulo.getDisplayedMnemonic());
    }

    @Test
    void laVentanaLlevaElIconoDeLaApp() {
        assertEquals(7, Tema.iconos().size());
        assertNotNull(Tema.marca().getIcon());
    }

    @Test
    void losColoresTienenContrasteSuficiente() {
        // Texto: 4,5:1 (WCAG AA). Bordes de los campos y anillo de foco: 3:1.
        assertContraste(4.5, Tema.TEXTO_SUAVE, Tema.FONDO);
        assertContraste(4.5, Tema.TEXTO_SUAVE, Tema.MENU);
        assertContraste(4.5, Color.WHITE, Tema.PRIMARIO);
        assertContraste(4.5, Color.WHITE, Tema.PRIMARIO_ELEGIDO);
        assertContraste(4.5, Color.WHITE, Tema.PELIGRO);
        assertContraste(4.5, Tema.TEXTO_AVISO, Tema.FONDO_AVISO);
        assertContraste(4.5, Tema.TEXTO_ERROR, Tema.FONDO_ERROR);
        assertContraste(4.5, Tema.TEXTO_BIEN, Tema.FONDO_BIEN);
        assertContraste(3, Tema.BORDE_CAMPO, Tema.PANEL);
        assertContraste(3, Tema.FOCO, Tema.FONDO);
        assertContraste(3, Tema.FOCO, Tema.MENU);
    }

    private static void enfocar(JComponent componente, boolean conFoco) {
        FocusEvent evento = new FocusEvent(componente, conFoco ? FocusEvent.FOCUS_GAINED : FocusEvent.FOCUS_LOST);
        for (FocusListener oyente : componente.getFocusListeners()) {
            if (conFoco) {
                oyente.focusGained(evento);
            } else {
                oyente.focusLost(evento);
            }
        }
    }

    private static void assertContraste(double minimo, Color uno, Color otro) {
        double contraste = (Math.max(luminancia(uno), luminancia(otro)) + 0.05)
                / (Math.min(luminancia(uno), luminancia(otro)) + 0.05);
        assertTrue(contraste >= minimo, uno + " sobre " + otro + ": " + String.format("%.2f", contraste));
    }

    private static double luminancia(Color color) {
        return 0.2126 * canal(color.getRed()) + 0.7152 * canal(color.getGreen()) + 0.0722 * canal(color.getBlue());
    }

    private static double canal(int valor) {
        double v = valor / 255.0;
        return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    }
}
