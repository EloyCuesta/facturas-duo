package com.facturas.dominio;

import com.facturas.Ejemplos;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReglasTest {
    @Test
    void elConceptoSaleDelClienteYNoDeLaHoja() {
        assertEquals("Limpieza de cristales", Reglas.conceptoPara(Ejemplos.comercio()));
        assertEquals("Limpieza de comunidad", Reglas.conceptoPara(Ejemplos.comunidad()));
        Cliente comunidades = new Cliente(0, "Comunidades Norte", "", "B1", "x", "", "", "", "");
        assertEquals("Limpieza de comunidad", Reglas.conceptoPara(comunidades));
        Cliente portalero = new Cliente(0, "Portalero SL", "", "B1", "x", "", "", "", "");
        assertEquals("Limpieza de cristales", Reglas.conceptoPara(portalero), "solo palabras enteras");
    }

    @Test
    void unaComunidadLlamadaPorSuCalleSeReconocePorElCifOPorLaTarifa() {
        // Como en la hoja «sociedades» de siempre: nombre de calle y CIF con H.
        Cliente calle = new Cliente(0, "C/ Mayor 12", "C/ Mayor 12", "H39000001", "C/ Mayor 12", "39300",
                "Torrelavega", "", "");
        assertEquals("Limpieza de comunidad", Reglas.concepto(calle, "", ""));
        Cliente sinCif = new Cliente(0, "LA RONDA 7", "LA RONDA 7", "B39000002", "C/ Ronda 7", "", "", "", "");
        assertEquals("Limpieza de cristales", Reglas.concepto(sinCif, "", ""));
        assertEquals("Limpieza de comunidad", Reglas.concepto(sinCif, "Comunidad", ""));
        assertEquals("Limpieza de cristales", Reglas.concepto(sinCif, "99.99", ""), "una tarifa numérica no cuenta");
    }

    @Test
    void laDescripcionDeLaHojaVaEntreParentesis() {
        assertEquals("Limpieza de cristales (abril mayo junio)",
                Reglas.concepto(Ejemplos.comercio(), "", " abril mayo junio "));
        assertEquals("Limpieza de comunidad (2º trimestre)",
                Reglas.concepto(Ejemplos.comunidad(), "Comunidad", "2º trimestre"));
    }

    @Test
    void formateaNifSinDuplicarGuion() {
        assertEquals("12345678-Z", Reglas.formatearNif(" 12345678Z "));
        assertEquals("12345678-Z", Reglas.formatearNif("12345678-Z"));
        assertEquals("12345678-Z", Reglas.formatearNif("12345678 z"));
        assertEquals("A12345678", Reglas.formatearNif(" A12345678 "));
    }

    @Test
    void elNombreDeLaHojaTieneQueCoincidirEntero() {
        Cliente central = new Cliente(1, "Farmacia Central", "", "B1", "x", "", "", "", "");
        Cliente parque = new Cliente(2, "Farmacia del Parque", "", "B2", "x", "", "", "", "");
        assertFalse(Reglas.coincideNombre("farmacia", central));
        assertFalse(Reglas.coincideNombre("farmacia", parque));
        assertTrue(Reglas.coincideNombre("FARMACIA  CENTRAL", central));
        assertTrue(Reglas.coincideNombre("Farmacia el Central", central), "se ignoran los artículos");
        assertTrue(Reglas.coincideNombre("farmacia parque", parque));
    }

    @Test
    void buscaPorNombreComercialOPorRazonSocialSinTildes() {
        Cliente cliente = Ejemplos.comercio();
        assertTrue(Reglas.coincideNombre("el salon vintage", cliente));
        assertTrue(Reglas.coincideNombre("ANA PRUEBA GOMEZ", cliente));
        assertFalse(Reglas.coincideNombre("", cliente));
    }

    @Test
    void normalizaElNumeroDeFactura() {
        assertEquals("269", Reglas.normalizarNumero(" 269 "));
        assertEquals("269", Reglas.normalizarNumero("269,0"));
        assertEquals("269", Reglas.normalizarNumero("269.00"));
        assertEquals("269", Reglas.normalizarNumero("26 9"));
        assertTrue(Reglas.numeroValido("269"));
        assertFalse(Reglas.numeroValido("A-269"));
    }

    @Test
    void escribeLosEurosComoLaPlantilla() {
        assertEquals("21,03 €", Reglas.euros(new BigDecimal("21.03")));
        assertEquals("1.234,50 €", Reglas.euros(new BigDecimal("1234.5")));
        assertEquals("0,00 €", Reglas.euros(null));
    }

    @Test
    void reconoceLasFormasDePago() {
        assertEquals(FormaPago.METALICO, FormaPago.desde("Metálico"));
        assertEquals(FormaPago.METALICO, FormaPago.desde("metalico"));
        assertEquals(FormaPago.METALICO, FormaPago.desde("En efectivo"));
        assertEquals(FormaPago.CARGO_A_CUENTA, FormaPago.desde("CARGO_A_CUENTA"));
        assertEquals(FormaPago.CARGO_A_CUENTA, FormaPago.desde("Domiciliación"));
        assertEquals(FormaPago.TRANSFERENCIA, FormaPago.desde("Transferencia"));
        assertNull(FormaPago.desde("Bizum"));
        assertNull(FormaPago.desde(null));
    }

    @Test
    void laEmpresaDiceQueLeFalta() {
        Empresa sinTelefono = new Empresa(1, "Pedro", "00000000-T", "C/ Mayor", "39300", "Torrelavega",
                " ", "a@b.c", null);
        assertEquals(java.util.List.of("teléfono"), sinTelefono.datosQueFaltan());
        assertTrue(Ejemplos.empresa().estaCompleta());
    }

    @Test
    void compruebaLaLetraDeDniNieYCif() {
        assertTrue(Reglas.nifValido("12345678Z"));
        assertTrue(Reglas.nifValido("12345678-z"));
        assertTrue(Reglas.nifValido("00000000T"));
        assertFalse(Reglas.nifValido("12345678A"));
        assertTrue(Reglas.nifValido("X1234567L"));
        assertFalse(Reglas.nifValido("X1234567A"));
        assertTrue(Reglas.nifValido("B39111117"), "CIF de sociedad con dígito de control");
        assertTrue(Reglas.nifValido("H39000005"), "comunidad de propietarios");
        assertFalse(Reglas.nifValido("H39000000"));
        assertTrue(Reglas.nifValido("P3900000E"), "control con letra");
        assertFalse(Reglas.nifValido(""));
        assertFalse(Reglas.nifValido("ABC"));
    }
}
