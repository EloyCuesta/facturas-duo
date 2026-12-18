# Facturas Dúo

App de escritorio para un autónomo que ya la usa con sus clientes reales, así que cada
cambio tiene que dejar intactos sus datos y sus facturas.

- Pruebas: `cd facturas-swing && mvn -B test`. Antes de dar algo por terminado, ejecuta
  `bash scripts/check.sh`, que es lo mismo que comprueba la CI en cada PR.
- Para arrancar la app sin tocar datos reales, usa otra carpeta:
  `mvn compile exec:java -Dfacturas.datos=/tmp/facturas-prueba`.
- No subas PDF ni bases `.mv.db` generadas: llevan datos reales de clientes.
- La numeración de facturas, la plantilla PDF y el esquema de la base cambian solo si la
  tarea lo pide, porque afectan a facturas ya emitidas y a la base que hay instalada.
- Cualquier cambio en el esquema necesita migrar la base existente: el autónomo actualiza
  encima de la versión anterior, no instala de cero.
- El instalador `.exe` solo se genera en Windows desde `build-exe.yml` al subir una
  etiqueta `v*`. No crees etiquetas ni publiques releases; eso lo hace Eloy.
- Los cambios de cada versión se apuntan en `CAMBIOS.md`.
