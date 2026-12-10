package com.facturas.pdf;

import com.facturas.dominio.Cliente;
import com.facturas.dominio.DatosFactura;
import com.facturas.dominio.Empresa;
import com.facturas.dominio.FormaPago;
import com.facturas.dominio.Reglas;

import java.awt.Color;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * La factura «vintage»: una copia a medida del PDF modelo {@code 1-vintage.pdf}.
 *
 * <p>No es una maquetación que fluye: cada marco, raya, franja gris y texto va
 * en la posición exacta que tenía el modelo (puntos desde la esquina superior
 * izquierda de un A4). Por eso las coordenadas son números con decimales y no
 * se deben «redondear» ni recolocar a ojo. Respecto al modelo:
 * <ul>
 *   <li>se quitó la fila de retención y el total sube una línea;</li>
 *   <li>el concepto y el «21%» del IVA son fijos; los importes no se calculan;</li>
 *   <li>la casilla de la forma de pago elegida lleva un aspa;</li>
 *   <li>un texto que no cabe se encoge hasta unos 8 pt y, si aun así no cabe, se corta con «...».</li>
 * </ul>
 * Se dibuja igual en el PDF y en la vista previa, sobre un {@link Lienzo}.
 */
public final class Plantilla {
    /** La marca dorada de la esquina superior derecha. */
    public static final String MARCA = "LIMPIEZAS DÚO";

    /**
     * La casilla copia el «□» de Calibri Negrita a 11,04 pt del modelo: 5,09 pt de
     * lado por fuera y trazo de 0,41 pt. Se dibuja como rectángulo para poder
     * marcar con un aspa la forma de pago elegida.
     */
    static final float GROSOR_CASILLA = .41f;
    static final float MARGEN_ASPA = .8f;

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Locale ES = Locale.forLanguageTag("es-ES");

    private static final float TAMANO_MINIMO = 8f;
    private static final float LADO_CASILLA = 4.68f;
    private static final float LETRA_EMPRESA = 12f;
    private static final float LETRA_CUERPO = 11.04f;
    private static final float LETRA_SECCION = 12.96f;
    private static final float LETRA_MARCA = 15.96f;

    private static final Color NEGRO = Color.BLACK;
    private static final Color AZUL = new Color(0, 0, 255);
    private static final Color DORADO = new Color(255, 192, 0);
    private static final Color GRIS = new Color(191, 191, 191);

    /** {x, arriba, ancho, alto} de cada raya y marco negro del modelo. */
    private static final float[][] RAYAS = {
            // Subrayados de los títulos.
            {131.16f, 285.60f, 99.12f, .84f},
            {130.92f, 315.24f, 40.56f, .72f},
            {130.92f, 329.76f, 16.92f, .72f},
            {130.92f, 344.28f, 46.08f, .72f},
            {130.92f, 358.80f, 14.76f, .72f},
            {131.16f, 420.36f, 62.88f, .84f},
            {131.16f, 627.24f, 54.00f, .84f},

            // Marco de la empresa.
            {102.24f, 53.76f, 1.92f, 144.36f},
            {525.24f, 55.20f, 1.92f, 142.92f},
            {104.16f, 53.76f, 423.00f, 1.44f},
            {104.16f, 196.20f, 423.00f, 1.92f},

            // Marco de fecha y número.
            {102.24f, 211.44f, 1.92f, 31.68f},
            {525.24f, 213.36f, 1.92f, 29.76f},
            {104.16f, 211.44f, 423.00f, 1.92f},
            {104.16f, 241.20f, 423.00f, 1.92f},

            // Marco del cliente.
            {102.24f, 256.44f, 1.92f, 120.96f},
            {525.24f, 258.36f, 1.92f, 119.04f},
            {104.16f, 256.44f, 423.00f, 1.92f},
            {104.16f, 375.48f, 423.00f, 1.92f},

            // Marco y tabla del concepto.
            {102.24f, 390.72f, 1.92f, 193.56f},
            {525.24f, 392.64f, 1.92f, 191.64f},
            {104.16f, 390.72f, 423.00f, 1.92f},
            {104.16f, 582.36f, 423.00f, 1.92f},
            {354.00f, 422.88f, .96f, 145.32f},
            {129.00f, 436.92f, 331.20f, .96f},
            {192.60f, 553.08f, 267.60f, .96f},

            // Marco del importe y la forma de pago.
            {102.24f, 597.60f, 1.92f, 150.00f},
            {525.24f, 599.52f, 1.92f, 148.08f},
            {104.16f, 597.60f, 423.00f, 1.92f},
            {104.16f, 745.68f, 423.00f, 1.92f},

            // Tabla del importe, ya sin la fila de retención.
            {354.00f, 629.76f, .96f, 58.20f},
            {129.00f, 643.80f, 331.20f, .96f},
            {129.00f, 672.84f, 331.20f, .96f},

            // Caja del tipo de pago.
            {192.12f, 716.40f, .96f, 15.48f},
            {459.60f, 717.36f, .96f, 14.52f},
            {193.08f, 716.40f, 267.48f, .96f},
            {193.08f, 730.92f, 267.48f, .96f},
    };

    private final Tipografia tipografia;

    public Plantilla(Tipografia tipografia) {
        this.tipografia = tipografia;
    }

    /** @param logo null si la empresa no tiene logo */
    public void dibujar(Lienzo lienzo, DatosFactura factura, Empresa empresa, Logo logo) {
        fondos(lienzo);
        rayas(lienzo);
        empresa(lienzo, empresa);
        fechaYNumero(lienzo, factura, empresa);
        cliente(lienzo, factura.cliente());
        concepto(lienzo, factura);
        importe(lienzo, factura);
        formaPago(lienzo, factura.formaPago());
        if (logo != null) {
            lienzo.imagen(logo, 382.44f, 72.72f, 120.24f, 109.44f);
        }
    }

    private void fondos(Lienzo l) {
        l.rectangulo(0f, 0f, Lienzo.ANCHO_A4, Lienzo.ALTO_A4, Color.WHITE);
        l.rectangulo(129.00f, 673.32f, 331.20f, 14.64f, GRIS); // TOTAL A COBRAR
        l.rectangulo(192.60f, 716.88f, 267.60f, 14.64f, GRIS); // Tipo de pago
    }

    private void rayas(Lienzo l) {
        for (float[] r : RAYAS) {
            l.rectangulo(r[0], r[1], r[2], r[3], NEGRO);
        }
        l.rectangulo(388.20f, 71.16f, 105.24f, 1.08f, DORADO); // subrayado de la marca
    }

    private void empresa(Lienzo l, Empresa e) {
        izquierda(l, e.nombre().toUpperCase(ES), 131.04f, 93.84f, 220f, true, LETRA_EMPRESA, NEGRO);
        izquierda(l, e.nif(), 131.04f, 109.08f, 220f, true, LETRA_EMPRESA, NEGRO);
        izquierda(l, e.direccion(), 131.04f, 124.32f, 220f, true, LETRA_EMPRESA, NEGRO);
        izquierda(l, (e.codigoPostal() + " " + e.localidad()).trim(), 131.04f, 139.56f, 220f, true,
                LETRA_EMPRESA, NEGRO);
        izquierda(l, e.telefono(), 135.48f, 154.80f, 215f, true, LETRA_EMPRESA, NEGRO);
        Ajuste email = izquierda(l, e.email(), 130.92f, 170.03f, 220f, false, LETRA_CUERPO, AZUL);
        // Subrayado de enlace, tan largo como el correo escrito (en el modelo, 127,80 pt).
        float anchoEmail = tipografia.ancho(email.texto(), false, email.tamano());
        if (anchoEmail > 0) {
            l.rectangulo(130.92f, 179.52f, anchoEmail, .72f, AZUL);
        }
        // En el modelo, la marca y el dibujo del logo son elementos separados.
        izquierda(l, MARCA, 388.21f, 57.38f, 105.24f, true, LETRA_MARCA, DORADO);
    }

    private void fechaYNumero(Lienzo l, DatosFactura f, Empresa e) {
        LocalDate fecha = f.fecha() == null ? LocalDate.now() : f.fecha();
        // Dos columnas, como en el modelo: «Torrelavega,» y «Nº Factura:» acaban en
        // el borde de los importes; la fecha y el número empiezan en 462,01.
        if (!e.localidad().isBlank()) {
            derecha(l, e.localidad().trim() + ",", 458.16f, 215.15f, 240f, true, LETRA_CUERPO, NEGRO);
        }
        texto(l, fecha.format(FECHA), 462.01f, 215.15f, true, LETRA_CUERPO);
        texto(l, "Nº Factura:", 406.33f, 230.03f, true, LETRA_CUERPO);
        izquierda(l, f.numero(), 462.01f, 230.03f, 54.64f, true, LETRA_CUERPO, NEGRO);
    }

    private void cliente(Lienzo l, Cliente c) {
        texto(l, "Nombre comercial", 131.17f, 274.43f, true, LETRA_SECCION);
        izquierda(l, c.nombreComercial(), 194.52f, 290.88f, 305f, true, LETRA_CUERPO, NEGRO);

        texto(l, "Nombre:", 130.92f, 305.76f, true, LETRA_CUERPO);
        nombreEnDosColumnas(l, c.nombreFiscal());

        texto(l, "CIF:", 130.92f, 320.27f, true, LETRA_CUERPO);
        izquierda(l, Reglas.formatearNif(c.nif()), 194.52f, 320.27f, 305f, false, LETRA_CUERPO, NEGRO);

        texto(l, "Dirección:", 130.92f, 334.79f, true, LETRA_CUERPO);
        izquierda(l, c.direccion(), 194.52f, 334.79f, 305f, false, LETRA_CUERPO, NEGRO);

        texto(l, "CP:", 130.92f, 349.31f, true, LETRA_CUERPO);
        String cpYLocalidad = (c.codigoPostal() + ", " + c.localidad()).replaceFirst("^,\\s*", "");
        izquierda(l, cpYLocalidad, 194.52f, 349.31f, 305f, false, LETRA_CUERPO, NEGRO);
    }

    /**
     * El modelo tiene dos columnas en la línea «Nombre:»: el nombre de pila en
     * la primera y los apellidos en la segunda. Se parte por el primer espacio.
     */
    private void nombreEnDosColumnas(Lienzo l, String nombre) {
        if (nombre.isEmpty()) {
            return;
        }
        int espacio = nombre.indexOf(' ');
        if (espacio < 0) {
            izquierda(l, nombre, 194.52f, 305.76f, 305f, false, LETRA_CUERPO, NEGRO);
            return;
        }
        izquierda(l, nombre.substring(0, espacio).trim(), 194.52f, 305.76f, 88f, false, LETRA_CUERPO, NEGRO);
        izquierda(l, nombre.substring(espacio + 1).trim(), 291.96f, 305.76f, 207f, false, LETRA_CUERPO, NEGRO);
    }

    private void concepto(Lienzo l, DatosFactura f) {
        texto(l, "CONCEPTO:", 131.17f, 409.18f, true, LETRA_SECCION);
        texto(l, "Trabajo", 224.76f, 425.15f, true, LETRA_CUERPO);
        texto(l, "Precio (sin IVA)", 388.21f, 425.63f, true, LETRA_CUERPO);

        derecha(l, f.concepto(), 352.52f, 454.68f, 194f, false, LETRA_CUERPO, NEGRO);
        derecha(l, Reglas.euros(f.base()), 458.13f, 454.55f, 93f, false, LETRA_CUERPO, NEGRO);

        texto(l, "Total", 329.17f, 556.31f, true, LETRA_CUERPO);
        derecha(l, Reglas.euros(f.base()), 458.13f, 556.31f, 93f, false, LETRA_CUERPO, NEGRO);
    }

    private void importe(Lienzo l, DatosFactura f) {
        texto(l, "IMPORTE:", 131.17f, 616.07f, true, LETRA_SECCION);
        derecha(l, "Total", 458.17f, 632.51f, 93f, true, LETRA_CUERPO, NEGRO);

        texto(l, "Base imponible", 130.92f, 647.04f, false, LETRA_CUERPO);
        derecha(l, Reglas.euros(f.base()), 458.13f, 647.04f, 93f, false, LETRA_CUERPO, NEGRO);

        // «IVA» y «21%» en columnas distintas: el porcentaje se alinea con los datos del cliente.
        texto(l, "IVA", 130.92f, 661.55f, false, LETRA_CUERPO);
        texto(l, "21%", 194.52f, 661.55f, false, LETRA_CUERPO);
        derecha(l, Reglas.euros(f.iva()), 458.13f, 661.55f, 93f, false, LETRA_CUERPO, NEGRO);

        texto(l, "TOTAL A COBRAR", 130.92f, 675.59f, true, LETRA_CUERPO);
        derecha(l, Reglas.euros(f.total()), 458.13f, 676.07f, 93f, true, LETRA_CUERPO, NEGRO);
    }

    private void formaPago(Lienzo l, FormaPago forma) {
        texto(l, "Tipo de pago:", 194.52f, 719.64f, true, LETRA_CUERPO);
        texto(l, "Metálico", 291.96f, 719.64f, true, LETRA_CUERPO);
        // Cada casilla ocupa el sitio del «□» que sigue a su texto en el modelo.
        l.casilla(335.92f, 723.05f, LADO_CASILLA, forma == FormaPago.METALICO);
        izquierda(l, "Cargo a cuenta", 380.89f, 719.64f, 70f, true, LETRA_CUERPO, NEGRO);
        l.casilla(452.43f, 723.05f, LADO_CASILLA, forma == FormaPago.CARGO_A_CUENTA);
    }

    // ---- colocar texto -------------------------------------------------------
    // "arriba" es la parte de arriba de las letras, como en el modelo; la línea
    // base queda un ascenso más abajo.

    private void texto(Lienzo l, String texto, float x, float arriba, boolean negrita, float tamano) {
        l.texto(texto, x, arriba + tipografia.ascenso(negrita, tamano), negrita, tamano, NEGRO);
    }

    private Ajuste izquierda(Lienzo l, String texto, float x, float arriba, float anchoMaximo, boolean negrita,
                             float tamano, Color color) {
        Ajuste a = ajustar(texto, negrita, tamano, anchoMaximo);
        l.texto(a.texto(), x, arriba + tipografia.ascenso(negrita, a.tamano()), negrita, a.tamano(), color);
        return a;
    }

    private void derecha(Lienzo l, String texto, float x, float arriba, float anchoMaximo, boolean negrita,
                         float tamano, Color color) {
        Ajuste a = ajustar(texto, negrita, tamano, anchoMaximo);
        float ancho = tipografia.ancho(a.texto(), negrita, a.tamano());
        l.texto(a.texto(), x - ancho, arriba + tipografia.ascenso(negrita, a.tamano()), negrita, a.tamano(), color);
    }

    /**
     * Encoge el texto de 0,25 en 0,25 pt mientras no quepa y siga por encima de 8 pt
     * (puede acabar algo por debajo, como en el original) y, si aun así no cabe, lo
     * corta con «...».
     */
    Ajuste ajustar(String valor, boolean negrita, float tamanoPreferido, float anchoMaximo) {
        String texto = valor == null ? "" : valor.trim();
        float tamano = tamanoPreferido;
        while (tamano > TAMANO_MINIMO && tipografia.ancho(texto, negrita, tamano) > anchoMaximo) {
            tamano -= .25f;
        }
        if (tipografia.ancho(texto, negrita, tamano) <= anchoMaximo) {
            return new Ajuste(texto, tamano);
        }
        String puntos = "...";
        while (!texto.isEmpty() && tipografia.ancho(texto + puntos, negrita, tamano) > anchoMaximo) {
            texto = texto.substring(0, texto.length() - 1).trim();
        }
        return new Ajuste(texto.isEmpty() ? "" : texto + puntos, tamano);
    }

    record Ajuste(String texto, float tamano) {
    }
}
