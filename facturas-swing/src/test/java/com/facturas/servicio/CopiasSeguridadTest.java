package com.facturas.servicio;

import com.facturas.Ejemplos;
import com.facturas.datos.BaseDePrueba;
import com.facturas.datos.ClienteRepositorio;
import com.facturas.datos.EmpresaRepositorio;
import com.facturas.datos.FacturaRepositorio;
import com.facturas.dominio.Cliente;
import com.facturas.dominio.Empresa;
import com.facturas.dominio.FacturaGuardada;
import com.facturas.dominio.FormaPago;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import javax.imageio.ImageIO;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CopiasSeguridadTest extends BaseDePrueba {
    @TempDir
    Path fuera;
    private final AtomicLong segundos = new AtomicLong(1_706_200_000L);
    private CopiasSeguridad copias;
    private ClienteRepositorio clientes;

    @BeforeEach
    void preparar() {
        // Un reloj que avanza un segundo cada vez que se mira: cada copia tiene su nombre.
        Clock reloj = new Clock() {
            @Override
            public ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(ZoneId zona) {
                return this;
            }

            @Override
            public Instant instant() {
                return Instant.ofEpochSecond(segundos.getAndIncrement());
            }
        };
        copias = new CopiasSeguridad(db, fuera.resolve("Copias"), reloj);
        clientes = new ClienteRepositorio(db);
    }

    @Test
    void hacerYRestaurarDevuelveLosDatosDeAntes() throws Exception {
        Cliente cliente = clientes.guardar(Ejemplos.comercio().conId(0));
        FacturaRepositorio facturas = new FacturaRepositorio(db);
        db.enTransaccion(c -> facturas.sustituir(c, FacturaGuardada.nueva(
                Ejemplos.factura("269", cliente, "21.03", "4.42", "25.45", FormaPago.METALICO), Path.of("f.pdf"))));
        Path zip = copias.hacer(fuera.resolve("mi copia.zip"));

        clientes.guardar(Ejemplos.comunidad().conId(0));
        db.enTransaccion(c -> facturas.sustituir(c, FacturaGuardada.nueva(
                Ejemplos.factura("270", cliente, "1", "0", "1", FormaPago.METALICO), Path.of("g.pdf"))));
        assertEquals(2, clientes.contar());

        Optional<Path> anterior = copias.restaurar(zip);

        assertEquals(1, clientes.contar());
        assertEquals(List.of("269"), facturas.buscar("", "", "").stream().map(FacturaGuardada::numero).toList());
        assertEquals(Optional.of(269L), facturas.ultimoNumero());
        assertTrue(anterior.isPresent(), "lo de antes queda guardado en la carpeta de copias");

        // Y se puede volver a lo de antes de restaurar.
        copias.restaurar(anterior.get());
        assertEquals(2, clientes.contar());
        assertEquals(2, facturas.contar());

        // Tras restaurar, la base sigue admitiendo datos nuevos (los contadores de id siguen bien).
        clientes.guardar(new Cliente(0, "Otro", "", "X9", "", "", "", "", ""));
        assertEquals(3, clientes.contar());
    }

    @Test
    void restaurarSobreUnArchivoApartadoMantieneElOrdenSinTildes() throws Exception {
        for (String[] cliente : new String[][]{{"zapatería", "1"}, {"Álvarez", "2"}, {"barra", "3"}}) {
            clientes.guardar(new Cliente(0, cliente[0], "", cliente[1], "", "", "", "", ""));
        }
        Path zip = copias.hacer(fuera.resolve("copia.zip"));

        copias.restaurarApartandoLaActual(zip);

        assertEquals(List.of("Álvarez", "barra", "zapatería"),
                clientes.todos().stream().map(Cliente::nombreComercial).toList());
        try (var archivos = Files.list(db.carpeta())) {
            assertTrue(archivos.anyMatch(a -> a.getFileName().toString().contains(".apartado-")),
                    "el archivo de antes se aparta, no se borra");
        }
    }

    @Test
    void laCopiaAutomaticaSoloSeHaceSiAlgoCambio() throws Exception {
        clientes.guardar(Ejemplos.comercio().conId(0));
        assertTrue(copias.automatica().isPresent(), "la primera siempre");
        assertEquals(Optional.empty(), copias.automatica(), "sin cambios no hace otra");

        clientes.guardar(Ejemplos.comunidad().conId(0));
        assertTrue(copias.automatica().isPresent());
        assertEquals(2, copias.copias().size());
    }

    @Test
    void guardaSoloLasUltimasDiez() throws Exception {
        for (int i = 0; i < CopiasSeguridad.CONSERVAR + 3; i++) {
            copias.hacerEnCarpeta();
        }
        List<Path> hechas = copias.copias();
        assertEquals(CopiasSeguridad.CONSERVAR, hechas.size());
        assertEquals(hechas.get(0), copias.ultima().orElseThrow());
        assertTrue(hechas.get(0).getFileName().toString().compareTo(hechas.get(9).getFileName().toString()) > 0);
    }

    @Test
    void unArchivoQueNoEsUnaCopiaNoTocaLosDatos() throws Exception {
        clientes.guardar(Ejemplos.comercio().conId(0));

        Path roto = fuera.resolve("roto.zip");
        Files.writeString(roto, "esto no es un zip");
        assertThrows(IOException.class, () -> copias.restaurar(roto));

        Path otro = fuera.resolve("otro.zip");
        try (var salida = new java.util.zip.ZipOutputStream(Files.newOutputStream(otro))) {
            salida.putNextEntry(new java.util.zip.ZipEntry("datos.sql"));
            salida.write("CREATE TABLE cosas (id INT);".getBytes());
            salida.closeEntry();
        }
        SQLException error = assertThrows(SQLException.class, () -> copias.restaurar(otro));
        assertTrue(error.getMessage().contains("no es de Facturas Dúo"), error.getMessage());

        assertEquals(1, clientes.contar(), "los datos siguen como estaban");
    }

    @Test
    void elLogoViajaEnLaCopia() throws Exception {
        Path imagen = fuera.resolve("mi logo.png");
        ImageIO.write(new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB), "png", imagen.toFile());
        String guardado = LogoEmpresa.aCarpeta(imagen.toString(), db.carpeta());
        assertEquals(db.carpeta(), Path.of(guardado).getParent(), "el logo se copia a la carpeta de datos");
        EmpresaRepositorio empresas = new EmpresaRepositorio(db);
        Empresa e = Ejemplos.empresa();
        empresas.guardar(new Empresa(0, e.nombre(), e.nif(), e.direccion(), e.codigoPostal(), e.localidad(),
                e.telefono(), e.email(), guardado));
        Path zip = copias.hacer(fuera.resolve("con-logo.zip"));

        Files.delete(Path.of(guardado));
        copias.restaurar(zip);

        Path restaurado = Path.of(empresas.obtener().orElseThrow().logo());
        assertTrue(Files.exists(restaurado));
        assertEquals(db.carpeta(), restaurado.getParent());
        assertArrayEquals(Files.readAllBytes(imagen), Files.readAllBytes(restaurado));
    }

    @Test
    void unLogoQueYaEstaEnLaCarpetaNoSeCopiaOtraVez() throws Exception {
        Path imagen = fuera.resolve("logo.jpg");
        Files.writeString(imagen, "x");
        String primero = LogoEmpresa.aCarpeta(imagen.toString(), db.carpeta());
        assertTrue(primero.endsWith(".jpg"));
        assertEquals(primero, LogoEmpresa.aCarpeta(primero, db.carpeta()));
        assertEquals("", LogoEmpresa.aCarpeta("", db.carpeta()));

        String segundo = LogoEmpresa.aCarpeta(imagen.toString(), db.carpeta());
        LogoEmpresa.borrarOtros(db.carpeta(), segundo);
        assertFalse(Files.exists(Path.of(primero)), "el logo viejo se borra");
        assertTrue(Files.exists(Path.of(segundo)));
    }
}
