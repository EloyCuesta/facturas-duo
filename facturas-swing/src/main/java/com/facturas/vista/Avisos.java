package com.facturas.vista;

import com.facturas.datos.DatoRepetido;

import javax.swing.JOptionPane;
import java.awt.Component;
import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;

/** Mensajes y acciones del sistema, con textos que entiende quien usa la app. */
final class Avisos {
    private Avisos() {
    }

    static void info(Component padre, String mensaje) {
        JOptionPane.showMessageDialog(padre, mensaje, "Facturas Dúo", JOptionPane.INFORMATION_MESSAGE);
    }

    static void atencion(Component padre, String mensaje) {
        JOptionPane.showMessageDialog(padre, mensaje, "Revisa esto", JOptionPane.WARNING_MESSAGE);
    }

    static void error(Component padre, String queSeIntentaba, Throwable e) {
        JOptionPane.showMessageDialog(padre, queSeIntentaba + "\n\n" + explicar(e), "Algo ha fallado",
                JOptionPane.ERROR_MESSAGE);
        if (!(e instanceof DatoRepetido) && !(e instanceof IllegalArgumentException)
                && !(e instanceof IllegalStateException)) {
            e.printStackTrace();
        }
    }

    /** Pregunta antes de hacer algo que no se deshace: lo que se elige con Intro es «Cancelar». */
    static boolean confirmar(Component padre, String pregunta, String accion) {
        return preguntar(padre, pregunta, accion, false);
    }

    /** Pregunta antes de seguir: lo que se elige con Intro es seguir. */
    static boolean confirmarSeguir(Component padre, String pregunta, String accion) {
        return preguntar(padre, pregunta, accion, true);
    }

    private static boolean preguntar(Component padre, String pregunta, String accion, boolean seguirPorDefecto) {
        Object[] opciones = {accion, "Cancelar"};
        int respuesta = JOptionPane.showOptionDialog(padre, pregunta, "Confirmar", JOptionPane.DEFAULT_OPTION,
                JOptionPane.QUESTION_MESSAGE, null, opciones, opciones[seguirPorDefecto ? 0 : 1]);
        return respuesta == 0;
    }

    static String explicar(Throwable e) {
        if (e instanceof DatoRepetido) {
            return e.getMessage();
        }
        if (e instanceof SQLException) {
            return "La base de datos ha respondido: " + e.getMessage()
                    + "\n¿Está MySQL en marcha? Puedes comprobarlo en Ajustes.";
        }
        String mensaje = e.getMessage();
        return mensaje == null || mensaje.isBlank() ? e.getClass().getSimpleName() : mensaje;
    }

    /** Abre un archivo o una carpeta con el programa del sistema. */
    static void abrir(Component padre, Path ruta) {
        if (ruta == null || !Files.exists(ruta)) {
            atencion(padre, "No se encuentra:\n" + ruta);
            return;
        }
        if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
            info(padre, "Este equipo no permite abrirlo desde la aplicación. Está en:\n" + ruta);
            return;
        }
        try {
            File archivo = ruta.toFile();
            Desktop.getDesktop().open(archivo);
        } catch (IOException | RuntimeException e) {
            error(padre, "No se pudo abrir " + ruta, e);
        }
    }
}
