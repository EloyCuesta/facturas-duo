# Cambios de la versión 3.4.0

Para corregir una factura sin tener que borrarlas todas.

- **«Eliminar varias…» en Facturas generadas:** saca una casilla a la izquierda de cada factura.
  Se marcan con un clic en la fila o con la barra espaciadora y se eliminan juntas. Antes se
  pregunta diciendo cuáles son y se hace una copia de seguridad. «Marcar todas» marca solo las
  que se ven: con una búsqueda puesta, las demás no se tocan.
- **Después de eliminar una factura se puede volver a generar solo esa.** Hasta ahora su PDF se
  quedaba en la carpeta y, como un PDF que no está en el historial no se pisa, no salía la
  corregida: había que borrar el PDF a mano o rehacerlas todas. Ahora el PDF pasa a la carpeta
  `Eliminadas`, dentro de la de las facturas. No se borra ninguno.
- **«Quitar del historial» ahora se llama «Eliminar»** y hace lo mismo con una sola factura.
- Si el PDF de una factura no se puede mover (por ejemplo, está abierto en otro programa), esa
  factura se queda como estaba y se dice; las demás se eliminan.
- **Si se corrige el Excel después de leerlo, la app lo vuelve a leer** al entrar en «Facturar el
  mes» o al pulsar «Generar». Antes seguía con lo leído al principio y la factura corregida
  salía otra vez con el importe viejo.
- La numeración, la plantilla del PDF y el esquema de la base no cambian.

## Lo que cambia por dentro

- `servicio/Facturacion.eliminar`: aparta el PDF y borra la fila; si la base falla, el PDF vuelve
  a su sitio.
- `vista/ModeloTabla`: `casillas(…)`, una columna para marcar filas que se enseña y se esconde.
  Con `Tema.alPulsarFila` se marca con el ratón o con el teclado.
- Tests nuevos: `ModeloTablaTest`, `PantallaHistorialTest`, `PantallaFacturarTest` y cinco casos
  de eliminar en `FacturacionTest`.

## Lo que no se ha podido comprobar

- Se ha probado con la app abierta en Linux, con ratón y teclado, a 960 × 620 y a 1180 × 760.
  Falta verlo instalado en Windows y eliminar una factura con su PDF abierto en el lector.

# Cambios de la versión 3.3.0

- **El PDF lleva el nombre del cliente:** `factura_<número>_<cliente>.pdf`, con barras bajas
  en vez de espacios. Por ejemplo, `factura_269_El_salón_vintage.pdf`. En los comercios va el
  nombre comercial y en las sociedades la razón social (al importarlas, su nombre comercial es
  la razón social). Si un cliente no tiene ninguno de los dos, sigue siendo `factura_<número>.pdf`.
- Se quitan los caracteres que Windows no admite en un nombre de archivo (`/ : * ? " < > |`).
- Los PDF ya generados no cambian de nombre. Si se vuelve a generar una factura que ya tenía
  PDF con el nombre antiguo, se sustituye ese mismo archivo: no quedan dos PDF de la misma factura.
- Un `factura_<número>.pdf` que está en la carpeta pero no en el historial sigue sin pisarse
  salvo que se marque «Volver a generar…».

# Cambios de la versión 3.2.1

La factura en PDF se ha medido contra el modelo «1-vintage.pdf» y se ajusta a él.

- «IVA» y «21%» van en columnas separadas, como en el modelo.
- El subrayado azul del correo mide lo mismo que el correo. Antes tenía un largo fijo y
  sobresalía si el correo era corto.
- «Torrelavega,» y «Nº Factura:» acaban en el borde de los importes. La fecha y el número
  empiezan en la misma columna.
- Las casillas de «Metálico» y «Cargo a cuenta» tienen el tamaño y el grosor del «□» del
  modelo. La forma de pago elegida sigue marcada con un aspa.
- «Cargo a cuenta» ya no sale en letra más pequeña.
- Se mantiene la factura sin fila de retenciones. La base, el IVA y el total siguen saliendo
  de la hoja.
- Los PDF ya generados no cambian. «Regenerar PDF…», en el Historial, rehace uno con el diseño
  nuevo.
- `GeneradorPdfTest` comprueba estas posiciones con datos ficticios.

Falta imprimir una factura en papel y ver la vista previa en la app con Windows al 125–150 %.

# Cambios de la versión 3.2.0

Repaso del diseño para dejarla como versión final: que todo quepa en la ventana más pequeña,
que cada fila bloqueada diga dónde se corrige y que se pueda usar entera con el teclado.

## Lo que cambia para quien la usa

- **El nombre y el icono de Facturas Dúo van arriba del menú.** Desaparece la banda de arriba
  y cada pantalla gana unos 80 px de alto. En la ventana más pequeña (960 × 620), «Facturar
  el mes» no llegaba a enseñar ninguna fila; ahora enseña cuatro.
- **El icono de la app** sale en la ventana, en la barra de tareas y en los avisos (antes, la
  taza de Java). El título de la ventana dice en qué pantalla estás.
- **Cada fila en rojo dice en qué celda se corrige:** «Falta el número de factura (celda A3)».
  Si la revisión se para antes de buscar al cliente, «Cliente encontrado» dice «(sin
  comprobar)» en vez de quedar vacío. Al pasar el ratón por una fila se lee qué hacer.
- La columna «Estado» va junto al cliente. Si la ventana es estrecha, «Cliente encontrado» y
  «Concepto» se ocultan en vez de quedar como «C…». Las fechas y los importes ya no se recortan.
- Mientras se lee el Excel se ve una barra de actividad. Con el Excel ya leído, el botón
  destacado es «Generar N facturas» y «Elegir otro Excel…» pasa a secundario.
- **Inicio** destaca el paso que toca (Mi empresa, Clientes o Facturar) y dice el número de la
  siguiente factura.
- **Ajustes** se desplaza en la ventana pequeña: los botones de las copias ya no se quedan fuera.
- En Historial y Clientes, los botones de una factura o de un cliente se activan al elegir una
  fila. Las tablas vacías explican qué hacer.
- «Regenerar PDF» avisa de que sustituye el PDF que hay y deja «Cancelar» como opción por defecto.
- La ventana se abre con un tamaño que cabe en la pantalla, también en un portátil al 150 %.

### Teclado y accesibilidad

- Se ve qué botón o campo tiene el foco: un recuadro oscuro en los botones y un borde azul en
  los campos.
- Tab sale de las tablas en vez de ir de celda en celda. Intro hace lo mismo que el doble clic:
  vista previa en Facturar, abrir el PDF en el historial y editar en Clientes.
- Las etiquetas van unidas a sus campos para el lector de pantalla, y Alt+letra lleva al campo:
  Alt+F (fecha) y Alt+P (forma de pago) en Facturar, Alt+C y Alt+E en Historial, Alt+B en Clientes.
- Los bordes de los campos de texto tienen más contraste (3,7:1).

## Lo que cambia por dentro

- `vista/Tema`: foco visible en botones y campos, y piezas nuevas (`navegacion`, `marca`,
  `iconos`, `rotulo`, `ruta`, `desplazable`, `alAbrirFila`) con los colores `BORDE_CAMPO` y `FOCO`.
- `vista/Correccion` (nueva): para cada error de `Revisor`, la celda o la pantalla donde se
  corrige, con las letras de columna de `Formato`. `Revisor` no cambia.
- `vista/ModeloTabla`: anchos mínimos por tipo, columnas prescindibles, texto de tabla vacía y
  explicación por fila.
- Los iconos de la ventana, en `src/main/resources/com/facturas/vista/` (los mismos que
  `facturas.ico`).
- Tests nuevos: `CorreccionTest` (cada error de una fila y el caso de una clienta registrada con
  guiones en el Nº) y `TemaTest` (foco, Tab, Intro, iconos y contraste).

## Lo que no se ha podido comprobar

- `mvn test` pasa (105 tests) y las pantallas se han revisado en capturas a 960 × 620 y
  1180 × 760, con la escala al 125 % y al 150 % simulada. Falta probar la app instalada con
  Windows al 125–150 % de verdad, recorrerla con el teclado y usarla con un lector de pantalla
  a través de Java Access Bridge.

# Cambios de la versión 3.1.2

- El instalador incluye Java Access Bridge para que Facturas Dúo arranque en Windows con la accesibilidad de Java activada.
- GitHub Actions prueba el lanzador que va dentro del instalador con Access Bridge activado antes de publicar la descarga.

# Cambios de la versión 3.1.1

- El instalador incluye un Java más pequeño y usa la carpeta del usuario sin pedir que elijas una ruta.
- Al abrir el instalador nuevo, Windows sustituye la versión 3.x anterior como parte de la misma instalación.
- En Inicio aparece «Desinstalar Facturas Dúo». Windows retira los archivos instalados y conserva los datos y PDF.

# Cambios de la versión 3.1.0

Para empezar a usarla ya: que el Excel se lea a la primera, que importar clientes no
estropee nada sin avisar, y dos arreglos tras revisar la 3.0.

## Lo que cambia para quien la usa

- **«Formato de las hojas»** en Facturar y en Clientes: qué hojas y columnas se leen, y un
  botón para guardar una **plantilla de Excel** (hojas `ejemplo`, `comercios`, `sociedades`
  con una fila de ejemplo, e `instrucciones`).
- **Mensajes de formato que ayudan:** si no está la hoja, dice qué hojas tiene el archivo; si
  el título de la columna del IVA, del total o del NIF no es el esperado, avisa de que
  seguramente se ha movido una columna.
- **Importar clientes enseña antes qué va a pasar:** nuevos, qué datos cambian en los que ya
  existían («Dirección: «C/ Luz 2» → «C/ Luz 4»»), filas que no se importan y por qué (con su
  hoja y fila), y lo que conviene revisar: NIF con la letra mal, sin dirección, código postal
  raro, email raro y dos clientes que se llamarían igual. Nada se guarda hasta «Importar».
- **Una celda vacía en la hoja ya no borra datos** de un cliente al actualizarlo.
- **Un NIF repetido en la hoja** ya no pisa en silencio a la fila anterior: se importa la
  primera y la otra se señala.
- **Facturar con el Excel que trae los clientes:** si el archivo del mes tiene también las
  hojas `comercios`/`sociedades`, lo dice, cuenta cuántos clientes son nuevos o tienen
  cambios y deja importarlos con «Importar clientes…». Un cliente no encontrado
  que está en esas hojas dice «está en la hoja «comercios», fila 12, sin importar».
- «Hay 2 clientes con ese nombre» ahora dice sus NIF.
- **No se pisan facturas ya emitidas que no están en el historial.** La 3.0 empezó con el
  historial vacío, así que un `factura_269.pdf` de la 2.x se habría sustituido sin avisar por
  uno con la fecha de hoy. Ahora, si el PDF ya está en la carpeta, no se toca salvo que se
  marque «Volver a generar…».
- **Copia de seguridad también al generar facturas**, no solo al cerrar: si Windows se apaga
  con la app abierta, la de al cerrar no llega a hacerse.

### Retoques de pantalla

- **La fecha de las facturas se pide.** Antes se proponía la de hoy y era fácil generar con
  ella sin darse cuenta. Ahora el campo empieza vacío (y se vacía al elegir otro Excel), y
  «Generar» pide escribirla. La vista previa, sin fecha, enseña la de hoy.

- Al generar, las facturas cuyo PDF ya estaba en la carpeta salen en amarillo y el aviso del
  final las cuenta aparte («ya estaban en la carpeta y no se han tocado»), en vez de como
  fallos.
- «Formato de las hojas» va arriba a la derecha, junto al título. En la ventana más estrecha
  (960 px) el buscador de Clientes tapaba los botones y la carpeta de Facturar se quedaba en
  un botón cortado: ahora la carpeta tiene su propia línea y el buscador es más corto.
- El aviso de «la columna del NIF parece movida» ya no sale si la columna se titula de otra
  forma («Documento», «Cód.»…) pero lo que hay debajo son NIF.
- En la ventana de importar clientes, cada fila dice «comercios · 12» y el nombre también en
  las filas que no se importan.

## Lo que cambia por dentro

- Nuevos: `dominio/ComprobacionClientes` (lo que pasará al importar; la pantalla lo enseña y
  el repositorio lo usa para guardar), `dominio/ClienteLeido` (cliente + hoja + fila),
  `importacion/Formato` (las columnas, en un solo sitio), `importacion/PlantillaExcel`,
  `vista/DialogoFormato`, `vista/DialogoImportarClientes`.
- `Reglas.nifValido`: letra de DNI y NIE, dígito o letra de control de CIF.
- `ImportadorClientes` y `ImportadorFacturas` leen de un libro ya abierto (Facturar abre el
  Excel una vez para las facturas y los clientes) y devuelven avisos de formato.
- `ClienteRepositorio.importar` recibe `ClienteLeido` y devuelve también los sin cambios.
- `Revisor` puede recibir los clientes del mismo archivo.
- Tests nuevos: `ComprobacionClientesTest`, `PlantillaExcelTest`, NIF en `ReglasTest`, avisos
  de columnas en los importadores, el cliente del archivo en `RevisorTest` y el PDF que ya
  existe en `FacturacionTest`.

## Lo que no se ha podido comprobar

- `mvn test` no se ha podido ejecutar aquí (sin acceso a Maven Central). Los tests de
  `dominio` (27) se han ejecutado y pasan; todo el código compila. Hay que pasar `mvn test`
  antes de etiquetar.
- Las pantallas se han revisado dibujándolas en Linux a 960 px de ancho, no en Windows.

# Cambios de la versión 3.0.0

Para usarla sin más: **ya no hace falta MySQL**. El instalador es una sola descarga que
trae Java y la base de datos dentro.

## Lo que cambia para quien la usa

- **Sin MySQL ni Workbench.** Los datos van en un archivo dentro del propio programa
  (`%APPDATA%\Facturas Duo\facturas.mv.db`). La app lo crea sola la primera vez.
- **Empieza con los datos vacíos.** No se traspasan los de MySQL: los clientes se vuelven a
  importar del Excel y los PDF ya generados siguen en su carpeta. Desinstala la versión
  anterior («FacturasSwing»).
- **Copias de seguridad.** Al cerrar se hace una copia si algo cambió (se guardan las 10
  últimas en `Documentos\Facturas\Copias`). En Ajustes: «Hacer copia…» donde quieras y
  «Restaurar copia…», que antes guarda lo actual por si acaso.
- **Si los datos no se pueden abrir** al arrancar, se puede restaurar una copia; el archivo
  estropeado no se borra, se aparta.
- **El logo se guarda con los datos.** Al guardar Mi empresa se copia a la carpeta de datos:
  ya no se pierde si se mueve la imagen original, y va dentro de las copias.
- **Solo una ventana a la vez.** Si la app ya está abierta, al abrirla otra vez lo dice.
- **Instalador nuevo:** se llama «Facturas Duo», tiene icono propio, se instala sin pedir
  permisos de administrador y las versiones siguientes se instalan encima sin perder datos.
- Fuera de Ajustes la conexión de MySQL («Probar conexión», «Cambiar…»). La contraseña que
  guardaba la 2.1 en el registro se borra al abrir la 3.0.

## Lo que cambia por dentro

- `mysql-connector-j` sustituido por H2 2.3 embebido. `BaseDatos` recibe la carpeta de
  datos (`Carpetas.datos()`, que se cambia con `FACTURAS_DATOS`) y versiona el esquema en
  la tabla `esquema` en lugar de añadir columnas con `ALTER … AFTER`.
- La base se crea con `SET COLLATION SPANISH STRENGTH PRIMARY`: ordena y compara sin
  mayúsculas ni tildes, como `utf8mb4_unicode_ci`.
- `FacturaRepositorio`: `DATE_FORMAT` → `FORMATDATETIME`, `LIKE … ESCAPE '\'` explícito y
  el último número se calcula en Java (sin `REGEXP` ni `CAST AS UNSIGNED`).
- `CopiasSeguridad` (zip con `SCRIPT` de H2 y el logo; la huella va en el comentario del
  zip para saber si algo cambió) y `LogoEmpresa`.
- Fuera `DialogoConexion` y `BaseDatos.Configuracion`.
- **Los tests de base de datos ya no se saltan:** usan una H2 en una carpeta temporal.
  Nuevos: `CopiasSeguridadTest` y más casos en `BaseDatosTest` y `RepositoriosTest`.
- CI: instala WiX 3 si falta y comprueba que el jar lleva H2 y nada de MySQL.

# Cambios de la versión 2.1.0

Para cerrar el proyecto: un fallo serio del instalador, dos detalles de pantalla y la
conexión de MySQL configurable sin variables de entorno.

## Lo que cambia para quien la usa

- **El instalador vuelve a abrir los `.xls`.** El jar único del `.exe` se hacía con
  `maven-assembly-plugin`, que de dos archivos con el mismo nombre se queda con uno. `poi`
  y `poi-ooxml` registran su lector de Excel en el mismo `META-INF/services`: se perdía el
  de `.xls` y el `.exe` decía «Your InputStream was neither an OLE2 stream…». En desarrollo
  no se notaba porque las librerías van por separado. Ahora el jar se hace con
  `maven-shade-plugin`, que junta esos archivos. El workflow comprueba que el jar lleva los
  dos lectores y hay tests que leen un `.xls`.
- **La conexión con MySQL se cambia desde la app.** Antes solo con variables de entorno,
  algo que con el `.exe` instalado no se hace a mano. Si no conecta al arrancar, el aviso
  tiene «Cambiar conexión…»; con la app abierta, está en Ajustes. Solo se guarda si conecta
  y vale al momento. Las variables de siempre siguen mandando si están puestas.
- **Si el servidor no contesta** (por ejemplo, una IP equivocada), el aviso sale a los 5
  segundos y no cuando se cansa Windows, unos 20. «Probar conexión» ya no congela la ventana.
- **Aviso de logo perdido.** Si el archivo del logo se movió o se borró, las facturas salían
  sin logo sin decir nada. Ahora Facturar y Mi empresa lo avisan.
- **Facturar no se puede tocar mientras genera.** La fecha, la forma de pago y «Volver a
  generar…» seguían activas; si se cambiaba la casilla a mitad, el resumen salía mal.

## Lo que cambia por dentro

- `BaseDatos.Configuracion` decide cada dato por este orden: variable de entorno,
  propiedad `-D`, lo guardado en la app y el valor por defecto. `BaseDatos.cambiar` cambia la
  conexión de todos los repositorios a la vez.
- `Ajustes` guarda la conexión (`db.url`, `db.usuario`, `db.contrasena`) en las mismas
  preferencias que el resto. La contraseña queda sin cifrar; está explicado en el README.
- Nuevo `vista/DialogoConexion`. `Main` crea los `Ajustes` y se los pasa al arranque y a la ventana.
- Fuera código sin uso (`Tema.sinFondo`, `ModeloTabla.filas()`, `ModeloTabla.columna` de dos
  argumentos y `Facturacion.empresa()`) y textos que solo hablaban de la hoja «ejemplo».
- 70 tests (antes 56): `.xls`, configuración de la conexión, ajustes y logo perdido.

## Lo que no se ha podido comprobar

- El `.exe` en sí: aquí no está WiX. Se ha comprobado el jar que lleva dentro (lee `.xls` y
  `.xlsx`) y una imagen de la aplicación hecha con jpackage.

# Cambios de la versión 2.0.0

Una reforma completa del código conservando lo que hace peculiar a la app: la
plantilla vintage con sus coordenadas exactas, los importes copiados sin calcular, el
concepto que sale del cliente, la hoja `ejemplo`, la lectura de `.ods` sin librerías,
MySQL y el instalador `.exe`. Las reglas están explicadas en el [README](README.md).

## Lo que cambia para quien la usa

- **Una sola pantalla para facturar.** «Importar», «Validar» y «Generar» eran tres
  pasos y dos pantallas; ahora se elige el archivo y al momento cada fila sale en verde,
  amarillo o rojo con su motivo. Al volver de dar de alta un cliente se revisa sola.
- **La vista previa es el PDF de verdad.** Antes era una imitación aparte que no
  coincidía (por ejemplo, decía «Limpieza de cristales» a una comunidad). Ahora dibuja
  la misma plantilla que el PDF, con flechas para pasar de una factura a otra.
- **No se duplican facturas.** Antes, generar otra vez el mismo número añadía otra fila
  al historial y sobrescribía el PDF con la fecha nueva. Ahora los números que ya están
  en el historial no se tocan, salvo que se marque «Volver a generar también las que
  ya están en el historial», y entonces se sustituyen.
- **«Regenerar» funciona** (antes solo mostraba un mensaje): rehace el PDF de una factura
  del historial con los datos actuales del cliente, manteniendo número, fecha e importes.
  Para eso se guarda la forma de pago (columna nueva `facturas.forma_pago`, que se añade
  sola; las facturas antiguas preguntan cuál usar).
- **Editar un cliente ya no borra su razón social.** El diálogo tenía un solo campo
  «Nombre / razón social» y lo copiaba en los dos: al editar un comercio importado
  («El salón vintage» / «Ana Pérez») la factura pasaba a decir «Nombre: El | salón
  vintage» y la hoja del mes dejaba de encontrarlo. Ahora son dos campos.
- **Ajustes que se guardan.** La pantalla de configuración tenía campos que no hacían
  nada (IVA, formato de número, plantilla, abrir PDF) y la carpeta se olvidaba al cerrar.
  Ahora guarda carpeta, forma de pago habitual y si abrir la carpeta al terminar, y
  enseña la conexión y la letra que se está usando.
- **Carpeta por defecto: `Documentos/Facturas`.** Antes era `facturas_generadas` dentro
  de la carpeta desde la que se arrancaba; con el `.exe` instalado esa carpeta puede
  ser la de Archivos de programa, donde no se puede escribir. Las facturas antiguas
  siguen donde estaban (el historial guarda la ruta completa).
- **PDF de ~180 KB en vez de ~1 MB.** El logo se metía entero (1254×1254) en cada
  factura; ahora se reduce a lo que se necesita para imprimirlo bien y se prepara una
  sola vez por tanda.
- **Si MySQL no está en marcha**, un aviso claro con «Reintentar» al arrancar, en vez
  de un error por cada pantalla.
- **Textos con tildes** en toda la interfaz, mensajes que dicen qué hacer, búsquedas al
  escribir, doble clic para editar o abrir, y totales en el historial.
- La URL por defecto añade `allowPublicKeyRetrieval=true` (MySQL 8 sin SSL lo necesita)
  y `createDatabaseIfNotExist=true` (crea `facturas_app` la primera vez).

## Lo que cambia por dentro

- **Una sola validación** (`dominio/Revisor`). Antes había dos con reglas distintas: la
  pantalla pedía NIF y dirección al cliente y la generación no.
- **Reglas en un sitio** (`dominio/Reglas`): concepto, NIF, nombre fiscal, búsqueda de
  cliente, formato de euros. Antes estaban copiadas en cinco clases con diferencias.
- **Guardar es todo o nada.** El PDF se escribe en un temporal, el anterior se aparta y,
  si la base de datos falla, se quita el nuevo y vuelve el anterior. Si el PDF está
  abierto en Windows, se avisa sin haber cambiado nada.
- **Importes de celdas numéricas**: se lee el valor real, no el texto que muestra Excel
  (un formato sin decimales recortaba los céntimos). Se sigue entendiendo «21,03 €»
  escrito como texto.
- **Fechas sin desfase** de zona horaria al guardar en MySQL.
- **Letra en Linux**: Carlito (mismas medidas que Calibri) en vez de Caladea (que imita
  a Cambria y descuadraba los subrayados). En Windows no cambia nada.
- **El `.ods` se lee sin resolver entidades externas** del XML.
- **El esquema vive en un solo sitio** (`schema.sql`), que la app aplica al arrancar.
- **El instalador solo lleva el jar.** jpackage recibía toda la carpeta `target`
  (clases, informes de tests y los PDF de prueba).
- **Fuera el código muerto**: el renderizador antiguo, `PanelFacturas`, unas 300 líneas
  de lectura de CSV que nunca se ejecutaban, `PdfFacturaVintageNotas` y varios métodos sin uso.
- **56 tests** (antes 10), con datos inventados. Los de MySQL crean y borran su propia
  base `facturas_test_*` y se saltan si no hay servidor configurado.
- `.gitignore`: `facturas_generadas/` y los temporales de PDF, para que no se vuelvan a
  subir facturas.

## Tras probar con el Excel real (junio, facturas 269 a 321)

- **Vuelve a leerse la `Hoja3`.** La app la leía al principio, pero desde el commit
  «Ejecutable» exigía una hoja llamada `ejemplo` y rechazaba el Excel de siempre. Ahora
  usa `ejemplo` si existe y, si no, la hoja con cabecera «Nº» y «Cliente».
- **La importación de clientes ya no falla.** «28669 Boadilla del Monte, Madrid» se
  cortaba por la coma y «28669 Boadilla del Monte» no cabía como código postal. En la app
  original eso dejaba la importación a medias con el aviso engañoso «Revise que tenga las
  hojas comercios y sociedades».
- **Las comunidades llevan «Limpieza de comunidad».** En la hoja se llaman por su calle
  («C/ Mayor 12») y la regla del nombre no las detectaba: ahora cuentan el CIF
  con H y la Tarifa «Comunidad».
- **La Descripción vuelve al concepto**, entre paréntesis (la trimestral de junio sale
  «Limpieza de cristales (abril mayo junio)»). Al regenerar se conserva el concepto con
  el que se facturó.
- **Ayuda ante erratas:** «Cliente no encontrado: ¿es «Bar El Puerto»?».
- **Número con guiones** («-------»): se explica como «Falta el número de factura».

Resultado con ese Excel: 78 clientes importados y 51 de 54 facturas generadas. Las tres
que no salen son fallos de la propia hoja: una sin número, una con el cliente mal
escrito y una sin cliente.

## Lo que no se ha podido comprobar

- El `.exe` no se ha generado: necesita Windows. Se ha probado el mismo empaquetado como
  imagen de aplicación en Linux y arranca.
- Con Calibri de verdad (en Linux se ha usado Carlito, que tiene las mismas medidas).
- Contra la base de datos real con las facturas de antes: la actualización del esquema
  se ha probado con una base creada como la de la primera versión.
