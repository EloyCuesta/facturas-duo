package com.facturas.vista;

import com.facturas.dominio.FacturaGuardada;
import com.facturas.dominio.FormaPago;
import com.facturas.dominio.Reglas;
import com.facturas.servicio.Facturacion;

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
import java.awt.CardLayout;
import java.awt.FlowLayout;
import java.awt.event.KeyEvent;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

/** Las facturas ya generadas: buscar, abrir, regenerar y eliminar, de una en una o marcando varias. */
final class PantallaHistorial implements Pantalla {
    /** Los dos juegos de botones de abajo: los de la factura elegida y los de marcar varias. */
    private static final String UNA = "una";
    private static final String VARIAS = "varias";
    /** Las que se nombran antes de eliminar o si fallan; de las demás solo se dice cuántas son. */
    private static final int MAXIMO_EN_LISTA = 10;

    private final Contexto contexto;
    private final JPanel raiz = Tema.pantalla();
    private final JTextField cliente = Tema.campo(16);
    private final JTextField numero = Tema.campo(8);
    private final JTextField fecha = Tema.campo(10);
    private final ModeloTabla<FacturaGuardada> modelo = new ModeloTabla<FacturaGuardada>()
            .casillas("Eliminar", FacturaGuardada::id)
            .columna("Nº", String.class, FacturaGuardada::numero, 50)
            .columna("Fecha", LocalDate.class, FacturaGuardada::fecha, 90)
            .columna("Cliente", String.class, FacturaGuardada::clienteNombre, 200)
            .columna("Concepto", String.class, FacturaGuardada::concepto, 150)
            .columna("Base", BigDecimal.class, FacturaGuardada::base, 80)
            .columna("IVA", BigDecimal.class, FacturaGuardada::iva, 75)
            .columna("Total", BigDecimal.class, FacturaGuardada::total, 85)
            .columna("Pago", String.class, f -> f.formaPago() == null ? "—" : f.formaPago().etiqueta(), 100)
            .columna("PDF", String.class, f -> Files.exists(f.pdf()) ? "Sí" : "No está", 60);
    private final JTable tabla = modelo.crearTabla(f -> modelo.marcada(f) ? Tema.FONDO_ERROR : null);
    private final JLabel resumen = Tema.ayuda(" ");
    private final JLabel franja = Tema.franja();
    private final CardLayout modos = new CardLayout();
    private final JPanel botones = new JPanel(modos);
    private final JButton eliminarVarias = Tema.secundario("Eliminar varias…");
    private final JButton eliminarMarcadas = Tema.peligro("Eliminar facturas");
    private final JButton marcarTodas = Tema.secundario("Marcar todas");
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
        JButton eliminar = Tema.peligro("Eliminar");
        tabla.getAccessibleContext().setAccessibleName("Facturas generadas");
        // Los botones solo se pueden pulsar con una factura elegida: así se ve qué se puede hacer.
        List<JButton> conFactura = List.of(abrirPdf, abrirCarpeta, regenerar, eliminar);
        conFactura.forEach(boton -> boton.setEnabled(false));
        tabla.getSelectionModel().addListSelectionListener(evento ->
                conFactura.forEach(boton -> boton.setEnabled(tabla.getSelectedRow() >= 0)));
        abrirPdf.addActionListener(evento -> conSeleccion(f -> Avisos.abrir(raiz, f.pdf())));
        abrirCarpeta.addActionListener(evento -> conSeleccion(f -> Avisos.abrir(raiz, f.pdf().getParent())));
        regenerar.addActionListener(evento -> conSeleccion(this::regenerar));
        eliminar.addActionListener(evento -> conSeleccion(f -> eliminar(List.of(f))));
        regenerar.setToolTipText("Vuelve a hacer el PDF con los datos actuales del cliente y de tu empresa.");
        eliminar.setToolTipText("La quita del historial y aparta su PDF, para poder generarla otra vez.");
        eliminarVarias.setToolTipText("Saca una casilla en cada factura para marcar las que quieres eliminar.");

        // Mientras se marcan varias, estos botones ocupan el sitio de los de una sola factura.
        JButton cancelar = Tema.secundario("Cancelar");
        eliminarVarias.addActionListener(evento -> {
            marcando(true);
            tabla.requestFocusInWindow();
        });
        cancelar.addActionListener(evento -> {
            marcando(false);
            eliminarVarias.requestFocusInWindow();
        });
        marcarTodas.addActionListener(evento -> modelo.marcarTodas(!modelo.todasMarcadas()));
        eliminarMarcadas.addActionListener(evento -> eliminar(modelo.marcadas()));
        modelo.alMarcar(this::refrescar);
        botones.setOpaque(false);
        botones.add(Tema.fila(FlowLayout.LEFT, abrirPdf, abrirCarpeta, regenerar, eliminar, eliminarVarias), UNA);
        botones.add(Tema.fila(FlowLayout.LEFT, eliminarMarcadas, marcarTodas, cancelar), VARIAS);
        raiz.add(botones, BorderLayout.SOUTH);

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
        Tema.alAbrirFila(tabla, () -> {
            if (!modelo.marcando()) {
                conSeleccion(f -> Avisos.abrir(raiz, f.pdf()));
            }
        });
    }

    @Override
    public JComponent componente() {
        return raiz;
    }

    @Override
    public void alMostrar() {
        marcando(false); // al volver de otra pantalla no quedan facturas marcadas de antes
    }

    private void cargar() {
        try {
            List<FacturaGuardada> facturas = contexto.facturas.buscar(cliente.getText(), numero.getText(),
                    fecha.getText());
            boolean filtrando = !(cliente.getText() + numero.getText() + fecha.getText()).isBlank();
            modelo.vacia(filtrando ? "Ninguna factura coincide con la búsqueda."
                    : "Aún no hay facturas. Se guardan aquí al generarlas en «Facturar el mes».");
            modelo.filas(facturas);
            eliminarVarias.setEnabled(!facturas.isEmpty());
            refrescar();
            Tema.avisar(franja, modelo.marcando() ? "Marca con un clic las facturas que quieres eliminar. "
                    + "No se elimina ninguna hasta que pulses el botón rojo." : null, Tema.FONDO_AVISO, Tema.TEXTO_AVISO);
        } catch (SQLException e) {
            Tema.avisar(franja, "No se puede leer el historial: " + e.getMessage(), Tema.FONDO_ERROR, Tema.TEXTO_ERROR);
        }
    }

    /** El recuento de debajo de la tabla y los botones, según las facturas que se ven y las marcadas. */
    private void refrescar() {
        List<FacturaGuardada> visibles = modelo.filas();
        List<FacturaGuardada> marcadas = modelo.marcadas();
        String texto = cuantas(visibles.size()) + "  ·  total a cobrar " + Reglas.euros(suma(visibles));
        if (modelo.marcando()) {
            long escondidas = marcadas.size() - visibles.stream().filter(modelo::marcada).count();
            texto += "  ·  " + marcadas.size() + (marcadas.size() == 1 ? " marcada (" : " marcadas (")
                    + Reglas.euros(suma(marcadas)) + ")"
                    + (escondidas > 0 ? ", " + escondidas + " fuera de esta búsqueda" : "");
        }
        resumen.setText(texto);
        eliminarMarcadas.setText("Eliminar " + (marcadas.isEmpty() ? "facturas" : cuantas(marcadas.size())));
        eliminarMarcadas.setEnabled(!marcadas.isEmpty());
        marcarTodas.setText(modelo.todasMarcadas() ? "Desmarcar todas" : "Marcar todas");
        marcarTodas.setEnabled(!visibles.isEmpty());
    }

    /** Saca las casillas para marcar varias facturas, o vuelve a los botones de una sola. */
    private void marcando(boolean siNo) {
        modelo.marcando(siNo);
        tabla.clearSelection();
        modos.show(botones, siNo ? VARIAS : UNA);
        cargar();
    }

    private static String cuantas(int numero) {
        return numero + (numero == 1 ? " factura" : " facturas");
    }

    private static BigDecimal suma(List<FacturaGuardada> facturas) {
        return facturas.stream().map(FacturaGuardada::total).reduce(BigDecimal.ZERO, BigDecimal::add);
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

    // ---- eliminar ------------------------------------------------------------

    private void eliminar(List<FacturaGuardada> elegidas) {
        List<FacturaGuardada> facturas = elegidas.stream()
                .sorted(Comparator.comparing(FacturaGuardada::numero, ModeloTabla.NUMERICO)).toList();
        if (!Avisos.confirmar(raiz, preguntaEliminar(facturas), "Eliminar")) {
            return;
        }
        boolean varias = modelo.marcando();
        eliminarMarcadas.setEnabled(false);
        EnSegundoPlano.hacer(raiz, "No se han eliminado las facturas.", () -> {
            if (varias) {
                // Por si se ha marcado alguna de más: con «Restaurar copia…» vuelven al historial.
                contexto.copias.automatica();
            }
            return contexto.facturacion.eliminar(facturas);
        }, this::eliminadas, this::refrescar);
    }

    /** Cuáles son, qué pasa con ellas y cómo se vuelven a hacer. */
    static String preguntaEliminar(List<FacturaGuardada> facturas) {
        boolean una = facturas.size() == 1;
        return (una ? "¿Eliminar esta factura?" : "¿Eliminar estas " + facturas.size() + " facturas?") + "\n\n"
                + lista(facturas.stream().map(f -> "Nº " + f.numero() + "  ·  " + f.clienteNombre() + "  ·  "
                        + Reglas.euros(f.total())).toList())
                + (una ? "\n\nSe quita del historial y su PDF se guarda aparte, en la carpeta «"
                        : "\n\nSe quitan del historial y sus PDF se guardan aparte, en la carpeta «")
                + Facturacion.ELIMINADAS + "».\nDespués se puede" + (una ? "" : "n")
                + " volver a generar desde «Facturar el mes».";
    }

    private void eliminadas(List<Facturacion.Eliminada> resultado) {
        List<Facturacion.Eliminada> hechas = resultado.stream().filter(Facturacion.Eliminada::hecha).toList();
        List<Facturacion.Eliminada> fallidas = resultado.stream().filter(e -> !e.hecha()).toList();
        boolean seguir = modelo.marcando() && !fallidas.isEmpty();
        marcando(seguir);
        if (seguir) {
            // Las que no se han podido eliminar siguen marcadas, para volver a intentarlo.
            modelo.marcar(fallidas.stream().map(Facturacion.Eliminada::factura).toList(), true);
        }
        if (!hechas.isEmpty()) {
            Tema.avisar(franja, avisoEliminadas(hechas), Tema.FONDO_BIEN, Tema.TEXTO_BIEN);
        }
        if (!fallidas.isEmpty()) {
            Avisos.atencion(raiz, "Sin eliminar: " + cuantas(fallidas.size()) + ". Siguen en el historial.\n\n"
                    + lista(fallidas.stream().map(e -> "Nº " + e.factura().numero() + ": " + e.error()).toList()));
        }
    }

    /** Qué se ha hecho y qué toca ahora, para la franja verde. */
    static String avisoEliminadas(List<Facturacion.Eliminada> hechas) {
        boolean una = hechas.size() == 1;
        long apartados = hechas.stream().filter(e -> e.pdf() != null).count();
        return (una ? "Eliminada la factura " + Tema.html(hechas.get(0).factura().numero()) + "."
                : "Eliminadas " + cuantas(hechas.size()) + ".")
                + (apartados == 0 ? "" : (apartados == 1 ? " Su PDF está" : " Sus PDF están")
                        + " en la carpeta «" + Facturacion.ELIMINADAS + "».")
                + "<br>Para volver a generar" + (una ? "la" : "las") + ", corrige y guarda el Excel y ve a «Facturar el mes»: "
                + "solo se " + (una ? "generará esa." : "generarán esas.");
    }

    private static String lista(List<String> lineas) {
        String primeras = String.join("\n", lineas.subList(0, Math.min(lineas.size(), MAXIMO_EN_LISTA)));
        return lineas.size() <= MAXIMO_EN_LISTA ? primeras
                : primeras + "\n… y " + (lineas.size() - MAXIMO_EN_LISTA) + " más";
    }
}
