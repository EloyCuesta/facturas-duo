package com.facturas.importacion;

import com.facturas.dominio.Cliente;
import com.facturas.importacion.ImportadorClientes.ClientesLeidos;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ImportadorClientesTest {
    @TempDir
    Path carpeta;

    private final ImportadorClientes importador = new ImportadorClientes();

    private HojasDePrueba libro() {
        return new HojasDePrueba()
                .hoja("comercios",
                        new Object[]{"Nombre comercial", "Nombre", "Apellidos", "NIF", "Dirección", "Población",
                                "Teléfono", "Email"},
                        new Object[]{"El salón vintage", "Ana", "Prueba Gómez", "12345678-z", "C/ Ancha 42",
                                "39300, Torrelavega", 600000001, "-"},
                        new Object[]{"Sin NIF", "Luis", "", "", "C/ Corta 1", "Torrelavega"})
                .hoja("sociedades",
                        new Object[]{"Razón social", "NIF", "Dirección", "Población", "Teléfono", "Email"},
                        new Object[]{"Comunidad Portal La Luz", "H 39000000", "C/ Luz 2", "39300 Torrelavega", "",
                                "luz@example.com"},
                        new Object[]{"Hostal Norte SL", "B39111111", "C/ Norte 3", "Santander"});
    }

    @Test
    void leeComerciosYSociedades() throws Exception {
        ClientesLeidos leidos = importador.leer(libro().xlsx(carpeta, "clientes.xlsx").toFile());

        assertEquals(3, leidos.clientes().size());
        assertEquals(1, leidos.omitidas(), "la fila sin NIF se cuenta como omitida");

        Cliente comercio = leidos.clientes().get(0);
        assertEquals("El salón vintage", comercio.nombreComercial());
        assertEquals("Ana Prueba Gómez", comercio.razonSocial());
        assertEquals("12345678Z", comercio.nif());
        assertEquals("39300", comercio.codigoPostal());
        assertEquals("Torrelavega", comercio.localidad());
        assertEquals("600000001", comercio.telefono());
        assertEquals("", comercio.email(), "un guion es «sin email»");

        Cliente comunidad = leidos.clientes().get(1);
        assertEquals("Comunidad Portal La Luz", comunidad.nombreComercial());
        assertEquals("Comunidad Portal La Luz", comunidad.razonSocial());
        assertEquals("H39000000", comunidad.nif());
        assertEquals("39300", comunidad.codigoPostal());
        assertEquals("luz@example.com", comunidad.email());

        Cliente hostal = leidos.clientes().get(2);
        assertEquals("", hostal.codigoPostal());
        assertEquals("Santander", hostal.localidad());
    }

    @Test
    void leeLoMismoDeUnOds() throws Exception {
        ClientesLeidos xlsx = importador.leer(libro().xlsx(carpeta, "clientes.xlsx").toFile());
        ClientesLeidos ods = importador.leer(libro().ods(carpeta, "clientes.ods").toFile());
        assertEquals(xlsx, ods);
    }

    @Test
    void leeLoMismoDeUnXls() throws Exception {
        ClientesLeidos xlsx = importador.leer(libro().xlsx(carpeta, "clientes.xlsx").toFile());
        ClientesLeidos xls = importador.leer(libro().xls(carpeta, "clientes.xls").toFile());
        assertEquals(xlsx, xls);
    }

    @Test
    void separaCodigoPostalYLocalidadComoVienenEnLasHojasReales() {
        assertEquals(new ImportadorClientes.Poblacion("39300", "Torrelavega"),
                ImportadorClientes.Poblacion.de("39300, Torrelavega"));
        assertEquals(new ImportadorClientes.Poblacion("39507", "Udias"),
                ImportadorClientes.Poblacion.de("39507,Udias"));
        assertEquals(new ImportadorClientes.Poblacion("39509", "Cabrojo (Cantabria)"),
                ImportadorClientes.Poblacion.de("39509 Cabrojo (Cantabria)"));
        assertEquals(new ImportadorClientes.Poblacion("28669", "Boadilla del Monte, Madrid"),
                ImportadorClientes.Poblacion.de("28669 Boadilla del Monte, Madrid"));
        assertEquals(new ImportadorClientes.Poblacion("39300", "Torrelavega"),
                ImportadorClientes.Poblacion.de("Torrelavega, 39300"));
        assertEquals(new ImportadorClientes.Poblacion("", "Torrelavega, Cantabria"),
                ImportadorClientes.Poblacion.de("Torrelavega, Cantabria"));
    }

    @Test
    void avisaSiNoHayNingunaDeLasDosHojas() throws Exception {
        Path archivo = new HojasDePrueba().hoja("clientes", new Object[]{"x"}).xlsx(carpeta, "x.xlsx");
        IOException error = assertThrows(IOException.class, () -> importador.leer(archivo.toFile()));
        assertEquals("El archivo no tiene las hojas «comercios» ni «sociedades». Tiene la hoja «clientes». "
                + "Renombra la hoja de clientes o descarga la plantilla en «Formato de las hojas».", error.getMessage());
    }

    @Test
    void diceDeQueFilaSaleCadaClienteYPorQueSeOmiteUna() throws Exception {
        ClientesLeidos leidos = importador.leer(libro().xlsx(carpeta, "clientes.xlsx").toFile());

        assertEquals("hoja «comercios», fila 2", leidos.leidos().get(0).donde());
        assertEquals("hoja «sociedades», fila 3", leidos.leidos().get(2).donde());
        assertEquals(List.of(new ImportadorClientes.Omitida("comercios", 3, "Sin NIF", "Sin NIF")), leidos.omitidasDetalle());
        assertEquals(List.of(), leidos.avisos());
    }

    @Test
    void avisaSiLaColumnaDelNifNoEsLaQueToca() throws Exception {
        Path archivo = new HojasDePrueba()
                .hoja("comercios",
                        new Object[]{"Nombre comercial", "Nombre", "Apellidos", "Teléfono", "NIF"},
                        new Object[]{"Bar Uno", "Ana", "Prueba", "600000000", "00000000T"})
                .xlsx(carpeta, "movida.xlsx");

        ClientesLeidos leidos = importador.leer(archivo.toFile());

        assertEquals(List.of("En la hoja «comercios», la columna D se titula «Teléfono» y ahí se espera el NIF: "
                + "comprueba que no se ha movido ninguna columna."), leidos.avisos());
    }

    @Test
    void noAvisaSiLaColumnaSeTituleDistintoPeroTieneNifs() throws Exception {
        Path archivo = new HojasDePrueba()
                .hoja("sociedades",
                        new Object[]{"Empresa", "Cód.", "Dirección", "Población"},
                        new Object[]{"Hostal Norte SL", "B39111117", "C/ Norte 3", "39300 Torrelavega"},
                        new Object[]{"Comunidad C/ Luz 2", "H39000005", "C/ Luz 2", "39300 Torrelavega"})
                .xlsx(carpeta, "titulos.xlsx");

        assertEquals(List.of(), importador.leer(archivo.toFile()).avisos());
    }
}
