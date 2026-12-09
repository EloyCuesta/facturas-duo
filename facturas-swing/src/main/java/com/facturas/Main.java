package com.facturas;

import com.facturas.datos.BaseDatos;
import com.facturas.datos.Carpetas;
import com.facturas.servicio.Ajustes;
import com.facturas.servicio.CopiasSeguridad;
import com.facturas.vista.Arranque;
import com.facturas.vista.VentanaPrincipal;

import javax.swing.SwingUtilities;

public class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            Arranque.prepararAspecto();
            Ajustes ajustes = new Ajustes();
            ajustes.borrarConexionAntigua();
            BaseDatos db = new BaseDatos(Carpetas.datos());
            CopiasSeguridad copias = new CopiasSeguridad(db, Carpetas.copias());
            if (!Arranque.abrir(db, copias)) {
                System.exit(0);
                return;
            }
            new VentanaPrincipal(db, ajustes, copias).setVisible(true);
        });
    }
}
