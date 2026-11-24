package com.facturas.dominio;

import java.util.ArrayList;
import java.util.List;

/** Quien emite las facturas (tabla {@code empresa}, una sola fila). */
public record Empresa(
        int id,
        String nombre,
        String nif,
        String direccion,
        String codigoPostal,
        String localidad,
        String telefono,
        String email,
        String logo
) {
    public Empresa {
        nombre = Textos.limpio(nombre);
        nif = Textos.limpio(nif);
        direccion = Textos.limpio(direccion);
        codigoPostal = Textos.limpio(codigoPostal);
        localidad = Textos.limpio(localidad);
        telefono = Textos.limpio(telefono);
        email = Textos.limpio(email);
        logo = Textos.limpio(logo);
    }

    public Empresa conId(int nuevoId) {
        return new Empresa(nuevoId, nombre, nif, direccion, codigoPostal, localidad, telefono, email, logo);
    }

    /**
     * Los datos que la plantilla vintage pinta siempre en la cabecera. Si falta
     * alguno no se genera ninguna factura. El logo es opcional.
     */
    public List<String> datosQueFaltan() {
        List<String> faltan = new ArrayList<>();
        if (nombre.isEmpty()) faltan.add("nombre");
        if (nif.isEmpty()) faltan.add("NIF");
        if (direccion.isEmpty()) faltan.add("dirección");
        if (codigoPostal.isEmpty()) faltan.add("código postal");
        if (localidad.isEmpty()) faltan.add("localidad");
        if (telefono.isEmpty()) faltan.add("teléfono");
        if (email.isEmpty()) faltan.add("email");
        return faltan;
    }

    public boolean estaCompleta() {
        return datosQueFaltan().isEmpty();
    }
}
