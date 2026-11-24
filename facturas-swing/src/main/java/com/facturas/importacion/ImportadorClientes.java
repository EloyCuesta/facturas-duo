package com.facturas.importacion;

import com.facturas.dominio.Cliente;
import com.facturas.dominio.Reglas;
import com.facturas.dominio.Textos;
import com.facturas.importacion.LectorHojas.Fila;
import com.facturas.importacion.LectorHojas.Hoja;
import com.facturas.importacion.LectorHojas.Libro;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lee los clientes de las hojas «comercios» y «sociedades». La primera fila de
 * cada hoja es la cabecera.
 *
 * <pre>
 *   comercios:  A nombre comercial · B nombre · C apellidos · D NIF · E dirección
 *               F población ("39300, Torrelavega") · G teléfono · H email
 *   sociedades: A razón social · B NIF · C dirección · D población · E teléfono · F email
 * </pre>
 */
public final class ImportadorClientes {
    public static final String HOJA_COMERCIOS = "comercios";
    public static final String HOJA_SOCIEDADES = "sociedades";

    /** @param omitidas filas con datos a las que les falta el nombre o el NIF */
    public record ClientesLeidos(List<Cliente> clientes, int omitidas) {
    }

    public ClientesLeidos leer(File archivo) throws IOException {
        if (LectorHojas.esCsv(archivo)) {
            throw new IOException("Los clientes se importan desde un Excel o un .ods, no desde un CSV.");
        }
        Libro libro = LectorHojas.leer(archivo);
        Optional<Hoja> comercios = libro.hoja(HOJA_COMERCIOS);
        Optional<Hoja> sociedades = libro.hoja(HOJA_SOCIEDADES);
        if (comercios.isEmpty() && sociedades.isEmpty()) {
            throw new IOException("El archivo no tiene las hojas «" + HOJA_COMERCIOS + "» ni «"
                    + HOJA_SOCIEDADES + "».");
        }

        List<Cliente> clientes = new ArrayList<>();
        int omitidas = 0;
        for (Fila fila : sinCabecera(comercios)) {
            Optional<Cliente> cliente = comercio(fila);
            if (cliente.isPresent()) clientes.add(cliente.get()); else omitidas++;
        }
        for (Fila fila : sinCabecera(sociedades)) {
            Optional<Cliente> cliente = sociedad(fila);
            if (cliente.isPresent()) clientes.add(cliente.get()); else omitidas++;
        }
        return new ClientesLeidos(clientes, omitidas);
    }

    private static Optional<Cliente> comercio(Fila fila) {
        String nombreComercial = fila.celda(0);
        String nif = Reglas.normalizarNif(fila.celda(3));
        if (nombreComercial.isEmpty() || nif.isEmpty()) {
            return Optional.empty();
        }
        String razonSocial = (fila.celda(1) + " " + fila.celda(2)).trim();
        Poblacion poblacion = Poblacion.de(fila.celda(5));
        return Optional.of(new Cliente(0, nombreComercial, razonSocial, nif, fila.celda(4),
                poblacion.codigoPostal(), poblacion.localidad(), fila.celda(6), email(fila.celda(7))));
    }

    private static Optional<Cliente> sociedad(Fila fila) {
        String razonSocial = fila.celda(0);
        String nif = Reglas.normalizarNif(fila.celda(1));
        if (razonSocial.isEmpty() || nif.isEmpty()) {
            return Optional.empty();
        }
        Poblacion poblacion = Poblacion.de(fila.celda(3));
        return Optional.of(new Cliente(0, razonSocial, razonSocial, nif, fila.celda(2),
                poblacion.codigoPostal(), poblacion.localidad(), fila.celda(4), email(fila.celda(5))));
    }

    private static List<Fila> sinCabecera(Optional<Hoja> hoja) {
        List<Fila> filas = hoja.map(Hoja::filas).orElse(List.of());
        return filas.isEmpty() ? filas : filas.subList(1, filas.size());
    }

    /** En las hojas un guion significa «sin email». */
    private static String email(String texto) {
        return texto.replace("-", "").isBlank() ? "" : texto;
    }

    /**
     * La población tal como se escribe en las hojas: "39300, Torrelavega",
     * "39507,Udias", "39509 Cabrojo (Cantabria)", "28669 Boadilla del Monte, Madrid",
     * "Torrelavega, 39300" o solo "Torrelavega". El código postal son las 5 cifras
     * del principio (o del final); todo lo demás es la localidad. Antes se cortaba
     * por la primera coma y "28669 Boadilla del Monte" no cabía como código postal:
     * la importación entera fallaba.
     */
    record Poblacion(String codigoPostal, String localidad) {
        private static final Pattern CODIGO_DELANTE = Pattern.compile("(\\d{5})[\\s,]*(.*)");
        private static final Pattern CODIGO_DETRAS = Pattern.compile("(.*?)[\\s,]+(\\d{5})");

        static Poblacion de(String texto) {
            String valor = Textos.limpio(texto);
            Matcher delante = CODIGO_DELANTE.matcher(valor);
            if (delante.matches()) {
                return new Poblacion(delante.group(1), delante.group(2).trim());
            }
            Matcher detras = CODIGO_DETRAS.matcher(valor);
            if (detras.matches()) {
                return new Poblacion(detras.group(2), detras.group(1).trim());
            }
            return new Poblacion("", valor);
        }
    }
}
