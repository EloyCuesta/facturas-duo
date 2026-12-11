package com.facturas.vista;

import com.facturas.datos.Carpetas;
import com.facturas.dominio.FormaPago;
import com.facturas.servicio.CopiasSeguridad;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.FlowLayout;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

/** Lo que se recuerda entre una vez y otra, dónde están los datos y sus copias. Se guarda al momento. */
final class PantallaAjustes implements Pantalla {
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy 'a las' HH:mm");

    private final Contexto contexto;
    private final JPanel raiz = Tema.pantalla();
    private final SelectorCarpeta carpeta;
    private final JComboBox<FormaPago> formaPago = new JComboBox<>(FormaPago.values());
    private final JCheckBox abrirCarpeta = new JCheckBox("Abrir la carpeta al terminar de generar");
    private final JLabel datos = Tema.ruta();
    private final JLabel ultimaCopia = new JLabel();
    private final JLabel letra = new JLabel();

    PantallaAjustes(Contexto contexto) {
        this.contexto = contexto;
        this.carpeta = new SelectorCarpeta(contexto.ajustes, true);
        raiz.add(Tema.cabecera("Ajustes", "Los cambios se guardan al momento."), BorderLayout.NORTH);
        abrirCarpeta.setOpaque(false);

        JButton abrirDatos = Tema.secundario("Abrir carpeta");
        JButton hacer = Tema.secundario("Hacer copia…");
        JButton restaurar = Tema.secundario("Restaurar copia…");
        JButton abrirCopias = Tema.secundario("Abrir la carpeta");
        abrirDatos.getAccessibleContext().setAccessibleName("Abrir la carpeta de los datos");
        abrirCopias.getAccessibleContext().setAccessibleName("Abrir la carpeta de las copias");
        hacer.setToolTipText("Guarda una copia donde elijas, por ejemplo en un USB.");
        restaurar.setToolTipText("Sustituye los datos actuales por los de una copia. Antes pregunta.");
        abrirDatos.addActionListener(evento -> Avisos.abrir(raiz, contexto.db.carpeta()));
        hacer.addActionListener(evento -> hacerCopia());
        restaurar.addActionListener(evento -> restaurarCopia());
        abrirCopias.addActionListener(evento -> abrirCopias());

        Formulario facturas = new Formulario()
                .campo("Carpeta de las facturas", carpeta,
                        "Ahí se guardan los PDF, con el nombre factura_<número>_<cliente>.pdf.")
                .campo("Forma de pago habitual", formaPago,
                        "La que aparece elegida al facturar.\nCon transferencia no se marca ninguna casilla.")
                .campo("", abrirCarpeta);
        // La ruta se recorta con «…» si no cabe (entera al pasar el ratón): así el botón no se esconde.
        JPanel lineaDatos = new JPanel(new BorderLayout(10, 0));
        lineaDatos.setOpaque(false);
        lineaDatos.add(datos, BorderLayout.CENTER);
        lineaDatos.add(abrirDatos, BorderLayout.EAST);
        Formulario sistema = new Formulario()
                .campo("Datos", lineaDatos, "Clientes, historial y datos de tu empresa. Se guardan en este equipo.")
                .campo("Copias de seguridad", ultimaCopia,
                        "Se hace sola al generar facturas y al cerrar, si algo cambió.\nSe guardan las "
                                + CopiasSeguridad.CONSERVAR + " últimas; de vez en cuando, lleva una a un USB.")
                .campo("", Tema.fila(FlowLayout.LEFT, hacer, restaurar, abrirCopias))
                .campo("Letra de las facturas", letra);

        JPanel tarjetas = new JPanel(new BorderLayout(0, 14));
        tarjetas.setOpaque(false);
        tarjetas.add(conTitulo("Facturas", facturas), BorderLayout.NORTH);
        tarjetas.add(conTitulo("Datos y copias", sistema), BorderLayout.CENTER);
        // En la ventana más pequeña no cabe todo: se desplaza, en vez de cortar los botones de las copias.
        raiz.add(Tema.desplazable(tarjetas), BorderLayout.CENTER);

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
        datos.setText(contexto.db.carpeta().toString());
        datos.setToolTipText(datos.getText());
        refrescarCopias();
        String fuente = contexto.facturacion.generador().tipografia().nombre();
        letra.setText(switch (fuente) {
            case "Calibri" -> "Calibri, la del modelo.";
            case "Carlito" -> "Carlito (no está Calibri; tiene sus mismas medidas).";
            default -> "<html>" + fuente + ": no se encuentra Calibri ni Carlito, "
                    + "<b>las facturas no quedarán como el modelo</b>.</html>";
        });
    }

    private void refrescarCopias() {
        try {
            List<Path> copias = contexto.copias.copias();
            if (copias.isEmpty()) {
                ultimaCopia.setForeground(Tema.TEXTO_SUAVE);
                ultimaCopia.setText("Aún no hay ninguna: la primera se hará al cerrar la aplicación.");
                return;
            }
            LocalDateTime cuando = LocalDateTime.ofInstant(
                    Files.getLastModifiedTime(copias.get(0)).toInstant(), ZoneId.systemDefault());
            ultimaCopia.setForeground(Tema.TEXTO);
            ultimaCopia.setText("Última: " + cuando.format(FECHA) + "  ·  " + copias.size()
                    + (copias.size() == 1 ? " copia guardada" : " copias guardadas"));
            ultimaCopia.setToolTipText(contexto.copias.carpeta().toString());
        } catch (IOException e) {
            ultimaCopia.setForeground(Tema.TEXTO_ERROR);
            ultimaCopia.setText("<html>No se puede leer la carpeta de copias: " + Tema.html(e.getMessage()) + "</html>");
        }
    }

    private void hacerCopia() {
        Path destino = SelectorCopia.guardarComo(raiz, Carpetas.documentos(), contexto.copias.nombreNuevo());
        if (destino == null) {
            return;
        }
        ocupado(true);
        try {
            contexto.copias.hacer(destino);
            Avisos.info(raiz, "Copia guardada en:\n" + destino
                    + "\n\nPara restaurarla: Ajustes → «Restaurar copia…».");
        } catch (SQLException | IOException e) {
            Avisos.error(raiz, "No se pudo hacer la copia.", e);
        } finally {
            ocupado(false);
        }
    }

    private void restaurarCopia() {
        Path zip = SelectorCopia.elegir(raiz, contexto.copias.carpeta());
        if (zip == null) {
            return;
        }
        if (!Avisos.confirmar(raiz, "Se sustituirán TODOS los datos actuales (clientes, historial de facturas y datos\n"
                + "de la empresa) por los de la copia:\n" + zip.getFileName() + "\n\n"
                + "Antes se guarda una copia de lo que hay ahora en la carpeta de copias, por si acaso.\n"
                + "Los PDF de las facturas no se tocan.", "Restaurar")) {
            return;
        }
        ocupado(true);
        try {
            Optional<Path> anterior = contexto.copias.restaurar(zip);
            Avisos.info(raiz, "Copia restaurada."
                    + anterior.map(copia -> "\n\nLo que había antes está en:\n" + copia).orElse(""));
            refrescarCopias();
        } catch (SQLException | IOException e) {
            Avisos.error(raiz, "No se pudo restaurar la copia. Los datos siguen como estaban.", e);
        } finally {
            ocupado(false);
        }
    }

    private void abrirCopias() {
        try {
            Files.createDirectories(contexto.copias.carpeta());
        } catch (IOException e) {
            Avisos.error(raiz, "No se pudo crear la carpeta de copias.", e);
            return;
        }
        Avisos.abrir(raiz, contexto.copias.carpeta());
    }

    private void ocupado(boolean siNo) {
        raiz.setCursor(siNo ? Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR) : Cursor.getDefaultCursor());
    }
}
