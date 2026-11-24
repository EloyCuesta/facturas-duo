package com.facturas.servicio;

import com.facturas.datos.BaseDatos;
import com.facturas.dominio.FormaPago;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.prefs.Preferences;

/**
 * Lo que la app recuerda entre una vez y otra (en Windows, en el registro del
 * usuario). Antes la pantalla de configuración no guardaba nada.
 */
public final class Ajustes {
    private static final String CARPETA = "carpetaFacturas";
    private static final String FORMA_PAGO = "formaPago";
    private static final String ABRIR_CARPETA = "abrirCarpetaAlTerminar";
    private static final String ULTIMA_CARPETA_HOJAS = "ultimaCarpetaHojas";
    private static final String DB_URL = "db.url";
    private static final String DB_USUARIO = "db.usuario";
    private static final String DB_CONTRASENA = "db.contrasena";

    private final Preferences preferencias;

    public Ajustes() {
        this(Preferences.userRoot().node("com/facturas/facturas-duo"));
    }

    public Ajustes(Preferences preferencias) {
        this.preferencias = preferencias;
    }

    /** Por defecto, «Documentos/Facturas» del usuario: siempre se puede escribir en ella. */
    public Path carpetaFacturas() {
        String guardada = preferencias.get(CARPETA, "");
        if (!guardada.isBlank()) {
            return Path.of(guardada);
        }
        Path casa = Path.of(System.getProperty("user.home"));
        Path documentos = casa.resolve("Documents");
        return (Files.isDirectory(documentos) ? documentos : casa).resolve("Facturas");
    }

    public void carpetaFacturas(Path carpeta) {
        preferencias.put(CARPETA, carpeta.toAbsolutePath().toString());
    }

    public FormaPago formaPago() {
        FormaPago forma = FormaPago.desde(preferencias.get(FORMA_PAGO, ""));
        return forma == null ? FormaPago.METALICO : forma;
    }

    public void formaPago(FormaPago forma) {
        preferencias.put(FORMA_PAGO, forma.name());
    }

    public boolean abrirCarpetaAlTerminar() {
        return preferencias.getBoolean(ABRIR_CARPETA, true);
    }

    public void abrirCarpetaAlTerminar(boolean abrir) {
        preferencias.putBoolean(ABRIR_CARPETA, abrir);
    }

    /** Donde estaba la última hoja que se abrió, para empezar ahí el selector. */
    public Path ultimaCarpetaHojas() {
        String guardada = preferencias.get(ULTIMA_CARPETA_HOJAS, "");
        return guardada.isBlank() ? null : Path.of(guardada);
    }

    public void ultimaCarpetaHojas(Path carpeta) {
        if (carpeta != null) {
            preferencias.put(ULTIMA_CARPETA_HOJAS, carpeta.toAbsolutePath().toString());
        }
    }

    /**
     * La conexión de MySQL guardada desde la app, si se guardó alguna. Las
     * variables FACTURAS_DB_* siguen mandando sobre ella (ver {@link BaseDatos}).
     */
    public Optional<BaseDatos.Configuracion> conexion() {
        String url = preferencias.get(DB_URL, "");
        if (url.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(new BaseDatos.Configuracion(url, preferencias.get(DB_USUARIO, ""),
                preferencias.get(DB_CONTRASENA, "")));
    }

    /** Se guarda tal cual, también la contraseña: es el registro del usuario en este equipo. */
    public void conexion(BaseDatos.Configuracion configuracion) {
        preferencias.put(DB_URL, configuracion.url());
        preferencias.put(DB_USUARIO, configuracion.usuario());
        preferencias.put(DB_CONTRASENA, configuracion.contrasena());
    }
}
