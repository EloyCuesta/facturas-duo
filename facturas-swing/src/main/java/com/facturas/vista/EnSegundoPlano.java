package com.facturas.vista;

import javax.swing.SwingWorker;
import java.awt.Component;
import java.awt.Cursor;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

/** Hace un trabajo lento (leer una hoja, generar PDFs) sin congelar la ventana. */
final class EnSegundoPlano {
    private EnSegundoPlano() {
    }

    /**
     * @param queSeHace para el mensaje de error («No se pudo leer el archivo»)
     * @param alTerminar se llama en la ventana con el resultado, si todo fue bien
     * @param siempre    se llama al final, haya ido bien o mal (puede ser null)
     */
    static <T> void hacer(Component padre, String queSeHace, Callable<T> trabajo, Consumer<T> alTerminar,
                          Runnable siempre) {
        padre.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return trabajo.call();
            }

            @Override
            protected void done() {
                padre.setCursor(Cursor.getDefaultCursor());
                try {
                    alTerminar.accept(get());
                } catch (ExecutionException e) {
                    Avisos.error(padre, queSeHace, e.getCause());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    if (siempre != null) {
                        siempre.run();
                    }
                }
            }
        }.execute();
    }
}
