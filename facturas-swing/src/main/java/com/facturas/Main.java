package com.facturas;

import com.facturas.datos.BaseDatos;
import com.facturas.servicio.Ajustes;
import com.facturas.vista.Arranque;
import com.facturas.vista.VentanaPrincipal;

import javax.swing.SwingUtilities;

public class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            Arranque.prepararAspecto();
            Ajustes ajustes = new Ajustes();
            BaseDatos db = new BaseDatos(BaseDatos.Configuracion.desdeEntorno(ajustes.conexion().orElse(null)));
            if (!Arranque.conectar(db, ajustes)) {
                System.exit(0);
                return;
            }
            new VentanaPrincipal(db, ajustes).setVisible(true);
        });
    }
}
