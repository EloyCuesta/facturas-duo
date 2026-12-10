package com.facturas.vista;

import com.facturas.importacion.Formato;
import com.facturas.importacion.PlantillaExcel;
import com.facturas.servicio.Ajustes;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JEditorPane;
import javax.swing.JFileChooser;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.event.KeyEvent;
import java.io.File;
import java.nio.file.Path;

/**
 * «Formato de las hojas»: qué hojas y columnas lee la app, explicado desde
 * {@link Formato}, y un botón para guardar una plantilla de Excel ya preparada.
 */
final class DialogoFormato extends JDialog {
    private final Ajustes ajustes;

    private DialogoFormato(Component padre, Ajustes ajustes) {
        super(SwingUtilities.getWindowAncestor(padre), "Formato de las hojas", ModalityType.APPLICATION_MODAL);
        this.ajustes = ajustes;

        JEditorPane texto = new JEditorPane("text/html", html());
        texto.setEditable(false);
        texto.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
        texto.setFont(Tema.LETRA);
        texto.setCaretPosition(0);
        JScrollPane desplazable = new JScrollPane(texto);
        desplazable.setPreferredSize(new Dimension(820, 560));

        JButton plantilla = Tema.primario("Guardar la plantilla de Excel…");
        plantilla.setToolTipText("Un Excel con las tres hojas, sus columnas, una fila de ejemplo y las instrucciones.");
        JButton cerrar = Tema.secundario("Cerrar");
        plantilla.addActionListener(evento -> guardarPlantilla());
        cerrar.addActionListener(evento -> dispose());
        getRootPane().registerKeyboardAction(evento -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);

        JPanel contenido = new JPanel(new BorderLayout(0, 12));
        contenido.setBackground(Tema.FONDO);
        contenido.setBorder(BorderFactory.createEmptyBorder(16, 16, 12, 16));
        contenido.add(desplazable, BorderLayout.CENTER);
        contenido.add(Tema.fila(FlowLayout.RIGHT, cerrar, plantilla), BorderLayout.SOUTH);
        setContentPane(contenido);
        pack();
        setLocationRelativeTo(getOwner());
    }

    static void mostrar(Component padre, Ajustes ajustes) {
        new DialogoFormato(padre, ajustes).setVisible(true);
    }

    static String html() {
        StringBuilder html = new StringBuilder("<html><body style='font-family:sans-serif; margin:8px'>");
        html.append("<p>La app lee <b>hojas de cálculo con un formato fijo</b>. Si el archivo no lo sigue, ")
                .append("lo dice al abrirlo: qué hoja falta o qué columna parece movida.</p><ul>");
        for (String regla : Formato.REGLAS_GENERALES) {
            html.append("<li>").append(Tema.html(regla)).append("</li>");
        }
        html.append("</ul>");
        for (Formato.Hoja hoja : Formato.TODAS) {
            html.append("<h3>Hoja «").append(Tema.html(hoja.nombre())).append("»</h3><p>")
                    .append(Tema.html(hoja.explicacion())).append("</p>")
                    .append("<table border='1' cellspacing='0' cellpadding='4' width='100%'>")
                    .append("<tr bgcolor='#eef2f7'><th>Col.</th><th>Título</th><th>Qué se escribe</th></tr>");
            for (Formato.Columna columna : hoja.columnas()) {
                html.append("<tr><td align='center'>").append(columna.letra()).append("</td><td>")
                        .append(columna.obligatoria() ? "<b>" : "").append(Tema.html(columna.cabecera()))
                        .append(columna.obligatoria() ? " *</b>" : "").append("</td><td>")
                        .append(Tema.html(columna.contenido())).append("</td></tr>");
            }
            html.append("</table>");
        }
        html.append("<p>* obligatoria: sin ella la fila no se usa.</p></body></html>");
        return html.toString();
    }

    private void guardarPlantilla() {
        JFileChooser selector = new JFileChooser();
        Path ultima = ajustes.ultimaCarpetaHojas();
        if (ultima != null) {
            selector.setCurrentDirectory(ultima.toFile());
        }
        selector.setDialogTitle("Guardar la plantilla");
        selector.setFileFilter(new FileNameExtensionFilter("Excel (*.xlsx)", "xlsx"));
        selector.setSelectedFile(new File(selector.getCurrentDirectory(), PlantillaExcel.NOMBRE_ARCHIVO));
        if (selector.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File elegido = selector.getSelectedFile();
        if (!elegido.getName().toLowerCase().endsWith(".xlsx")) {
            elegido = new File(elegido.getParentFile(), elegido.getName() + ".xlsx");
        }
        if (elegido.exists() && !Avisos.confirmar(this, "Ya existe " + elegido.getName() + ". ¿Sustituirlo?",
                "Sustituir")) {
            return;
        }
        Path destino = elegido.toPath();
        ajustes.ultimaCarpetaHojas(destino.getParent());
        EnSegundoPlano.hacer(this, "No se pudo guardar la plantilla.", () -> {
            PlantillaExcel.escribir(destino);
            return destino;
        }, guardada -> {
            if (Avisos.confirmarSeguir(this, "Plantilla guardada en\n" + guardada
                    + "\n\nBorra las filas de ejemplo antes de usarla.", "Abrirla")) {
                Avisos.abrir(this, guardada);
            }
        }, null);
    }
}
