package com.facturas.servicio;

import com.facturas.datos.BaseDatos.Configuracion;
import com.facturas.dominio.FormaPago;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Cada test usa su propio nodo de preferencias y lo borra: nunca toca los ajustes de la app. */
class AjustesTest {
    private Preferences nodo;
    private Ajustes ajustes;

    @BeforeEach
    void crear() {
        nodo = Preferences.userRoot().node("com/facturas/test-" + UUID.randomUUID());
        ajustes = new Ajustes(nodo);
    }

    @AfterEach
    void borrar() throws BackingStoreException {
        nodo.removeNode();
    }

    @Test
    void sinConexionGuardadaNoHayNada() {
        assertEquals(Optional.empty(), ajustes.conexion());
    }

    @Test
    void guardaYLeeLaConexion() {
        Configuracion conexion = Configuracion.local("servidor:3307", "ana", "");
        ajustes.conexion(conexion);
        assertEquals(Optional.of(conexion), new Ajustes(nodo).conexion());
    }

    @Test
    void recuerdaLaFormaDePagoYLaCarpeta() {
        assertEquals(FormaPago.METALICO, ajustes.formaPago(), "por defecto");
        ajustes.formaPago(FormaPago.TRANSFERENCIA);
        assertEquals(FormaPago.TRANSFERENCIA, ajustes.formaPago());

        assertTrue(ajustes.carpetaFacturas().endsWith("Facturas"));
        ajustes.carpetaFacturas(java.nio.file.Path.of("otra"));
        assertTrue(ajustes.carpetaFacturas().isAbsolute());
        assertTrue(ajustes.carpetaFacturas().endsWith("otra"));
    }
}
