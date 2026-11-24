package com.facturas.dominio;

/**
 * Un cliente tal como se guarda en la tabla {@code clientes}.
 *
 * <p>El nombre comercial es el rótulo del negocio («El salón vintage») y la razón
 * social es quien factura («Ana Pérez Gómez»). En las sociedades suelen coincidir.
 * Si la razón social está vacía, el nombre fiscal es el comercial.
 */
public record Cliente(
        int id,
        String nombreComercial,
        String razonSocial,
        String nif,
        String direccion,
        String codigoPostal,
        String localidad,
        String telefono,
        String email
) {
    public Cliente {
        nombreComercial = Textos.limpio(nombreComercial);
        razonSocial = Textos.limpio(razonSocial);
        nif = Textos.limpio(nif);
        direccion = Textos.limpio(direccion);
        codigoPostal = Textos.limpio(codigoPostal);
        localidad = Textos.limpio(localidad);
        telefono = Textos.limpio(telefono);
        email = Textos.limpio(email);
    }

    public Cliente conId(int nuevoId) {
        return new Cliente(nuevoId, nombreComercial, razonSocial, nif, direccion, codigoPostal, localidad, telefono, email);
    }

    public Cliente conNif(String nuevoNif) {
        return new Cliente(id, nombreComercial, razonSocial, nuevoNif, direccion, codigoPostal, localidad, telefono, email);
    }

    /** El nombre que va en la línea «Nombre:» de la factura. */
    public String nombreFiscal() {
        return razonSocial.isEmpty() ? nombreComercial : razonSocial;
    }
}
