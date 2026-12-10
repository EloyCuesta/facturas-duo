package com.facturas.dominio;

import com.facturas.Ejemplos;
import com.facturas.dominio.Revision.Estado;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static com.facturas.Ejemplos.fila;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RevisorTest {
    private final List<Cliente> clientes = List.of(Ejemplos.comercio(), Ejemplos.comunidad());

    @Test
    void unaFilaCorrectaQuedaListaConSuCliente() {
        Revision revision = revisar(fila("269", "El salon vintage", "21.03", "4.42", "25.45"));
        assertEquals(Estado.LISTA, revision.estado());
        assertEquals(10, revision.cliente().id());
        assertTrue(revision.seGenera(false));
    }

    @Test
    void sinEmpresaCompletaNoSeGeneraNada() {
        Empresa incompleta = new Empresa(1, "Pedro", "", "", "", "", "", "", "");
        Revision revision = new Revisor(incompleta, clientes, Set.of())
                .revisar(List.of(fila("1", "El salon vintage", "1", "0", "1"))).get(0);
        assertEquals("Completa los datos de tu empresa", revision.mensaje());
        Revision sinEmpresa = new Revisor(null, clientes, Set.of())
                .revisar(List.of(fila("1", "El salon vintage", "1", "0", "1"))).get(0);
        assertTrue(sinEmpresa.esError());
    }

    @Test
    void explicaCadaErrorDeLaFila() {
        assertEquals("Falta el número de factura", revisar(fila("", "El salon vintage", "1", "0", "1")).mensaje());
        assertEquals("Número no válido: solo cifras",
                revisar(fila("F-1", "El salon vintage", "1", "0", "1")).mensaje());
        assertEquals("Falta el cliente", revisar(fila("1", "", "1", "0", "1")).mensaje());
        assertEquals("Falta el total o no es mayor que cero",
                revisar(fila("1", "El salon vintage", "1", "0", null)).mensaje());
        assertEquals("Falta la base imponible o no es mayor que cero",
                revisar(fila("1", "El salon vintage", "0", "0", "1")).mensaje());
        assertEquals("Falta el IVA o es negativo", revisar(fila("1", "El salon vintage", "1", "-1", "1")).mensaje());
        assertEquals("Cliente no encontrado", revisar(fila("1", "Bar desconocido", "1", "0", "1")).mensaje());
        assertEquals("Falta el número de factura", revisar(fila("-------", "El salon vintage", "1", "0", "1")).mensaje());
    }

    @Test
    void anteUnaErrataSugiereElClienteMasParecidoSinElegirlo() {
        Revision errata = revisar(fila("298", "el salom vintaje", "16.5", "3.47", "19.97"));
        assertTrue(errata.esError());
        assertTrue(errata.sinCliente());
        assertEquals("Cliente no encontrado: ¿es «El salón vintage»?", errata.mensaje());
    }

    @Test
    void elIvaPuedeSerCero() {
        assertEquals(Estado.LISTA, revisar(fila("1", "El salon vintage", "10", "0", "10")).estado());
    }

    @Test
    void unNumeroRepetidoEnLaHojaSoloValeLaPrimeraVez() {
        List<Revision> revisiones = new Revisor(Ejemplos.empresa(), clientes, Set.of()).revisar(List.of(
                fila("5", "El salon vintage", "1", "0", "1"),
                fila("5", "Portal La Luz", "1", "0", "1")));
        assertEquals(Estado.LISTA, revisiones.get(0).estado());
        assertEquals("Número repetido en la hoja", revisiones.get(1).mensaje());
    }

    @Test
    void dosClientesConElMismoNombreEsUnError() {
        Cliente otro = new Cliente(12, "El salón vintage", "", "B2", "C/ Otra", "", "", "", "");
        Revision revision = new Revisor(Ejemplos.empresa(), List.of(Ejemplos.comercio(), otro), Set.of())
                .revisar(List.of(fila("1", "el salon vintage", "1", "0", "1"))).get(0);
        assertEquals("Hay 2 clientes con ese nombre (NIF " + Ejemplos.comercio().nif()
                + ", B2): cambia el nombre comercial de uno", revision.mensaje());
    }

    @Test
    void siElClienteEstaEnLasHojasDelMismoArchivoDiceQueFaltaImportarlo() {
        Cliente nuevo = new Cliente(0, "Bar Nuevo", "Luis Prueba", "00000000T", "C/ Nueva 1", "39300",
                "Torrelavega", "", "");
        Revisor revisor = new Revisor(Ejemplos.empresa(), clientes, Set.of(),
                List.of(new ClienteLeido("comercios", 12, nuevo)));
        Revision revision = revisor.revisar(List.of(fila("1", "bar nuevo", "1", "0", "1"))).get(0);
        assertTrue(revision.sinCliente());
        assertEquals("Cliente no encontrado: está en la hoja «comercios», fila 12, sin importar",
                revision.mensaje());
    }

    @Test
    void elClienteNecesitaNifYDireccion() {
        Cliente sinNif = new Cliente(20, "Bar Uno", "", "", "C/ Uno", "", "", "", "");
        Cliente sinDireccion = new Cliente(21, "Bar Dos", "", "B2", "", "", "", "", "");
        Revisor revisor = new Revisor(Ejemplos.empresa(), List.of(sinNif, sinDireccion), Set.of());
        List<Revision> revisiones = revisor.revisar(List.of(
                fila("1", "Bar Uno", "1", "0", "1"),
                fila("2", "Bar Dos", "1", "0", "1")));
        assertEquals("El cliente no tiene NIF", revisiones.get(0).mensaje());
        assertEquals("El cliente no tiene dirección", revisiones.get(1).mensaje());
    }

    @Test
    void unaFacturaYaGeneradaNoSeRepiteSalvoQueSePida() {
        Revision revision = new Revisor(Ejemplos.empresa(), clientes, Set.of("269"))
                .revisar(List.of(fila("269", "El salon vintage", "1", "0", "1"))).get(0);
        assertEquals(Estado.YA_GENERADA, revision.estado());
        assertFalse(revision.seGenera(false));
        assertTrue(revision.seGenera(true));
    }

    private Revision revisar(FilaFactura fila) {
        return new Revisor(Ejemplos.empresa(), clientes, Set.of()).revisar(List.of(fila)).get(0);
    }
}
