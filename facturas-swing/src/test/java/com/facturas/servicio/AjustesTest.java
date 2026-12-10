package com.facturas.servicio;

import com.facturas.dominio.FormaPago;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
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
    void borraLaConexionDeMySqlDeLasVersionesAnteriores() {
        nodo.put("db.url", "jdbc:mysql://localhost:3306/facturas_app");
        nodo.put("db.usuario", "root");
        nodo.put("db.contrasena", "secreta");
        nodo.put("formaPago", FormaPago.TRANSFERENCIA.name());

        ajustes.borrarConexionAntigua();

        for (String clave : Ajustes.CONEXION_ANTIGUA) {
            assertNull(nodo.get(clave, null), clave);
        }
        assertEquals(FormaPago.TRANSFERENCIA, ajustes.formaPago(), "lo demás se queda");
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
