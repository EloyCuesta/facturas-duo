package com.facturas.vista;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PantallaFacturarTest {
    @TempDir
    Path carpeta;

    /** Si no se notara, tras corregir el Excel se volverían a generar los importes de antes. */
    @Test
    void notaQueElExcelSeHaGuardadoDespuesDeLeerlo() throws Exception {
        Path excel = Files.writeString(carpeta.resolve("mes.xlsx"), "x");
        FileTime alLeerlo = PantallaFacturar.guardadoEn(excel.toFile());
        assertFalse(PantallaFacturar.haCambiado(excel.toFile(), alLeerlo));

        Files.setLastModifiedTime(excel, FileTime.fromMillis(alLeerlo.toMillis() + 60_000));
        assertTrue(PantallaFacturar.haCambiado(excel.toFile(), alLeerlo));
    }

    @Test
    void sinExcelLeidoOSiYaNoEstaNoHayNadaQueReleer() throws Exception {
        Path excel = Files.writeString(carpeta.resolve("mes.xlsx"), "x");
        FileTime alLeerlo = PantallaFacturar.guardadoEn(excel.toFile());
        assertFalse(PantallaFacturar.haCambiado(null, null));
        assertFalse(PantallaFacturar.haCambiado(excel.toFile(), null));

        Files.delete(excel);
        assertFalse(PantallaFacturar.haCambiado(excel.toFile(), alLeerlo));
    }
}
