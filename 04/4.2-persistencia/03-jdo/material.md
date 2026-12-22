# Programación Aplicada

## 4.2.3. Java Data Objects · Persistencia de objetos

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

**Continuidad.** Continúa el proyecto de [4.2.2](../02-javabeans/material.md). En 4.1 configuramos PostgreSQL y JDBC; en 4.2.1 implementamos CRUD y transacciones manuales; en 4.2.2 construimos modelos, DTO, mappers, DAO y servicios. Ahora estudiaremos una alternativa que automatiza parte de la persistencia: Java Data Objects, JDO.

**Objetivo.** Comprender cómo un proveedor JDO persiste y recupera objetos, administra su estado y coordina transacciones. Comparar ese mecanismo con el CRUD JDBC de las etapas anteriores.

La parte práctica de JDO incorpora sus propias dependencias y un paso adicional de compilación. Se mantiene aislada en un subproyecto para que el inventario JDBC continúe funcionando sin cambios. Si el tiempo de clase es limitado, los conceptos y la demostración del docente pueden priorizarse sobre la instalación individual del proveedor.

<a id="conceptos"></a>

## 1. Conceptos

### 1.1. De JDBC a la persistencia de objetos

Con JDBC, el programador abre una conexión, escribe SQL, enlaza parámetros, recorre resultados y construye instancias de las clases. En 4.2.2 encapsulamos estas tareas en los DAO.

Java Data Objects define una API de persistencia orientada a objetos. Un proveedor implementa esa API, interpreta los metadatos de las clases y administra la comunicación con el almacenamiento. El proveedor utilizado en este apartado es DataNucleus.

```mermaid
flowchart TD
    A[Aplicación JDBC] --> B[DAO: SQL y parámetros]
    B --> C[Mapper: filas a objetos]
    C --> D[(PostgreSQL)]
    E[Aplicación JDO] --> F[PersistenceManager]
    F --> G[DataNucleus: metadatos y persistencia]
    G --> D
```

En el ejemplo JDO la aplicación no define manualmente las sentencias INSERT, SELECT, UPDATE y DELETE de cada objeto. El proveedor las genera según el modelo y la operación solicitada. No obstante, el diseño de la base, sus restricciones, la demarcación de transacciones y las reglas de negocio siguen siendo importantes.

### 1.2. API JDO y proveedor

| Componente | Responsabilidad |
| --- | --- |
| JDO | API que define operaciones y metadatos de persistencia. |
| DataNucleus | Implementa JDO y accede al almacenamiento. |
| `PersistenceManagerFactory` | Crea administradores de persistencia y gestiona recursos del proveedor. |
| `PersistenceManager` | Administra objetos persistentes dentro de un contexto de trabajo. |
| `Transaction` | Controla la confirmación o reversión de un conjunto de operaciones. |
| `JDOHelper` | Permite construir la fábrica a partir de propiedades de configuración. |

La fábrica se crea una vez para la demostración y se cierra al terminar. Cada operación abre su propio administrador y lo cierra cuando concluye. No se necesita crear una infraestructura Singleton ni un pool para la práctica.

### 1.3. Modelo persistente e identidad

Una clase persistente contiene metadatos que permiten al proveedor relacionar sus atributos con una estructura del almacenamiento.

| Anotación | Función |
| --- | --- |
| `@PersistenceCapable` | Declara que la clase puede ser administrada por JDO y permite indicar su tabla. |
| `@PrimaryKey` | Identifica la propiedad que forma la clave de aplicación. |
| `@Column` | Establece la correspondencia con la columna de la base de datos. |

En esta guía `ProductoJdo` utiliza el código como identidad de aplicación. El modelo se ha simplificado para centrarse en las operaciones de persistencia. Se mantiene una tabla independiente, `producto_jdo`, por lo que no se modifica la tabla `producto` del inventario JDBC, su clave numérica, las categorías ni las reservas.

### 1.4. Enhancement

DataNucleus requiere preparar el bytecode de las clases persistentes mediante un proceso de enhancement. Este proceso se ejecuta sobre las clases compiladas y permite al proveedor realizar el seguimiento del estado de los objetos.

```mermaid
flowchart LR
    A[ProductoJdo.java] --> B[Compilación]
    B --> C[ProductoJdo.class]
    C --> D[Enhancement]
    D --> E[Ejecución JDO]
```

El subproyecto incorpora una tarea Gradle para ejecutar el enhancer antes de la tarea `run`. Si cambias la clase persistente, debes volver a compilarla y ejecutar el enhancement. Si ejecutas directamente la clase desde el IDE sin pasar por esa tarea, la clase podría no estar preparada para persistencia.

### 1.5. CRUD y ciclo de vida de los objetos

| Operación | JDBC manual | JDO |
| --- | --- | --- |
| Crear | INSERT con parámetros | `makePersistent(objeto)` |
| Leer | SELECT y mapeo | `getObjectById(Clase.class, id)` |
| Actualizar | UPDATE parametrizado | Modificar un objeto persistente dentro de la transacción |
| Eliminar | DELETE parametrizado | `deletePersistent(objeto)` |
| Confirmar | `Connection.commit()` | `Transaction.commit()` |
| Revertir | `Connection.rollback()` | `Transaction.rollback()` |

Un objeto construido con `new` todavía es transitorio. Cuando el administrador lo incorpora mediante `makePersistent()`, pasa a ser administrado. El proveedor puede detectar cambios en sus atributos mientras se encuentra en el contexto de persistencia. La transacción confirma esos cambios o los revierte.

Los métodos de una entidad administrada deben utilizarse dentro del contexto apropiado. Para devolver datos a la aplicación después de cerrar el administrador, podemos copiarlos a un DTO, tal como hicimos en 4.2.2.

### 1.6. Transacciones

El flujo de trabajo de una operación JDO es similar al de JDBC:

1. Solicitar un `PersistenceManager` a la fábrica.
2. Obtener su transacción actual.
3. Iniciar la transacción con `begin()`.
4. Ejecutar las operaciones.
5. Confirmar con `commit()`.
6. Si la transacción permanece activa por un error, revertir con `rollback()`.
7. Cerrar el administrador.

`flush()` solicita que los cambios pendientes se sincronicen con el almacenamiento dentro de la transacción; no equivale a confirmar los cambios. Por ello puede comprobarse un rollback después de llamar a `flush()`.

<a id="configuracion"></a>

## 2. Ampliar el mismo proyecto

### 2.1. Conservar el proyecto JDBC

No reemplaces `build.gradle.kts`, `App.java`, `Conexion.java`, `Configuracion.java`, `SqlScripts.java`, `.env` ni `application.yml` del proyecto raíz. Tampoco modifiques los DAO y servicios de 4.2.2.

La aplicación JDO reutilizará la configuración existente. La clase `Conexion` se emplea únicamente para ejecutar el script de creación de la tabla de demostración; el proveedor administra sus propias conexiones a partir de las mismas propiedades de configuración.

Se conserva JDK 25 y `options.release.set(17)` del proyecto raíz de 4.1. Para el subproyecto JDO y su enhancer se selecciona JDK 17. Instálalo si no está disponible y comprueba las toolchains detectadas desde la raíz:

```bash
./gradlew --version
./gradlew -q javaToolchains
```

### 2.2. Agregar el subproyecto Gradle

En el `settings.gradle.kts` existente, conserva el nombre del proyecto y agrega el subproyecto.

```kotlin
rootProject.name = "icc-pap-u4-inventario"
include("jdo-demo")
```

Crea la carpeta `jdo-demo` y su archivo Gradle. Las dependencias específicas de JDO conservan las versiones de la guía original; no es necesario introducirlas en el proyecto JDBC principal.

#### `jdo-demo/build.gradle.kts`

```kotlin
plugins {
    application
}

repositories {
    mavenCentral()
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(17))
    }
}

dependencies {
    // Reutilizar Configuracion, Conexion y SqlScripts del proyecto raíz.
    implementation(project(":"))

    implementation("javax.jdo:jdo-api:3.2.1")
    implementation("org.datanucleus:datanucleus-core:6.0.11")
    implementation("org.datanucleus:datanucleus-api-jdo:6.0.5")
    implementation("org.datanucleus:datanucleus-rdbms:6.0.10")

    runtimeOnly("org.postgresql:postgresql:42.7.8")
}

application {
    mainClass.set("edu.ups.pap.u04.jdo.JdoApp")
}

val enhance by tasks.registering(JavaExec::class) {
    // Compilar antes de transformar el bytecode.
    dependsOn(tasks.classes)
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("org.datanucleus.enhancer.DataNucleusEnhancer")

    // Utilizar JDK 17 también para el enhancer.
    javaLauncher.set(javaToolchains.launcherFor {
        languageVersion.set(JavaLanguageVersion.of(17))
    })

    args(
        "-api", "JDO",
        layout.buildDirectory.file(
            "classes/java/main/edu/ups/pap/u04/jdo/ProductoJdo.class"
        ).get().asFile.absolutePath
    )
}

tasks.named<JavaExec>("run") {
    dependsOn(enhance)

    // Configuracion.cargar() encuentra el mismo .env de 4.1.
    workingDir = rootProject.projectDir

    javaLauncher.set(javaToolchains.launcherFor {
        languageVersion.set(JavaLanguageVersion.of(17))
    })
}
```

| Dependencia | Responsabilidad |
| --- | --- |
| Proyecto raíz | Configuración, conexión JDBC y recursos SQL existentes. |
| jdo-api | Interfaces y anotaciones JDO. |
| datanucleus-core | Componentes principales y enhancer. |
| datanucleus-api-jdo | Implementación de la API JDO. |
| datanucleus-rdbms | Adaptador para bases de datos relacionales. |
| postgresql | Controlador JDBC usado para PostgreSQL. |

No se agrega un pool de conexiones ni se configura un sistema de logging. Gradle descarga las dependencias y ejecuta la tarea de enhancement como parte de la ejecución del subproyecto.

### 2.3. Crear el esquema de demostración

Agrega un recurso SQL al proyecto raíz. Conserva los cinco scripts anteriores.

#### `src/main/resources/db/06-producto-jdo.sql`

```sql
CREATE TABLE IF NOT EXISTS producto_jdo (
    codigo VARCHAR(36) PRIMARY KEY,
    nombre VARCHAR(100) NOT NULL,
    precio NUMERIC(10, 2) NOT NULL CHECK (precio >= 0)
);
```

Se utiliza una tabla nueva para comparar ambas alternativas sin alterar las operaciones realizadas en `producto` ni los datos de reservas.

### 2.4. Crear el modelo persistente

#### `jdo-demo/src/main/java/edu/ups/pap/u04/jdo/ProductoJdo.java`

```java
package edu.ups.pap.u04.jdo;

import java.math.BigDecimal;
import javax.jdo.annotations.*;

@PersistenceCapable(table = "producto_jdo", identityType = IdentityType.APPLICATION)
public class ProductoJdo {

    @PrimaryKey
    @Column(name = "codigo", length = 36)
    private String codigo;

    @Column(name = "nombre", length = 100, allowsNull = "false")
    private String nombre;

    @Column(name = "precio", length = 10, scale = 2, allowsNull = "false")
    private BigDecimal precio;

    public ProductoJdo() {}

    public ProductoJdo(String codigo, String nombre, BigDecimal precio) {
        if (codigo == null || codigo.isBlank()) {
            throw new IllegalArgumentException("Código requerido");
        }
        this.codigo = codigo;
        setNombre(nombre);
        setPrecio(precio);
    }

    public String getCodigo() {
        return codigo;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        if (nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException("Nombre requerido");
        }
        this.nombre = nombre;
    }

    public BigDecimal getPrecio() {
        return precio;
    }

    public void setPrecio(BigDecimal precio) {
        if (precio == null || precio.signum() < 0) {
            throw new IllegalArgumentException("Precio inválido");
        }
        this.precio = precio;
    }
}
```

Compara esta clase con `ProductoBean` de 4.2.2. Ambas representan datos mediante objetos y validaciones, pero solo `ProductoJdo` contiene metadatos explícitos para que el proveedor gestione la persistencia. No se modifica el código del objeto después de construirlo, porque corresponde a su identidad.

### 2.5. Preparar la aplicación JDO

Crea el archivo siguiente. Se reutilizan los valores de configuración de 4.1 y el DTO de 4.2.2. Así no es necesario crear otro `.env`, YAML ni guardar contraseñas en las propiedades del proyecto.

#### `jdo-demo/src/main/java/edu/ups/pap/u04/jdo/JdoApp.java`

```java
package edu.ups.pap.u04.jdo;

import edu.ups.pap.u04.Conexion;
import edu.ups.pap.u04.Configuracion;
import edu.ups.pap.u04.ProductoDTO;
import edu.ups.pap.u04.SqlScripts;

import java.math.BigDecimal;
import java.sql.Connection;
import java.util.Properties;
import java.util.UUID;
import javax.jdo.*;

public class JdoApp {

    private static PersistenceManagerFactory crearFabrica() {
        Configuracion config = Configuracion.cargar();

        Properties p = new Properties();

        p.setProperty("javax.jdo.PersistenceManagerFactoryClass",
                "org.datanucleus.api.jdo.JDOPersistenceManagerFactory");

        p.setProperty("javax.jdo.option.ConnectionDriverName",
                "org.postgresql.Driver");
        p.setProperty("javax.jdo.option.ConnectionURL", config.url());
        p.setProperty("javax.jdo.option.ConnectionUserName", config.usuario());
        p.setProperty("javax.jdo.option.ConnectionPassword", config.clave());

        // La tabla se crea vía SQL, no automáticamente con el proveedor.
        p.setProperty("datanucleus.schema.autoCreateAll", "false");

        // No utilizar un pool de conexiones en esta demostración.
        p.setProperty("datanucleus.connectionPoolingType", "None");
        p.setProperty("datanucleus.connectionPoolingType.nontx", "None");

        return JDOHelper.getPersistenceManagerFactory(p);
    }

    public static void main(String[] args) throws Exception {

        // Reutilizar la conexión JDBC solo para preparar la tabla.
        try (Connection c = Conexion.abrir()) {
            SqlScripts.ejecutar(c, "/db/06-producto-jdo.sql");
        }

        PersistenceManagerFactory fabrica = crearFabrica();

        try {
            // Incorporar las llamadas progresivamente según los ejemplos.
            String codigo = runEjemplo15(fabrica);
            runEjemplo16(fabrica, codigo);
            runEjemplo17(fabrica, codigo);
            runEjemplo18(fabrica, codigo);
            runEjemplo19(fabrica);
        } finally {
            fabrica.close();
        }
    }
}
```

La clase aún necesita los métodos de los ejemplos 15 a 19 de la sección 3. Añádelos antes de su llave final. Si deseas compilar un ejemplo por vez, deja únicamente las llamadas a métodos ya implementados en `main` y agrega las restantes conforme avances.

`PersistenceManagerFactory` es un recurso del proveedor, no la conexión JDBC de 4.1. Se crea una vez durante la ejecución y se cierra al finalizar todos los ejemplos. Las propiedades `connectionPoolingType` desactivan el pooling de DataNucleus para conexiones transaccionales y no transaccionales. Nunca imprimas las propiedades de configuración completas, porque contienen credenciales.

### 2.6. Estructura del proyecto

```text
icc-pap-u4-inventario/
├── .env
├── .env.example
├── settings.gradle.kts          # incluye jdo-demo
├── build.gradle.kts             # sin cambios
├── gradlew
├── gradlew.bat
├── src/main/
│   ├── java/edu/ups/pap/u04/
│   │   ├── App.java
│   │   ├── Configuracion.java
│   │   ├── Conexion.java
│   │   ├── SqlScripts.java
│   │   ├── ProductoBean.java
│   │   ├── ProductoDTO.java
│   │   ├── ProductoMapper.java
│   │   ├── ProductoDao.java
│   │   ├── CategoriaDao.java
│   │   ├── ReservaDao.java
│   │   └── ProductoServicio.java
│   └── resources/
│       ├── application.yml
│       └── db/
│           ├── 01-categoria.sql
│           ├── 02-producto.sql
│           ├── 03-categorias.sql
│           ├── 04-productos.sql
│           ├── 05-reserva.sql
│           └── 06-producto-jdo.sql
└── jdo-demo/
    ├── build.gradle.kts
    └── src/main/java/edu/ups/pap/u04/jdo/
        ├── ProductoJdo.java
        └── JdoApp.java
```

<a id="ejemplos"></a>

## 3. Ejemplos incrementales en Java

Los ejemplos 1 a 14 permanecen en `App.java`. Para JDO continuamos con los ejemplos 15 a 19 dentro de `JdoApp.java`. Se usa otro punto de entrada para no mezclar las dependencias del proveedor con las del inventario JDBC.

<a id="ejemplo15"></a>

### 3.1. Ejemplo 15 · CREATE: persistir un objeto

Se construye un producto en memoria y se solicita al proveedor que lo persista. Se utiliza un UUID para generar un código de 36 caracteres único en la tabla de demostración.

```java
private static String runEjemplo15(PersistenceManagerFactory fabrica) {
    System.out.println("Ejemplo 15 - Persistir producto");

    String codigo = UUID.randomUUID().toString();
    ProductoJdo producto = new ProductoJdo(
            codigo, "Regla", new BigDecimal("1.50"));

    PersistenceManager pm = fabrica.getPersistenceManager();
    Transaction tx = pm.currentTransaction();

    try {
        tx.begin();
        pm.makePersistent(producto);
        tx.commit();

        System.out.println("Producto guardado: " + codigo);
        return codigo;
    } finally {
        try {
            if (tx.isActive()) tx.rollback();
        } finally {
            pm.close();
        }
    }
}
```

En JDBC debíamos escribir un INSERT y asignar cada valor. Aquí el administrador recibe un objeto y el proveedor traduce la operación mediante sus metadatos. El código se devuelve para utilizarlo en los siguientes ejemplos.

<a id="ejemplo16"></a>

### 3.2. Ejemplo 16 · READ: recuperar y transferir datos

```java
private static void runEjemplo16(PersistenceManagerFactory fabrica, String codigo) {
    System.out.println("Ejemplo 16 - Recuperar por identidad");

    PersistenceManager pm = fabrica.getPersistenceManager();
    Transaction tx = pm.currentTransaction();

    ProductoDTO dto;

    try {
        tx.begin();

        ProductoJdo producto = pm.getObjectById(ProductoJdo.class, codigo);

        // Copiar los datos mientras el contexto está abierto.
        dto = new ProductoDTO(
                producto.getCodigo(),
                producto.getNombre(),
                producto.getPrecio()
        );

        tx.commit();
    } finally {
        try {
            if (tx.isActive()) tx.rollback();
        } finally {
            pm.close();
        }
    }

    // El DTO no depende de un PersistenceManager abierto.
    System.out.println("Producto recuperado: " + dto);
}
```

`getObjectById()` busca el objeto por la identidad definida en los metadatos. Se abre un administrador diferente del utilizado para guardar. El proveedor puede utilizar su caché; la comprobación con un cliente SQL verifica el almacenamiento directamente. En lugar de devolver un objeto administrado fuera de su contexto, se copian los datos al DTO que ya implementamos en 4.2.2.

<a id="ejemplo17"></a>

### 3.3. Ejemplo 17 · UPDATE: modificar un objeto persistente

```java
private static void runEjemplo17(PersistenceManagerFactory fabrica, String codigo) {
    System.out.println("Ejemplo 17 - Actualizar producto");

    PersistenceManager pm = fabrica.getPersistenceManager();
    Transaction tx = pm.currentTransaction();

    try {
        tx.begin();

        ProductoJdo producto = pm.getObjectById(ProductoJdo.class, codigo);
        producto.setPrecio(new BigDecimal("1.75"));

        // El proveedor detecta el cambio; no escribimos UPDATE.
        tx.commit();
    } finally {
        try {
            if (tx.isActive()) tx.rollback();
        } finally {
            pm.close();
        }
    }

    // Verificar con otro administrador y otra transacción.
    pm = fabrica.getPersistenceManager();
    tx = pm.currentTransaction();

    try {
        tx.begin();
        ProductoJdo producto = pm.getObjectById(ProductoJdo.class, codigo);
        System.out.println("Precio actualizado: " + producto.getPrecio());
        tx.commit();
    } finally {
        try {
            if (tx.isActive()) tx.rollback();
        } finally {
            pm.close();
        }
    }
}
```

El cambio del precio se realiza sobre un objeto administrado dentro de la transacción. El proveedor registra el cambio y lo aplica cuando corresponde, sin necesidad de escribir manualmente una sentencia SQL UPDATE. Se verifica el nuevo valor desde un administrador distinto.

<a id="ejemplo18"></a>

### 3.4. Ejemplo 18 · DELETE: eliminar un objeto persistente

```java
private static void runEjemplo18(PersistenceManagerFactory fabrica, String codigo) {
    System.out.println("Ejemplo 18 - Eliminar producto");

    PersistenceManager pm = fabrica.getPersistenceManager();
    Transaction tx = pm.currentTransaction();

    try {
        tx.begin();

        ProductoJdo producto = pm.getObjectById(ProductoJdo.class, codigo);
        pm.deletePersistent(producto);

        tx.commit();
    } finally {
        try {
            if (tx.isActive()) tx.rollback();
        } finally {
            pm.close();
        }
    }

    verificarAusencia(fabrica, codigo);
    System.out.println("Eliminación verificada: " + codigo);
}
```

El método siguiente se comparte con el ejemplo 19. Comprueba que la identidad ya no está disponible; el acceso al getter fuerza la lectura si el proveedor cargó el objeto de manera diferida.

```java
private static void verificarAusencia(PersistenceManagerFactory fabrica, String codigo) {
    PersistenceManager pm = fabrica.getPersistenceManager();
    Transaction tx = pm.currentTransaction();

    try {
        tx.begin();
        ProductoJdo producto = pm.getObjectById(ProductoJdo.class, codigo);
        producto.getNombre();

        // Alcanzar este punto indica que se encontró el objeto.
        throw new IllegalStateException("El producto todavía existe: " + codigo);

    } catch (JDOObjectNotFoundException esperado) {
        // La identidad no está presente; es el resultado esperado.
    } finally {
        try {
            if (tx.isActive()) tx.rollback();
        } finally {
            pm.close();
        }
    }
}
```

Solo se elimina la identidad creada en el ejemplo 15. No se modifica la tabla del inventario JDBC ni se borra la totalidad de la tabla JDO.

<a id="ejemplo19"></a>

### 3.5. Ejemplo 19 · Transacción y rollback

Se persiste un objeto temporal y se solicita una sincronización explícita con el almacenamiento. Después se revierte la transacción y se verifica que la identidad no existe.

```java
private static void runEjemplo19(PersistenceManagerFactory fabrica) {
    System.out.println("Ejemplo 19 - Verificar rollback");

    String codigo = UUID.randomUUID().toString();

    PersistenceManager pm = fabrica.getPersistenceManager();
    Transaction tx = pm.currentTransaction();

    try {
        tx.begin();

        pm.makePersistent(new ProductoJdo(
                codigo, "Producto temporal", new BigDecimal("2.00")));

        // Enviar los cambios pendientes dentro de la transacción.
        pm.flush();

        // No confirmar la inserción.
        tx.rollback();

    } finally {
        try {
            if (tx.isActive()) tx.rollback();
        } finally {
            pm.close();
        }
    }

    verificarAusencia(fabrica, codigo);
    System.out.println("Rollback verificado: " + codigo);
}
```

El rollback debe revertir la inserción aunque el proveedor haya enviado la sentencia mediante `flush()`. Si el objeto continúa presente, la verificación genera una excepción.

### 3.6. Compilar y ejecutar

Desde la raíz de `icc-pap-u4-inventario`, una vez creados ambos archivos Java del subproyecto:

```bash
./gradlew :jdo-demo:clean :jdo-demo:run
```

Para observar el paso de enhancement por separado:

```bash
./gradlew :jdo-demo:enhance
./gradlew :jdo-demo:run
```

En Windows reemplaza `./gradlew` por `.\gradlew.bat`.

Salida esperada si las operaciones terminan correctamente; los códigos se generan en cada ejecución y el proveedor puede emitir mensajes adicionales:

```text
Ejemplo 15 - Persistir producto
Producto guardado: <codigo-generado>
Ejemplo 16 - Recuperar por identidad
Producto recuperado: ProductoDTO[codigo=<codigo-generado>, nombre=Regla, precio=1.50]
Ejemplo 17 - Actualizar producto
Precio actualizado: 1.75
Ejemplo 18 - Eliminar producto
Eliminación verificada: <codigo-generado>
Ejemplo 19 - Verificar rollback
Rollback verificado: <otro-codigo-generado>
```

Desde un cliente SQL comprueba las identidades impresas:

```sql
SELECT codigo, nombre, precio
FROM producto_jdo
ORDER BY codigo;
```

Después de ejecutar correctamente los cinco ejemplos, ninguno de los dos códigos nuevos debe aparecer. Si la tabla ya contenía filas de ejecuciones anteriores o de otras prácticas, estas se conservan. Para observar físicamente el INSERT o UPDATE antes de eliminarlos, ejecuta primero solo los ejemplos 15 a 17 y comprueba los datos desde el cliente SQL.

El inventario JDBC sigue disponible:

```bash
./gradlew :run --args="4"
./gradlew :run --args="13"
```

### 3.7. Diagnóstico de errores de ejecución

| Situación | Causa que debes verificar | Acción |
| --- | --- | --- |
| Gradle no encuentra JDK 17 | El subproyecto requiere esa toolchain. | Instalar JDK 17 y revisar `./gradlew -q javaToolchains`. |
| Gradle no resuelve dependencias | Repositorio, red o coordenadas de dependencias. | Verificar acceso a Maven Central y las coordenadas especificadas. |
| Clase no preparada para persistencia | Se omitió el enhancement o se recompiló la clase después. | Ejecutar `./gradlew :jdo-demo:clean :jdo-demo:run`. |
| No se encuentra la variable de entorno | `.env` ausente o directorio de ejecución incorrecto. | Conservar `.env` de 4.1 y el `workingDir` configurado. |
| Tabla no encontrada | Falta ejecutar el esquema o no se utiliza la misma base. | Verificar `06-producto-jdo.sql`, permisos y URL. |
| Error de mapeo | Metadatos incompatibles con el esquema existente. | Comparar `ProductoJdo` con las columnas de `producto_jdo`. |

<a id="otros"></a>

## 4. Otros lenguajes

JDO pertenece a Java. Otros ecosistemas ofrecen mecanismos de persistencia de objetos, como SQLAlchemy en Python y TypeORM en TypeScript. Cada biblioteca posee sus propios metadatos, contexto y gestión de transacciones.

El objetivo común es reducir el código repetitivo de persistencia, no eliminar la necesidad de diseñar el esquema, validar datos y respetar las restricciones de la base. En esta guía no se agregan dependencias de otros lenguajes.

<a id="practica"></a>

## 5. PC4.2.3 · Práctica de clase

1. Agrega el subproyecto JDO y ejecuta los ejemplos 15 a 19.
2. Comprueba las operaciones de creación, recuperación, modificación y eliminación. Interrumpe la secuencia después del ejemplo 17 para inspeccionar el precio directamente en PostgreSQL; conserva el código generado y completa después la eliminación con ese código o desde tu cliente SQL.
3. Verifica que el objeto del ejemplo 19 no existe después del rollback.
4. Transfiere los datos a un `ProductoDTO` antes de cerrar el administrador. Explica la utilidad de mantener el DTO independiente del proveedor.
5. Compara los ejemplos 5–8 y 14 con los ejemplos 15–19. Identifica qué tareas se realizan mediante JDBC manual y cuáles asume DataNucleus.

**Ampliación opcional:** incorpora una descripción al modelo persistente y crea una migración nueva, por ejemplo `ALTER TABLE producto_jdo ADD COLUMN IF NOT EXISTS descripcion VARCHAR(200)`. Si la tabla ya contiene filas, decide qué valor utilizar para los datos existentes. Actualiza el modelo y su mapeo, vuelve a ejecutar el enhancement y comprueba que el nuevo atributo se guarda y recupera correctamente.

En `evidencias/PC4.2.3.md` registra archivos, dependencias, comandos, resultados del enhancement, verificaciones SQL y enlace al commit. No incluyas contraseñas ni archivos generados dentro de `build/`.

```bash
git status
git add src jdo-demo settings.gradle.kts evidencias
git commit -m "feat(pc4.2.3): persistencia-java-data-objects"
git push
git log -1 --format=%H
```

<a id="esencial"></a>

## 6. Lo esencial

JDO ofrece una API para gestionar objetos persistentes mediante un proveedor. DataNucleus utiliza metadatos y enhancement para administrar el estado de las instancias y ejecutar las operaciones correspondientes. El administrador y la fábrica se cierran explícitamente. Las transacciones siguen siendo fundamentales.

La secuencia de 4.1 a 4.2.3 permite diferenciar cuatro niveles:

| Apartado | Resultado |
| --- | --- |
| 4.1 | Conexión, scripts de inicialización y consulta básica. |
| 4.2.1 | CRUD y transacciones con JDBC directo. |
| 4.2.2 | Modelos, DTO, mapeo, DAO y capa de servicios. |
| 4.2.3 | CRUD y transacciones mediante persistencia de objetos JDO. |

<a id="referencias"></a>

## 7. Referencias

[Apache JDO](https://db.apache.org/jdo/)  
[API JDO 3.2](https://db.apache.org/jdo/content/api32/apidocs/index.html)  
[DataNucleus JDO 6.0](https://www.datanucleus.org/products/accessplatform_6_0/jdo/guide.html)  
[Guía de persistencia y configuración de DataNucleus](https://www.datanucleus.org/products/accessplatform_6_0/jdo/persistence.html)  
[Guía de enhancement](https://www.datanucleus.org/products/accessplatform_6_0/jdo/enhancer.html)  
[Guía de Java y Gradle](https://gist.github.com/PabloT18/5a9b6b23ee4a7434146347f50cbe0812)  
[Guía de PostgreSQL con Docker y clientes](https://gist.github.com/PabloT18/462fbf924e11fe9a8e5c560c17a12218)  
[Guía de repositorios y persistencia](https://github.com/PabloT18/icc-ppw-frameworks-backend/blob/main/spring-boot/05_repositorios_persistencia.md)  
[Documentación PostgreSQL](https://www.postgresql.org/docs/current/)  
[API JDBC de Java 25](https://docs.oracle.com/en/java/javase/25/docs/api/java.sql/java/sql/package-summary.html)
