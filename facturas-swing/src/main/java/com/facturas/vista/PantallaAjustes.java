package com.facturas.vista;

import com.facturas.dominio.FormaPago;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingWorker;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.FlowLayout;
import java.sql.SQLException;
import java.util.concurrent.ExecutionException;

/** Lo que se recuerda entre una vez y otra, y cómo está la conexión. Se guarda al momento. */
final class PantallaAjustes implements Pantalla {
    private final Contexto contexto;
    private final JPanel raiz = Tema.pantalla();
    private final SelectorCarpeta carpeta;
    private final JComboBox<FormaPago> formaPago = new JComboBox<>(FormaPago.values());
    private final JCheckBox abrirCarpeta = new JCheckBox("Abrir la carpeta al terminar de generar");
    private final JLabel conexion = new JLabel();
    private final JLabel estado = new JLabel(" ");
    private final JLabel letra = new JLabel();
    private final JButton probar = Tema.secundario("Probar conexión");
    private final JButton cambiar = Tema.secundario("Cambiar…");

    PantallaAjustes(Contexto contexto) {
        this.contexto = contexto;
        this.carpeta = new SelectorCarpeta(contexto.ajustes, true);
        raiz.add(Tema.cabecera("Ajustes", "Los cambios se guardan al momento."), BorderLayout.NORTH);

        probar.addActionListener(evento -> probar());
        cambiar.addActionListener(evento -> cambiarConexion());
        abrirCarpeta.setOpaque(false);

        Formulario facturas = new Formulario()
                .campo("Carpeta de las facturas", carpeta,
                        "Ahí se guardan los PDF, con el nombre factura_<número>.pdf.")
                .campo("Forma de pago habitual", formaPago,
                        "La que aparece elegida al facturar. Con transferencia no se marca ninguna casilla.")
                .campo("", abrirCarpeta);
        Formulario sistema = new Formulario()
                .campo("Base de datos", Tema.fila(FlowLayout.LEFT, conexion, probar, cambiar),
                        "Servidor, usuario y contraseña de MySQL. Las variables FACTURAS_DB_*, si las hay, mandan.")
                .campo("", estado)
                .campo("Letra de las facturas", letra);

        JPanel tarjetas = new JPanel(new BorderLayout(0, 14));
        tarjetas.setOpaque(false);
        tarjetas.add(conTitulo("Facturas", facturas), BorderLayout.NORTH);
        tarjetas.add(conTitulo("Sistema", sistema), BorderLayout.CENTER);
        JPanel arriba = new JPanel(new BorderLayout());
        arriba.setOpaque(false);
        arriba.add(tarjetas, BorderLayout.NORTH);
        raiz.add(arriba, BorderLayout.CENTER);

        formaPago.addActionListener(evento -> contexto.ajustes.formaPago((FormaPago) formaPago.getSelectedItem()));
        abrirCarpeta.addActionListener(evento -> contexto.ajustes.abrirCarpetaAlTerminar(abrirCarpeta.isSelected()));
    }

    private static JPanel conTitulo(String titulo, JComponent contenido) {
        JPanel tarjeta = Tema.tarjeta();
        tarjeta.setLayout(new BorderLayout(0, 10));
        tarjeta.add(Tema.seccion(titulo), BorderLayout.NORTH);
        tarjeta.add(contenido, BorderLayout.CENTER);
        return tarjeta;
    }

    @Override
    public JComponent componente() {
        return raiz;
    }

    @Override
    public void alMostrar() {
        carpeta.refrescar();
        formaPago.setSelectedItem(contexto.ajustes.formaPago());
        abrirCarpeta.setSelected(contexto.ajustes.abrirCarpetaAlTerminar());
        conexion.setText(contexto.db.configuracion().descripcion());
        String fuente = contexto.facturacion.generador().tipografia().nombre();
        letra.setText(switch (fuente) {
            case "Calibri" -> "Calibri, la del modelo.";
            case "Carlito" -> "Carlito (no está Calibri; tiene sus mismas medidas).";
            default -> "<html>" + fuente + ": no se encuentra Calibri ni Carlito, "
                    + "<b>las facturas no quedarán como el modelo</b>.</html>";
        });
    }

    /** En segundo plano: si MySQL no contesta, la ventana no se queda congelada mientras espera. */
    private void probar() {
        probar.setEnabled(false);
        cambiar.setEnabled(false);
        estado.setForeground(Tema.TEXTO_SUAVE);
        estado.setText("Conectando…");
        raiz.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        new SwingWorker<Integer, Void>() {
            @Override
            protected Integer doInBackground() throws SQLException {
                contexto.db.prepararEsquema();
                return contexto.clientes.contar();
            }

            @Override
            protected void done() {
                raiz.setCursor(Cursor.getDefaultCursor());
                probar.setEnabled(true);
                cambiar.setEnabled(true);
                try {
                    int clientes = get();
                    estado.setForeground(Tema.TEXTO_BIEN);
                    estado.setText("Conectado. Hay " + clientes + (clientes == 1 ? " cliente." : " clientes."));
                } catch (ExecutionException e) {
                    Throwable causa = e.getCause() == null ? e : e.getCause();
                    estado.setForeground(Tema.TEXTO_ERROR);
                    estado.setText("<html>No se puede conectar: " + Tema.html(causa.getMessage()) + "</html>");
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }.execute();
    }

    private void cambiarConexion() {
        if (DialogoConexion.cambiar(raiz, contexto.db, contexto.ajustes)) {
            conexion.setText(contexto.db.configuracion().descripcion());
            probar();
        }
    }
}
