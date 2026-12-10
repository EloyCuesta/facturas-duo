package com.facturas.vista;

import com.facturas.datos.BaseDatos;
import com.facturas.datos.ClienteRepositorio;
import com.facturas.datos.EmpresaRepositorio;
import com.facturas.datos.FacturaRepositorio;
import com.facturas.pdf.GeneradorPdf;
import com.facturas.servicio.Ajustes;
import com.facturas.servicio.CopiasSeguridad;
import com.facturas.servicio.Facturacion;

import java.util.function.Consumer;

/** Lo que comparten las pantallas: los datos, los ajustes, las copias y cómo ir a otra pantalla. */
final class Contexto {
    final BaseDatos db;
    final Ajustes ajustes;
    final ClienteRepositorio clientes;
    final EmpresaRepositorio empresas;
    final FacturaRepositorio facturas;
    final Facturacion facturacion;
    final CopiasSeguridad copias;
    private Consumer<Pantalla.Nombre> navegador = nombre -> { };

    Contexto(BaseDatos db, Ajustes ajustes, CopiasSeguridad copias) {
        this.db = db;
        this.ajustes = ajustes;
        this.clientes = new ClienteRepositorio(db);
        this.empresas = new EmpresaRepositorio(db);
        this.facturas = new FacturaRepositorio(db);
        this.facturacion = new Facturacion(db, new GeneradorPdf());
        this.copias = copias;
    }

    void navegador(Consumer<Pantalla.Nombre> navegador) {
        this.navegador = navegador;
    }

    void ir(Pantalla.Nombre pantalla) {
        navegador.accept(pantalla);
    }
}
