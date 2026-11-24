# Facturas Dúo

Aplicación de escritorio (Java 21 + Swing + MySQL) para Limpiezas Dúo: guarda los
clientes y los datos de la empresa, lee el Excel del mes y genera una factura en PDF
por fila, copiando al punto el modelo «vintage» (`1-vintage.pdf`).

Los cambios respecto a la primera versión están en [CAMBIOS.md](CAMBIOS.md).

## Cómo se usa cada mes

1. **Mi empresa**: tus datos y el logo. Todo sale en la cabecera; sin ellos no se genera nada.
   «Ver cómo queda una factura» enseña una de prueba.
2. **Clientes**: da de alta los nuevos, a mano o con «Importar desde Excel…».
3. **Facturar el mes**: elige el Excel u `.ods`. Al momento ves cada fila en verde
   (lista), amarillo (ya generada) o rojo (con el motivo). Elige fecha y forma de pago,
   mira la vista previa (doble clic en una fila) y pulsa «Generar N facturas». Si el
   archivo del logo ya no está donde se eligió, un aviso amarillo lo dice: las facturas
   saldrían sin logo.
4. **Facturas generadas**: el historial. Abrir el PDF, abrir la carpeta, regenerar un PDF
   tras corregir un cliente, o quitarlo del historial.

## Las hojas de cálculo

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

Si el NIF ya existe (sin contar guiones ni espacios), el cliente se actualiza con lo de la hoja.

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
  facturas con el mismo número en el historial).

## Instalar y ejecutar

Hace falta **MySQL 8** en marcha. La app crea la base `facturas_app` y sus tablas al
arrancar (el esquema está en `src/main/resources/schema.sql`). Por defecto se conecta a
`localhost:3306` con el usuario `root` y la contraseña `mysql`.

**Cambiar la conexión desde la app:** si no conecta al arrancar, el aviso tiene
«Cambiar conexión…»; con la app abierta, está en **Ajustes → Base de datos → Cambiar…**.
Se escriben el servidor (`localhost:3306`), el usuario y la contraseña, y solo se guarda si
conecta. Se guarda en este equipo, en las preferencias del usuario de Windows (el registro,
en `HKEY_CURRENT_USER\Software\JavaSoft\Prefs\com\facturas\facturas-duo`). **La contraseña
queda ahí sin cifrar**: cualquiera que use tu usuario de Windows puede leerla.

Las variables de entorno de siempre (o las propiedades `-Dfacturas.db.url`, `.user`,
`.password`) siguen funcionando y **mandan** sobre lo guardado en la app; el diálogo avisa
si hay alguna puesta:

```
FACTURAS_DB_URL=jdbc:mysql://localhost:3306/facturas_app?useSSL=false&serverTimezone=UTC
FACTURAS_DB_USER=...
FACTURAS_DB_PASSWORD=...
```

Si MySQL no contesta, el aviso sale a los 5 segundos (`connectTimeout=5000` en la URL por defecto).

En desarrollo, con `JAVA_HOME` apuntando a un JDK 21:

```bash
cd facturas-swing
mvn clean compile exec:java
```

Los PDF se guardan en `Documentos/Facturas` (se cambia en Ajustes) con el nombre
`factura_<número>.pdf`.

## Pruebas

```bash
cd facturas-swing
mvn test
```

Los tests que necesitan MySQL se saltan si no se configura un servidor de pruebas. Para
ejecutarlos, un usuario que pueda crear y borrar bases `facturas_test_%` (cada test crea
la suya y la borra; nunca tocan `facturas_app`):

```bash
FACTURAS_TEST_DB_URL=jdbc:mysql://localhost:3306/ \
FACTURAS_TEST_DB_USER=facturas_test FACTURAS_TEST_DB_PASSWORD=... mvn test
```

Los datos de los tests son inventados.

## Instalador para Windows

El workflow `.github/workflows/build-exe.yml` genera el `.exe` al subir una etiqueta
`v*` (o a mano desde Actions). En local, en Windows con JDK 21 y WiX:

```bash
cd facturas-swing
mvn clean package jpackage:jpackage
```

El instalador queda en `target/dist/`. Solo lleva el jar de `target/jpackage/`, un jar
único con todas las dependencias hecho con `maven-shade-plugin`. Tiene que ser shade (y no
`maven-assembly-plugin`) porque `poi` y `poi-ooxml` registran su lector de Excel en el mismo
archivo `META-INF/services` y hay que juntarlos: con assembly se perdía uno y el instalador
no abría los `.xls`. El workflow comprueba que el jar lleva los dos.

## Cómo está organizado el código

```
com.facturas
  Main            arranque: comprueba MySQL una vez y abre la ventana
  dominio/        reglas puras, sin Swing ni base de datos (Reglas, Revisor, modelos)
  importacion/    lectura de .xlsx/.xls/.ods y de las hojas ejemplo, comercios y sociedades
  pdf/            la plantilla vintage, dibujada igual en el PDF y en la vista previa
  datos/          MySQL: conexión, esquema y repositorios
  servicio/       facturar (revisar, generar, regenerar) y los ajustes guardados (también la conexión)
  vista/          las pantallas Swing
```

La validación de una fila vive solo en `dominio/Revisor.java`: la pantalla y la
generación usan la misma. La vista previa usa la misma plantilla que el PDF
(`pdf/Plantilla.java` sobre un `Lienzo`), así que lo que se ve es lo que se imprime.
