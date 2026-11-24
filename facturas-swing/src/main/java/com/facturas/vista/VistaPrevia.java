package com.facturas.vista;

import com.facturas.dominio.DatosFactura;
import com.facturas.dominio.Empresa;
import com.facturas.pdf.GeneradorPdf;
import com.facturas.pdf.Lienzo;
import com.facturas.pdf.Logo;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.util.List;

/**
 * La vista previa: la misma plantilla que el PDF, dibujada en pantalla. Lo que
 * se ve aquí es lo que sale en el papel.
 */
final class VistaPrevia extends JDialog {
    private static final Color FONDO = new Color(214, 219, 226);

    private final List<DatosFactura> facturas;
    private final Hoja hoja;
    private final JLabel posicion = new JLabel();
    private final JButton anterior = Tema.secundario("← Anterior");
    private final JButton siguiente = Tema.secundario("Siguiente →");
    private int indice;

    VistaPrevia(Window padre, GeneradorPdf generador, Empresa empresa, List<DatosFactura> facturas, int inicial)
            throws IOException {
        super(padre, "Vista previa", ModalityType.APPLICATION_MODAL);
        this.facturas = facturas;
        this.indice = Math.max(0, Math.min(inicial, facturas.size() - 1));
        this.hoja = new Hoja(generador, empresa, Logo.cargar(empresa.logo()).orElse(null));

        JScrollPane desplazable = new JScrollPane(hoja);
        desplazable.setBorder(BorderFactory.createEmptyBorder());
        desplazable.getViewport().setBackground(FONDO);
        desplazable.getVerticalScrollBar().setUnitIncrement(24);

        JButton cerrar = Tema.primario("Cerrar");
        anterior.addActionListener(evento -> mover(-1));
        siguiente.addActionListener(evento -> mover(1));
        cerrar.addActionListener(evento -> dispose());
        posicion.setFont(Tema.LETRA_NEGRITA);

        JPanel pie = new JPanel(new BorderLayout());
        pie.setBackground(Tema.FONDO);
        pie.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
        pie.add(Tema.fila(FlowLayout.LEFT, anterior, siguiente, posicion), BorderLayout.WEST);
        pie.add(Tema.fila(FlowLayout.RIGHT, cerrar), BorderLayout.EAST);

        setLayout(new BorderLayout());
        add(desplazable, BorderLayout.CENTER);
        add(pie, BorderLayout.SOUTH);

        JComponent raiz = getRootPane();
        raiz.registerKeyboardAction(evento -> mover(-1), KeyStroke.getKeyStroke(KeyEvent.VK_LEFT, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        raiz.registerKeyboardAction(evento -> mover(1), KeyStroke.getKeyStroke(KeyEvent.VK_RIGHT, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        raiz.registerKeyboardAction(evento -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);

        setSize(780, Math.min(980, padre == null ? 900 : Math.max(640, padre.getHeight())));
        setLocationRelativeTo(padre);
        actualizar();
    }

    private void mover(int paso) {
        int nuevo = indice + paso;
        if (nuevo >= 0 && nuevo < facturas.size()) {
            indice = nuevo;
            actualizar();
        }
    }

    private void actualizar() {
        DatosFactura factura = facturas.get(indice);
        hoja.mostrar(factura);
        posicion.setText("Factura " + factura.numero() + "  ·  " + (indice + 1) + " de " + facturas.size());
        anterior.setEnabled(indice > 0);
        siguiente.setEnabled(indice < facturas.size() - 1);
    }

    /** Una hoja A4 blanca que se ajusta al ancho de la ventana. */
    static final class Hoja extends JComponent {
        private static final int MARGEN = 20;
        private final GeneradorPdf generador;
        private final Empresa empresa;
        private final Logo logo;
        private DatosFactura factura;

        Hoja(GeneradorPdf generador, Empresa empresa, Logo logo) {
            this.generador = generador;
            this.empresa = empresa;
            this.logo = logo;
            setOpaque(true);
            setBackground(FONDO);
        }

        void mostrar(DatosFactura nueva) {
            this.factura = nueva;
            revalidate();
            repaint();
        }

        private double escala() {
            int ancho = getParent() == null ? 700 : getParent().getWidth();
            return Math.max(0.5, (ancho - 2.0 * MARGEN) / Lienzo.ANCHO_A4);
        }

        @Override
        public Dimension getPreferredSize() {
            double escala = escala();
            return new Dimension((int) (Lienzo.ANCHO_A4 * escala) + 2 * MARGEN,
                    (int) (Lienzo.ALTO_A4 * escala) + 2 * MARGEN);
        }

        @Override
        protected void paintComponent(Graphics grafico) {
            grafico.setColor(getBackground());
            grafico.fillRect(0, 0, getWidth(), getHeight());
            if (factura == null) {
                return;
            }
            double escala = escala();
            int ancho = (int) (Lienzo.ANCHO_A4 * escala);
            int alto = (int) (Lienzo.ALTO_A4 * escala);
            int x = Math.max(MARGEN, (getWidth() - ancho) / 2);
            grafico.setColor(new Color(0, 0, 0, 40));
            grafico.fillRect(x + 3, MARGEN + 3, ancho, alto);

            Graphics2D g = (Graphics2D) grafico.create();
            try {
                g.translate(x, MARGEN);
                g.scale(escala, escala);
                g.clipRect(0, 0, (int) Math.ceil(Lienzo.ANCHO_A4), (int) Math.ceil(Lienzo.ALTO_A4));
                generador.dibujar(g, factura, empresa, logo);
            } finally {
                g.dispose();
            }
        }
    }
}
