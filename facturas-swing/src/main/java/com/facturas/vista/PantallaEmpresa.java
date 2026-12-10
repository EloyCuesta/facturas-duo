package com.facturas.vista;

import com.facturas.dominio.Cliente;
import com.facturas.dominio.DatosFactura;
import com.facturas.dominio.Empresa;
import com.facturas.pdf.Logo;
import com.facturas.servicio.LogoEmpresa;

import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Los datos de quien factura y su logo. Todo sale en la cabecera de cada factura. */
final class PantallaEmpresa implements Pantalla {
    private final Contexto contexto;
    private final JPanel raiz = Tema.pantalla();
    private final JTextField nombre = Tema.campo(30);
    private final JTextField nif = Tema.campo(14);
    private final JTextField direccion = Tema.campo(30);
    private final JTextField codigoPostal = Tema.campo(8);
    private final JTextField localidad = Tema.campo(20);
    private final JTextField telefono = Tema.campo(14);
    private final JTextField email = Tema.campo(26);
    private final JLabel logoVista = new JLabel("Sin logo", SwingConstants.CENTER);
    private final JLabel franja = Tema.franja();
    private int id;
    private String logo = "";

    PantallaEmpresa(Contexto contexto) {
        this.contexto = contexto;
        raiz.add(Tema.cabecera("Mi empresa",
                "Todos los datos salen en la cabecera de la factura. El logo es opcional."), BorderLayout.NORTH);

        Formulario formulario = new Formulario()
                .campo("Nombre y apellidos", nombre, "Sale en mayúsculas arriba a la izquierda.")
                .campo("DNI / NIF / CIF", nif)
                .campo("Dirección", direccion)
                .campo("Código postal", codigoPostal)
                .campo("Localidad", localidad, "También va delante de la fecha («Torrelavega, 25/01/2024»).")
                .campo("Teléfono", telefono)
                .campo("Email", email);
        formulario.entero(panelLogo());

        JPanel tarjeta = Tema.tarjeta();
        tarjeta.setLayout(new BorderLayout(0, 12));
        tarjeta.add(franja, BorderLayout.NORTH);
        tarjeta.add(formulario, BorderLayout.CENTER);

        JPanel envoltura = new JPanel(new BorderLayout());
        envoltura.setOpaque(false);
        envoltura.add(tarjeta, BorderLayout.NORTH);
        JScrollPane desplazable = new JScrollPane(envoltura);
        desplazable.setBorder(BorderFactory.createEmptyBorder());
        desplazable.getViewport().setBackground(Tema.FONDO);
        raiz.add(desplazable, BorderLayout.CENTER);

        JButton guardar = Tema.primario("Guardar");
        JButton deshacer = Tema.secundario("Deshacer cambios");
        JButton probar = Tema.secundario("Ver cómo queda una factura");
        guardar.addActionListener(evento -> guardar());
        deshacer.addActionListener(evento -> cargar());
        probar.addActionListener(evento -> verEjemplo());
        raiz.add(Tema.fila(FlowLayout.LEFT, guardar, deshacer, probar), BorderLayout.SOUTH);
    }

    private JPanel panelLogo() {
        logoVista.setPreferredSize(new Dimension(180, 120));
        logoVista.setOpaque(true);
        logoVista.setBackground(Color.WHITE);
        logoVista.setBorder(BorderFactory.createLineBorder(Tema.BORDE));

        JButton elegir = Tema.secundario("Elegir logo…");
        JButton quitar = Tema.secundario("Quitar logo");
        elegir.addActionListener(evento -> elegirLogo());
        quitar.addActionListener(evento -> {
            logo = "";
            mostrarLogo();
        });

        JPanel botones = new JPanel(new BorderLayout(0, 6));
        botones.setOpaque(false);
        botones.add(Tema.fila(FlowLayout.LEFT, elegir, quitar), BorderLayout.NORTH);
        botones.add(Tema.ayuda("<html>Se le quita solo el fondo blanco o gris que lo rodea,<br>"
                + "igual que en la factura.</html>"), BorderLayout.CENTER);

        JPanel panel = new JPanel(new BorderLayout(14, 0));
        panel.setOpaque(false);
        panel.setBorder(BorderFactory.createTitledBorder(BorderFactory.createLineBorder(Tema.BORDE), "Logo"));
        panel.add(logoVista, BorderLayout.WEST);
        panel.add(botones, BorderLayout.CENTER);
        return panel;
    }

    @Override
    public JComponent componente() {
        return raiz;
    }

    @Override
    public void alMostrar() {
        cargar();
    }

    private void cargar() {
        try {
            Optional<Empresa> guardada = contexto.empresas.obtener();
            Empresa e = guardada.orElse(new Empresa(0, "", "", "", "", "", "", "", ""));
            id = e.id();
            nombre.setText(e.nombre());
            nif.setText(e.nif());
            direccion.setText(e.direccion());
            codigoPostal.setText(e.codigoPostal());
            localidad.setText(e.localidad());
            telefono.setText(e.telefono());
            email.setText(e.email());
            logo = e.logo();
            mostrarLogo();
            avisarSiFalta(guardada.isEmpty() ? null : e);
        } catch (SQLException e) {
            Tema.avisar(franja, "No se pueden leer los datos: " + e.getMessage(), Tema.FONDO_ERROR, Tema.TEXTO_ERROR);
        }
    }

    private Empresa leerFormulario() {
        return new Empresa(id, nombre.getText(), nif.getText(), direccion.getText(), codigoPostal.getText(),
                localidad.getText(), telefono.getText(), email.getText(), logo);
    }

    private void guardar() {
        try {
            // El logo se copia a la carpeta de datos: así no depende de la imagen original.
            logo = LogoEmpresa.aCarpeta(logo, contexto.db.carpeta());
            Empresa guardada = contexto.empresas.guardar(leerFormulario());
            LogoEmpresa.borrarOtros(contexto.db.carpeta(), guardada.logo());
            id = guardada.id();
            mostrarLogo();
            avisarSiFalta(guardada);
            Avisos.info(raiz, guardada.estaCompleta()
                    ? "Datos guardados."
                    : "Datos guardados, pero faltan: " + String.join(", ", guardada.datosQueFaltan())
                    + ".\nHasta completarlos no se pueden generar facturas.");
        } catch (SQLException e) {
            Avisos.error(raiz, "No se pudieron guardar los datos de la empresa.", e);
        } catch (IOException e) {
            Avisos.error(raiz, "No se pudo copiar el logo a la carpeta de datos.", e);
        }
    }

    private void avisarSiFalta(Empresa empresa) {
        if (empresa == null) {
            Tema.avisar(franja, "Aún no hay datos guardados.", Tema.FONDO_AVISO, Tema.TEXTO_AVISO);
        } else if (!empresa.estaCompleta()) {
            Tema.avisar(franja, "Faltan: " + String.join(", ", empresa.datosQueFaltan())
                    + ". Sin ellos no se pueden generar facturas.", Tema.FONDO_AVISO, Tema.TEXTO_AVISO);
        } else if (Logo.falta(empresa.logo())) {
            Tema.avisar(franja, Tema.avisoLogoPerdido(empresa.logo()), Tema.FONDO_AVISO, Tema.TEXTO_AVISO);
        } else {
            Tema.avisar(franja, null, null, null);
        }
    }

    private void elegirLogo() {
        JFileChooser selector = new JFileChooser();
        selector.setFileFilter(new FileNameExtensionFilter("Imágenes (*.png, *.jpg, *.jpeg)", "png", "jpg", "jpeg"));
        if (selector.showOpenDialog(raiz) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File archivo = selector.getSelectedFile();
        try {
            if (Logo.cargar(archivo.getAbsolutePath()).isEmpty()) {
                Avisos.atencion(raiz, "No se encuentra la imagen.");
                return;
            }
            logo = archivo.getAbsolutePath();
            mostrarLogo();
        } catch (IOException e) {
            Avisos.error(raiz, "No se puede usar esa imagen como logo.", e);
        }
    }

    private void mostrarLogo() {
        try {
            Optional<Logo> cargado = Logo.cargar(logo);
            if (cargado.isEmpty()) {
                logoVista.setIcon(null);
                logoVista.setText(logo.isEmpty() ? "Sin logo" : "No se encuentra el archivo");
                return;
            }
            BufferedImage imagen = cargado.get().imagen();
            double escala = Math.min(170.0 / imagen.getWidth(), 110.0 / imagen.getHeight());
            Image reducida = imagen.getScaledInstance((int) (imagen.getWidth() * escala),
                    (int) (imagen.getHeight() * escala), Image.SCALE_SMOOTH);
            logoVista.setText("");
            logoVista.setIcon(new ImageIcon(reducida));
            logoVista.setToolTipText(logo);
        } catch (IOException e) {
            logoVista.setIcon(null);
            logoVista.setText("El archivo no es una imagen");
        }
    }

    /** Una factura de prueba con estos datos (aunque no estén guardados todavía). */
    private void verEjemplo() {
        Empresa empresa = leerFormulario();
        if (!empresa.estaCompleta()) {
            Avisos.atencion(raiz, "Faltan: " + String.join(", ", empresa.datosQueFaltan()) + ".");
            return;
        }
        Cliente ejemplo = new Cliente(0, "Cliente de ejemplo", "Nombre Apellido Apellido", "00000000T",
                "C/ Ejemplo 1", empresa.codigoPostal(), empresa.localidad(), "", "");
        DatosFactura factura = new DatosFactura("1", LocalDate.now(), ejemplo, new BigDecimal("100.00"),
                new BigDecimal("21.00"), new BigDecimal("121.00"), contexto.ajustes.formaPago());
        try {
            new VistaPrevia(SwingUtilities.getWindowAncestor(raiz), contexto.facturacion.generador(), empresa,
                    List.of(factura), 0).setVisible(true);
        } catch (IOException e) {
            Avisos.error(raiz, "No se pudo preparar la vista previa.", e);
        }
    }
}
