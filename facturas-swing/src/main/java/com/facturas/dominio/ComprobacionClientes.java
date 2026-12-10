package com.facturas.dominio;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Lo que va a pasar al importar unos clientes, antes de tocar la base de datos.
 * La pantalla lo enseña para confirmar y el repositorio lo usa para guardar, así
 * que lo que se ve es lo que se hace.
 *
 * <ul>
 *   <li>Un cliente se reconoce por el NIF, sin contar guiones ni espacios.</li>
 *   <li>Al actualizar, una celda vacía en la hoja no borra lo que ya había
 *       (antes, un email vacío en la hoja borraba el que se había escrito a mano).</li>
 *   <li>Si dos filas de la hoja tienen el mismo NIF, se importa la primera y la otra
 *       se avisa (antes la segunda pisaba a la primera sin decir nada).</li>
 * </ul>
 */
public final class ComprobacionClientes {
    public enum Tipo {
        NUEVO("Nuevo"),
        ACTUALIZA("Se actualiza"),
        SIN_CAMBIOS("Sin cambios"),
        REPETIDO("No se importa");

        private final String texto;

        Tipo(String texto) {
            this.texto = texto;
        }

        @Override
        public String toString() {
            return texto;
        }
    }

    /** Un dato que cambia en un cliente que ya existía. */
    public record Cambio(String campo, String antes, String despues) {
        @Override
        public String toString() {
            return campo + ": «" + antes + "» → «" + despues + "»";
        }
    }

    /**
     * @param existente el cliente que ya estaba en la base de datos con ese NIF, o null
     * @param queda     cómo queda el cliente tras importar (con el id del existente)
     * @param avisos    cosas a revisar; no impiden importar
     */
    public record Resultado(ClienteLeido leido, Tipo tipo, Cliente existente, Cliente queda, List<Cambio> cambios,
                            List<String> avisos) {
        public boolean seGuarda() {
            return tipo == Tipo.NUEVO || tipo == Tipo.ACTUALIZA;
        }

        public boolean tieneAvisos() {
            return !avisos.isEmpty();
        }
    }

    private static final List<Campo> CAMPOS = List.of(
            new Campo("Nombre comercial", Cliente::nombreComercial),
            new Campo("Razón social", Cliente::razonSocial),
            new Campo("Dirección", Cliente::direccion),
            new Campo("Código postal", Cliente::codigoPostal),
            new Campo("Localidad", Cliente::localidad),
            new Campo("Teléfono", Cliente::telefono),
            new Campo("Email", Cliente::email));

    private record Campo(String nombre, Function<Cliente, String> valor) {
    }

    private ComprobacionClientes() {
    }

    public static List<Resultado> comprobar(List<ClienteLeido> leidos, Collection<Cliente> existentes) {
        Map<String, Cliente> existentePorNif = new HashMap<>();
        for (Cliente cliente : existentes) {
            existentePorNif.put(Reglas.normalizarNif(cliente.nif()), cliente);
        }
        // Cómo quedan todos los clientes después de importar, para ver qué nombres chocan.
        Map<String, Cliente> despues = new LinkedHashMap<>(existentePorNif);
        Map<String, ClienteLeido> primeraFila = new HashMap<>();

        List<Resultado> resultados = new ArrayList<>();
        for (ClienteLeido leido : leidos) {
            String nif = Reglas.normalizarNif(leido.cliente().nif());
            ClienteLeido anterior = primeraFila.putIfAbsent(nif, leido);
            if (anterior != null) {
                resultados.add(new Resultado(leido, Tipo.REPETIDO, null, null, List.of(),
                        List.of("Mismo NIF que " + anterior.donde() + " («" + anterior.cliente().nombreComercial()
                                + "»): se importa aquella y esta no")));
                continue;
            }
            Cliente existente = existentePorNif.get(nif);
            if (existente == null) {
                Cliente nuevo = leido.cliente().conId(0).conNif(nif);
                despues.put(nif, nuevo);
                resultados.add(new Resultado(leido, Tipo.NUEVO, null, nuevo, List.of(), new ArrayList<>()));
                continue;
            }
            Cliente queda = combinar(existente, leido.cliente());
            List<Cambio> cambios = cambios(existente, queda);
            despues.put(nif, queda);
            resultados.add(new Resultado(leido, cambios.isEmpty() ? Tipo.SIN_CAMBIOS : Tipo.ACTUALIZA, existente,
                    queda, cambios, new ArrayList<>()));
        }

        for (Resultado resultado : resultados) {
            if (resultado.tipo() != Tipo.REPETIDO) {
                resultado.avisos().addAll(avisos(resultado.queda(), despues.values()));
            }
        }
        return resultados.stream()
                .map(r -> new Resultado(r.leido(), r.tipo(), r.existente(), r.queda(), r.cambios(),
                        List.copyOf(r.avisos())))
                .toList();
    }

    /**
     * El cliente tal como queda al actualizarlo con una fila de la hoja: lo que trae
     * la hoja manda, pero una celda vacía no borra lo que ya había.
     */
    public static Cliente combinar(Cliente existente, Cliente deLaHoja) {
        return new Cliente(existente.id(),
                elegir(deLaHoja.nombreComercial(), existente.nombreComercial()),
                elegir(deLaHoja.razonSocial(), existente.razonSocial()),
                Reglas.normalizarNif(deLaHoja.nif()),
                elegir(deLaHoja.direccion(), existente.direccion()),
                elegir(deLaHoja.codigoPostal(), existente.codigoPostal()),
                elegir(deLaHoja.localidad(), existente.localidad()),
                elegir(deLaHoja.telefono(), existente.telefono()),
                elegir(deLaHoja.email(), existente.email()));
    }

    private static String elegir(String nuevo, String anterior) {
        return nuevo.isEmpty() ? anterior : nuevo;
    }

    private static List<Cambio> cambios(Cliente antes, Cliente despues) {
        List<Cambio> cambios = new ArrayList<>();
        for (Campo campo : CAMPOS) {
            String viejo = campo.valor().apply(antes);
            String nuevo = campo.valor().apply(despues);
            if (!viejo.equals(nuevo)) {
                cambios.add(new Cambio(campo.nombre(), viejo, nuevo));
            }
        }
        // El NIF no se compara: es por lo que se reconoce al cliente, y que pase de
        // «12345678-Z» a «12345678Z» no es un cambio que haya que revisar.
        return cambios;
    }

    /** Lo que conviene revisar de un cliente, sabiendo cómo quedan todos los demás. */
    static List<String> avisos(Cliente cliente, Collection<Cliente> todos) {
        List<String> avisos = new ArrayList<>();
        if (!Reglas.nifValido(cliente.nif())) {
            avisos.add("El NIF «" + cliente.nif() + "» no parece correcto: revisa la letra o las cifras");
        }
        if (cliente.direccion().isEmpty()) {
            avisos.add("Sin dirección: no se le podrá facturar hasta completarla");
        }
        if (cliente.codigoPostal().isEmpty() || cliente.localidad().isEmpty()) {
            avisos.add("Sin código postal o localidad");
        } else if (!cliente.codigoPostal().matches("\\d{5}")) {
            avisos.add("El código postal «" + cliente.codigoPostal() + "» no tiene 5 cifras");
        }
        if (!cliente.email().isEmpty() && !cliente.email().matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
            avisos.add("El email «" + cliente.email() + "» no parece válido");
        }
        String nif = Reglas.normalizarNif(cliente.nif());
        for (Cliente otro : todos) {
            if (Reglas.normalizarNif(otro.nif()).equals(nif)) {
                continue;
            }
            String choca = nombreQueChoca(cliente, otro);
            if (choca != null) {
                avisos.add("Otro cliente (NIF " + otro.nif() + ") también se llama «" + choca
                        + "»: en la hoja del mes no se sabrá cuál es");
            }
        }
        return avisos;
    }

    /**
     * El nombre con el que la hoja del mes encontraría a los dos clientes, o null.
     * Que dos locales del mismo dueño compartan la razón social no se avisa: en la
     * hoja del mes se escribe el nombre comercial.
     */
    private static String nombreQueChoca(Cliente uno, Cliente otro) {
        String comercial = Reglas.claveNombre(uno.nombreComercial());
        if (!comercial.isEmpty() && (comercial.equals(Reglas.claveNombre(otro.nombreComercial()))
                || comercial.equals(Reglas.claveNombre(otro.razonSocial())))) {
            return uno.nombreComercial();
        }
        String razon = Reglas.claveNombre(uno.razonSocial());
        if (!razon.isEmpty() && !razon.equals(comercial) && razon.equals(Reglas.claveNombre(otro.nombreComercial()))) {
            return uno.razonSocial();
        }
        return null;
    }
}
