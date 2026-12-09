package com.facturas.datos;

import java.nio.file.Path;
import java.sql.SQLException;

/** La base ya la tiene abierta otra ventana de Facturas Dúo: dos a la vez no pueden. */
public final class BaseEnUso extends SQLException {
    public BaseEnUso(Path carpeta, SQLException causa) {
        super("Facturas Dúo ya está abierto en este equipo (los datos de " + carpeta
                + " solo los puede usar una ventana a la vez).", causa.getSQLState(), causa.getErrorCode(), causa);
    }
}
