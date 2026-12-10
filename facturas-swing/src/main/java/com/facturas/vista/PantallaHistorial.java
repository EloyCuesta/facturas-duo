package com.facturas.vista;

import com.facturas.dominio.FacturaGuardada;
import com.facturas.dominio.FormaPago;
import com.facturas.dominio.Reglas;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.KeyEvent;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

/** Las facturas ya generadas: buscar, abrir, regenerar o quitar del historial. */
final class PantallaHistorial implements Pantalla {
    private final Contexto contexto;
    private final JPanel raiz = Tema.pantalla();
    private final JTextField cliente = Tema.campo(16);
    private final JTextField numero = Tema.campo(8);
    private final JTextField fecha = Tema.campo(10);
    private final ModeloTabla<FacturaGuardada> modelo = new ModeloTabla<FacturaGuardada>()
            .columna("Nº", String.class, FacturaGuardada::numero, 50)
            .columna("Fecha", LocalDate.class, FacturaGuardada::fecha, 90)
            .columna("Cliente", String.class, FacturaGuardada::clienteNombre, 200)
            .columna("Concepto", String.class, FacturaGuardada::concepto, 150)
            .columna("Base", BigDecimal.class, FacturaGuardada::base, 80)
            .columna("IVA", BigDecimal.class, FacturaGuardada::iva, 75)
            .columna("Total", BigDecimal.class, FacturaGuardada::total, 85)
            .columna("Pago", String.class, f -> f.formaPago() == null ? "—" : f.formaPago().etiqueta(), 100)
            .columna("PDF", String.class, f -> Files.exists(f.pdf()) ? "Sí" : "No está", 60);
    private final JTable tabla = modelo.crearTabla();
    private final JLabel resumen = Tema.ayuda(" ");
    private final JLabel franja = Tema.franja();
    private final Timer espera = new Timer(250, evento -> cargar());

    PantallaHistorial(Contexto contexto) {
        this.contexto = contexto;
        raiz.add(Tema.cabecera("Facturas generadas",
                "El historial de PDF creados. Doble clic o Intro para abrir una factura."), BorderLayout.NORTH);

        // La pista de la fecha va en su propia línea: al lado de los campos no cabía y se cortaba.
        JPanel filtros = Tema.tarjeta();
        filtros.setLayout(new BorderLayout(0, 6));
        filtros.add(Tema.fila(FlowLayout.LEFT, Tema.rotulo("Cliente", cliente, KeyEvent.VK_C), cliente,
                Tema.rotuloSeparado("Nº", numero, 0), numero, Tema.rotuloSeparado("Fecha", fecha, KeyEvent.VK_E), fecha),
                BorderLayout.NORTH);
        JLabel pista = Tema.ayuda("Basta con una parte: «/01/2024» enseña las de enero de 2024.");
        pista.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 0));
        filtros.add(pista, BorderLayout.CENTER);
        fecha.getAccessibleContext().setAccessibleDescription(pista.getText());

        JPanel arriba = new JPanel(new BorderLayout(0, 10));
        arriba.setOpaque(false);
        arriba.add(filtros, BorderLayout.NORTH);
        arriba.add(franja, BorderLayout.SOUTH);

        JPanel centro = new JPanel(new BorderLayout(0, 8));
        centro.setOpaque(false);
        centro.add(arriba, BorderLayout.NORTH);
        centro.add(new JScrollPane(tabla), BorderLayout.CENTER);
        centro.add(resumen, BorderLayout.SOUTH);
        raiz.add(centro, BorderLayout.CENTER);

        JButton abrirPdf = Tema.primario("Abrir PDF");
        JButton abrirCarpeta = Tema.secundario("Abrir carpeta");
        JButton regenerar = Tema.secundario("Regenerar PDF…");
        JButton quitar = Tema.peligro("Quitar del historial");
        tabla.getAccessibleContext().setAccessibleName("Facturas generadas");
        // Los botones solo se pueden pulsar con una factura elegida: así se ve qué se puede hacer.
        List<JButton> conFactura = List.of(abrirPdf, abrirCarpeta, regenerar, quitar);
        conFactura.forEach(boton -> boton.setEnabled(false));
        tabla.getSelectionModel().addListSelectionListener(evento ->
                conFactura.forEach(boton -> boton.setEnabled(tabla.getSelectedRow() >= 0)));
        abrirPdf.addActionListener(evento -> conSeleccion(f -> Avisos.abrir(raiz, f.pdf())));
        abrirCarpeta.addActionListener(evento -> conSeleccion(f -> Avisos.abrir(raiz, f.pdf().getParent())));
        regenerar.addActionListener(evento -> conSeleccion(this::regenerar));
        quitar.addActionListener(evento -> conSeleccion(this::quitar));
        regenerar.setToolTipText("Vuelve a hacer el PDF con los datos actuales del cliente y de tu empresa.");
        raiz.add(Tema.fila(FlowLayout.LEFT, abrirPdf, abrirCarpeta, regenerar, quitar), BorderLayout.SOUTH);

        espera.setRepeats(false);
        DocumentListener alEscribir = new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                espera.restart();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                espera.restart();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                espera.restart();
            }
        };
        cliente.getDocument().addDocumentListener(alEscribir);
        numero.getDocument().addDocumentListener(alEscribir);
        fecha.getDocument().addDocumentListener(alEscribir);
        Tema.alAbrirFila(tabla, () -> conSeleccion(f -> Avisos.abrir(raiz, f.pdf())));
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
            List<FacturaGuardada> facturas = contexto.facturas.buscar(cliente.getText(), numero.getText(),
                    fecha.getText());
            boolean filtrando = !(cliente.getText() + numero.getText() + fecha.getText()).isBlank();
            modelo.vacia(filtrando ? "Ninguna factura coincide con la búsqueda."
                    : "Aún no hay facturas. Se guardan aquí al generarlas en «Facturar el mes».");
            modelo.filas(facturas);
            BigDecimal suma = facturas.stream().map(FacturaGuardada::total).reduce(BigDecimal.ZERO, BigDecimal::add);
            resumen.setText(facturas.size() + (facturas.size() == 1 ? " factura" : " facturas")
                    + "  ·  total a cobrar " + Reglas.euros(suma));
            Tema.avisar(franja, null, null, null);
        } catch (SQLException e) {
            Tema.avisar(franja, "No se puede leer el historial: " + e.getMessage(), Tema.FONDO_ERROR, Tema.TEXTO_ERROR);
        }
    }

    private void conSeleccion(java.util.function.Consumer<FacturaGuardada> accion) {
        FacturaGuardada elegida = modelo.seleccionada(tabla);
        if (elegida == null) {
            Avisos.info(raiz, "Elige primero una factura de la tabla.");
            return;
        }
        accion.accept(elegida);
    }

    private void regenerar(FacturaGuardada factura) {
        JComboBox<FormaPago> forma = new JComboBox<>(FormaPago.values());
        forma.setSelectedItem(factura.formaPago() == null ? contexto.ajustes.formaPago() : factura.formaPago());
        JPanel pregunta = new JPanel(new BorderLayout(0, 10));
        pregunta.add(new JLabel("<html>Se vuelve a hacer el PDF de la factura <b>" + factura.numero()
                + "</b> con los datos <b>actuales</b> del cliente y de tu empresa.<br>"
                + "Se mantienen el número, la fecha (" + factura.fecha().format(ModeloTabla.FECHA)
                + "), el concepto y los importes.<br>"
                + "El PDF que hay ahora se sustituye.</html>"), BorderLayout.NORTH);
        pregunta.add(Tema.fila(FlowLayout.LEFT, Tema.rotulo("Forma de pago", forma, 0), forma), BorderLayout.CENTER);
        // Sustituye un PDF ya emitido: lo que se elige con Intro es «Cancelar».
        Object[] opciones = {"Regenerar", "Cancelar"};
        int respuesta = JOptionPane.showOptionDialog(raiz, pregunta, "Regenerar PDF", JOptionPane.DEFAULT_OPTION,
                JOptionPane.QUESTION_MESSAGE, null, opciones, opciones[1]);
        if (respuesta != 0) {
            return;
        }
        FormaPago elegida = (FormaPago) forma.getSelectedItem();
        EnSegundoPlano.hacer(raiz, "No se pudo regenerar la factura " + factura.numero() + ".",
                () -> contexto.facturacion.regenerar(factura, elegida, contexto.ajustes.carpetaFacturas()),
                hecha -> {
                    cargar();
                    if (Avisos.confirmarSeguir(raiz, "PDF de la factura " + hecha.numero() + " regenerado:\n"
                            + hecha.pdf(), "Abrirlo")) {
                        Avisos.abrir(raiz, hecha.pdf());
                    }
                }, null);
    }

    private void quitar(FacturaGuardada factura) {
        if (!Avisos.confirmar(raiz, "¿Quitar la factura " + factura.numero() + " del historial?\n"
                + "El PDF no se borra; podrás volver a generarla desde «Facturar el mes».", "Quitar")) {
            return;
        }
        try {
            contexto.facturas.eliminar(factura.id());
            cargar();
        } catch (SQLException e) {
            Avisos.error(raiz, "No se pudo quitar la factura.", e);
        }
    }
}
