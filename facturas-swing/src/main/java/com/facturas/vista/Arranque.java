package com.facturas.vista;

import com.facturas.datos.BaseDatos;

import javax.swing.JOptionPane;
import java.sql.SQLException;

/** Lo que pasa antes de abrir la ventana. */
public final class Arranque {
    private Arranque() {
    }

    public static void prepararAspecto() {
        Tema.aplicar();
    }

    /**
     * Comprueba que MySQL responde y prepara las tablas. Si no responde, lo dice
     * una vez (y no un error por cada pantalla) y deja reintentar.
     *
     * @return false si la persona prefiere salir
     */
    public static boolean conectar(BaseDatos db) {
        while (true) {
            try {
                db.prepararEsquema();
                return true;
            } catch (SQLException e) {
                String mensaje = "No se puede conectar con la base de datos MySQL.\n\n"
                        + db.configuracion().descripcion() + "\n"
                        + e.getMessage() + "\n\n"
                        + "Comprueba que MySQL está en marcha. El usuario y la contraseña se cambian con las\n"
                        + "variables FACTURAS_DB_URL, FACTURAS_DB_USER y FACTURAS_DB_PASSWORD.";
                Object[] opciones = {"Reintentar", "Salir"};
                int respuesta = JOptionPane.showOptionDialog(null, mensaje, "Facturas Dúo",
                        JOptionPane.DEFAULT_OPTION, JOptionPane.ERROR_MESSAGE, null, opciones, opciones[0]);
                if (respuesta != 0) {
                    return false;
                }
            }
        }
    }
}
