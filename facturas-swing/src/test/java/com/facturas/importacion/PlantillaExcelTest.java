package com.facturas.importacion;

import com.facturas.Ejemplos;
import com.facturas.dominio.Cliente;
import com.facturas.dominio.ClienteLeido;
import com.facturas.dominio.Revision;
import com.facturas.dominio.Revisor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PlantillaExcelTest {
    @TempDir
    Path carpeta;

    /** La plantilla se lee sin avisos y sus ejemplos casan: importando sus clientes, las facturas quedan listas. */
    @Test
    void laPlantillaSeLeeYSusFacturasQuedanListas() throws Exception {
        Path archivo = carpeta.resolve(PlantillaExcel.NOMBRE_ARCHIVO);
        PlantillaExcel.escribir(archivo);

        LectorHojas.Libro libro = LectorHojas.leer(archivo.toFile());
        ImportadorFacturas.Leidas facturas = new ImportadorFacturas().leerConHoja(libro);
        assertEquals(ImportadorFacturas.HOJA, facturas.hoja());
        assertEquals(List.of(), facturas.avisos());
        assertEquals(2, facturas.filas().size());
        assertEquals(new BigDecimal("10.50"), facturas.filas().get(0).iva());
        assertEquals(new BigDecimal("60.50"), facturas.filas().get(0).total());

        ImportadorClientes.ClientesLeidos clientes = new ImportadorClientes().leer(libro);
        assertEquals(2, clientes.leidos().size());
        assertEquals(0, clientes.omitidas());
        assertEquals(List.of(), clientes.avisos());

        List<Cliente> dados = new ArrayList<>();
        int id = 1;
        for (ClienteLeido leido : clientes.leidos()) {
            dados.add(leido.cliente().conId(id++));
        }
        List<Revision> revisiones = new Revisor(Ejemplos.empresa(), dados, Set.of()).revisar(facturas.filas());
        assertEquals(List.of(Revision.Estado.LISTA, Revision.Estado.LISTA),
                revisiones.stream().map(Revision::estado).toList());
        assertEquals("Limpieza de cristales", revisiones.get(0).fila().concepto(revisiones.get(0).cliente()));
        assertEquals("Limpieza de comunidad (abril mayo junio)",
                revisiones.get(1).fila().concepto(revisiones.get(1).cliente()));
    }
}
