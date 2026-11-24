package com.facturas.datos;

import com.facturas.datos.BaseDatos.Configuracion;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** La configuración de la conexión, sin necesidad de MySQL. */
class BaseDatosTest {
    private static final String[] PROPIEDADES = {"facturas.db.url", "facturas.db.user", "facturas.db.password"};

    @BeforeEach
    void sinVariablesNiPropiedades() {
        assumeTrue(System.getenv("FACTURAS_DB_URL") == null && System.getenv("FACTURAS_DB_USER") == null
                && System.getenv("FACTURAS_DB_PASSWORD") == null, "hay variables FACTURAS_DB_* en este equipo");
        borrarPropiedades();
    }

    @AfterEach
    void borrarPropiedades() {
        for (String propiedad : PROPIEDADES) {
            System.clearProperty(propiedad);
        }
    }

    @Test
    void sinNadaGuardadoUsaLosValoresDeSiempre() {
        Configuracion configuracion = Configuracion.desdeEntorno();
        assertEquals(BaseDatos.URL_POR_DEFECTO, configuracion.url());
        assertEquals("root", configuracion.usuario());
        assertEquals("mysql", configuracion.contrasena());
        assertTrue(configuracion.url().contains("connectTimeout=5000"));
        assertTrue(Configuracion.variablesQueMandan().isEmpty());
    }

    @Test
    void loGuardadoEnLaAppSeUsaSiNoHayVariables() {
        Configuracion guardada = Configuracion.local("servidor:3307", "ana", "");
        Configuracion configuracion = Configuracion.desdeEntorno(guardada);
        assertEquals(guardada, configuracion, "una contraseña vacía guardada también vale");
    }

    @Test
    void lasPropiedadesMandanSobreLoGuardado() {
        System.setProperty("facturas.db.user", "luis");
        Configuracion configuracion = Configuracion.desdeEntorno(Configuracion.local("servidor:3307", "ana", "x"));
        assertEquals("luis", configuracion.usuario());
        assertEquals("servidor:3307", configuracion.servidor(), "lo demás sigue saliendo de lo guardado");
        assertEquals("x", configuracion.contrasena());
        assertEquals(List.of("facturas.db.user"), Configuracion.variablesQueMandan());
    }

    @Test
    void unaUrlGuardadaVaciaNoVale() {
        Configuracion configuracion = Configuracion.desdeEntorno(new Configuracion("", "", "x"));
        assertEquals(BaseDatos.URL_POR_DEFECTO, configuracion.url());
        assertEquals("root", configuracion.usuario());
    }

    @Test
    void formaLaUrlYSacaElServidor() {
        Configuracion local = Configuracion.local(" 192.168.1.20:3306 ", "ana", "x");
        assertEquals("jdbc:mysql://192.168.1.20:3306/facturas_app?" + BaseDatos.PARAMETROS, local.url());
        assertEquals("192.168.1.20:3306", local.servidor());
        assertEquals("localhost:3306", Configuracion.local("", "ana", "x").servidor());
        assertEquals("db", new Configuracion("jdbc:mysql://db?x=1", "a", "b").servidor());
        assertEquals("localhost:3306", new Configuracion("otra cosa", "a", "b").servidor());
    }

    @Test
    void laDescripcionNoEnsenaLaContrasenaNiLosParametros() {
        String descripcion = Configuracion.local("localhost:3306", "ana", "secreta").descripcion();
        assertEquals("jdbc:mysql://localhost:3306/facturas_app (usuario ana)", descripcion);
        assertFalse(descripcion.contains("secreta"));
    }

    @Test
    void elEsquemaNoCreaNiEligeLaBase() {
        List<String> sentencias = BaseDatos.sentenciasDelEsquema();
        assertEquals(3, sentencias.size());
        assertTrue(sentencias.stream().allMatch(s -> s.startsWith("CREATE TABLE IF NOT EXISTS")), sentencias::toString);
    }

    @Test
    void cambiarLaConexionLaUsaAlMomento() {
        BaseDatos db = new BaseDatos(Configuracion.desdeEntorno());
        Configuracion otra = Configuracion.local("otro:3306", "ana", "x");
        db.cambiar(otra);
        assertEquals(otra, db.configuracion());
    }
}
