package com.facturas.vista;

import com.facturas.Ejemplos;
import com.facturas.dominio.Cliente;
import com.facturas.dominio.ClienteLeido;
import com.facturas.dominio.Empresa;
import com.facturas.dominio.FilaFactura;
import com.facturas.dominio.Revision;
import com.facturas.dominio.Revisor;
import com.facturas.vista.Correccion.Donde;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static com.facturas.Ejemplos.dinero;
import static com.facturas.Ejemplos.fila;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CorreccionTest {
    private static final Cliente MERCEDES = new Cliente(12, "Peluquería Mercedes", "Mercedes Prueba Gómez",
            "12345678Z", "C/ Ancha 42, bajo", "39300", "Torrelavega", "", "");
    private final List<Cliente> clientes = List.of(Ejemplos.comercio(), Ejemplos.comunidad(), MERCEDES);

    /** El criterio de aceptación: registrada, pero con guiones en el Nº. */
    @Test
    void peluqueriaMercedesConGuionesDiceQueFaltaElNumeroYEnQueCelda() {
        Revision revision = revisar(new FilaFactura(3, "-------", "Peluquería Mercedes",
                dinero("50.00"), dinero("10.50"), dinero("60.50")));

        assertTrue(revision.esError(), "la fila sigue bloqueada");
        assertEquals("Falta el número de factura (celda A3)", Correccion.estado(revision));
        assertEquals("(sin comprobar)", Correccion.clienteEncontrado(revision),
                "no parece «no encontrado»: el cliente aún no se ha buscado");
        assertEquals("Corrige la celda A3 del Excel y pulsa «Volver a leer». El cliente se comprueba después.",
                Correccion.queHacer(revision));
    }

    @Test
    void cadaErrorDeLaHojaDiceSuCelda() {
        assertCelda("A2", fila("", "El salon vintage", "1", "0", "1"));
        assertCelda("A2", fila("F-1", "El salon vintage", "1", "0", "1"));
        assertCelda("B2", fila("1", "", "1", "0", "1"));
        assertCelda("F2", fila("1", "El salon vintage", "1", "0", null));
        assertCelda("C2", fila("1", "El salon vintage", "0", "0", "1"));
        assertCelda("D2", fila("1", "El salon vintage", "1", "-1", "1"));
    }

    @Test
    void unNumeroRepetidoSeCorrigeEnSuPropiaFila() {
        List<Revision> revisiones = new Revisor(Ejemplos.empresa(), clientes, Set.of()).revisar(List.of(
                new FilaFactura(2, "7", "El salon vintage", dinero("1"), dinero("0"), dinero("1")),
                new FilaFactura(5, "7", "Portal La Luz", dinero("1"), dinero("0"), dinero("1"))));
        assertEquals("A5", Correccion.pista(revisiones.get(1)).celda());
    }

    @Test
    void unClienteQueNoEstaSeDaDeAltaOSeCorrigeSuNombre() {
        Revision revision = revisar(fila("1", "Bar desconocido", "1", "0", "1"));
        Correccion.Pista pista = Correccion.pista(revision);
        assertEquals(Donde.CLIENTES, pista.donde());
        assertEquals("B2", pista.celda());
        assertTrue(pista.clienteComprobado());
        assertEquals("", Correccion.clienteEncontrado(revision));
    }

    @Test
    void unClienteDeLasHojasDelArchivoSeImporta() {
        Cliente nuevo = new Cliente(0, "Bar nuevo", "Luis Prueba", "11111111H", "C/ Sol 1", "39300",
                "Torrelavega", "", "");
        Revision revision = new Revisor(Ejemplos.empresa(), clientes, Set.of(),
                List.of(new ClienteLeido("comercios", 12, nuevo)))
                .revisar(List.of(fila("1", "Bar nuevo", "1", "0", "1"))).get(0);
        assertEquals(Donde.IMPORTAR, Correccion.pista(revision).donde());
    }

    @Test
    void losDatosQueFaltanEnLaFichaDelClienteSeCorrigenEnClientes() {
        Cliente sinDireccion = new Cliente(20, "Bar Central", "Luis Prueba", "11111111H", "", "39300",
                "Torrelavega", "", "");
        Cliente gemelo = new Cliente(21, "Portal La Luz", "Otra comunidad", "H39000001", "C/ Luz 4", "39300",
                "Torrelavega", "", "");
        List<Cliente> conProblemas = List.of(Ejemplos.comercio(), Ejemplos.comunidad(), sinDireccion, gemelo);
        Revisor revisor = new Revisor(Ejemplos.empresa(), conProblemas, Set.of());

        Revision direccion = revisor.revisar(List.of(fila("1", "Bar Central", "1", "0", "1"))).get(0);
        Revision repetido = revisor.revisar(List.of(fila("2", "Portal La Luz", "1", "0", "1"))).get(0);

        assertEquals(Donde.CLIENTES, Correccion.pista(direccion).donde());
        assertEquals("Luis Prueba", Correccion.clienteEncontrado(direccion));
        assertEquals(Donde.CLIENTES, Correccion.pista(repetido).donde());
        assertNull(Correccion.pista(repetido).celda());
    }

    @Test
    void sinEmpresaSeCompletaEnMiEmpresa() {
        Revision revision = new Revisor(new Empresa(1, "Pedro", "", "", "", "", "", "", ""), clientes, Set.of())
                .revisar(List.of(fila("1", "El salon vintage", "1", "0", "1"))).get(0);
        assertEquals(Donde.EMPRESA, Correccion.pista(revision).donde());
    }

    @Test
    void lasFilasListasOYaGeneradasNoLlevanPista() {
        Revision lista = revisar(fila("269", "El salon vintage", "21.03", "4.42", "25.45"));
        Revision yaGenerada = new Revisor(Ejemplos.empresa(), clientes, Set.of("269"))
                .revisar(List.of(fila("269", "El salon vintage", "21.03", "4.42", "25.45"))).get(0);
        assertNull(Correccion.pista(lista));
        assertNull(Correccion.pista(yaGenerada));
        assertEquals("Lista", Correccion.estado(lista));
        assertEquals("Ana Prueba Gómez", Correccion.clienteEncontrado(lista));
    }

    private void assertCelda(String celda, FilaFactura fila) {
        Revision revision = revisar(fila);
        Correccion.Pista pista = Correccion.pista(revision);
        assertNotNull(pista, revision.mensaje());
        assertEquals(Donde.CELDA, pista.donde(), revision.mensaje());
        assertEquals(celda, pista.celda(), revision.mensaje());
        assertFalse(pista.clienteComprobado(), revision.mensaje());
        assertTrue(Correccion.estado(revision).endsWith("(celda " + celda + ")"));
    }

    private Revision revisar(FilaFactura fila) {
        return new Revisor(Ejemplos.empresa(), clientes, Set.of()).revisar(List.of(fila)).get(0);
    }
}
