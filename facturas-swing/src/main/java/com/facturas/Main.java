package com.facturas;

import com.facturas.datos.BaseDatos;
import com.facturas.vista.Arranque;
import com.facturas.vista.VentanaPrincipal;

import javax.swing.SwingUtilities;

public class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            Arranque.prepararAspecto();
            BaseDatos db = BaseDatos.desdeEntorno();
            if (!Arranque.conectar(db)) {
                System.exit(0);
                return;
            }
            new VentanaPrincipal(db).setVisible(true);
        });
    }
}
