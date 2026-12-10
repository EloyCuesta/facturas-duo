package com.facturas.vista;

import com.facturas.datos.ClienteRepositorio;
import com.facturas.dominio.Cliente;
import com.facturas.dominio.ComprobacionClientes;
import com.facturas.dominio.Textos;
import com.facturas.importacion.ImportadorClientes;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.event.KeyEvent;
import java.io.File;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.function.Consumer;

/** Los clientes: buscar, dar de alta, editar e importar desde su Excel. */
final class PantallaClientes implements Pantalla {
    private final Contexto contexto;
    private final JPanel raiz = Tema.pantalla();
    private final JTextField buscar = Tema.campo(18);
    private final ModeloTabla<Cliente> modelo = new ModeloTabla<Cliente>()
            .columna("Nombre comercial", String.class, Cliente::nombreComercial, 170)
            .columna("Razón social", String.class, Cliente::razonSocial, 170)
            .columna("NIF", String.class, Cliente::nif, 90, 84)
            .columna("Dirección", String.class, Cliente::direccion, 180)
            .columna("CP", String.class, Cliente::codigoPostal, 55, 48)
            .columna("Localidad", String.class, Cliente::localidad, 110)
            .columna("Teléfono", String.class, Cliente::telefono, 90)
            .columna("Email", String.class, Cliente::email, 150);
    private final JTable tabla = modelo.crearTabla();
    private final JLabel resumen = Tema.ayuda(" ");
    private final JLabel franja = Tema.franja();
    private List<Cliente> todos = List.of();

    PantallaClientes(Contexto contexto) {
        this.contexto = contexto;
        JButton formato = Tema.secundario("Formato de las hojas");
        raiz.add(Tema.cabecera("Clientes",
                "En la hoja del mes, escribe cada cliente igual que aquí.", formato), BorderLayout.NORTH);

        JButton nuevo = Tema.primario("Nuevo cliente");
        JButton importar = Tema.secundario("Importar desde Excel…");
        nuevo.addActionListener(evento -> nuevo());
        importar.addActionListener(evento -> importar());
        formato.addActionListener(evento -> DialogoFormato.mostrar(raiz, contexto.ajustes));
        importar.setToolTipText("Lee las hojas «comercios» y «sociedades» y enseña qué va a cambiar antes de guardar.");
        formato.setToolTipText("Qué columnas tiene que tener cada hoja, y una plantilla de Excel para descargar.");

        JPanel barra = Tema.tarjeta();
        barra.setLayout(new BorderLayout(10, 0));
        barra.add(Tema.fila(FlowLayout.LEFT, Tema.rotulo("Buscar", buscar, KeyEvent.VK_B), buscar), BorderLayout.WEST);
        buscar.setToolTipText("Por nombre comercial, razón social, NIF o localidad. Da igual las tildes.");
        barra.add(Tema.fila(FlowLayout.RIGHT, importar, nuevo), BorderLayout.EAST);

        JPanel arriba = new JPanel(new BorderLayout(0, 10));
        arriba.setOpaque(false);
        arriba.add(barra, BorderLayout.NORTH);
        arriba.add(franja, BorderLayout.SOUTH);

        JPanel centro = new JPanel(new BorderLayout(0, 8));
        centro.setOpaque(false);
        centro.add(arriba, BorderLayout.NORTH);
        centro.add(new JScrollPane(tabla), BorderLayout.CENTER);
        centro.add(resumen, BorderLayout.SOUTH);
        raiz.add(centro, BorderLayout.CENTER);

        JButton editar = Tema.secundario("Editar");
        JButton duplicar = Tema.secundario("Duplicar");
        JButton eliminar = Tema.peligro("Eliminar");
        editar.addActionListener(evento -> conSeleccion(this::editar));
        duplicar.addActionListener(evento -> conSeleccion(this::duplicar));
        eliminar.addActionListener(evento -> conSeleccion(this::eliminar));
        duplicar.setToolTipText("Un cliente nuevo con los mismos datos menos el NIF, por ejemplo para otro local.");
        tabla.getAccessibleContext().setAccessibleName("Clientes");
        // Los botones solo se pueden pulsar con un cliente elegido: así se ve qué se puede hacer.
        List<JButton> conCliente = List.of(editar, duplicar, eliminar);
        conCliente.forEach(boton -> boton.setEnabled(false));
        tabla.getSelectionModel().addListSelectionListener(evento ->
                conCliente.forEach(boton -> boton.setEnabled(tabla.getSelectedRow() >= 0)));
        raiz.add(Tema.fila(FlowLayout.LEFT, editar, duplicar, eliminar), BorderLayout.SOUTH);

        buscar.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                filtrar();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                filtrar();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                filtrar();
            }
        });
        Tema.alAbrirFila(tabla, () -> conSeleccion(this::editar));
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
            todos = contexto.clientes.todos();
            Tema.avisar(franja, null, null, null);
        } catch (SQLException e) {
            todos = List.of();
            Tema.avisar(franja, "No se pueden leer los clientes: " + e.getMessage(), Tema.FONDO_ERROR, Tema.TEXTO_ERROR);
        }
        filtrar();
    }

    /** Busca sin tildes en nombre, razón social, NIF y localidad. */
    private void filtrar() {
        String texto = Textos.sinTildes(buscar.getText());
        List<Cliente> visibles = texto.isEmpty() ? todos : todos.stream()
                .filter(c -> Textos.sinTildes(String.join(" ", c.nombreComercial(), c.razonSocial(), c.nif(),
                        c.localidad())).contains(texto))
                .toList();
        modelo.vacia(todos.isEmpty()
                ? "Aún no hay clientes. Pulsa «Nuevo cliente» o «Importar desde Excel…»."
                : "Ningún cliente coincide con «" + buscar.getText().trim() + "».");
        modelo.filas(visibles);
        resumen.setText(visibles.size() == todos.size()
                ? todos.size() + (todos.size() == 1 ? " cliente" : " clientes")
                : visibles.size() + " de " + todos.size() + " clientes");
    }

    private void conSeleccion(java.util.function.Consumer<Cliente> accion) {
        Cliente elegido = modelo.seleccionada(tabla);
        if (elegido == null) {
            Avisos.info(raiz, "Elige primero un cliente de la tabla.");
            return;
        }
        accion.accept(elegido);
    }

    private void nuevo() {
        abrir("Nuevo cliente", null);
    }

    private void editar(Cliente cliente) {
        abrir("Editar cliente", cliente);
    }

    private void duplicar(Cliente cliente) {
        // Una copia para otro local del mismo dueño: todo igual menos el NIF, que es único.
        abrir("Nuevo cliente (copia)", cliente.conId(0).conNif(""));
    }

    private void abrir(String titulo, Cliente cliente) {
        Cliente guardado = new DialogoCliente(SwingUtilities.getWindowAncestor(raiz), titulo, cliente,
                contexto.clientes::guardar).mostrar();
        if (guardado != null) {
            cargar();
            seleccionar(guardado.id());
        }
    }

    private void seleccionar(int id) {
        for (int i = 0; i < tabla.getRowCount(); i++) {
            if (modelo.fila(tabla.convertRowIndexToModel(i)).id() == id) {
                tabla.setRowSelectionInterval(i, i);
                tabla.scrollRectToVisible(tabla.getCellRect(i, 0, true));
                return;
            }
        }
    }

    private void eliminar(Cliente cliente) {
        if (!Avisos.confirmar(raiz, "¿Eliminar a «" + cliente.nombreComercial() + "»?\n"
                + "Sus facturas se quedan en el historial, pero ya no se podrán regenerar.", "Eliminar")) {
            return;
        }
        try {
            contexto.clientes.eliminar(cliente.id());
            cargar();
        } catch (SQLException e) {
            Avisos.error(raiz, "No se pudo eliminar el cliente.", e);
        }
    }

    private void importar() {
        JFileChooser selector = new JFileChooser();
        Path ultima = contexto.ajustes.ultimaCarpetaHojas();
        if (ultima != null) {
            selector.setCurrentDirectory(ultima.toFile());
        }
        selector.setDialogTitle("Excel de clientes (hojas «comercios» y «sociedades»)");
        selector.setFileFilter(new FileNameExtensionFilter("Hojas de cálculo (*.xlsx, *.xls, *.ods)",
                "xlsx", "xls", "ods"));
        if (selector.showOpenDialog(raiz) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File archivo = selector.getSelectedFile();
        contexto.ajustes.ultimaCarpetaHojas(archivo.toPath().getParent());
        EnSegundoPlano.hacer(raiz, "No se pudieron leer los clientes de " + archivo.getName() + ".", () -> {
            ImportadorClientes.ClientesLeidos leidos = new ImportadorClientes().leer(archivo);
            return new Comprobado(leidos, contexto.clientes.comprobar(leidos.leidos()));
        }, comprobado -> confirmarEImportar(raiz, contexto, archivo.getName(), comprobado, this::importados), null);
    }

    /** Lo leído de la hoja y lo que pasaría al importarlo. */
    record Comprobado(ImportadorClientes.ClientesLeidos leidos, List<ComprobacionClientes.Resultado> resultados) {
    }

    /**
     * Enseña la comprobación y, si se confirma, importa. Lo usan Clientes y Facturar
     * (cuando el Excel del mes trae también las hojas de clientes).
     */
    static void confirmarEImportar(Component padre, Contexto contexto, String origen, Comprobado comprobado,
                                   Consumer<ClienteRepositorio.Importacion> alTerminar) {
        if (comprobado.leidos().leidos().isEmpty() && comprobado.leidos().omitidas() == 0) {
            Avisos.atencion(padre, "Las hojas de clientes de " + origen + " están vacías.");
            return;
        }
        if (!DialogoImportarClientes.confirmar(padre, origen, comprobado.leidos(), comprobado.resultados())) {
            return;
        }
        EnSegundoPlano.hacer(padre, "No se pudieron importar los clientes de " + origen + ".",
                () -> contexto.clientes.importar(comprobado.leidos().leidos(), comprobado.leidos().omitidas()),
                alTerminar, null);
    }

    private void importados(ClienteRepositorio.Importacion resultado) {
        cargar();
        Avisos.info(raiz, resumenImportacion(resultado));
    }

    static String resumenImportacion(ClienteRepositorio.Importacion resultado) {
        String mensaje = "Clientes nuevos: " + resultado.creados()
                + "\nClientes actualizados: " + resultado.actualizados()
                + "\nSin cambios: " + resultado.sinCambios();
        if (resultado.omitidos() > 0) {
            mensaje += "\nFilas que no se han importado (sin nombre, sin NIF o NIF repetido): " + resultado.omitidos();
        }
        return mensaje;
    }
}
