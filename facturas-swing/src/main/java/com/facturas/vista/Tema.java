package com.facturas.vista;

import javax.imageio.ImageIO;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JViewport;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.table.JTableHeader;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.Image;
import java.awt.KeyboardFocusManager;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BaseMultiResolutionImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntConsumer;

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
    /** El borde de los campos de texto: 3,7:1 sobre blanco, para que se vea dónde se escribe. */
    static final Color BORDE_CAMPO = new Color(122, 134, 150);
    /** El anillo que marca el control que tiene el foco del teclado. */
    static final Color FOCO = TEXTO;

    static final Color FONDO_BIEN = new Color(232, 245, 233);
    static final Color FONDO_AVISO = new Color(255, 246, 214);
    static final Color FONDO_ERROR = new Color(255, 235, 235);
    static final Color TEXTO_BIEN = new Color(30, 110, 50);
    static final Color TEXTO_AVISO = new Color(140, 90, 0);
    static final Color TEXTO_ERROR = new Color(170, 30, 30);

    static final String FAMILIA = elegirFamilia();
    static final Font LETRA = new Font(FAMILIA, Font.PLAIN, 13);
    static final Font LETRA_NEGRITA = LETRA.deriveFont(Font.BOLD);

    /** Los tamaños del icono de la app (los mismos que lleva el instalador). */
    private static final int[] LADOS_ICONO = {16, 24, 32, 48, 64, 128, 256};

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
        for (String clave : new String[]{"ToolTip.font", "ProgressBar.font", "TextArea.font", "RadioButton.font"}) {
            UIManager.put(clave, LETRA);
        }
        UIManager.put("TableHeader.font", LETRA_NEGRITA);
        // Los avisos que salen antes de abrir la ventana, con el icono de la app y no el de Java.
        JOptionPane.getRootFrame().setIconImages(iconos());
    }

    // ---- icono ---------------------------------------------------------------

    /** El icono de la app en todos sus tamaños, para la ventana y la barra de tareas. */
    static List<Image> iconos() {
        List<Image> iconos = new ArrayList<>();
        for (int lado : LADOS_ICONO) {
            Image icono = icono(lado);
            if (icono != null) {
                iconos.add(icono);
            }
        }
        return iconos;
    }

    private static Image icono(int lado) {
        try (InputStream entrada = Tema.class.getResourceAsStream("icono-" + lado + ".png")) {
            return entrada == null ? null : ImageIO.read(entrada);
        } catch (IOException e) {
            return null;
        }
    }

    /** El nombre de la app con su icono, nítido también con la pantalla al 125 % o al 150 %. */
    static JLabel marca() {
        JLabel marca = etiqueta("Facturas Dúo", LETRA.deriveFont(Font.BOLD, 17f), TEXTO);
        List<Image> variantes = new ArrayList<>();
        for (int lado : new int[]{32, 48, 64}) {
            Image icono = icono(lado);
            if (icono != null) {
                variantes.add(icono);
            }
        }
        if (!variantes.isEmpty()) {
            Icon icono = new ImageIcon(new BaseMultiResolutionImage(variantes.toArray(Image[]::new)));
            marca.setIcon(icono);
            marca.setIconTextGap(10);
        }
        return marca;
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

    /**
     * Una ruta de archivo o carpeta. Pide poco ancho: se recorta con «…» si no cabe
     * (entera al pasar el ratón) en vez de ensanchar el formulario y apretar lo demás.
     */
    static JLabel ruta() {
        return new JLabel() {
            @Override
            public Dimension getPreferredSize() {
                Dimension medida = super.getPreferredSize();
                return new Dimension(Math.min(medida.width, 160), medida.height);
            }
        };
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

    /** Una etiqueta unida a su campo: el lector de pantalla los lee juntos y la tecla Alt+letra lleva al campo. */
    static JLabel rotulo(String texto, JComponent campo, int tecla) {
        JLabel rotulo = new JLabel(texto);
        rotulo.setLabelFor(campo);
        if (tecla != 0) {
            rotulo.setDisplayedMnemonic(tecla);
        }
        return rotulo;
    }

    /** Como {@link #rotulo}, separada del campo anterior de la misma línea (con margen, no con espacios). */
    static JLabel rotuloSeparado(String texto, JComponent campo, int tecla) {
        JLabel rotulo = rotulo(texto, campo, tecla);
        rotulo.setBorder(BorderFactory.createEmptyBorder(0, 14, 0, 0));
        return rotulo;
    }

    // ---- contenedores --------------------------------------------------------

    static JPanel pantalla() {
        JPanel panel = new JPanel(new BorderLayout(16, 12));
        panel.setBackground(FONDO);
        panel.setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));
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

    /**
     * Una columna de tarjetas que se desplaza en vertical y se ajusta al ancho de la
     * ventana: en la ventana más pequeña no se corta nada ni sale barra horizontal.
     */
    static JScrollPane desplazable(JComponent contenido) {
        JScrollPane desplazable = new JScrollPane(new Ajustado(contenido),
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        desplazable.setBorder(BorderFactory.createEmptyBorder());
        desplazable.getViewport().setBackground(FONDO);
        desplazable.getVerticalScrollBar().setUnitIncrement(16);
        return desplazable;
    }

    /** Lo de dentro de {@link #desplazable}: arriba del todo y con el ancho de la ventana. */
    private static final class Ajustado extends JPanel implements Scrollable {
        Ajustado(JComponent contenido) {
            super(new BorderLayout());
            setOpaque(false);
            add(contenido, BorderLayout.NORTH);
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visible, int orientacion, int sentido) {
            return 16;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visible, int orientacion, int sentido) {
            return orientacion == SwingConstants.VERTICAL ? Math.max(16, visible.height - 32) : visible.width;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return getParent() instanceof JViewport vista && vista.getHeight() > getPreferredSize().height;
        }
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
        // Con el foco, el borde se hace más grueso y azul: el mismo tamaño total, para que nada se mueva.
        Border normal = BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDE_CAMPO),
                BorderFactory.createEmptyBorder(6, 8, 6, 8));
        Border conFoco = BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(PRIMARIO, 2),
                BorderFactory.createEmptyBorder(5, 7, 5, 7));
        campo.setBorder(normal);
        campo.addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent evento) {
                campo.setBorder(conFoco);
            }

            @Override
            public void focusLost(FocusEvent evento) {
                campo.setBorder(normal);
            }
        });
        return campo;
    }

    /**
     * Doble clic o Intro sobre una fila hacen lo mismo (abrir, editar, ver la vista
     * previa): así también se puede con el teclado.
     */
    static void alAbrirFila(JTable tabla, Runnable accion) {
        tabla.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent evento) {
                if (evento.getClickCount() == 2 && tabla.getSelectedRow() >= 0) {
                    accion.run();
                }
            }
        });
        tabla.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "tema.abrirFila");
        tabla.getActionMap().put("tema.abrirFila", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent evento) {
                if (tabla.getSelectedRow() >= 0) {
                    accion.run();
                }
            }
        });
    }

    /**
     * Un clic o la barra espaciadora sobre una fila, para marcarla. El segundo clic de un
     * doble clic no cuenta: quien hace doble clic para marcar también la deja marcada.
     *
     * @param accion recibe la fila tal como se ve en la tabla
     */
    static void alPulsarFila(JTable tabla, IntConsumer accion) {
        tabla.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent evento) {
                int fila = tabla.rowAtPoint(evento.getPoint());
                if (fila >= 0 && SwingUtilities.isLeftMouseButton(evento) && evento.getClickCount() % 2 == 1) {
                    accion.accept(fila);
                }
            }
        });
        tabla.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0), "tema.pulsarFila");
        tabla.getActionMap().put("tema.pulsarFila", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent evento) {
                if (tabla.getSelectedRow() >= 0) {
                    accion.accept(tabla.getSelectedRow());
                }
            }
        });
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
        // Las tablas son de solo lectura: Tab sale de la tabla en vez de ir de celda en celda.
        tabla.setFocusTraversalKeys(KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS, null);
        tabla.setFocusTraversalKeys(KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS, null);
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

    /** Un apartado del menú lateral: plano, sin borde, como una lista. */
    static JButton navegacion(String texto) {
        JButton boton = boton(texto, MENU, TEXTO, BorderFactory.createEmptyBorder(9, 15, 9, 15));
        boton.setHorizontalAlignment(SwingConstants.LEFT);
        return boton;
    }

    /** Marca el apartado del menú de la pantalla que se ve: color, negrita y, para el lector, «pantalla actual». */
    static void elegirNavegacion(JButton boton, boolean elegido) {
        colorear(boton, elegido ? PRIMARIO_ELEGIDO : MENU, elegido ? Color.WHITE : TEXTO);
        boton.setFont(elegido ? LETRA_NEGRITA : LETRA);
        boton.getAccessibleContext().setAccessibleDescription(elegido ? "Pantalla actual" : null);
    }

    static void colorear(JButton boton, Color fondo, Color texto) {
        boton.putClientProperty("tema.fondo", fondo);
        boton.putClientProperty("tema.texto", texto);
        actualizar(boton);
    }

    private static JButton boton(String texto, Color fondo, Color letra) {
        return boton(texto, fondo, letra, BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(180, 192, 207)),
                BorderFactory.createEmptyBorder(8, 14, 8, 14)));
    }

    /** @param normal el borde sin foco: tiene que medir 9 px arriba y abajo y 15 px a los lados */
    private static JButton boton(String texto, Color fondo, Color letra, Border normal) {
        JButton boton = new JButton(texto);
        // BasicButtonUI respeta los colores en todos los sistemas, también en Windows.
        boton.setUI(new BasicButtonUI());
        boton.setOpaque(true);
        boton.setContentAreaFilled(true);
        boton.setRolloverEnabled(true);
        // En vez del punteado de Swing, un anillo oscuro con un filo blanco por dentro: se ve
        // sobre el fondo claro y sobre los botones azules o rojos. Mide lo mismo que el borde
        // normal, así que al pasar el foco nada se mueve.
        boton.setFocusPainted(false);
        Border conFoco = BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(FOCO, 2),
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(Color.WHITE),
                        BorderFactory.createEmptyBorder(6, 12, 6, 12)));
        boton.setBorder(normal);
        boton.addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent evento) {
                boton.setBorder(conFoco);
            }

            @Override
            public void focusLost(FocusEvent evento) {
                boton.setBorder(normal);
            }
        });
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
