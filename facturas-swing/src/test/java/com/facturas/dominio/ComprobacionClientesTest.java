package com.facturas.dominio;

import com.facturas.Ejemplos;
import com.facturas.dominio.ComprobacionClientes.Resultado;
import com.facturas.dominio.ComprobacionClientes.Tipo;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ComprobacionClientesTest {
    private static ClienteLeido comercio(int fila, Cliente cliente) {
        return new ClienteLeido("comercios", fila, cliente);
    }

    @Test
    void distingueNuevosActualizadosYSinCambios() {
        Cliente existente = Ejemplos.comercio();
        Cliente igual = new Cliente(0, existente.nombreComercial(), existente.razonSocial(), "12345678-z",
                existente.direccion(), existente.codigoPostal(), existente.localidad(), "", "");
        Cliente cambiado = new Cliente(0, "Portal La Luz", "Comunidad de propietarios La Luz", "H39000000",
                "C/ Luz 4", "39300", "Torrelavega", "", "");
        Cliente nuevo = new Cliente(0, "Bar Nuevo", "Luis Prueba", "00000000T", "C/ Nueva 1", "39300",
                "Torrelavega", "", "");

        List<Resultado> resultados = ComprobacionClientes.comprobar(
                List.of(comercio(2, igual), comercio(3, cambiado), comercio(4, nuevo)),
                List.of(existente, Ejemplos.comunidad()));

        assertEquals(Tipo.SIN_CAMBIOS, resultados.get(0).tipo(), "el NIF con guion y en minúscula es el mismo");
        assertEquals(Tipo.ACTUALIZA, resultados.get(1).tipo());
        assertEquals(List.of(new ComprobacionClientes.Cambio("Dirección", "C/ Luz 2", "C/ Luz 4")),
                resultados.get(1).cambios());
        assertEquals(11, resultados.get(1).queda().id(), "se actualiza el que ya existía");
        assertEquals(Tipo.NUEVO, resultados.get(2).tipo());
        assertEquals(0, resultados.get(2).queda().id());
    }

    @Test
    void unaCeldaVaciaEnLaHojaNoBorraLoQueYaHabia() {
        Cliente existente = new Cliente(5, "Bar Uno", "Ana Prueba", "00000000T", "C/ Uno 1", "39300",
                "Torrelavega", "600000000", "bar@example.com");
        Cliente deLaHoja = new Cliente(0, "Bar Uno", "", "00000000-T", "C/ Uno 2", "", "", "", "");

        Cliente queda = ComprobacionClientes.combinar(existente, deLaHoja);

        assertEquals(new Cliente(5, "Bar Uno", "Ana Prueba", "00000000T", "C/ Uno 2", "39300", "Torrelavega",
                "600000000", "bar@example.com"), queda);
    }

    @Test
    void unNifRepetidoEnLaHojaSoloSeImportaLaPrimeraVez() {
        Cliente uno = new Cliente(0, "Bar Uno", "", "00000000T", "C/ Uno", "39300", "Torrelavega", "", "");
        Cliente otro = new Cliente(0, "Bar Otro", "", "00000000-T", "C/ Otra", "39300", "Torrelavega", "", "");

        List<Resultado> resultados = ComprobacionClientes.comprobar(List.of(comercio(2, uno), comercio(9, otro)),
                List.of());

        assertEquals(Tipo.NUEVO, resultados.get(0).tipo());
        assertEquals(Tipo.REPETIDO, resultados.get(1).tipo());
        assertFalse(resultados.get(1).seGuarda());
        assertEquals(List.of("Mismo NIF que hoja «comercios», fila 2 («Bar Uno»): se importa aquella y esta no"),
                resultados.get(1).avisos());
    }

    @Test
    void avisaDeLoQueHayQueRevisarSinImpedirImportar() {
        Cliente mal = new Cliente(0, "Bar Malo", "", "12345678A", "", "393", "Torrelavega", "", "sin-arroba");

        Resultado resultado = ComprobacionClientes.comprobar(List.of(comercio(2, mal)), List.of()).get(0);

        assertTrue(resultado.seGuarda());
        assertEquals(List.of(
                "El NIF «12345678A» no parece correcto: revisa la letra o las cifras",
                "Sin dirección: no se le podrá facturar hasta completarla",
                "El código postal «393» no tiene 5 cifras",
                "El email «sin-arroba» no parece válido"), resultado.avisos());
    }

    @Test
    void avisaSiDosClientesSeLlamanIgualParaLaHojaDelMes() {
        Cliente otroSalon = new Cliente(0, "El Salon Vintage", "Luis Prueba", "00000000T", "C/ Otra 1", "39300",
                "Torrelavega", "", "");

        Resultado resultado = ComprobacionClientes.comprobar(List.of(comercio(2, otroSalon)),
                List.of(Ejemplos.comercio())).get(0);

        assertEquals(List.of("Otro cliente (NIF 12345678Z) también se llama «El Salon Vintage»: en la hoja del "
                + "mes no se sabrá cuál es"), resultado.avisos());
    }

    @Test
    void dosLocalesDelMismoDuenoPuedenCompartirRazonSocial() {
        Cliente otroLocal = new Cliente(0, "El salón vintage 2", "Ana Prueba Gómez", "00000000T", "C/ Otra 1",
                "39300", "Torrelavega", "", "");

        Resultado resultado = ComprobacionClientes.comprobar(List.of(comercio(2, otroLocal)),
                List.of(Ejemplos.comercio())).get(0);

        assertEquals(List.of(), resultado.avisos());
    }
}
