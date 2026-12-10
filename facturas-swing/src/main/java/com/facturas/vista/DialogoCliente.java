package com.facturas.vista;

import com.facturas.dominio.Cliente;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.sql.SQLException;

/**
 * Alta y edición de un cliente. El nombre comercial y la razón social van por
 * separado: antes el diálogo los igualaba y, al editar un comercio importado,
 * se perdía la razón social que sale en la factura.
 */
final class DialogoCliente extends JDialog {
    @FunctionalInterface
    interface Guardar {
        Cliente guardar(Cliente cliente) throws SQLException;
    }

    private final JTextField nombreComercial = Tema.campo(28);
    private final JTextField razonSocial = Tema.campo(28);
    private final JTextField nif = Tema.campo(14);
    private final JTextField direccion = Tema.campo(28);
    private final JTextField codigoPostal = Tema.campo(8);
    private final JTextField localidad = Tema.campo(20);
    private final JTextField telefono = Tema.campo(14);
    private final JTextField email = Tema.campo(24);
    private final int id;
    private final Guardar guardar;
    private Cliente guardado;

    DialogoCliente(Window padre, String titulo, Cliente cliente, Guardar guardar) {
        super(padre, titulo, ModalityType.APPLICATION_MODAL);
        this.id = cliente == null ? 0 : cliente.id();
        this.guardar = guardar;

        Formulario formulario = new Formulario()
                .campo("Nombre comercial *", nombreComercial, "El rótulo del negocio; sale en «Nombre comercial».")
                .campo("Razón social", razonSocial, "Sale en «Nombre:». Si la dejas vacía, se usa el nombre comercial.")
                .campo("NIF / CIF *", nif)
                .campo("Dirección *", direccion)
                .campo("Código postal *", codigoPostal)
                .campo("Localidad *", localidad)
                .campo("Teléfono", telefono)
                .campo("Email", email);
        JPanel tarjeta = Tema.tarjeta();
        tarjeta.setLayout(new BorderLayout(0, 8));
        tarjeta.add(formulario, BorderLayout.CENTER);
        tarjeta.add(Tema.ayuda("* Obligatorio: sale en la factura."), BorderLayout.SOUTH);

        JButton aceptar = Tema.primario("Guardar");
        JButton cancelar = Tema.secundario("Cancelar");
        aceptar.addActionListener(evento -> aceptar());
        cancelar.addActionListener(evento -> dispose());
        getRootPane().setDefaultButton(aceptar);
        getRootPane().registerKeyboardAction(evento -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);

        JPanel contenido = new JPanel(new BorderLayout(0, 12));
        contenido.setBackground(Tema.FONDO);
        contenido.setBorder(BorderFactory.createEmptyBorder(16, 16, 12, 16));
        contenido.add(tarjeta, BorderLayout.CENTER);
        contenido.add(Tema.fila(FlowLayout.RIGHT, cancelar, aceptar), BorderLayout.SOUTH);
        setContentPane(contenido);

        if (cliente != null) {
            nombreComercial.setText(cliente.nombreComercial());
            razonSocial.setText(cliente.razonSocial().equals(cliente.nombreComercial()) ? "" : cliente.razonSocial());
            nif.setText(cliente.nif());
            direccion.setText(cliente.direccion());
            codigoPostal.setText(cliente.codigoPostal());
            localidad.setText(cliente.localidad());
            telefono.setText(cliente.telefono());
            email.setText(cliente.email());
        }
        pack();
        setMinimumSize(getSize());
        setLocationRelativeTo(padre);
    }

    /** Muestra el diálogo y devuelve el cliente guardado, o null si se canceló. */
    Cliente mostrar() {
        setVisible(true);
        return guardado;
    }

    private void aceptar() {
        String falta = nombreComercial.getText().isBlank() ? "el nombre comercial"
                : nif.getText().isBlank() ? "el NIF"
                : direccion.getText().isBlank() ? "la dirección"
                : codigoPostal.getText().isBlank() ? "el código postal"
                : localidad.getText().isBlank() ? "la localidad"
                : null;
        if (falta != null) {
            Avisos.atencion(this, "Falta " + falta + ": sale en la factura.");
            return;
        }
        String nombre = nombreComercial.getText().trim();
        String razon = razonSocial.getText().isBlank() ? nombre : razonSocial.getText().trim();
        Cliente cliente = new Cliente(id, nombre, razon, nif.getText(), direccion.getText(),
                codigoPostal.getText(), localidad.getText(), telefono.getText(), email.getText());
        try {
            guardado = guardar.guardar(cliente);
            dispose();
        } catch (SQLException e) {
            Avisos.error(this, "No se pudo guardar el cliente.", e);
        }
    }
}
