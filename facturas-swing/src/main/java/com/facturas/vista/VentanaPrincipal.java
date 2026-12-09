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
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.sql.SQLException;
import java.util.EnumMap;
import java.util.Map;

/** La ventana: cabecera, menú a la izquierda y la pantalla elegida. */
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

        setSize(1180, 760);
        setMinimumSize(new Dimension(960, 620));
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
        raiz.add(cabecera(), BorderLayout.NORTH);
        raiz.add(menu(), BorderLayout.WEST);
        raiz.add(centro, BorderLayout.CENTER);
        setContentPane(raiz);

        mostrar(Pantalla.Nombre.INICIO);
    }

    private JPanel cabecera() {
        JPanel cabecera = new JPanel(new BorderLayout(8, 2));
        cabecera.setBackground(Color.WHITE);
        cabecera.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Tema.BORDE),
                BorderFactory.createEmptyBorder(14, 22, 12, 22)));
        cabecera.add(Tema.titulo("Facturas Dúo"), BorderLayout.NORTH);
        cabecera.add(Tema.ayuda("Clientes, Excel del mes y facturas en PDF con el modelo vintage"), BorderLayout.CENTER);
        return cabecera;
    }

    private JPanel menu() {
        JPanel lista = new JPanel(new GridLayout(0, 1, 0, 8));
        lista.setOpaque(false);
        lista.setBorder(BorderFactory.createEmptyBorder(18, 14, 18, 14));
        for (Pantalla.Nombre nombre : Pantalla.Nombre.values()) {
            JButton boton = Tema.secundario(nombre.etiqueta);
            boton.setHorizontalAlignment(JButton.LEFT);
            boton.addActionListener(evento -> mostrar(nombre));
            botones.put(nombre, boton);
            lista.add(boton);
        }

        JPanel menu = new JPanel(new BorderLayout());
        menu.setBackground(Tema.MENU);
        menu.setPreferredSize(new Dimension(210, 0));
        menu.setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, Tema.BORDE));
        menu.add(lista, BorderLayout.NORTH);
        String version = VentanaPrincipal.class.getPackage().getImplementationVersion();
        JLabel pie = Tema.ayuda("Versión " + (version == null ? "de desarrollo" : version));
        pie.setBorder(BorderFactory.createEmptyBorder(0, 16, 14, 14));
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
        botones.forEach((otro, boton) -> Tema.colorear(boton,
                otro == nombre ? Tema.PRIMARIO_ELEGIDO : Tema.SECUNDARIO,
                otro == nombre ? Color.WHITE : Tema.TEXTO));
        pantallas.get(nombre).alMostrar();
    }
}
