package com.facturas.vista;

import com.facturas.datos.BaseDatos;
import com.facturas.servicio.Ajustes;
import com.facturas.servicio.CopiasSeguridad;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.GridLayout;
import java.awt.Rectangle;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.sql.SQLException;
import java.util.EnumMap;
import java.util.Map;

/** La ventana: el menú a la izquierda, con el nombre de la app arriba, y la pantalla elegida. */
public final class VentanaPrincipal extends JFrame {
    private final CardLayout tarjetas = new CardLayout();
    private final JPanel centro = new JPanel(tarjetas);
    private final Map<Pantalla.Nombre, Pantalla> pantallas = new EnumMap<>(Pantalla.Nombre.class);
    private final Map<Pantalla.Nombre, JButton> botones = new EnumMap<>(Pantalla.Nombre.class);

    private final Contexto contexto;

    public VentanaPrincipal(BaseDatos db, Ajustes ajustes, CopiasSeguridad copias) {
        super("Facturas Dúo");
        contexto = new Contexto(db, ajustes, copias);
        contexto.navegador(this::mostrar);

        setIconImages(Tema.iconos());
        // Que quepa en la pantalla: en un portátil al 150 % el alto útil es menor que 760 y
        // los botones de abajo («Generar…») se quedaban tapados por la barra de tareas.
        Rectangle util = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        setMinimumSize(new Dimension(Math.min(960, util.width), Math.min(620, util.height)));
        setSize(Math.min(1180, util.width), Math.min(760, util.height));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent evento) {
                cerrar();
            }
        });

        pantallas.put(Pantalla.Nombre.INICIO, new PantallaInicio(contexto));
        pantallas.put(Pantalla.Nombre.FACTURAR, new PantallaFacturar(contexto));
        pantallas.put(Pantalla.Nombre.HISTORIAL, new PantallaHistorial(contexto));
        pantallas.put(Pantalla.Nombre.CLIENTES, new PantallaClientes(contexto));
        pantallas.put(Pantalla.Nombre.EMPRESA, new PantallaEmpresa(contexto));
        pantallas.put(Pantalla.Nombre.AJUSTES, new PantallaAjustes(contexto));
        pantallas.forEach((nombre, pantalla) -> centro.add(pantalla.componente(), nombre.name()));

        JPanel raiz = new JPanel(new BorderLayout());
        raiz.setBackground(Tema.FONDO);
        raiz.add(menu(), BorderLayout.WEST);
        raiz.add(centro, BorderLayout.CENTER);
        setContentPane(raiz);

        mostrar(Pantalla.Nombre.INICIO);
    }

    /**
     * El nombre de la app va arriba del menú y no en una banda a todo lo ancho: así cada
     * pantalla gana unos 80 px de alto (en la ventana más pequeña, la tabla de Facturar no
     * llegaba a enseñar ninguna fila).
     */
    private JPanel menu() {
        JLabel marca = Tema.marca();
        marca.setBorder(BorderFactory.createEmptyBorder(20, 18, 18, 14));

        JPanel lista = new JPanel(new GridLayout(0, 1, 0, 4));
        lista.setOpaque(false);
        lista.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Tema.BORDE),
                BorderFactory.createEmptyBorder(12, 10, 12, 10)));
        lista.getAccessibleContext().setAccessibleName("Menú");
        for (Pantalla.Nombre nombre : Pantalla.Nombre.values()) {
            JButton boton = Tema.navegacion(nombre.etiqueta);
            boton.addActionListener(evento -> mostrar(nombre));
            botones.put(nombre, boton);
            lista.add(boton);
        }

        JPanel arriba = new JPanel(new BorderLayout());
        arriba.setOpaque(false);
        arriba.add(marca, BorderLayout.NORTH);
        arriba.add(lista, BorderLayout.CENTER);

        JPanel menu = new JPanel(new BorderLayout());
        menu.setBackground(Tema.MENU);
        menu.setPreferredSize(new Dimension(210, 0));
        menu.setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, Tema.BORDE));
        menu.add(arriba, BorderLayout.NORTH);
        String version = VentanaPrincipal.class.getPackage().getImplementationVersion();
        JLabel pie = Tema.ayuda("Versión " + (version == null ? "de desarrollo" : version));
        pie.setBorder(BorderFactory.createEmptyBorder(0, 18, 14, 14));
        menu.add(pie, BorderLayout.SOUTH);
        return menu;
    }

    /**
     * Al cerrar se hace la copia automática (solo si algo cambió desde la última)
     * y se cierra la base. Si la copia falla, se pregunta antes de salir.
     */
    private void cerrar() {
        try {
            contexto.copias.automatica();
        } catch (SQLException | IOException | RuntimeException e) {
            e.printStackTrace();
            if (!Avisos.confirmarSeguir(this, "No se pudo hacer la copia de seguridad automática:\n"
                    + Avisos.explicar(e) + "\n\nLos datos están guardados igualmente. ¿Cerrar la aplicación?",
                    "Cerrar")) {
                return;
            }
        }
        contexto.db.cerrar();
        dispose();
        System.exit(0);
    }

    private void mostrar(Pantalla.Nombre nombre) {
        tarjetas.show(centro, nombre.name());
        botones.forEach((otro, boton) -> Tema.elegirNavegacion(boton, otro == nombre));
        // En la barra de tareas y para el lector de pantalla, también dónde se está.
        setTitle(nombre == Pantalla.Nombre.INICIO ? "Facturas Dúo" : nombre.etiqueta + " · Facturas Dúo");
        pantallas.get(nombre).alMostrar();
    }
}
