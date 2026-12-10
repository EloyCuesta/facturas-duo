package com.facturas.vista;

import com.facturas.servicio.Ajustes;

import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;

/**
 * La carpeta de las facturas con sus botones. La ruta se recorta con «...» si
 * no cabe (entera en el tooltip), para que una ruta larga no esconda los botones.
 */
final class SelectorCarpeta extends JPanel {
    private final Ajustes ajustes;
    private final JLabel ruta = Tema.ruta();
    private final JButton cambiar = Tema.secundario("Cambiar…");

    SelectorCarpeta(Ajustes ajustes, boolean conAbrir) {
        super(new BorderLayout(10, 0));
        this.ajustes = ajustes;
        setOpaque(false);
        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        botones.setOpaque(false);
        botones.add(cambiar);
        cambiar.getAccessibleContext().setAccessibleName("Cambiar la carpeta de las facturas");
        if (conAbrir) {
            JButton abrir = Tema.secundario("Abrir");
            abrir.getAccessibleContext().setAccessibleName("Abrir la carpeta de las facturas");
            abrir.addActionListener(evento -> Avisos.abrir(this, ajustes.carpetaFacturas()));
            botones.add(abrir);
        }
        add(ruta, BorderLayout.CENTER);
        add(botones, BorderLayout.EAST);
        cambiar.addActionListener(evento -> elegir());
        refrescar();
    }

    void refrescar() {
        String texto = ajustes.carpetaFacturas().toString();
        ruta.setText(texto);
        ruta.setToolTipText(texto);
        cambiar.getAccessibleContext().setAccessibleDescription(texto);
    }

    @Override
    public void setEnabled(boolean activo) {
        super.setEnabled(activo);
        cambiar.setEnabled(activo);
    }

    private void elegir() {
        JFileChooser selector = new JFileChooser(ajustes.carpetaFacturas().toFile());
        selector.setDialogTitle("Carpeta donde guardar los PDF");
        selector.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (selector.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            ajustes.carpetaFacturas(selector.getSelectedFile().toPath());
            refrescar();
        }
    }
}
