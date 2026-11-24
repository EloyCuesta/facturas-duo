package com.facturas.vista;

import com.facturas.datos.BaseDatos;
import com.facturas.datos.BaseDatos.Configuracion;
import com.facturas.servicio.Ajustes;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.ExecutionException;

/**
 * El servidor, el usuario y la contraseña de MySQL. Antes solo se cambiaban con
 * variables de entorno, algo que con el .exe instalado no se puede hacer a mano.
 * Solo se guarda si conecta.
 */
final class DialogoConexion extends JDialog {
    private final JTextField servidor = Tema.campo(22);
    private final JTextField usuario = Tema.campo(16);
    private final JPasswordField contrasena = Tema.contrasena(16);
    private final JLabel estado = new JLabel(" ");
    private final JButton probar = Tema.secundario("Probar");
    private final JButton guardar = Tema.primario("Guardar");
    private Configuracion guardada;

    private DialogoConexion(Window padre, Configuracion actual) {
        super(padre, "Conexión con MySQL", ModalityType.APPLICATION_MODAL);

        servidor.setText(actual.servidor());
        usuario.setText(actual.usuario());
        contrasena.setText(actual.contrasena());

        Formulario formulario = new Formulario()
                .campo("Servidor", servidor, "Nombre o IP y puerto. Si MySQL está en este equipo: localhost:3306.")
                .campo("Usuario", usuario)
                .campo("Contraseña", contrasena, "Se guarda en este equipo, en los ajustes de tu usuario de Windows.");
        List<String> mandan = Configuracion.variablesQueMandan();
        if (!mandan.isEmpty()) {
            boolean una = mandan.size() == 1;
            JLabel aviso = Tema.ayuda("<html><b>Ojo:</b> " + (una ? "está puesta " : "están puestas ")
                    + Tema.html(String.join(" y ", mandan)) + (una ? ", que manda" : ", que mandan")
                    + " sobre lo que guardes aquí.</html>");
            aviso.setForeground(Tema.TEXTO_AVISO);
            formulario.entero(aviso);
        }
        formulario.entero(estado);

        JPanel tarjeta = Tema.tarjeta();
        tarjeta.setLayout(new BorderLayout());
        tarjeta.add(formulario, BorderLayout.CENTER);

        JButton cancelar = Tema.secundario("Cancelar");
        probar.addActionListener(evento -> intentar(false));
        guardar.addActionListener(evento -> intentar(true));
        cancelar.addActionListener(evento -> dispose());
        getRootPane().setDefaultButton(guardar);
        getRootPane().registerKeyboardAction(evento -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);

        JPanel contenido = new JPanel(new BorderLayout(0, 12));
        contenido.setBackground(Tema.FONDO);
        contenido.setBorder(BorderFactory.createEmptyBorder(16, 16, 12, 16));
        contenido.add(tarjeta, BorderLayout.CENTER);
        contenido.add(Tema.fila(FlowLayout.RIGHT, probar, cancelar, guardar), BorderLayout.SOUTH);
        setContentPane(contenido);

        pack();
        setMinimumSize(new Dimension(Math.max(520, getWidth()), getHeight()));
        setLocationRelativeTo(padre);
    }

    /**
     * Enseña el diálogo y, si se guarda una conexión que funciona, la recuerda y
     * la aplica a {@code db} en el momento.
     *
     * @return true si se cambió la conexión
     */
    static boolean cambiar(Component padre, BaseDatos db, Ajustes ajustes) {
        Window ventana = padre == null ? null
                : padre instanceof Window propia ? propia : SwingUtilities.getWindowAncestor(padre);
        DialogoConexion dialogo = new DialogoConexion(ventana, db.configuracion());
        dialogo.setVisible(true);
        if (dialogo.guardada == null) {
            return false;
        }
        ajustes.conexion(dialogo.guardada);
        db.cambiar(Configuracion.desdeEntorno(dialogo.guardada));
        return true;
    }

    private Configuracion leer() {
        return Configuracion.local(servidor.getText(), usuario.getText(), new String(contrasena.getPassword()));
    }

    /** Conecta en segundo plano con lo escrito (más las variables que manden) y, si va bien, guarda. */
    private void intentar(boolean yGuardar) {
        if (usuario.getText().isBlank()) {
            mostrar("Falta el usuario.", false);
            return;
        }
        Configuracion escrita = leer();
        Configuracion efectiva = Configuracion.desdeEntorno(escrita);
        ocupar(true);
        mostrar("Conectando con " + efectiva.servidor() + "…", true);
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws SQLException {
                new BaseDatos(efectiva).prepararEsquema();
                return null;
            }

            @Override
            protected void done() {
                ocupar(false);
                try {
                    get();
                    if (yGuardar) {
                        guardada = escrita;
                        dispose();
                    } else {
                        mostrar("Conecta bien. Pulsa «Guardar» para usarla.", true);
                    }
                } catch (ExecutionException e) {
                    Throwable causa = e.getCause() == null ? e : e.getCause();
                    mostrar("No conecta: " + causa.getMessage(), false);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }.execute();
    }

    private void ocupar(boolean siNo) {
        setCursor(siNo ? Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR) : Cursor.getDefaultCursor());
        probar.setEnabled(!siNo);
        guardar.setEnabled(!siNo);
        servidor.setEnabled(!siNo);
        usuario.setEnabled(!siNo);
        contrasena.setEnabled(!siNo);
    }

    private void mostrar(String texto, boolean bien) {
        estado.setForeground(bien ? Tema.TEXTO_BIEN : Tema.TEXTO_ERROR);
        estado.setText("<html><div style='width:380px'>" + Tema.html(texto) + "</div></html>");
        pack();
    }
}
