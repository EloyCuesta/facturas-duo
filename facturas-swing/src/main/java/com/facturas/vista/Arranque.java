package com.facturas.vista;

import com.facturas.datos.BaseDatos;
import com.facturas.datos.BaseEnUso;
import com.facturas.servicio.CopiasSeguridad;

import javax.swing.JOptionPane;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;

/** Lo que pasa antes de abrir la ventana. */
public final class Arranque {
    private static final int REINTENTAR = 0;
    private static final int RESTAURAR = 1;

    private Arranque() {
    }

    public static void prepararAspecto() {
        Tema.aplicar();
    }

    /**
     * Abre los datos (la primera vez, los crea vacíos). Si otra ventana de la app
     * ya los tiene abiertos, lo dice y no abre otra. Si el archivo no se puede
     * abrir, deja reintentar o restaurar una copia de seguridad.
     *
     * @return false si no hay que abrir la ventana
     */
    public static boolean abrir(BaseDatos db, CopiasSeguridad copias) {
        while (true) {
            try {
                db.prepararEsquema();
                return true;
            } catch (BaseEnUso e) {
                JOptionPane.showMessageDialog(null,
                        "Facturas Dúo ya está abierto.\nBusca su ventana en la barra de tareas.",
                        "Facturas Dúo", JOptionPane.INFORMATION_MESSAGE);
                return false;
            } catch (SQLException e) {
                String mensaje = "No se pueden abrir los datos de Facturas Dúo.\n\n"
                        + db.archivo() + "\n" + e.getMessage() + "\n\n"
                        + "Si tienes una copia de seguridad, puedes restaurarla: el archivo actual\n"
                        + "no se borra, se aparta con otro nombre en la misma carpeta.";
                Object[] opciones = {"Reintentar", "Restaurar una copia…", "Salir"};
                int respuesta = JOptionPane.showOptionDialog(null, mensaje, "Facturas Dúo",
                        JOptionPane.DEFAULT_OPTION, JOptionPane.ERROR_MESSAGE, null, opciones, opciones[0]);
                if (respuesta == RESTAURAR) {
                    restaurar(copias);
                } else if (respuesta != REINTENTAR) {
                    return false;
                }
            }
        }
    }

    private static void restaurar(CopiasSeguridad copias) {
        Path zip = SelectorCopia.elegir(null, copias.carpeta());
        if (zip == null) {
            return;
        }
        try {
            copias.restaurarApartandoLaActual(zip);
            Avisos.info(null, "Copia restaurada.");
        } catch (SQLException | IOException e) {
            Avisos.error(null, "No se pudo restaurar la copia.", e);
        }
    }
}
