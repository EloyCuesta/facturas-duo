package com.facturas.pdf;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * El logo de la empresa ya preparado para la factura: sin el fondo gris o blanco
 * que lo rodea y reducido a lo que se necesita para imprimirlo bien (antes se
 * metía entero y cada PDF pesaba alrededor de 1 MB).
 */
public final class Logo {
    /** Lado máximo en píxeles: el hueco del logo mide unos 120 pt, así que da más de 300 ppp. */
    static final int LADO_MAXIMO = 600;

    private static final Map<Path, Guardado> CACHE = new HashMap<>();

    private final BufferedImage imagen;
    private final byte[] png;

    private Logo(BufferedImage imagen, byte[] png) {
        this.imagen = imagen;
        this.png = png;
    }

    /**
     * Carga el logo de una ruta. Devuelve vacío si no hay ruta o el archivo ya no
     * existe; lanza IOException si existe pero no es una imagen.
     * Se recuerda mientras el archivo no cambie, para no procesarlo en cada factura.
     */
    public static Optional<Logo> cargar(String ruta) throws IOException {
        if (ruta == null || ruta.isBlank()) {
            return Optional.empty();
        }
        Path archivo = Path.of(ruta).toAbsolutePath();
        if (!Files.isRegularFile(archivo)) {
            return Optional.empty();
        }
        FileTime modificado = Files.getLastModifiedTime(archivo);
        synchronized (CACHE) {
            Guardado guardado = CACHE.get(archivo);
            if (guardado != null && guardado.modificado().equals(modificado)) {
                return Optional.of(guardado.logo());
            }
        }
        BufferedImage original = ImageIO.read(archivo.toFile());
        if (original == null) {
            throw new IOException("El logo no es una imagen PNG o JPG: " + archivo.getFileName());
        }
        Logo logo = desde(original);
        synchronized (CACHE) {
            CACHE.put(archivo, new Guardado(modificado, logo));
        }
        return Optional.of(logo);
    }

    /**
     * Hay un logo elegido pero el archivo ya no está (se movió o se borró). Las
     * facturas se generan igual, sin logo, así que hay que avisar.
     */
    public static boolean falta(String ruta) {
        return ruta != null && !ruta.isBlank() && !Files.isRegularFile(Path.of(ruta.trim()));
    }

    static Logo desde(BufferedImage original) throws IOException {
        BufferedImage preparada = reducir(limpiarFondo(original), LADO_MAXIMO);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(preparada, "png", bytes);
        return new Logo(preparada, bytes.toByteArray());
    }

    public BufferedImage imagen() {
        return imagen;
    }

    byte[] png() {
        return png;
    }

    /**
     * Hace transparente únicamente el fondo neutro conectado al borde. De este
     * modo desaparecen tanto el rectángulo como su sombra gris, sin borrar blancos
     * que formen parte del propio logotipo.
     */
    static BufferedImage limpiarFondo(BufferedImage original) {
        int ancho = original.getWidth();
        int alto = original.getHeight();
        BufferedImage resultado = new BufferedImage(ancho, alto, BufferedImage.TYPE_INT_ARGB);
        boolean[][] visitado = new boolean[alto][ancho];
        ArrayDeque<Integer> pendientes = new ArrayDeque<>();

        for (int x = 0; x < ancho; x++) {
            encolarFondo(original, x, 0, visitado, pendientes);
            encolarFondo(original, x, alto - 1, visitado, pendientes);
        }
        for (int y = 1; y < alto - 1; y++) {
            encolarFondo(original, 0, y, visitado, pendientes);
            encolarFondo(original, ancho - 1, y, visitado, pendientes);
        }
        while (!pendientes.isEmpty()) {
            int posicion = pendientes.removeFirst();
            int x = posicion % ancho;
            int y = posicion / ancho;
            for (int dy = -1; dy <= 1; dy++) {
                for (int dx = -1; dx <= 1; dx++) {
                    encolarFondo(original, x + dx, y + dy, visitado, pendientes);
                }
            }
        }

        for (int y = 0; y < alto; y++) {
            for (int x = 0; x < ancho; x++) {
                int argb = original.getRGB(x, y);
                resultado.setRGB(x, y, visitado[y][x] ? argb & 0x00ffffff : argb);
            }
        }
        return resultado;
    }

    private static void encolarFondo(BufferedImage imagen, int x, int y, boolean[][] visitado,
                                     ArrayDeque<Integer> pendientes) {
        if (x < 0 || y < 0 || x >= imagen.getWidth() || y >= imagen.getHeight()
                || visitado[y][x] || !esFondoOSombra(imagen.getRGB(x, y))) {
            return;
        }
        visitado[y][x] = true;
        pendientes.addLast(y * imagen.getWidth() + x);
    }

    private static boolean esFondoOSombra(int argb) {
        int alfa = (argb >>> 24) & 0xff;
        int rojo = (argb >>> 16) & 0xff;
        int verde = (argb >>> 8) & 0xff;
        int azul = argb & 0xff;
        int minimo = Math.min(rojo, Math.min(verde, azul));
        int maximo = Math.max(rojo, Math.max(verde, azul));
        return alfa == 0 || (minimo >= 135 && maximo - minimo <= 28);
    }

    /** Reduce a la mitad las veces que haga falta y luego al tamaño final: queda nítido. */
    static BufferedImage reducir(BufferedImage imagen, int ladoMaximo) {
        int lado = Math.max(imagen.getWidth(), imagen.getHeight());
        if (lado <= ladoMaximo) {
            return imagen;
        }
        double escala = (double) ladoMaximo / lado;
        int anchoFinal = Math.max(1, (int) Math.round(imagen.getWidth() * escala));
        int altoFinal = Math.max(1, (int) Math.round(imagen.getHeight() * escala));
        BufferedImage actual = imagen;
        int ancho = imagen.getWidth();
        int alto = imagen.getHeight();
        do {
            ancho = Math.max(anchoFinal, ancho / 2);
            alto = Math.max(altoFinal, alto / 2);
            BufferedImage siguiente = new BufferedImage(ancho, alto, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = siguiente.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(actual, 0, 0, ancho, alto, null);
            g.dispose();
            actual = siguiente;
        } while (ancho != anchoFinal || alto != altoFinal);
        return actual;
    }

    private record Guardado(FileTime modificado, Logo logo) {
    }
}
