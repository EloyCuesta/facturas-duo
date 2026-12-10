package com.facturas.vista;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.table.JTableHeader;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.util.Arrays;

/** Colores, letras y piezas comunes de las pantallas. */
final class Tema {
    static final Color FONDO = new Color(244, 247, 251);
    static final Color PANEL = Color.WHITE;
    static final Color BORDE = new Color(205, 214, 225);
    static final Color TEXTO = new Color(27, 36, 49);
    static final Color TEXTO_SUAVE = new Color(82, 94, 111);
    static final Color PRIMARIO = new Color(18, 92, 160);
    static final Color PRIMARIO_ELEGIDO = new Color(13, 66, 119);
    static final Color SECUNDARIO = new Color(231, 237, 245);
    static final Color PELIGRO = new Color(174, 45, 45);
    static final Color MENU = new Color(236, 240, 245);

    static final Color FONDO_BIEN = new Color(232, 245, 233);
    static final Color FONDO_AVISO = new Color(255, 246, 214);
    static final Color FONDO_ERROR = new Color(255, 235, 235);
    static final Color TEXTO_BIEN = new Color(30, 110, 50);
    static final Color TEXTO_AVISO = new Color(140, 90, 0);
    static final Color TEXTO_ERROR = new Color(170, 30, 30);

    static final String FAMILIA = elegirFamilia();
    static final Font LETRA = new Font(FAMILIA, Font.PLAIN, 13);
    static final Font LETRA_NEGRITA = LETRA.deriveFont(Font.BOLD);

    private Tema() {
    }

    static void aplicar() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignorada) {
            // Se queda el aspecto por defecto de Swing.
        }
        for (String clave : new String[]{"Label.font", "Button.font", "TextField.font", "Table.font", "ComboBox.font",
                "CheckBox.font", "List.font", "OptionPane.messageFont", "OptionPane.buttonFont", "TitledBorder.font"}) {
            UIManager.put(clave, LETRA);
        }
        UIManager.put("TableHeader.font", LETRA_NEGRITA);
    }

    private static String elegirFamilia() {
        try {
            String[] instaladas = GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames();
            return Arrays.asList(instaladas).contains("Segoe UI") ? "Segoe UI" : Font.DIALOG;
        } catch (RuntimeException e) {
            return Font.DIALOG;
        }
    }

    // ---- textos --------------------------------------------------------------

    static JLabel titulo(String texto) {
        return etiqueta(texto, LETRA.deriveFont(Font.BOLD, 22f), TEXTO);
    }

    static JLabel seccion(String texto) {
        return etiqueta(texto, LETRA.deriveFont(Font.BOLD, 15f), TEXTO);
    }

    static JLabel ayuda(String texto) {
        return etiqueta(texto, LETRA, TEXTO_SUAVE);
    }

    static JLabel grande(String texto) {
        return etiqueta(texto, LETRA.deriveFont(Font.BOLD, 24f), TEXTO);
    }

    private static JLabel etiqueta(String texto, Font letra, Color color) {
        JLabel etiqueta = new JLabel(texto);
        etiqueta.setFont(letra);
        etiqueta.setForeground(color);
        return etiqueta;
    }

    /** Título y una línea de ayuda, arriba de cada pantalla. */
    static JPanel cabecera(String titulo, String ayuda) {
        JPanel panel = new JPanel(new BorderLayout(4, 4));
        panel.setOpaque(false);
        panel.add(titulo(titulo), BorderLayout.NORTH);
        panel.add(ayuda(ayuda), BorderLayout.CENTER);
        return panel;
    }

    /** La cabecera con un botón a la derecha del título (por ejemplo, una ayuda). */
    static JPanel cabecera(String titulo, String ayuda, Component derecha) {
        JPanel panel = new JPanel(new BorderLayout(16, 0));
        panel.setOpaque(false);
        panel.add(cabecera(titulo, ayuda), BorderLayout.CENTER);
        JPanel arriba = new JPanel(new BorderLayout());
        arriba.setOpaque(false);
        arriba.add(derecha, BorderLayout.NORTH);
        panel.add(arriba, BorderLayout.EAST);
        return panel;
    }

    // ---- contenedores --------------------------------------------------------

    static JPanel pantalla() {
        JPanel panel = new JPanel(new BorderLayout(16, 16));
        panel.setBackground(FONDO);
        panel.setBorder(BorderFactory.createEmptyBorder(22, 24, 22, 24));
        return panel;
    }

    static JPanel tarjeta() {
        JPanel panel = new JPanel();
        panel.setBackground(PANEL);
        panel.setBorder(bordeTarjeta());
        return panel;
    }

    static Border bordeTarjeta() {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDE),
                BorderFactory.createEmptyBorder(14, 16, 14, 16));
    }

    static JPanel fila(int alineacion, Component... piezas) {
        JPanel panel = new JPanel(new FlowLayout(alineacion, 10, 0));
        panel.setOpaque(false);
        for (Component pieza : piezas) {
            panel.add(pieza);
        }
        return panel;
    }

    /** Una franja de aviso de color, oculta hasta que se le da texto. */
    static JLabel franja() {
        JLabel franja = new JLabel();
        franja.setOpaque(true);
        franja.setVisible(false);
        franja.setBorder(BorderFactory.createEmptyBorder(9, 12, 9, 12));
        return franja;
    }

    /** Un texto cualquiera (una ruta, un mensaje de error) dentro de una etiqueta con HTML. */
    static String html(String texto) {
        return texto == null ? "" : texto.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** El mismo aviso en Facturar y en Mi empresa cuando el archivo del logo ya no está. */
    static String avisoLogoPerdido(String ruta) {
        return "No se encuentra el logo (" + html(ruta) + "): las facturas saldrán sin él. "
                + "Elígelo otra vez en «Mi empresa».";
    }

    /** @param texto puede llevar etiquetas HTML sencillas ({@code <br>}, {@code <b>}) */
    static void avisar(JLabel franja, String texto, Color fondo, Color letra) {
        franja.setText(texto == null ? "" : "<html>" + texto + "</html>");
        franja.setBackground(fondo);
        franja.setForeground(letra);
        franja.setVisible(texto != null && !texto.isBlank());
    }

    // ---- controles -----------------------------------------------------------

    static JTextField campo(int columnas) {
        JTextField campo = new JTextField(columnas);
        campo.setBorder(bordeCampo());
        return campo;
    }

    private static Border bordeCampo() {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDE),
                BorderFactory.createEmptyBorder(6, 8, 6, 8));
    }

    static void tabla(JTable tabla) {
        tabla.setRowHeight(28);
        tabla.setShowGrid(true);
        tabla.setGridColor(new Color(234, 238, 244));
        tabla.setSelectionBackground(new Color(215, 231, 247));
        tabla.setSelectionForeground(TEXTO);
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabla.setFillsViewportHeight(true);
        JTableHeader cabecera = tabla.getTableHeader();
        cabecera.setBackground(new Color(238, 242, 247));
        cabecera.setForeground(TEXTO);
        cabecera.setReorderingAllowed(false);
    }

    static JButton primario(String texto) {
        return boton(texto, PRIMARIO, Color.WHITE);
    }

    static JButton secundario(String texto) {
        return boton(texto, SECUNDARIO, TEXTO);
    }

    static JButton peligro(String texto) {
        return boton(texto, PELIGRO, Color.WHITE);
    }

    static void colorear(JButton boton, Color fondo, Color texto) {
        boton.putClientProperty("tema.fondo", fondo);
        boton.putClientProperty("tema.texto", texto);
        actualizar(boton);
    }

    private static JButton boton(String texto, Color fondo, Color letra) {
        JButton boton = new JButton(texto);
        // BasicButtonUI respeta los colores en todos los sistemas, también en Windows.
        boton.setUI(new BasicButtonUI());
        boton.setOpaque(true);
        boton.setContentAreaFilled(true);
        boton.setRolloverEnabled(true);
        boton.setFocusPainted(false);
        boton.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(180, 192, 207)),
                BorderFactory.createEmptyBorder(8, 14, 8, 14)));
        boton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        boton.getModel().addChangeListener(evento -> actualizar(boton));
        boton.addPropertyChangeListener("enabled", evento -> actualizar(boton));
        colorear(boton, fondo, letra);
        return boton;
    }

    private static void actualizar(JButton boton) {
        Color fondo = (Color) boton.getClientProperty("tema.fondo");
        Color texto = (Color) boton.getClientProperty("tema.texto");
        if (fondo == null || texto == null) {
            return;
        }
        if (!boton.isEnabled()) {
            boton.setBackground(mezclar(fondo, Color.WHITE, 0.55));
            boton.setForeground(new Color(103, 113, 126));
        } else if (boton.getModel().isPressed()) {
            boton.setBackground(mezclar(fondo, Color.BLACK, 0.20));
            boton.setForeground(texto);
        } else if (boton.getModel().isRollover()) {
            boton.setBackground(mezclar(fondo, texto.equals(Color.WHITE) ? Color.WHITE : Color.BLACK, 0.09));
            boton.setForeground(texto);
        } else {
            boton.setBackground(fondo);
            boton.setForeground(texto);
        }
    }

    private static Color mezclar(Color base, Color destino, double proporcion) {
        double origen = 1.0 - proporcion;
        return new Color(
                (int) (base.getRed() * origen + destino.getRed() * proporcion),
                (int) (base.getGreen() * origen + destino.getGreen() * proporcion),
                (int) (base.getBlue() * origen + destino.getBlue() * proporcion));
    }
}
