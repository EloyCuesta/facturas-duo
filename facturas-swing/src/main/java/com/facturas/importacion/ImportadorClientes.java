package com.facturas.importacion;

import com.facturas.dominio.Cliente;
import com.facturas.dominio.ClienteLeido;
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
    private static final String[] PALABRAS_NIF = {"nif", "cif", "dni", "nie", "documento", "identificacion"};

    /**
     * Una fila con datos que no se importa, y por qué.
     *
     * @param nombre lo que haya en la columna del nombre (puede estar vacío)
     */
    public record Omitida(String hoja, int fila, String nombre, String motivo) {
    }

    /**
     * @param leidos   los clientes, con la hoja y la fila de las que salen
     * @param omitidasDetalle filas con datos a las que les falta el nombre o el NIF
     * @param avisos   columnas que no parecen estar en su sitio
     */
    public record ClientesLeidos(List<ClienteLeido> leidos, List<Omitida> omitidasDetalle, List<String> avisos) {
        public List<Cliente> clientes() {
            return leidos.stream().map(ClienteLeido::cliente).toList();
        }

        public int omitidas() {
            return omitidasDetalle.size();
        }
    }

    public ClientesLeidos leer(File archivo) throws IOException {
        if (LectorHojas.esCsv(archivo)) {
            throw new IOException("Los clientes se importan desde un Excel o un .ods, no desde un CSV.");
        }
        Libro libro = LectorHojas.leer(archivo);
        if (!tieneClientes(libro)) {
            throw new IOException("El archivo no tiene las hojas «" + HOJA_COMERCIOS + "» ni «" + HOJA_SOCIEDADES
                    + "». Tiene " + LectorHojas.nombres(libro) + ". Renombra la hoja de clientes o descarga la "
                    + "plantilla en «Formato de las hojas».");
        }
        return leer(libro);
    }

    /** Si el libro trae alguna de las dos hojas de clientes. */
    public static boolean tieneClientes(Libro libro) {
        return libro.hoja(HOJA_COMERCIOS).isPresent() || libro.hoja(HOJA_SOCIEDADES).isPresent();
    }

    /** Lee las hojas de clientes de un libro ya abierto (vacío si no las tiene). */
    public ClientesLeidos leer(Libro libro) {
        Optional<Hoja> comercios = libro.hoja(HOJA_COMERCIOS);
        Optional<Hoja> sociedades = libro.hoja(HOJA_SOCIEDADES);

        List<ClienteLeido> leidos = new ArrayList<>();
        List<Omitida> omitidas = new ArrayList<>();
        List<String> avisos = new ArrayList<>();
        comercios.ifPresent(hoja -> {
            avisarColumna(hoja, 3, "NIF", avisos, PALABRAS_NIF);
            for (Fila fila : sinCabecera(hoja)) {
                Optional<Cliente> cliente = comercio(fila);
                if (cliente.isPresent()) {
                    leidos.add(new ClienteLeido(hoja.nombre(), fila.numero(), cliente.get()));
                } else {
                    omitidas.add(new Omitida(hoja.nombre(), fila.numero(), fila.celda(0),
                            motivo(fila.celda(0), fila.celda(3))));
                }
            }
        });
        sociedades.ifPresent(hoja -> {
            avisarColumna(hoja, 1, "NIF", avisos, PALABRAS_NIF);
            for (Fila fila : sinCabecera(hoja)) {
                Optional<Cliente> cliente = sociedad(fila);
                if (cliente.isPresent()) {
                    leidos.add(new ClienteLeido(hoja.nombre(), fila.numero(), cliente.get()));
                } else {
                    omitidas.add(new Omitida(hoja.nombre(), fila.numero(), fila.celda(0),
                            motivo(fila.celda(0), fila.celda(1))));
                }
            }
        });
        return new ClientesLeidos(List.copyOf(leidos), List.copyOf(omitidas), List.copyOf(avisos));
    }

    private static String motivo(String nombre, String nif) {
        if (nombre.isEmpty() && Reglas.normalizarNif(nif).isEmpty()) {
            return "Sin nombre ni NIF";
        }
        return nombre.isEmpty() ? "Sin nombre" : "Sin NIF";
    }

    /** Si el título de una columna clave no es el esperado, seguramente se ha movido una columna. */
    private static void avisarColumna(Hoja hoja, int columna, String esperado, List<String> avisos,
                                      String... palabras) {
        if (hoja.filas().isEmpty()) {
            return;
        }
        String titulo = hoja.filas().get(0).celda(columna);
        if (!Formato.pareceCabecera(titulo, palabras) && !pareceColumnaDeNif(hoja, columna)) {
            avisos.add("En la hoja «" + hoja.nombre() + "», la columna " + (char) ('A' + columna) + " se titula «"
                    + titulo + "» y ahí se espera el " + esperado + ": comprueba que no se ha movido ninguna columna.");
        }
    }

    /**
     * Si el título no lo dice pero lo que hay debajo tiene forma de NIF (8 cifras y una
     * letra, o una letra, 7 cifras y otra), la columna está bien: solo se titula distinto.
     */
    private static boolean pareceColumnaDeNif(Hoja hoja, int columna) {
        List<Fila> filas = sinCabecera(hoja);
        long conValor = filas.stream().filter(fila -> !fila.celda(columna).isEmpty()).count();
        long conForma = filas.stream()
                .map(fila -> Reglas.normalizarNif(fila.celda(columna)))
                .filter(nif -> nif.matches("\\d{8}[A-Z]|[A-Z]\\d{7}[A-Z0-9]"))
                .count();
        return conValor > 0 && conForma * 2 >= conValor;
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

    private static List<Fila> sinCabecera(Hoja hoja) {
        List<Fila> filas = hoja.filas();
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
