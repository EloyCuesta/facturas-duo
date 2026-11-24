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

    /** "39300, Torrelavega", "39300 Torrelavega" o solo "Torrelavega". */
    record Poblacion(String codigoPostal, String localidad) {
        static Poblacion de(String texto) {
            String valor = Textos.limpio(texto);
            int coma = valor.indexOf(',');
            if (coma > 0) {
                return new Poblacion(valor.substring(0, coma).trim(), valor.substring(coma + 1).trim());
            }
            String[] partes = valor.split("\\s+", 2);
            if (partes.length == 2 && partes[0].matches("\\d{5}")) {
                return new Poblacion(partes[0], partes[1].trim());
            }
            return new Poblacion("", valor);
        }
    }
}
