package com.facturas.vista;

import com.facturas.datos.BaseDatos;
import com.facturas.servicio.Ajustes;

import javax.swing.JOptionPane;
import java.sql.SQLException;

/** Lo que pasa antes de abrir la ventana. */
public final class Arranque {
    private static final int REINTENTAR = 0;
    private static final int CAMBIAR_CONEXION = 1;

    private Arranque() {
    }

    public static void prepararAspecto() {
        Tema.aplicar();
    }

    /**
     * Comprueba que MySQL responde y prepara las tablas. Si no responde, lo dice
     * una vez (y no un error por cada pantalla) y deja reintentar o cambiar la
     * conexión, que se guarda para las siguientes veces.
     *
     * @return false si la persona prefiere salir
     */
    public static boolean conectar(BaseDatos db, Ajustes ajustes) {
        while (true) {
            try {
                db.prepararEsquema();
                return true;
            } catch (SQLException e) {
                String mensaje = "No se puede conectar con la base de datos MySQL.\n\n"
                        + db.configuracion().descripcion() + "\n"
                        + e.getMessage() + "\n\n"
                        + "Comprueba que MySQL está en marcha. Si el servidor, el usuario o la contraseña\n"
                        + "no son esos, pulsa «Cambiar conexión…».";
                Object[] opciones = {"Reintentar", "Cambiar conexión…", "Salir"};
                int respuesta = JOptionPane.showOptionDialog(null, mensaje, "Facturas Dúo",
                        JOptionPane.DEFAULT_OPTION, JOptionPane.ERROR_MESSAGE, null, opciones, opciones[0]);
                if (respuesta == CAMBIAR_CONEXION) {
                    // Si se guarda, el diálogo ya ha comprobado que conecta: el bucle lo confirma.
                    DialogoConexion.cambiar(null, db, ajustes);
                } else if (respuesta != REINTENTAR) {
                    return false;
                }
            }
        }
    }
}
