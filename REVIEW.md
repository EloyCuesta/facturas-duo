# Instrucciones de revisión

Aquí un fallo grave es una factura con un importe, un número o unos datos de cliente
incorrectos, o perder datos de la base al actualizar. Eso siempre es Importante.

- Si dices algo sobre el comportamiento, apóyalo en un archivo y una línea.
- Si un fallo forma parte de un patrón, dilo, para que se arreglen todos los casos.
- Cuando cambien `schema.sql` o `datos/`, comprueba que una base de la versión anterior
  sigue abriéndose y conserva sus datos.
- Cuando cambie `pdf/`, comprueba que `GeneradorPdfTest` sigue cubriendo las posiciones.
- Sáltate lo que ya comprueba la CI (los tests) y los archivos generados.
- El estilo y los nombres son un Nit. Como mucho cinco.
