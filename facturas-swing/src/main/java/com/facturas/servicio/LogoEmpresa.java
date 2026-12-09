package com.facturas.servicio;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * El logo se guarda dentro de la carpeta de datos, como {@code logo-<fecha>.<ext>}:
 * así no se pierde si se mueve o borra la imagen original, y viaja en las copias
 * de seguridad. Cada logo nuevo lleva otro nombre, para no cambiar el que está
 * guardado hasta que se guarde el nuevo.
 */
public final class LogoEmpresa {
    static final String PREFIJO = "logo-";
    private static final DateTimeFormatter MARCA = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS");

    private LogoEmpresa() {
    }

    /**
     * Copia el logo a la carpeta de datos, si no está ya ahí.
     *
     * @param ruta la ruta elegida, o vacía si no hay logo
     * @return la ruta que hay que guardar (vacía si no hay logo)
     */
    public static String aCarpeta(String ruta, Path carpetaDatos) throws IOException {
        if (ruta == null || ruta.isBlank()) {
            return "";
        }
        Path origen = Path.of(ruta).toAbsolutePath().normalize();
        Path carpeta = carpetaDatos.toAbsolutePath().normalize();
        if (carpeta.equals(origen.getParent())) {
            return origen.toString();
        }
        if (!Files.isRegularFile(origen)) {
            // Se guarda tal cual: la pantalla ya avisa de que el archivo no está.
            return ruta;
        }
        return copiar(origen, carpeta).toString();
    }

    /** Copia una imagen a la carpeta de datos con un nombre nuevo de logo. */
    static Path copiar(Path origen, Path carpeta) throws IOException {
        Files.createDirectories(carpeta);
        Path destino = carpeta.resolve(PREFIJO + LocalDateTime.now().format(MARCA) + extension(origen));
        Files.copy(origen, destino, StandardCopyOption.REPLACE_EXISTING);
        return destino;
    }

    /** Borra de la carpeta de datos los logos que ya no se usan. */
    public static void borrarOtros(Path carpetaDatos, String enUso) {
        Path usado = enUso == null || enUso.isBlank() ? null : Path.of(enUso).toAbsolutePath().normalize();
        if (!Files.isDirectory(carpetaDatos)) {
            return;
        }
        try (DirectoryStream<Path> logos = Files.newDirectoryStream(carpetaDatos, PREFIJO + "*")) {
            for (Path logo : logos) {
                if (!logo.toAbsolutePath().normalize().equals(usado)) {
                    Files.deleteIfExists(logo);
                }
            }
        } catch (IOException e) {
            // Un logo viejo que no se puede borrar no estorba.
        }
    }

    static String extension(Path archivo) {
        String nombre = archivo.getFileName().toString();
        int punto = nombre.lastIndexOf('.');
        String extension = punto < 0 ? "" : nombre.substring(punto).toLowerCase(Locale.ROOT);
        return extension.matches("\\.(png|jpe?g)") ? extension : ".png";
    }
}
