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
   mira la vista previa (doble clic en una fila) y pulsa «Generar N facturas».
4. **Facturas generadas**: el historial. Abrir el PDF, abrir la carpeta, regenerar un PDF
   tras corregir un cliente, o quitarlo del historial.

## Las hojas de cálculo

**Facturas del mes** — solo se lee la hoja `ejemplo` de un `.xlsx`, `.xls` u `.ods`
(un CSV se rechaza). La fila de cabecera se reconoce por «Nº» y «Cliente»; si no está,
se salta la primera fila.

| Columna | Contenido | Uso |
| --- | --- | --- |
| A | Nº | número de factura, solo cifras |
| B | Cliente | nombre comercial o razón social, escrito entero como en Clientes |
| C | Base imponible | se copia tal cual |
| D | IVA | se copia tal cual |
| E | Tarifa | no se usa |
| F | Total | se copia tal cual |

Las filas sin ningún importe mayor que cero (totales, notas) no cuentan.

**Clientes** — hojas `comercios` y `sociedades`; la primera fila de cada una es la cabecera.

- `comercios`: A nombre comercial · B nombre · C apellidos · D NIF · E dirección ·
  F población («39300, Torrelavega») · G teléfono · H email («-» = sin email).
  La razón social es «nombre apellidos».
- `sociedades`: A razón social · B NIF · C dirección · D población · E teléfono · F email.

Si el NIF ya existe (sin contar guiones ni espacios), el cliente se actualiza con lo de la hoja.

## Reglas que la app respeta a propósito

Son peculiares, pero son así porque así se factura. Están en `dominio/Reglas.java` y
`pdf/Plantilla.java`, con sus tests.

- **Los importes no se calculan.** Base, IVA y total se copian de la hoja (redondeados a
  céntimos). La etiqueta «IVA 21%» es fija. No hay retención.
- **El concepto sale del cliente**, no de la hoja: «Limpieza de comunidad» si el nombre
  comercial o la razón social contienen *portal*, *comunidad* o *comunidades*; si no,
  «Limpieza de cristales».
- **El cliente se busca por el nombre entero**, sin tildes, mayúsculas, signos ni
  artículos (el, la, los, las, de, del). «Farmacia» no encuentra a «Farmacia Central».
  Si coinciden dos clientes, es un error.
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
`localhost:3306` con el usuario `root` y la contraseña `mysql`; se cambia con variables
de entorno (o propiedades `-Dfacturas.db.url`, `.user`, `.password`):

```
FACTURAS_DB_URL=jdbc:mysql://localhost:3306/facturas_app?useSSL=false&serverTimezone=UTC
FACTURAS_DB_USER=...
FACTURAS_DB_PASSWORD=...
```

En desarrollo:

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

El instalador queda en `target/dist/`. Solo lleva el jar de `target/jpackage/`.

## Cómo está organizado el código

```
com.facturas
  Main            arranque: comprueba MySQL una vez y abre la ventana
  dominio/        reglas puras, sin Swing ni base de datos (Reglas, Revisor, modelos)
  importacion/    lectura de .xlsx/.xls/.ods y de las hojas ejemplo, comercios y sociedades
  pdf/            la plantilla vintage, dibujada igual en el PDF y en la vista previa
  datos/          MySQL: conexión, esquema y repositorios
  servicio/       facturar (revisar, generar, regenerar) y los ajustes guardados
  vista/          las pantallas Swing
```

La validación de una fila vive solo en `dominio/Revisor.java`: la pantalla y la
generación usan la misma. La vista previa usa la misma plantilla que el PDF
(`pdf/Plantilla.java` sobre un `Lienzo`), así que lo que se ve es lo que se imprime.
