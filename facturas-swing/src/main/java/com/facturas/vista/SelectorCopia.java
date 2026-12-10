package com.facturas.vista;

import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.Component;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;

/** Elegir un archivo de copia de seguridad (.zip) para restaurar o dónde guardar una nueva. */
final class SelectorCopia {
    private static final FileNameExtensionFilter ZIP =
            new FileNameExtensionFilter("Copias de Facturas Dúo (*.zip)", "zip");

    private SelectorCopia() {
    }

    /** @return la copia elegida, o null si se cancela */
    static Path elegir(Component padre, Path carpeta) {
        JFileChooser selector = new JFileChooser(Files.isDirectory(carpeta) ? carpeta.toFile() : null);
        selector.setDialogTitle("Restaurar una copia de seguridad");
        selector.setFileFilter(ZIP);
        if (selector.showOpenDialog(padre) != JFileChooser.APPROVE_OPTION) {
            return null;
        }
        return selector.getSelectedFile().toPath();
    }

    /** @return dónde guardar la copia (con .zip), o null si se cancela */
    static Path guardarComo(Component padre, Path carpeta, String nombre) {
        JFileChooser selector = new JFileChooser(Files.isDirectory(carpeta) ? carpeta.toFile() : null);
        selector.setDialogTitle("Guardar una copia de seguridad");
        selector.setFileFilter(ZIP);
        selector.setSelectedFile(new File(nombre));
        if (selector.showSaveDialog(padre) != JFileChooser.APPROVE_OPTION) {
            return null;
        }
        Path elegido = selector.getSelectedFile().toPath();
        if (!elegido.getFileName().toString().toLowerCase().endsWith(".zip")) {
            elegido = elegido.resolveSibling(elegido.getFileName() + ".zip");
        }
        if (Files.exists(elegido) && JOptionPane.showConfirmDialog(padre,
                "Ya existe " + elegido.getFileName() + ". ¿Sustituirlo?", "Confirmar",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return null;
        }
        return elegido;
    }
}
