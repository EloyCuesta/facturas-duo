package com.facturas.vista;

import com.facturas.dominio.ComprobacionClientes;
import com.facturas.dominio.ComprobacionClientes.Resultado;
import com.facturas.dominio.ComprobacionClientes.Tipo;
import com.facturas.importacion.ImportadorClientes;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Antes de importar clientes se enseña qué va a pasar con cada fila: nuevos, qué
 * cambia en los que ya existían, filas que no se importan y por qué, y lo que
 * conviene revisar (NIF con la letra mal, sin dirección, dos clientes con el mismo
 * nombre…). Hasta que no se pulsa «Importar» no se guarda nada.
 */
final class DialogoImportarClientes extends JDialog {
    /** Una fila de la tabla: un cliente leído o una fila que no se importa. */
    record Fila(String donde, String nombre, String nif, String que, String detalle, Color fondo, boolean importa) {
        boolean interesa() {
            return importa || fondo != null;
        }
    }

    private final ModeloTabla<Fila> modelo = new ModeloTabla<Fila>()
            .columna("Hoja y fila", String.class, Fila::donde, 110)
            .columna("Cliente", String.class, Fila::nombre, 190)
            .columna("NIF", String.class, Fila::nif, 90)
            .columna("Qué pasa", String.class, Fila::que, 100)
            .columna("Detalle", String.class, Fila::detalle, 420);
    private final List<Fila> filas;
    private final JCheckBox soloInteresantes = new JCheckBox("Ver solo lo que cambia o hay que revisar", true);
    private boolean aceptado;

    private DialogoImportarClientes(Component padre, String origen, ImportadorClientes.ClientesLeidos leidos,
                                    List<Resultado> resultados) {
        super(SwingUtilities.getWindowAncestor(padre), "Importar clientes", ModalityType.APPLICATION_MODAL);
        this.filas = filas(leidos, resultados);

        long nuevos = contar(resultados, Tipo.NUEVO);
        long actualizados = contar(resultados, Tipo.ACTUALIZA);
        long iguales = contar(resultados, Tipo.SIN_CAMBIOS);
        long noSeImportan = contar(resultados, Tipo.REPETIDO) + leidos.omitidas();
        long conAvisos = resultados.stream().filter(r -> r.seGuarda() && r.tieneAvisos()).count();

        JLabel resumen = Tema.seccion(nuevos + " nuevos  ·  " + actualizados + " se actualizan  ·  " + iguales
                + " sin cambios  ·  " + noSeImportan + " filas no se importan");
        JLabel ayuda = Tema.ayuda("<html>" + Tema.html(origen) + ". Se reconoce a cada cliente por el NIF; "
                + "una celda vacía no borra lo que ya tenía. Nada se guarda hasta pulsar «Importar». "
                + "Si un detalle no cabe, deja el ratón encima para leerlo entero.</html>");
        JLabel franja = Tema.franja();
        List<String> avisos = new ArrayList<>(leidos.avisos().stream().map(Tema::html).toList());
        if (conAvisos > 0) {
            avisos.add(conAvisos + (conAvisos == 1 ? " cliente tiene" : " clientes tienen")
                    + " algo que revisar (en amarillo). Se importan igual; corrígelo en el Excel o luego en Clientes.");
        }
        Tema.avisar(franja, avisos.isEmpty() ? null : String.join("<br>", avisos), Tema.FONDO_AVISO,
                Tema.TEXTO_AVISO);

        JPanel arriba = new JPanel(new BorderLayout(0, 6));
        arriba.setOpaque(false);
        arriba.add(resumen, BorderLayout.NORTH);
        arriba.add(ayuda, BorderLayout.CENTER);
        arriba.add(franja, BorderLayout.SOUTH);

        JTable tabla = modelo.crearTabla(Fila::fondo);
        JScrollPane desplazable = new JScrollPane(tabla);
        desplazable.setPreferredSize(new Dimension(980, 380));

        long seGuardan = nuevos + actualizados;
        JButton importar = Tema.primario(seGuardan == 0 ? "Importar"
                : seGuardan == 1 ? "Importar 1 cliente" : "Importar " + seGuardan + " clientes");
        importar.setEnabled(seGuardan > 0);
        JButton cancelar = Tema.secundario(seGuardan == 0 ? "Cerrar" : "Cancelar");
        importar.addActionListener(evento -> {
            aceptado = true;
            dispose();
        });
        cancelar.addActionListener(evento -> dispose());
        soloInteresantes.setOpaque(false);
        soloInteresantes.addActionListener(evento -> filtrar());
        getRootPane().registerKeyboardAction(evento -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);

        JPanel abajo = new JPanel(new BorderLayout());
        abajo.setOpaque(false);
        abajo.add(soloInteresantes, BorderLayout.WEST);
        abajo.add(Tema.fila(FlowLayout.RIGHT, cancelar, importar), BorderLayout.EAST);

        JPanel contenido = new JPanel(new BorderLayout(0, 12));
        contenido.setBackground(Tema.FONDO);
        contenido.setBorder(BorderFactory.createEmptyBorder(16, 16, 12, 16));
        contenido.add(arriba, BorderLayout.NORTH);
        contenido.add(desplazable, BorderLayout.CENTER);
        contenido.add(abajo, BorderLayout.SOUTH);
        setContentPane(contenido);
        filtrar();
        pack();
        setLocationRelativeTo(getOwner());
    }

    /**
     * Enseña la comprobación y devuelve true si se pulsa «Importar».
     *
     * @param origen de dónde salen, para la línea de ayuda («clientes.xlsx»)
     */
    static boolean confirmar(Component padre, String origen, ImportadorClientes.ClientesLeidos leidos,
                             List<Resultado> resultados) {
        DialogoImportarClientes dialogo = new DialogoImportarClientes(padre, origen, leidos, resultados);
        dialogo.setVisible(true);
        return dialogo.aceptado;
    }

    private void filtrar() {
        List<Fila> visibles = soloInteresantes.isSelected()
                ? filas.stream().filter(Fila::interesa).toList()
                : filas;
        // Si no hay nada que cambie ni que revisar, se enseña todo para que no salga una tabla vacía.
        modelo.filas(visibles.isEmpty() ? filas : visibles);
    }

    static List<Fila> filas(ImportadorClientes.ClientesLeidos leidos, List<Resultado> resultados) {
        List<Fila> filas = new ArrayList<>();
        for (ImportadorClientes.Omitida omitida : leidos.omitidasDetalle()) {
            filas.add(new Fila(donde(omitida.hoja(), omitida.fila()), omitida.nombre(), "", "No se importa",
                    omitida.motivo(), Tema.FONDO_ERROR, false));
        }
        for (Resultado resultado : resultados) {
            List<String> detalle = new ArrayList<>(resultado.avisos());
            if (!resultado.cambios().isEmpty()) {
                detalle.add(resultado.cambios().stream().map(ComprobacionClientes.Cambio::toString)
                        .collect(Collectors.joining("; ")));
            }
            Color fondo = resultado.tipo() == Tipo.REPETIDO ? Tema.FONDO_ERROR
                    : resultado.tieneAvisos() ? Tema.FONDO_AVISO
                    : null;
            filas.add(new Fila(donde(resultado.leido().hoja(), resultado.leido().fila()),
                    resultado.leido().cliente().nombreComercial(),
                    resultado.leido().cliente().nif(), resultado.tipo().toString(), String.join(" · ", detalle),
                    fondo, resultado.seGuarda()));
        }
        return filas;
    }

    /** «comercios · 12»: corto, para que quepa en la columna. */
    private static String donde(String hoja, int fila) {
        return hoja.isEmpty() ? String.valueOf(fila) : hoja + " · " + fila;
    }

    private static long contar(List<Resultado> resultados, Tipo tipo) {
        return resultados.stream().filter(r -> r.tipo() == tipo).count();
    }
}
