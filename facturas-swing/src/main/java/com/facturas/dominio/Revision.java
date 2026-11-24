package com.facturas.dominio;

/**
 * El resultado de revisar una fila de la hoja antes de generar su factura.
 *
 * @param cliente el cliente encontrado, o null si no se encontró uno solo
 */
public record Revision(FilaFactura fila, Cliente cliente, Estado estado, String mensaje) {
    public static final String CLIENTE_NO_ENCONTRADO = "Cliente no encontrado";

    public enum Estado {
        /** Se puede generar. */
        LISTA,
        /** Ese número ya está en el historial: solo se vuelve a generar si se pide. */
        YA_GENERADA,
        /** Falta algo o hay un dato mal: no se genera. */
        ERROR
    }

    public boolean sinCliente() {
        return mensaje.startsWith(CLIENTE_NO_ENCONTRADO);
    }

    public boolean esError() {
        return estado == Estado.ERROR;
    }

    public boolean seGenera(boolean sustituirYaGeneradas) {
        return estado == Estado.LISTA || (sustituirYaGeneradas && estado == Estado.YA_GENERADA);
    }
}
