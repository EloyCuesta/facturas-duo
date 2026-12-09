package com.facturas.datos;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Dónde guarda la app lo suyo. Los datos van a la carpeta de la aplicación del
 * usuario de Windows ({@code %APPDATA%\Facturas Duo}), fuera de la carpeta del
 * programa: así reinstalar o actualizar no los toca.
 * <p>
 * La variable de entorno {@code FACTURAS_DATOS} o la propiedad de Java
 * {@code facturas.datos} cambian esa carpeta (para pruebas o para llevar la app
 * en un USB).
 */
public final class Carpetas {
    static final String VARIABLE = "FACTURAS_DATOS";
    static final String PROPIEDAD = "facturas.datos";
    static final String NOMBRE = "Facturas Duo";

    private Carpetas() {
    }

    /** La carpeta de los datos: la base ({@code facturas.mv.db}) y el logo. */
    public static Path datos() {
        String elegida = System.getenv(VARIABLE);
        if (vacio(elegida)) {
            elegida = System.getProperty(PROPIEDAD);
        }
        if (!vacio(elegida)) {
            return Path.of(elegida.trim()).toAbsolutePath();
        }
        String appdata = System.getenv("APPDATA");
        if (!vacio(appdata)) {
            return Path.of(appdata, NOMBRE);
        }
        return casa().resolve("." + NOMBRE.toLowerCase().replace(' ', '-'));
    }

    /** «Documentos» del usuario, o su carpeta personal si no la hay. */
    public static Path documentos() {
        Path documentos = casa().resolve("Documents");
        return Files.isDirectory(documentos) ? documentos : casa();
    }

    /** Donde van las copias de seguridad automáticas: «Documentos/Facturas/Copias». */
    public static Path copias() {
        return documentos().resolve("Facturas").resolve("Copias");
    }

    private static Path casa() {
        return Path.of(System.getProperty("user.home"));
    }

    private static boolean vacio(String texto) {
        return texto == null || texto.isBlank();
    }
}
