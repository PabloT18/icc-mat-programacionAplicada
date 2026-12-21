# Programación Aplicada

## 4.1. Modelo relacional y SQL

**Autor** Ing. Pablo Torres, Mgtr.  
**Unidad** 4. Conexión a bases de datos  
**Caso de trabajo** Inventario de una librería

---

<a id="indice"></a>

## Índice

1. [Conceptos](#conceptos)
2. [Proyecto y configuración paso a paso](#configuracion)
3. [Ejemplos incrementales en Java](#ejemplos)
4. [Otros lenguajes](#otros)
5. [Práctica de clase](#practica)
6. [Lo esencial](#esencial)
7. [Referencias](#referencias)

---

<a id="conceptos"></a>

## 1. Conceptos

El inventario de una librería organiza productos y categorías. Cada producto pertenece a una categoría y conserva su precio y existencias. Durante la unidad construiremos un proyecto Java que consulta y modifica estos datos en PostgreSQL.

<a id="sql-intro"></a>

### 1.1. SQL y bases de datos

Una base de datos almacena información de forma persistente para que una aplicación pueda consultarla y modificarla. SQL (*Structured Query Language*) es un lenguaje usado para definir estructuras y operar con datos; no es una base de datos ni un lenguaje exclusivo de Java. PostgreSQL es el sistema gestor que ejecuta las sentencias SQL de esta guía.

Las sentencias SQL tienen distintos propósitos: `CREATE TABLE` define una tabla, `INSERT` agrega filas, `SELECT` consulta datos, `UPDATE` modifica filas y `DELETE` las elimina. Más adelante conectaremos Java a PostgreSQL con JDBC para ejecutar estas operaciones.

<a id="tipos-bd"></a>

### 1.2. Bases de datos relacionales y no relacionales

Una base de datos relacional organiza los datos en tablas con filas y columnas. Las claves y restricciones definen identidades, relaciones y reglas para conservar datos coherentes. PostgreSQL, que usaremos en esta unidad, y MySQL son ejemplos de sistemas relacionales.

Las bases de datos no relacionales (NoSQL) usan modelos como documentos, pares clave-valor, grafos o familias de columnas. Por ejemplo, MongoDB almacena documentos y Redis ofrece estructuras clave-valor. El modelo puede facilitar ciertos tipos de acceso o datos cambiantes, pero cada sistema tiene sus propias consultas y reglas; NoSQL no significa que no haya estructura ni que siempre sea una mejor opción. Se elige según las consultas, las relaciones y las necesidades de consistencia de la aplicación.

En este curso usaremos PostgreSQL porque el inventario necesita relacionar productos y categorías, y aplicar restricciones sobre esos datos.

<a id="crud"></a>

### 1.3. Operaciones CRUD

CRUD nombra las cuatro operaciones básicas sobre los datos: crear (*Create*), leer (*Read*), actualizar (*Update*) y eliminar (*Delete*). En SQL relacional suelen corresponder a estas sentencias:

| Operación | Sentencia SQL | Propósito |
|---|---|---|
| Create | `INSERT` | Agregar una fila |
| Read | `SELECT` | Consultar una o más filas |
| Update | `UPDATE` | Modificar filas existentes |
| Delete | `DELETE` | Eliminar filas |

En este acrónimo, *Create* significa crear registros y se realiza con `INSERT`; no debe confundirse con `CREATE TABLE`, que define la estructura. Antes de ejecutar `UPDATE` o `DELETE`, revisa la condición `WHERE`: sin ella, la sentencia puede afectar todas las filas de la tabla.

<a id="relaciones"></a>

### 1.4. Tablas, filas y claves

Una tabla organiza filas con columnas tipadas. La clave primaria identifica cada fila y no admite valores nulos. Una clave foránea relaciona una columna con una clave de otra tabla. En el inventario, `producto.categoria_id` referencia `categoria.id`.

Separar las categorías evita repetir su nombre en cada producto. Dos productos pueden compartir una categoría. Una categoría también puede existir sin productos.

<a id="restricciones"></a>

### 1.5. Tipos y restricciones

`BIGINT` almacena identificadores enteros y `NUMERIC(10, 2)` representa precios decimales exactos. `NOT NULL` exige un valor, `UNIQUE` evita duplicados y `CHECK` verifica una condición sobre la fila. La clave foránea impide asignar una categoría inexistente.

La validación en Java puede detectar un error antes de enviar la consulta. Las restricciones de PostgreSQL también protegen los datos cuando escribe otro cliente. El esquema del ejemplo conserva los productos relacionados al impedir borrar una categoría que todavía se utiliza.

<a id="sql"></a>

### 1.6. Consultas y modificaciones

`WHERE` delimita las filas afectadas por una consulta o modificación. `ORDER BY` establece el orden de salida; sin esa cláusula PostgreSQL no garantiza un orden determinado.

`JOIN` combina filas mediante una condición. `LEFT JOIN` conserva las filas de la izquierda aunque no exista una coincidencia. `COUNT(p.id)` cuenta solo los identificadores no nulos y permite mostrar cero para una categoría vacía.

```sql
SELECT c.nombre, COUNT(p.id) AS cantidad
FROM categoria c
LEFT JOIN producto p ON p.categoria_id = c.id
GROUP BY c.id, c.nombre
ORDER BY c.nombre;
```

La siguiente transacción permite observar una modificación y una eliminación sobre datos de desarrollo. `ROLLBACK` revierte ambas operaciones.

```sql
BEGIN;
UPDATE producto SET precio = 4.00 WHERE codigo = 'P001';
DELETE FROM categoria WHERE nombre = 'Accesorios';
ROLLBACK;
```

<a id="flujo"></a>

### 1.7. Del esquema a Java

El esquema define las tablas y las restricciones. Los datos iniciales permiten comprobar consultas repetibles. Java abre una conexión JDBC, ejecuta los scripts y recorre los resultados. En este primer proyecto Gradle administra las dependencias y una clase propia carga la configuración YAML.

Los scripts se ejecutan en el orden de sus nombres. Se guardan junto al código y se aplican a una base de desarrollo. `CREATE TABLE IF NOT EXISTS` facilita repetir esta demostración, pero no migra una tabla existente cuando cambia su definición.

<a id="configuracion"></a>

## 2. Proyecto y configuración paso a paso

Crea el proyecto `icc-pap-u4-inventario`. Esta estructura se conserva durante los cuatro temas. Cada paso indica las rutas que debes crear o modificar. Los ejemplos usan el paquete `edu.ups.pap.u04`.

<a id="entorno"></a>

### 2.1. Preparar Java, Gradle y PostgreSQL

Instala JDK 25 y comprueba que `java` y `javac` estén disponibles. Para generar el Wrapper necesitas una instalación de Gradle compatible. La guía de Java y Gradle enlazada al final explica la instalación. Después utilizarás el Wrapper del proyecto.

```bash
java -version
javac -version
gradle --version
```

Instala PostgreSQL o levántalo con Docker. La guía de PostgreSQL contiene la preparación del contenedor y las opciones de cliente. Para seguir estos ejemplos usa la base `devdb`, el usuario `ups` y el puerto local `5432`. El siguiente comando crea un entorno local de desarrollo con una contraseña de ejemplo.

```bash
docker run -d --name postgres-dev -e POSTGRES_USER=ups -e POSTGRES_PASSWORD=ups123 -e POSTGRES_DB=devdb -p 127.0.0.1:5432:5432 -v pgdata19:/var/lib/postgresql postgres:19
docker ps
docker logs postgres-dev
```

El volumen `pgdata19` conserva los datos. Si el contenedor ya existe, revisa su estado antes de crearlo otra vez. Si el puerto está ocupado, elige otro puerto local y ajusta la URL JDBC. Utiliza un volumen compatible con la versión de PostgreSQL. No borres volúmenes que contengan datos necesarios.

Con PostgreSQL instalado directamente, crea el usuario y la base desde un cliente con permisos administrativos. En DBeaver, DataGrip o TablePlus registra host `localhost`, puerto `5432`, base `devdb` y usuario `ups`. Introduce la contraseña configurada en tu servidor. Con `psql` puedes comprobar la conexión así.

```bash
psql -h localhost -p 5432 -U ups -d devdb
```

Si usaste el contenedor, también puedes abrir `psql` dentro de él. Esta comprobación usa el cliente del contenedor.

```bash
docker exec -it postgres-dev psql -U ups -d devdb
```

<a id="gradle"></a>

### 2.2. Crear el proyecto Gradle

Crea las carpetas y archivos de la estructura. El directorio raíz contiene la configuración de Gradle. Los archivos Java van bajo `src/main/java` y los recursos bajo `src/main/resources`.

```text
icc-pap-u4-inventario/
├── .env
├── .env.example
├── settings.gradle.kts
├── build.gradle.kts
└── src/main/
    ├── java/edu/ups/pap/u04/
    │   ├── App.java
    │   ├── Configuracion.java
    │   ├── Conexion.java
    │   └── SqlScripts.java
    └── resources/
        ├── application.yml
        └── db/
            ├── 01-categoria.sql
            ├── 02-producto.sql
            ├── 03-categorias.sql
            └── 04-productos.sql
```

#### `settings.gradle.kts`

```kotlin
rootProject.name = "icc-pap-u4-inventario"
```

#### `build.gradle.kts`

```kotlin
plugins {
    application
}

repositories {
    mavenCentral()
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(25))
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.release.set(17)
}

dependencies {
    // Resto de dependencias
    implementation("org.yaml:snakeyaml:2.5")
    runtimeOnly("org.postgresql:postgresql:42.7.8")
}

application {
    mainClass.set("edu.ups.pap.u04.App")
}
```

El plugin `application` agrega las tareas de compilación y ejecución. La toolchain selecciona JDK 25. `options.release.set(17)` genera clases compatibles con Java 17 para compartirlas con el subproyecto JDO de la última guía. SnakeYAML lee el archivo de configuración y el controlador PostgreSQL se carga durante la ejecución.

Desde la raíz genera el Wrapper. Gradle crea `gradlew`, `gradlew.bat` y `gradle/wrapper/`. Inclúyelos en el repositorio.

```bash
gradle wrapper --gradle-version 9.1.0
./gradlew --version
```

En Windows ejecuta `.\gradlew.bat --version`. Si Gradle no detecta JDK 25, revisa `JAVA_HOME` y las instalaciones disponibles para toolchains.


#### Archivos de configuración
##### .env
Contiene los valores utilizados en el entorno local.

```
PAP_DB_URL=jdbc:postgresql://localhost:5432/devdb
PAP_DB_USER=ups
PAP_DB_PASSWORD=ups123
```


##### .env.example
Sirve como plantilla de configuración para los estudiantes. Este archivo sí se incluye en Git.
```
PAP_DB_URL=jdbc:postgresql://localhost:5432/devdb
PAP_DB_USER=ups
PAP_DB_PASSWORD=
```


> Agregar el archivo `.env` al `.gitignore` evita subir la contraseña real al repositorio.


Agregar a las dependencias de Gradle el controlador PostgreSQL y SnakeYAML permite ejecutar los ejemplos de conexión y configuración.

```kotlin
dependencies {
    // Resto de dependencias
    implementation("io.github.cdimascio:dotenv-java:3.2.0")
}
```

<a id="yaml"></a>

### 2.3. Configurar la conexión

#### `src/main/resources/application.yml`

```yaml
database:
  url: ${PAP_DB_URL}
  user: ${PAP_DB_USER}
  password: ${PAP_DB_PASSWORD}
```

Java SE no lee YAML automáticamente. `Configuracion.cargar()` abre el recurso del classpath, valida la sección `database` y permite sobrescribir la URL y el usuario mediante variables de entorno. La contraseña se exige por separado.

#### `src/main/java/edu/ups/pap/u04/Configuracion.java`

```java
package edu.ups.pap.u04;

import io.github.cdimascio.dotenv.Dotenv;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;

public record Configuracion(
        String url,
        String usuario,
        String clave
) {

    // Carga las variables de entorno y el archivo .env
    private static final Dotenv dotenv = Dotenv.configure()
            .ignoreIfMissing()
            .load();

    public static Configuracion cargar() {

        LoaderOptions opciones = new LoaderOptions();
        opciones.setMaxAliasesForCollections(10);
        opciones.setCodePointLimit(100_000);

        Yaml yaml = new Yaml(new SafeConstructor(opciones));

        try (InputStream entrada = Configuracion.class
                .getResourceAsStream("/application.yml")) {

            if (entrada == null) {
                throw new IllegalStateException(
                        "No se encontró application.yml"
                );
            }

            // Cargar la estructura del archivo YAML
            Map<String, Object> configuracion = yaml.load(entrada);

            if (configuracion == null ||
                    !(configuracion.get("database") instanceof Map<?, ?> database)) {
                throw new IllegalStateException(
                        "Falta la sección database"
                );
            }

            // Resolver las referencias a variables de entorno
            String url = resolver(database.get("url"));
            String usuario = resolver(database.get("user"));
            String clave = resolver(database.get("password"));

            if (!url.startsWith("jdbc:postgresql:")) {
                throw new IllegalStateException(
                        "La URL debe usar JDBC PostgreSQL"
                );
            }

            return new Configuracion(url, usuario, clave);

        } catch (IOException e) {
            throw new IllegalStateException(
                    "Error al leer application.yml", e
            );
        }
    }

    private static String resolver(Object valor) {

        if (!(valor instanceof String texto) || texto.isBlank()) {
            throw new IllegalStateException(
                    "Valor de configuración inválido"
            );
        }

        // Identificar referencias con el formato ${VARIABLE}
        if (texto.matches("\\$\\{[A-Za-z_][A-Za-z0-9_]*\\}")) {

            String variable = texto.substring(2, texto.length() - 1);

            // Buscar primero en el entorno y luego en .env
            String resultado = dotenv.get(variable);

            if (resultado == null || resultado.isBlank()) {
                throw new IllegalStateException(
                        "Variable no configurada: " + variable
                );
            }

            return resultado;
        }

        // Permitir también valores directos desde YAML
        return texto;
    }

    @Override
    public String toString() {
        return "Configuracion[credenciales ocultas]";
    }
}
```

`SafeConstructor` limita la construcción de objetos al cargar YAML. Las opciones establecen límites para alias y tamaño. `valor()` elige primero el valor del entorno y luego el del archivo. `toString()` evita imprimir las credenciales del registro de configuración.

#### `src/main/java/edu/ups/pap/u04/Conexion.java`

```java
package edu.ups.pap.u04;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public final class Conexion {
    private Conexion() {}

    public static Connection abrir() throws SQLException {
        Configuracion config = Configuracion.cargar();
        return DriverManager.getConnection(config.url(), config.usuario(), config.clave());
    }
}
```

`DriverManager.getConnection()` entrega una sesión JDBC. El código que llama a `Conexion.abrir()` debe cerrarla. Los ejemplos usan `try-with-resources` para hacerlo incluso cuando ocurre una excepción.

#### `src/main/java/edu/ups/pap/u04/SqlScripts.java`

```java
package edu.ups.pap.u04;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

public final class SqlScripts {
    private SqlScripts() {}

    public static void ejecutar(Connection conexion, String recurso)
            throws IOException, SQLException {
        try (InputStream entrada = SqlScripts.class.getResourceAsStream(recurso)) {
            if (entrada == null) throw new IOException("No existe " + recurso);
            String sql = new String(entrada.readAllBytes(), StandardCharsets.UTF_8);
            try (Statement sentencia = conexion.createStatement()) {
                sentencia.execute(sql);
            }
        }
    }
}
```

`SqlScripts` lee un recurso SQL y lo ejecuta sobre una conexión abierta. Cada archivo de esta guía contiene una sola sentencia. El método no confirma la transacción. La decisión corresponde al código que administra la conexión.



#### JavaExec

Agregar en build.gradle.kts 

```
tasks.named<JavaExec>("run") {
    workingDir = rootProject.projectDir
}
```

Lo anula para que la ejecución use el directorio raíz del proyecto y encuentre `.env` y `application.yml`. Sin esto, Gradle ejecuta desde `build/` y no encuentra los recursos.


####



<a id="esquema"></a>

### 2.4. Crear el esquema y los datos

#### `src/main/resources/db/01-categoria.sql`

```sql
CREATE TABLE IF NOT EXISTS categoria (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre VARCHAR(80) NOT NULL UNIQUE
);
```

#### `src/main/resources/db/02-producto.sql`

```sql
CREATE TABLE IF NOT EXISTS producto (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    codigo VARCHAR(32) NOT NULL UNIQUE,
    nombre VARCHAR(100) NOT NULL,
    precio NUMERIC(10, 2) NOT NULL CHECK (precio >= 0),
    stock INTEGER NOT NULL CHECK (stock >= 0),
    categoria_id BIGINT NOT NULL REFERENCES categoria(id)
);
```

#### `src/main/resources/db/03-categorias.sql`

```sql
INSERT INTO categoria(nombre)
VALUES ('Papelería'), ('Oficina'), ('Accesorios')
ON CONFLICT (nombre) DO NOTHING;
```

#### `src/main/resources/db/04-productos.sql`

```sql
INSERT INTO producto(codigo, nombre, precio, stock, categoria_id)
SELECT v.codigo, v.nombre, v.precio, v.stock, c.id
FROM (VALUES
    ('P001', 'Cuaderno', 3.50, 20, 'Papelería'),
    ('P002', 'Lápiz', 0.75, 40, 'Papelería'),
    ('P003', 'Archivador', 4.20, 12, 'Oficina')
) AS v(codigo, nombre, precio, stock, categoria)
JOIN categoria c ON c.nombre = v.categoria
ON CONFLICT (codigo) DO NOTHING;
```

Los dos primeros archivos crean las tablas. Los otros insertan datos iniciales sin duplicar códigos o nombres existentes. La categoría Accesorios queda sin productos para comprobar el comportamiento de `LEFT JOIN`.

<a id="ejemplos"></a>

## 3. Ejemplos incrementales en Java

Crea `App.java` con el contenido siguiente. `main` elige el ejemplo mediante un argumento. Si omites el argumento, ejecuta el ejemplo 1. Los métodos son estáticos y comparten las clases de conexión creadas antes.

#### `src/main/java/edu/ups/pap/u04/App.java`

```java
package edu.ups.pap.u04;

import java.sql.*;

public class App {
    public static void main(String[] args) throws Exception {
        String ejemplo = args.length == 0 ? "1" : args[0];
        switch (ejemplo) {
            case "1" -> runEjemplo1();
            case "2" -> runEjemplo2();
            case "3" -> runEjemplo3();
            default -> throw new IllegalArgumentException("Elige 1, 2 o 3");
        }
    }

    private static void runEjemplo1() throws SQLException {
        System.out.println("Ejemplo 1 - Conexión");
        try (Connection c = Conexion.abrir()) {
            DatabaseMetaData meta = c.getMetaData();
            System.out.println("Motor: " + meta.getDatabaseProductName());
            try (Statement s = c.createStatement();
                 ResultSet r = s.executeQuery("SELECT current_database(), current_user")) {
                if (r.next()) {
                    System.out.println("Base: " + r.getString(1));
                    System.out.println("Usuario: " + r.getString(2));
                }
            }
        }
    }

    private static void runEjemplo2() throws Exception {
        System.out.println("Ejemplo 2 - Esquema y datos iniciales");
        String[] recursos = {
            "/db/01-categoria.sql", "/db/02-producto.sql",
            "/db/03-categorias.sql", "/db/04-productos.sql"
        };
        try (Connection c = Conexion.abrir()) {
            c.setAutoCommit(false);
            try {
                for (String recurso : recursos) SqlScripts.ejecutar(c, recurso);
                c.commit();
                System.out.println("Esquema y datos disponibles");
            } catch (Exception e) {
                c.rollback();
                throw e;
            }
        }
    }

    private static void runEjemplo3() throws SQLException {
        System.out.println("Ejemplo 3 - Productos por categoría");
        String sql = "SELECT c.nombre, COUNT(p.id) AS cantidad "
                + "FROM categoria c LEFT JOIN producto p ON p.categoria_id = c.id "
                + "GROUP BY c.id, c.nombre ORDER BY c.nombre";
        try (Connection c = Conexion.abrir();
             Statement s = c.createStatement();
             ResultSet r = s.executeQuery(sql)) {
            while (r.next()) {
                System.out.println(r.getString("nombre") + ": " + r.getLong("cantidad"));
            }
        }
    }
}
```

<a id="ejemplo1"></a>

### 3.1. Ejemplo 1 · Comprobar la conexión

`runEjemplo1()` llama a `Conexion.abrir()`. `getMetaData()` informa el nombre del motor. La consulta `current_database()` y `current_user` confirma la base y el usuario efectivos. `next()` avanza a la primera fila y los accesores recuperan sus columnas.

```bash
./gradlew run --args="1"
```

La salida debe identificar PostgreSQL, la base `devdb` y el usuario configurado. Si la conexión falla, comprueba el servicio, el puerto, las credenciales y los permisos. No imprimas la contraseña para diagnosticar el error.

<a id="ejemplo2"></a>

### 3.2. Ejemplo 2 · Crear tablas y cargar datos

`runEjemplo2()` abre una conexión y desactiva `autoCommit`. El bucle ejecuta los cuatro recursos en orden. `commit()` confirma el conjunto cuando termina. Si falla un script, `rollback()` revierte los cambios de esa transacción.

```bash
./gradlew run --args="2"
```

El mensaje esperado es `Esquema y datos disponibles`. Puedes repetir el ejemplo para conservar los datos existentes. Para reconstruir un entorno, usa una base de desarrollo nueva o una migración controlada.

<a id="ejemplo3"></a>

### 3.3. Ejemplo 3 · Consultar categorías

Ejecuta primero el ejemplo 2. `runEjemplo3()` consulta la unión de categorías y productos. `ResultSet.next()` avanza por cada fila y `getLong("cantidad")` recupera el conteo. Accesorios aparece con cero porque la consulta conserva la categoría sin coincidencias.

```bash
./gradlew run --args="3"
```

```text
Ejemplo 3 - Productos por categoría
Accesorios: 0
Oficina: 1
Papelería: 2
```

El orden de los nombres depende de la intercalación configurada en la base. Si ya modificaste las filas, compara los conteos con los datos actuales.

<a id="otros"></a>

## 4. Otros lenguajes

SQL se ejecuta en PostgreSQL desde cualquier cliente. En Python se puede ejecutar la consulta con `psycopg` y en TypeScript con `pg`. Los ejemplos siguientes requieren sus propias dependencias y una conexión configurada. El proyecto incremental de esta unidad utiliza Java.

```python
import os
import psycopg

with psycopg.connect(os.environ["DATABASE_URL"]) as conexion:
    with conexion.cursor() as cursor:
        cursor.execute("SELECT nombre FROM categoria ORDER BY nombre")
        for fila in cursor:
            print(fila[0])
```

`DATABASE_URL` debe ser una URI PostgreSQL válida para el cliente. El contexto cierra el cursor y la conexión. La consulta recupera las categorías en el orden indicado.

```typescript
import { Client } from "pg";

const cliente = new Client({ connectionString: process.env.DATABASE_URL });
await cliente.connect();
try {
    const resultado = await cliente.query("SELECT nombre FROM categoria ORDER BY nombre");
    for (const fila of resultado.rows) console.log(fila.nombre);
} finally {
    await cliente.end();
}
```

`query()` devuelve las filas y `end()` cierra la conexión. La configuración de módulos y la instalación de `pg` corresponden al proyecto TypeScript donde se ejecute.

<a id="practica"></a>

## 5. PC4.1 · Práctica de clase

Amplía tu proyecto de inventario en tu repositorio de prácticas. Conserva los ejemplos anteriores.

1. Agrega una tabla de proveedores y relaciona cada producto con un proveedor mediante una clave foránea.
2. Versiona el esquema y los datos iniciales. Incluye un proveedor sin productos.
3. Escribe una consulta con `LEFT JOIN` y otra con el promedio de precio por categoría.
4. Prueba una referencia inexistente y registra el error de la restricción.

En `evidencias/PC4.1.md` registra los archivos modificados, comandos, entradas, salidas y enlace al commit. Incluye un caso válido y uno de error.

```bash
git status
git add src build.gradle.kts settings.gradle.kts gradle gradlew gradlew.bat evidencias
git commit -m "feat(pc4.1): modelo-relacional-y-sql"
git push
git log -1 --format=%H
```

<a id="esencial"></a>

## 6. Lo esencial

SQL permite operar con datos persistentes. Las operaciones CRUD agregan, consultan, modifican y eliminan filas; las claves identifican y relacionan esos datos, y las restricciones los protegen. `LEFT JOIN` conserva filas sin coincidencia y `ORDER BY` define el orden. JDBC permite ejecutar estas operaciones desde Java.

<a id="referencias"></a>

## 7. Referencias

[Guía de Java y Gradle](https://gist.github.com/PabloT18/5a9b6b23ee4a7434146347f50cbe0812)  
[Guía de PostgreSQL con Docker y clientes](https://gist.github.com/PabloT18/462fbf924e11fe9a8e5c560c17a12218)  
[Guía de repositorios y persistencia](https://github.com/PabloT18/icc-ppw-frameworks-backend/blob/main/spring-boot/05_repositorios_persistencia.md)  
[Documentación de PostgreSQL](https://www.postgresql.org/docs/current/)  
[API JDBC de Java 25](https://docs.oracle.com/en/java/javase/25/docs/api/java.sql/java/sql/package-summary.html)

