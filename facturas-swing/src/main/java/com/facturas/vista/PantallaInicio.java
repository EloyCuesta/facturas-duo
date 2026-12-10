package com.facturas.vista;

import com.facturas.dominio.Empresa;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.sql.SQLException;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

/** Un vistazo: qué falta por preparar y por qué número van las facturas. */
final class PantallaInicio implements Pantalla {
    private final Contexto contexto;
    private final JPanel raiz = Tema.pantalla();
    private final JLabel empresa = Tema.grande("—");
    private final JLabel clientes = Tema.grande("—");
    private final JLabel facturas = Tema.grande("—");
    private final JLabel ultima = Tema.grande("—");
    private final JLabel detalleEmpresa = Tema.ayuda(" ");
    private final JLabel detalleUltima = Tema.ayuda(" ");
    private final JLabel franja = Tema.franja();
    private final Map<Pantalla.Nombre, JButton> botonesPaso = new EnumMap<>(Pantalla.Nombre.class);

    PantallaInicio(Contexto contexto) {
        this.contexto = contexto;
        raiz.add(Tema.cabecera("Inicio", "Así está todo para facturar."), BorderLayout.NORTH);

        JPanel tarjetas = new JPanel(new GridLayout(1, 4, 14, 14));
        tarjetas.setOpaque(false);
        tarjetas.add(tarjeta("Tu empresa", empresa, detalleEmpresa));
        tarjetas.add(tarjeta("Clientes", clientes, Tema.ayuda("registrados")));
        tarjetas.add(tarjeta("Facturas", facturas, Tema.ayuda("en el historial")));
        tarjetas.add(tarjeta("Última factura", ultima, detalleUltima));

        JPanel pasos = Tema.tarjeta();
        pasos.setLayout(new GridLayout(0, 1, 6, 6));
        pasos.add(Tema.seccion("Cada mes"));
        pasos.add(paso("1. Revisa que tus datos y tu logo están bien.", "Mi empresa", Pantalla.Nombre.EMPRESA));
        pasos.add(paso("2. Da de alta los clientes nuevos, a mano o desde su Excel.", "Clientes",
                Pantalla.Nombre.CLIENTES));
        pasos.add(paso("3. Elige el Excel del mes, revisa las filas y genera los PDF.", "Facturar el mes",
                Pantalla.Nombre.FACTURAR));

        JPanel centro = new JPanel(new BorderLayout(14, 14));
        centro.setOpaque(false);
        centro.add(franja, BorderLayout.NORTH);
        JPanel cuerpo = new JPanel(new BorderLayout(14, 14));
        cuerpo.setOpaque(false);
        cuerpo.add(tarjetas, BorderLayout.NORTH);
        cuerpo.add(pasos, BorderLayout.CENTER);
        centro.add(cuerpo, BorderLayout.CENTER);
        JPanel arriba = new JPanel(new BorderLayout());
        arriba.setOpaque(false);
        arriba.add(centro, BorderLayout.NORTH);
        raiz.add(arriba, BorderLayout.CENTER);
    }

    private JPanel tarjeta(String titulo, JLabel valor, JLabel detalle) {
        JPanel tarjeta = Tema.tarjeta();
        tarjeta.setLayout(new BorderLayout(4, 6));
        tarjeta.add(Tema.ayuda(titulo), BorderLayout.NORTH);
        tarjeta.add(valor, BorderLayout.CENTER);
        tarjeta.add(detalle, BorderLayout.SOUTH);
        return tarjeta;
    }

    private JPanel paso(String texto, String boton, Pantalla.Nombre destino) {
        JPanel fila = new JPanel(new BorderLayout(10, 0));
        fila.setOpaque(false);
        fila.add(new JLabel(texto), BorderLayout.CENTER);
        JButton ir = Tema.secundario(boton);
        ir.addActionListener(evento -> contexto.ir(destino));
        botonesPaso.put(destino, ir);
        JPanel derecha = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        derecha.setOpaque(false);
        derecha.add(ir);
        fila.add(derecha, BorderLayout.EAST);
        return fila;
    }

    @Override
    public JComponent componente() {
        return raiz;
    }

    @Override
    public void alMostrar() {
        try {
            Optional<Empresa> datos = contexto.empresas.obtener();
            boolean empresaLista = datos.isPresent() && datos.get().estaCompleta();
            if (datos.isEmpty()) {
                empresa.setText("Sin datos");
                detalleEmpresa.setText("rellénalos en «Mi empresa»");
            } else if (!empresaLista) {
                empresa.setText("Incompleta");
                detalleEmpresa.setText("falta: " + String.join(", ", datos.get().datosQueFaltan()));
            } else {
                empresa.setText("Lista");
                detalleEmpresa.setText(datos.get().nombre());
            }
            empresa.setForeground(empresaLista ? Tema.TEXTO_BIEN : Tema.TEXTO_ERROR);
            detalleEmpresa.setToolTipText(detalleEmpresa.getText());
            int cuantosClientes = contexto.clientes.contar();
            clientes.setText(String.valueOf(cuantosClientes));
            facturas.setText(String.valueOf(contexto.facturas.contar()));
            Optional<Long> numero = contexto.facturas.ultimoNumero();
            ultima.setText(numero.map(n -> "Nº " + n).orElse("—"));
            detalleUltima.setText(numero.map(n -> "la siguiente, Nº " + (n + 1)).orElse("aún no hay ninguna"));
            // El paso que toca ahora es el botón principal: primero la empresa, luego clientes, luego facturar.
            Pantalla.Nombre siguiente = !empresaLista ? Pantalla.Nombre.EMPRESA
                    : cuantosClientes == 0 ? Pantalla.Nombre.CLIENTES
                    : Pantalla.Nombre.FACTURAR;
            botonesPaso.forEach((destino, boton) -> Tema.colorear(boton,
                    destino == siguiente ? Tema.PRIMARIO : Tema.SECUNDARIO,
                    destino == siguiente ? Color.WHITE : Tema.TEXTO));
            Tema.avisar(franja, null, null, null);
        } catch (SQLException e) {
            Tema.avisar(franja, "No se puede leer la base de datos: " + e.getMessage(), Tema.FONDO_ERROR,
                    Tema.TEXTO_ERROR);
        }
    }
}
