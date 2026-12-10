package com.facturas.vista;

import com.facturas.dominio.Revision;
import com.facturas.importacion.Formato;

/**
 * Qué hacer con una fila de «Facturar el mes» que no se puede generar: en qué
 * celda del Excel o en qué pantalla se corrige. Parte del mensaje de
 * {@link com.facturas.dominio.Revisor}, que no se toca: aquí solo se añade el
 * dónde, con las letras de columna de {@link Formato}.
 */
final class Correccion {
    /** Dónde se arregla una fila bloqueada. */
    enum Donde {
        /** En una celda de la hoja del mes. */
        CELDA,
        /** En la ficha del cliente, en «Clientes» (o el nombre de la celda B). */
        CLIENTES,
        /** El cliente está en las hojas de clientes del mismo Excel: falta importarlo. */
        IMPORTAR,
        /** Faltan datos de quien factura, en «Mi empresa». */
        EMPRESA
    }

    /**
     * @param celda              «A3», o null si no se corrige en la hoja
     * @param clienteComprobado  false si la revisión se paró antes de buscar el cliente
     */
    record Pista(Donde donde, String celda, boolean clienteComprobado) {
    }

    private static final String NUMERO = columna("Nº");
    private static final String CLIENTE = columna("Cliente");
    private static final String BASE = columna("Base imponible");
    private static final String IVA = columna("IVA");
    private static final String TOTAL = columna("Total");

    private Correccion() {
    }

    /** @return null si la fila no tiene error, o si es un error que aún no se sabe explicar */
    static Pista pista(Revision revision) {
        if (!revision.esError()) {
            return null;
        }
        String mensaje = revision.mensaje();
        int fila = revision.fila().filaHoja();
        if (mensaje.startsWith("Completa los datos de tu empresa")) {
            return new Pista(Donde.EMPRESA, null, false);
        }
        if (mensaje.startsWith("Falta el número") || mensaje.startsWith("Número ")) {
            return new Pista(Donde.CELDA, NUMERO + fila, false);
        }
        if (mensaje.startsWith("Falta el cliente")) {
            return new Pista(Donde.CELDA, CLIENTE + fila, false);
        }
        if (mensaje.startsWith("Falta el total")) {
            return new Pista(Donde.CELDA, TOTAL + fila, false);
        }
        if (mensaje.startsWith("Falta la base")) {
            return new Pista(Donde.CELDA, BASE + fila, false);
        }
        if (mensaje.startsWith("Falta el IVA")) {
            return new Pista(Donde.CELDA, IVA + fila, false);
        }
        if (revision.sinCliente()) {
            return mensaje.endsWith("sin importar")
                    ? new Pista(Donde.IMPORTAR, null, true)
                    : new Pista(Donde.CLIENTES, CLIENTE + fila, true);
        }
        if (mensaje.startsWith("Hay ") || mensaje.startsWith("El cliente no tiene")) {
            return new Pista(Donde.CLIENTES, null, true);
        }
        return null;
    }

    /** Lo que dice la columna Estado: el motivo y, si se corrige en la hoja, la celda. */
    static String estado(Revision revision) {
        Pista pista = pista(revision);
        return pista == null || pista.celda() == null || pista.donde() != Donde.CELDA
                ? revision.mensaje()
                : revision.mensaje() + " (celda " + pista.celda() + ")";
    }

    /** Lo que dice la columna «Cliente encontrado». */
    static String clienteEncontrado(Revision revision) {
        if (revision.cliente() != null) {
            return revision.cliente().nombreFiscal();
        }
        Pista pista = pista(revision);
        return pista != null && !pista.clienteComprobado() ? "(sin comprobar)" : "";
    }

    /** Qué hacer, en una frase, para la línea de debajo de la tabla. */
    static String queHacer(Revision revision) {
        Pista pista = pista(revision);
        if (pista == null) {
            return revision.esError() ? "No se generará." : "";
        }
        return switch (pista.donde()) {
            case CELDA -> "Corrige la celda " + pista.celda() + " del Excel y pulsa «Volver a leer»."
                    + (pista.clienteComprobado() ? "" : " El cliente se comprueba después.");
            case CLIENTES -> pista.celda() == null
                    ? "Corrígelo en «Clientes» y vuelve aquí: se revisa solo."
                    : "Dalo de alta en «Clientes» o corrige el nombre en la celda " + pista.celda() + ".";
            case IMPORTAR -> "Pulsa «Importar clientes…» para darlo de alta.";
            case EMPRESA -> "Complétalos en «Mi empresa».";
        };
    }

    private static String columna(String cabecera) {
        return Formato.FACTURAS.columnas().stream()
                .filter(columna -> columna.cabecera().equals(cabecera))
                .map(Formato.Columna::letra)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Formato sin la columna «" + cabecera + "»"));
    }
}
