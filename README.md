# Facturas Dúo

Aplicación de escritorio (Java 21 + Swing) para Limpiezas Dúo: guarda los clientes y
los datos de la empresa, lee el Excel del mes y genera una factura en PDF por fila,
copiando al punto el modelo «vintage» (`1-vintage.pdf`).

**Es una sola descarga:** el instalador trae Java y la base de datos dentro. No hace falta
MySQL, Workbench ni nada más.

Los cambios respecto a la primera versión están en [CAMBIOS.md](CAMBIOS.md).

## Cómo se usa cada mes

1. **Mi empresa**: tus datos y el logo. Todo sale en la cabecera; sin ellos no se genera nada.
   «Ver cómo queda una factura» enseña una de prueba.
2. **Clientes**: da de alta los nuevos, a mano o con «Importar desde Excel…». Antes de
   guardar se enseña qué pasará con cada fila (nuevo, qué cambia, qué no se importa y
   qué conviene revisar). Si el Excel del mes trae también las hojas de clientes, se
   pueden importar desde Facturar con «Importar clientes…».
3. **Facturar el mes**: elige el Excel u `.ods`. Al momento ves cada fila en blanco
   (lista), amarillo (ya generada) o rojo: la columna «Estado» dice el motivo y, si se
   corrige en el Excel, la celda («Falta el número de factura (celda A3)»). Escribe la fecha
   (no se propone ninguna: se pide cada vez que eliges otro Excel) y elige la forma de pago,
   mira la vista previa (doble clic o Intro en una fila) y pulsa «Generar N facturas». Si el
   archivo del logo ya no está donde se eligió, un aviso amarillo lo dice: las facturas
   saldrían sin logo. Cada PDF se llama `factura_<número>_<cliente>.pdf`, con barras bajas
   en vez de espacios (`factura_269_El_salón_vintage.pdf`): el cliente es el nombre comercial
   en los comercios y la razón social en las sociedades. Si en la carpeta ya hay un
   `factura_<número>.pdf` (el nombre de antes de la 3.3) que no está en el historial, no se
   pisa salvo que se marque «Volver a generar…». Al terminar se hace una copia de seguridad.
   Si corriges el Excel después de leerlo, la app lo vuelve a leer antes de generar.
4. **Facturas generadas**: el historial. Abrir el PDF, abrir la carpeta, regenerar un PDF
   tras corregir un cliente, o eliminar facturas: una, o varias a la vez con «Eliminar
   varias…», que saca una casilla en cada una.

**Para corregir el importe de una factura ya generada:** arréglalo en el Excel y guárdalo,
elimina esa factura en «Facturas generadas» y vuelve a «Facturar el mes». Solo quedará esa por
generar; las demás no se tocan. Escribe la misma fecha que llevaba.

## Las hojas de cálculo

En la app, el botón **«Formato de las hojas»** (en Facturar y en Clientes) explica todo
esto y guarda una **plantilla de Excel** con las tres hojas, sus columnas, una fila de
ejemplo y una hoja de instrucciones. Las columnas se definen en un solo sitio
(`importacion/Formato.java`): la ayuda, la plantilla y los avisos salen de ahí.

Cuenta la **posición** de la columna, no su título. Por eso, si el título de una columna
clave no es el esperado (IVA en D, Total en F, NIF en D de `comercios` o en B de
`sociedades`), la app avisa de que seguramente se ha insertado o movido una columna. Si
no encuentra la hoja, dice qué hojas tiene el archivo.

**Facturas del mes** — se lee una sola hoja de un `.xlsx`, `.xls` u `.ods` (un CSV se
rechaza): la que se llame `ejemplo` o, si no hay, la que tenga una cabecera con «Nº» y
«Cliente». En el Excel de siempre es `Hoja3`, con el título «FACTURAS EMITIDAS <mes>»
encima, una fila «Comercios», luego «Comunidades», y el IVA, subtotal y total al final.

| Columna | Contenido | Uso |
| --- | --- | --- |
| A | Nº | número de factura, solo cifras («-------» = no se factura) |
| B | Cliente | nombre comercial o razón social, escrito entero como en Clientes |
| C | Base imponible | se copia tal cual |
| D | IVA | se copia tal cual (en la hoja es la fórmula C × 0,21) |
| E | Tarifa | si dice «Comunidad», el concepto es «Limpieza de comunidad» |
| F | Total | se copia tal cual (en la hoja, C + D) |
| G, H | CP, Cobro | no se usan |
| I | Descripción | si trae algo, va entre paréntesis detrás del concepto |

Las filas sin número ni cliente (secciones, totales) y las que no tienen ningún importe
no cuentan. De las fórmulas se usa su resultado redondeado a céntimos, como lo enseña
Excel; por eso la suma de las facturas puede diferir en unos céntimos del «Subtotal» de
la hoja, que suma los valores sin redondear.

**Clientes** — hojas `comercios` y `sociedades`; la primera fila de cada una es la cabecera.

- `comercios`: A nombre comercial · B nombre · C apellidos · D NIF · E dirección ·
  F población · G teléfono · H email («-» = sin email). La razón social es
  «nombre apellidos». Las columnas de periodicidad, precio y detalles no se usan.
- `sociedades`: A razón social · B NIF · C dirección · D población · E teléfono · F email.
  Aquí están también las comunidades, con su calle como nombre y CIF con H.
- La población puede venir como «39300, Torrelavega», «39507,Udias»,
  «39509 Cabrojo (Cantabria)» o «28669 Boadilla del Monte, Madrid»: el código postal
  son las 5 cifras y el resto la localidad.

Al importar clientes (`dominio/ComprobacionClientes.java`):

- Si el NIF ya existe (sin contar guiones ni espacios), el cliente se actualiza con lo de
  la hoja, pero **una celda vacía no borra** lo que ya tenía (un email escrito a mano, por ejemplo).
- Si dos filas tienen el mismo NIF, se importa la primera y la otra se señala.
- Se avisa, sin impedir importar, de: NIF cuya letra o dígito de control no cuadra (DNI,
  NIE y CIF), cliente sin dirección (no se le podrá facturar), código postal que no tiene
  5 cifras, email sin forma de email, y **dos clientes que se llamarían igual** en la hoja
  del mes (dos locales del mismo dueño pueden compartir razón social: eso no se avisa).
- Las filas sin nombre o sin NIF se listan con su hoja y su fila.

En Facturar, si un cliente no se encuentra pero está en las hojas de clientes del mismo
archivo, la fila lo dice («está en la hoja «comercios», fila 12, sin importar»). Si dos
clientes se llaman igual, la fila dice sus NIF.

## Reglas que la app respeta a propósito

Son peculiares, pero son así porque así se factura. Están en `dominio/Reglas.java` y
`pdf/Plantilla.java`, con sus tests.

- **Los importes no se calculan.** Base, IVA y total se copian de la hoja (redondeados a
  céntimos). La etiqueta «IVA 21%» es fija. No hay retención.
- **El concepto** es «Limpieza de comunidad» si la Tarifa de la fila dice «Comunidad»,
  si el CIF del cliente empieza por H (comunidades de propietarios) o si su nombre
  contiene *portal*, *comunidad* o *comunidades*; si no, «Limpieza de cristales». Si la
  fila trae Descripción, va entre paréntesis: «Limpieza de cristales (abril mayo junio)».
- **El cliente se busca por el nombre entero**, sin tildes, mayúsculas, signos ni
  artículos (el, la, los, las, de, del). «Farmacia» no encuentra a «Farmacia Central».
  Si coinciden dos clientes, es un error. Ante una errata («bar el puertoo») se sugiere
  el cliente más parecido, pero no se elige solo.
- **La plantilla es una copia a medida del modelo**: cada marco, raya y texto va en su
  coordenada exacta (puntos desde la esquina superior izquierda de un A4). No se
  recoloca a ojo. En la línea «Nombre:» la primera palabra va en una columna y el resto
  en otra, como en el modelo. Un DNI de 8 cifras se escribe con guion (`12345678-Z`).
  Un texto largo se encoge hasta unos 8 pt y, si aun así no cabe, se corta con «...».
- **La marca «LIMPIEZAS DÚO»** va fija en dorado, aparte del logo.
- **Forma de pago**: hay casillas para «Metálico» y «Cargo a cuenta»; con
  transferencia no se marca ninguna.
- **La letra es Calibri** (la del modelo). Si no está, Carlito, que mide exactamente
  igual. En último caso Helvetica, y Ajustes avisa de que no quedará igual.
- **Un número ya generado no se vuelve a generar** salvo que se marque «Volver a generar
  también las que ya están en el historial» (entonces se sustituye: nunca hay dos
  facturas con el mismo número en el historial) o que se elimine antes del historial.

## Instalar

1. Descarga `Facturas Duo-<versión>.exe` (de la página *Releases* del repositorio) y
   ábrelo. Se instala para tu usuario, sin pedir permisos de administrador, y deja un
   acceso directo en el escritorio y en el menú Inicio («Facturas Duo»).
2. Como el instalador no está firmado, Windows puede decir «Windows protegió su PC».
   Pulsa **Más información → Ejecutar de todas formas**.
3. Abre la app. La primera vez empieza vacía: rellena **Mi empresa** e importa los clientes.

Para **actualizar desde la 3.x**, cierra Facturas Dúo y abre el instalador nuevo.
Windows sustituye la versión anterior y conserva los datos y las facturas.

Para **desinstalar**, busca **Desinstalar Facturas Dúo** en el menú Inicio y confirma.
También se puede hacer desde **Configuración → Aplicaciones → Aplicaciones instaladas**.
Los datos y las facturas quedan en sus carpetas para poder recuperarlos al reinstalar.

La versión 2.x (FacturasSwing, con MySQL) se instala por separado. Puedes instalar la
3.x directamente y volver a importar los clientes del Excel (`comercios` y
`sociedades`). Los PDF ya generados siguen en su carpeta.

## Dónde están los datos

| Qué | Dónde |
| --- | --- |
| Clientes, historial de facturas y datos de la empresa | `%APPDATA%\Facturas Duo\facturas.mv.db` |
| El logo (se copia ahí al guardar Mi empresa) | `%APPDATA%\Facturas Duo\logo-….png` |
| Los PDF de las facturas | `Documentos\Facturas` (se cambia en Ajustes) |
| Los PDF de las facturas eliminadas | `Eliminadas`, dentro de la carpeta de las facturas |
| Copias de seguridad automáticas | `Documentos\Facturas\Copias` |

`facturas.mv.db` es una base de datos [H2](https://h2database.com) dentro del propio
programa. Solo una ventana de la app puede tenerla abierta: si se abre otra, avisa de que
ya está abierta. Ajustes → **Datos y copias** enseña la carpeta y la abre.

La variable de entorno `FACTURAS_DATOS` (o `-Dfacturas.datos=…`) cambia la carpeta de los
datos, por ejemplo para llevar la app en un USB o para hacer pruebas.

## Copias de seguridad

- **Automáticas:** al cerrar la app y después de generar facturas se hace una copia si algo
  cambió desde la última, en
  `Documentos\Facturas\Copias` (`facturas-AAAA-MM-DD_HHMMSS.zip`). Se guardan las 10 últimas.
- **A mano:** Ajustes → «Hacer copia…» guarda un `.zip` donde elijas. Llévalo de vez en
  cuando a un USB o a la nube: las automáticas están en el mismo equipo.
- **Restaurar:** Ajustes → «Restaurar copia…». Sustituye todos los datos por los de la
  copia; antes guarda lo que había en la carpeta de copias, por si acaso.
- Si al arrancar los datos no se pueden abrir, el aviso deja **restaurar una copia**. El
  archivo estropeado no se borra: se aparta como `facturas.mv.db.apartado-…`.

Cada copia es un `.zip` con `datos.sql` (todos los datos como SQL de texto, así no depende
de la versión de H2) y el logo. Los PDF no van dentro: ya son archivos en su carpeta.

## Ejecutar en desarrollo

Con `JAVA_HOME` apuntando a un JDK 21:

```bash
cd facturas-swing
mvn clean compile exec:java
```

Para no tocar los datos de verdad, usa otra carpeta:
`mvn compile exec:java -Dfacturas.datos=/tmp/facturas-prueba`.

## Pruebas

```bash
cd facturas-swing
mvn test
```

Todas se ejecutan sin instalar nada: las que usan la base crean una H2 vacía en una
carpeta temporal. Los datos de los tests son inventados.

## Instalador para Windows

El workflow `.github/workflows/build-exe.yml` genera el `.exe` al subir una etiqueta
`v*` (o a mano desde Actions) y lo publica en la Release. En local, en Windows con JDK 21 y
[WiX 3](https://github.com/wixtoolset/wix3/releases) en el `PATH`:

```bash
cd facturas-swing
mvn clean package jpackage:jpackage
```

El instalador queda en `target/dist/` y lleva solo los módulos de Java que usa la
aplicación y sus dependencias. Se instala por usuario y con un `winUpgradeUuid` fijo,
para que una versión nueva sustituya a la anterior. El icono y el acceso de
desinstalación están en `src/main/jpackage/`.

Solo lleva el jar de `target/jpackage/`, un jar único con todas las dependencias hecho con
`maven-shade-plugin`. Tiene que ser shade (y no `maven-assembly-plugin`) porque `poi` y
`poi-ooxml` registran su lector de Excel en el mismo archivo `META-INF/services` y hay que
juntarlos: con assembly se perdía uno y el instalador no abría los `.xls`. El workflow
comprueba que el jar lleva los dos lectores y la base H2, y que no queda nada de MySQL.

## Cómo está organizado el código

```
com.facturas
  Main            arranque: abre los datos (o avisa si ya está abierta) y la ventana
  dominio/        reglas puras, sin Swing ni base de datos (Reglas, Revisor, modelos)
  importacion/    lectura de .xlsx/.xls/.ods y de las hojas ejemplo, comercios y sociedades
  pdf/            la plantilla vintage, dibujada igual en el PDF y en la vista previa
  datos/          la base H2: carpetas, esquema, repositorios y volcado para las copias
  servicio/       facturar, copias de seguridad, el logo y los ajustes guardados
  vista/          las pantallas Swing
```

La validación de una fila vive solo en `dominio/Revisor.java`: la pantalla y la
generación usan la misma. La vista previa usa la misma plantilla que el PDF
(`pdf/Plantilla.java` sobre un `Lienzo`), así que lo que se ve es lo que se imprime.
