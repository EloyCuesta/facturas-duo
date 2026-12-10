package com.facturas.vista;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

/** Un formulario de dos columnas: etiqueta a la izquierda, campo a la derecha. */
final class Formulario extends JPanel {
    private int fila;

    Formulario() {
        super(new GridBagLayout());
        setOpaque(false);
    }

    Formulario campo(String etiqueta, JComponent campo) {
        return campo(etiqueta, campo, null);
    }

    /** @param ayuda texto gris bajo el campo (o null); con «\n», en varias líneas para que no se corte */
    Formulario campo(String etiqueta, JComponent campo, String ayuda) {
        GridBagConstraints izquierda = new GridBagConstraints();
        izquierda.gridx = 0;
        izquierda.gridy = fila;
        izquierda.insets = new Insets(6, 4, ayuda == null ? 6 : 0, 12);
        izquierda.anchor = GridBagConstraints.LINE_END;
        JLabel nombre = new JLabel(etiqueta);
        nombre.setLabelFor(campo);
        add(nombre, izquierda);

        GridBagConstraints derecha = new GridBagConstraints();
        derecha.gridx = 1;
        derecha.gridy = fila;
        derecha.insets = new Insets(6, 0, ayuda == null ? 6 : 0, 4);
        derecha.fill = GridBagConstraints.HORIZONTAL;
        derecha.weightx = 1;
        add(campo, derecha);
        fila++;

        if (ayuda != null) {
            GridBagConstraints debajo = new GridBagConstraints();
            debajo.gridx = 1;
            debajo.gridy = fila++;
            debajo.insets = new Insets(2, 0, 8, 4);
            debajo.anchor = GridBagConstraints.LINE_START;
            add(Tema.ayuda(ayuda.contains("\n")
                    ? "<html>" + String.join("<br>", ayuda.lines().map(Tema::html).toList()) + "</html>"
                    : ayuda), debajo);
        }
        return this;
    }

    /** Una pieza que ocupa las dos columnas. */
    Formulario entero(JComponent pieza) {
        GridBagConstraints todo = new GridBagConstraints();
        todo.gridx = 0;
        todo.gridy = fila++;
        todo.gridwidth = 2;
        todo.insets = new Insets(10, 4, 6, 4);
        todo.fill = GridBagConstraints.HORIZONTAL;
        todo.weightx = 1;
        add(pieza, todo);
        return this;
    }
}
