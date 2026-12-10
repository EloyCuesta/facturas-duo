package com.facturas.dominio;

import com.facturas.dominio.Revision.Estado;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Revisa las filas de la hoja de facturas del mes antes de generar. Es la única
 * validación: la pantalla y la generación usan la misma.
 */
public final class Revisor {
    private final Empresa empresa;
    private final List<Cliente> clientes;
    private final Set<String> numerosGenerados;
    private final List<ClienteLeido> clientesDelArchivo;

    /**
     * @param empresa          los datos del emisor, o null si aún no se han guardado
     * @param clientes         todos los clientes de la base de datos
     * @param numerosGenerados los números que ya están en el historial
     */
    public Revisor(Empresa empresa, Collection<Cliente> clientes, Collection<String> numerosGenerados) {
        this(empresa, clientes, numerosGenerados, List.of());
    }

    /**
     * @param clientesDelArchivo los clientes de las hojas «comercios» y «sociedades» del
     *                           mismo Excel, si las trae: para decir que un cliente no
     *                           encontrado está ahí, pero sin importar
     */
    public Revisor(Empresa empresa, Collection<Cliente> clientes, Collection<String> numerosGenerados,
                   List<ClienteLeido> clientesDelArchivo) {
        this.empresa = empresa;
        this.clientes = List.copyOf(clientes);
        this.numerosGenerados = Set.copyOf(numerosGenerados);
        this.clientesDelArchivo = List.copyOf(clientesDelArchivo);
    }

    public List<Revision> revisar(List<FilaFactura> filas) {
        Set<String> vistos = new HashSet<>();
        List<Revision> revisiones = new ArrayList<>();
        for (FilaFactura fila : filas) {
            revisiones.add(revisar(fila, vistos));
        }
        return revisiones;
    }

    private Revision revisar(FilaFactura fila, Set<String> vistos) {
        if (empresa == null || !empresa.estaCompleta()) {
            return error(fila, null, "Completa los datos de tu empresa");
        }
        // En la hoja, una fila que no se factura lleva guiones en vez de número («-------»).
        if (fila.numero().isEmpty() || fila.numero().matches("[-–—_.]+")) {
            return error(fila, null, "Falta el número de factura");
        }
        if (!Reglas.numeroValido(fila.numero())) {
            return error(fila, null, "Número no válido: solo cifras");
        }
        if (!vistos.add(fila.numero())) {
            return error(fila, null, "Número repetido en la hoja");
        }
        if (fila.cliente().isEmpty()) {
            return error(fila, null, "Falta el cliente");
        }
        if (!positivo(fila.total())) {
            return error(fila, null, "Falta el total o no es mayor que cero");
        }
        if (!positivo(fila.base())) {
            return error(fila, null, "Falta la base imponible o no es mayor que cero");
        }
        if (fila.iva() == null || fila.iva().signum() < 0) {
            return error(fila, null, "Falta el IVA o es negativo");
        }

        List<Cliente> encontrados = clientes.stream()
                .filter(cliente -> Reglas.coincideNombre(fila.cliente(), cliente))
                .toList();
        if (encontrados.isEmpty()) {
            return error(fila, null, clienteNoEncontrado(fila.cliente()));
        }
        if (encontrados.size() > 1) {
            List<String> nifs = encontrados.stream().map(Cliente::nif).toList();
            return error(fila, null, "Hay " + encontrados.size() + " clientes con ese nombre (NIF "
                    + String.join(", ", nifs) + "): cambia el nombre comercial de uno");
        }
        Cliente cliente = encontrados.get(0);
        if (cliente.nif().isEmpty()) {
            return error(fila, cliente, "El cliente no tiene NIF");
        }
        if (cliente.direccion().isEmpty()) {
            return error(fila, cliente, "El cliente no tiene dirección");
        }

        if (numerosGenerados.contains(fila.numero())) {
            return new Revision(fila, cliente, Estado.YA_GENERADA, "Ya generada");
        }
        return new Revision(fila, cliente, Estado.LISTA, "Lista");
    }

    /**
     * Por qué no se encuentra: si el cliente está en las hojas de clientes del mismo
     * archivo es que falta importarlo; si no, se sugiere el nombre más parecido.
     */
    private String clienteNoEncontrado(String nombre) {
        for (ClienteLeido leido : clientesDelArchivo) {
            if (Reglas.coincideNombre(nombre, leido.cliente())) {
                return Revision.CLIENTE_NO_ENCONTRADO + ": está en la " + leido.donde() + ", sin importar";
            }
        }
        String parecido = Reglas.clienteParecido(nombre, clientes);
        return parecido == null
                ? Revision.CLIENTE_NO_ENCONTRADO
                : Revision.CLIENTE_NO_ENCONTRADO + ": ¿es «" + parecido + "»?";
    }

    private static Revision error(FilaFactura fila, Cliente cliente, String mensaje) {
        return new Revision(fila, cliente, Estado.ERROR, mensaje);
    }

    private static boolean positivo(BigDecimal importe) {
        return importe != null && importe.signum() > 0;
    }
}
