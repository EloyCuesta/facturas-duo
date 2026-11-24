package com.facturas.vista;

import javax.swing.JComponent;

/** Una de las pantallas del menú lateral. */
interface Pantalla {
    enum Nombre {
        INICIO("Inicio"),
        FACTURAR("Facturar el mes"),
        HISTORIAL("Facturas generadas"),
        CLIENTES("Clientes"),
        EMPRESA("Mi empresa"),
        AJUSTES("Ajustes");

        final String etiqueta;

        Nombre(String etiqueta) {
            this.etiqueta = etiqueta;
        }
    }

    JComponent componente();

    /** Se llama cada vez que la pantalla se muestra: es el momento de recargar. */
    void alMostrar();
}
