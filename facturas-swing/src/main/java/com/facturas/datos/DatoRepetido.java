package com.facturas.datos;

import java.sql.SQLException;

/** Se intentó guardar algo que tiene que ser único (por ejemplo, el NIF de un cliente). */
public final class DatoRepetido extends SQLException {
    public DatoRepetido(String mensaje, SQLException causa) {
        super(mensaje, causa.getSQLState(), causa.getErrorCode(), causa);
    }
}
