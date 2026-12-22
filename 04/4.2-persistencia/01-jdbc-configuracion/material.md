# Programación Aplicada

## 4.2.1. JDBC, Gradle y configuración YAML · Operaciones CRUD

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

**Continuidad.** Continúa el proyecto de [4.1. Modelo relacional y SQL](../../4.1-modelo-relacional/material.md). En esa etapa se configuró JDBC, Gradle y YAML, se ejecutaron scripts para crear tablas y cargar datos iniciales y se realizó una consulta de agrupación. En esta sección se implementa por primera vez el CRUD programático: consultas y modificaciones cuyos valores se proporcionan desde Java.

**Objetivo.** Ejecutar operaciones CRUD seguras mediante JDBC, interpretar sus resultados y agrupar modificaciones relacionadas en una transacción, sin incorporar nuevas dependencias.

<a id="conceptos"></a>

## 1. Conceptos

### 1.1. JDBC y el controlador

JDBC es la API de Java para comunicarse con bases de datos relacionales. El controlador PostgreSQL implementa las interfaces de JDBC y se comunica con el servidor.

| Componente | Responsabilidad |
| --- | --- |
| `DriverManager` | Establecer una conexión física utilizando una URL JDBC y credenciales. |
| `Connection` | Representar una sesión con la base de datos. |
| `Statement` | Ejecutar una sentencia SQL sin parámetros enlazados. |
| `PreparedStatement` | Ejecutar una sentencia con parámetros. |
| `ResultSet` | Recorrer las filas devueltas por una consulta. |
| `SQLException` | Representar errores de acceso a la base de datos. |

La clase `Conexion` de 4.1 llama a `DriverManager.getConnection()`. No se modifica su implementación. Cada operación abre su conexión y la cierra al finalizar.

### 1.2. Ciclo de vida de los recursos

Una conexión crea sentencias y una sentencia SELECT devuelve un resultado. Estos recursos deben cerrarse, incluso si ocurre una excepción. `try-with-resources` realiza el cierre automático en orden inverso a su declaración.

```java
try (Connection c = Conexion.abrir();
     PreparedStatement p = c.prepareStatement("SELECT nombre FROM categoria");
     ResultSet r = p.executeQuery()) {

    while (r.next()) {
        System.out.println(r.getString("nombre"));
    }
}
```

El cursor del `ResultSet` comienza antes de la primera fila; `next()` avanza y devuelve si existe una fila disponible. Los métodos `getString()`, `getInt()`, `getLong()` y `getBigDecimal()` recuperan valores con su tipo correspondiente.

No debe mantenerse una conexión global abierta ni compartirse una conexión entre hilos sin un diseño específico. Los pools de conexiones se estudiarán como una ampliación de infraestructura, no como requisito para estos ejemplos.

### 1.3. Consultas parametrizadas y SQL Injection

Cuando un dato procede de una interfaz, un archivo o un argumento, no debe concatenarse para construir un predicado SQL.

```java
// Incorrecto: el contenido de codigo puede alterar la estructura SQL.
String sql = "SELECT nombre FROM producto WHERE codigo = '" + codigo + "'";
```

En cambio, una consulta preparada especifica la estructura SQL y entrega los valores por separado:

```java
String sql = "SELECT nombre FROM producto WHERE codigo = ?";
try (PreparedStatement p = c.prepareStatement(sql)) {
    p.setString(1, codigo);
    try (ResultSet r = p.executeQuery()) {
        while (r.next()) {
            System.out.println(r.getString("nombre"));
        }
    }
}
```

Los parámetros se numeran desde 1. El controlador interpreta los datos como valores, no como instrucciones. Los nombres de tablas, columnas y palabras clave no pueden sustituirse por `?`. Si deben variar, elige entre identificadores expresamente permitidos.

| Método | Uso |
| --- | --- |
| `setString(1, codigo)` | Enlazar texto. |
| `setInt(2, stock)` | Enlazar un entero. |
| `setLong(3, id)` | Enlazar un identificador entero largo. |
| `setBigDecimal(4, precio)` | Enlazar un decimal exacto. |
| `executeQuery()` | Ejecutar SELECT y devolver un ResultSet. |
| `executeUpdate()` | Ejecutar INSERT, UPDATE y DELETE y devolver el número de filas afectadas. |

Se utiliza `BigDecimal` para representar precios sin la aproximación binaria de `float` o `double`. Construye valores monetarios con cadenas, por ejemplo `new BigDecimal("1.50")`.

### 1.4. Operaciones CRUD desde Java

| Operación | SQL | Finalidad en la aplicación |
| --- | --- | --- |
| Create | INSERT | Registrar un producto. |
| Read | SELECT | Consultar los productos existentes. |
| Update | UPDATE | Cambiar precio o existencias de un producto. |
| Delete | DELETE | Eliminar un producto identificado. |

En 4.1 ya se utilizaron sentencias INSERT dentro de archivos de inicialización. Ahora la aplicación suministra los valores de cada operación mediante JDBC, verifica el número de filas afectadas y decide qué hacer con el resultado. No es necesario crear un archivo SQL para cada modificación.

Una modificación que afecta cero filas no implica necesariamente un error SQL: puede significar que el código no existe, que una condición no se cumple o que se ha ignorado un conflicto. En cambio, violar una restricción de la base puede producir una `SQLException`.

### 1.5. Relaciones y restricciones

La tabla `producto` contiene una clave foránea `categoria_id`. Para consultar el nombre de la categoría se utiliza JOIN. Para insertar un producto es necesario identificar una categoría existente.

El esquema creado en 4.1 protege el código único, los campos obligatorios, los precios y las existencias no negativas. La base de datos debe mantener estas restricciones incluso si la aplicación valida los datos.

### 1.6. Transacciones

Una transacción agrupa operaciones que deben confirmarse juntas. Normalmente JDBC inicia una conexión con confirmación automática, de modo que cada sentencia de modificación se confirma al completarse. Para agrupar varias sentencias:

1. Abrir una conexión.
2. Desactivar la confirmación automática con `setAutoCommit(false)`.
3. Ejecutar todas las sentencias sobre esa misma conexión.
4. Ejecutar `commit()` si todas las operaciones cumplen sus condiciones.
5. Ejecutar `rollback()` si alguna operación falla.
6. Cerrar la conexión.

En el ejemplo de reserva, se debe descontar stock y registrar la reserva en una misma transacción. La actualización condicionada por el stock disponible evita realizar un descuento que dejaría existencias negativas, incluso si otra transacción modifica el mismo producto.

<a id="configuracion"></a>

## 2. Continuar el proyecto

### 2.1. Infraestructura existente

Conserva los archivos de 4.1:

- `build.gradle.kts` y `settings.gradle.kts`.
- Gradle Wrapper, JDK y controlador PostgreSQL existentes.
- `.env`, `.env.example` y `application.yml`.
- `Configuracion.java`, `Conexion.java` y `SqlScripts.java`.
- Los cuatro recursos SQL y los métodos `runEjemplo1()`, `runEjemplo2()` y `runEjemplo3()`.

Las dependencias de 4.1 son suficientes:

```kotlin
dependencies {
    implementation("org.yaml:snakeyaml:2.5")
    implementation("io.github.cdimascio:dotenv-java:3.2.0")
    runtimeOnly("org.postgresql:postgresql:42.7.8")
}
```

No reemplaces todo el archivo Gradle: conserva el plugin `application`, la toolchain, `options.release.set(17)`, la clase principal y el directorio de trabajo que configuraste en 4.1. No se necesita HikariCP ni ninguna nueva configuración de logging.

La clase de conexión sigue funcionando así:

```java
public static Connection abrir() throws SQLException {
    Configuracion config = Configuracion.cargar();
    return DriverManager.getConnection(
            config.url(), config.usuario(), config.clave());
}
```

### 2.2. Verificar la base existente

Desde la raíz del proyecto:

```bash
./gradlew run --args="1"
./gradlew run --args="2"
./gradlew run --args="3"
```

En Windows utiliza `.\gradlew.bat` en lugar de `./gradlew`. Ejecuta el ejemplo 2 para disponer del esquema y los datos iniciales. Recuerda que volver a ejecutar los scripts de 4.1 no restaura el precio ni el stock de los productos existentes.

### 2.3. Crear la tabla de reservas

Agrega un único recurso para el ejemplo de transacciones.

#### `src/main/resources/db/05-reserva.sql`

```sql
CREATE TABLE IF NOT EXISTS reserva_stock (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    producto_id BIGINT NOT NULL REFERENCES producto(id),
    cantidad INTEGER NOT NULL CHECK (cantidad > 0),
    creada_en TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
```

La relación obliga a registrar reservas de productos existentes; `CHECK` exige cantidades positivas. La tabla se crea en el ejemplo 8 antes de iniciar la transacción de reserva.

### 2.4. Estructura al finalizar

```text
src/main/
├── java/edu/ups/pap/u04/
│   ├── App.java                # añadir ejemplos 4 a 8
│   ├── Configuracion.java      # sin cambios
│   ├── Conexion.java           # sin cambios
│   └── SqlScripts.java         # sin cambios
└── resources/
    ├── application.yml
    └── db/
        ├── 01-categoria.sql
        ├── 02-producto.sql
        ├── 03-categorias.sql
        ├── 04-productos.sql
        └── 05-reserva.sql        # nuevo
```

<a id="ejemplos"></a>

## 3. Ejemplos incrementales en Java

En `src/main/java/edu/ups/pap/u04/App.java` conserva `import java.sql.*;` y añade:

```java
import java.math.BigDecimal;
```

Reemplaza únicamente el método `main`. Mantén todos los métodos de 4.1.

```java
public static void main(String[] args) throws Exception {
    String ejemplo = args.length == 0 ? "1" : args[0];
    switch (ejemplo) {
        case "1" -> runEjemplo1();
        case "2" -> runEjemplo2();
        case "3" -> runEjemplo3();
        case "4" -> runEjemplo4();
        case "5" -> runEjemplo5();
        case "6" -> runEjemplo6();
        case "7" -> runEjemplo7();
        case "8" -> runEjemplo8();
        default -> throw new IllegalArgumentException("Elige un ejemplo del 1 al 8");
    }
}
```

Agrega los métodos siguientes dentro de `App`. Cada ejemplo conserva los anteriores y no requiere clases DAO ni servicios todavía.

<a id="ejemplo4"></a>

### 3.1. Ejemplo 4 · SELECT con parámetros

Consulta los productos de una categoría. A diferencia de la consulta de agrupación de 4.1, aquí el valor de búsqueda se proporciona desde Java.

```java
private static void runEjemplo4() throws SQLException {
    System.out.println("Ejemplo 4 - Consulta parametrizada");
    String categoria = "Papelería";

    String sql = """
            SELECT p.codigo, p.nombre, p.precio, p.stock
            FROM producto p
            JOIN categoria c ON c.id = p.categoria_id
            WHERE c.nombre = ?
            ORDER BY p.codigo
            """;

    try (Connection c = Conexion.abrir();
         PreparedStatement p = c.prepareStatement(sql)) {

        // El valor se entrega separado de la estructura SQL.
        p.setString(1, categoria);

        try (ResultSet r = p.executeQuery()) {
            while (r.next()) {
                System.out.printf("%s | %s | %s | %d%n",
                        r.getString("codigo"),
                        r.getString("nombre"),
                        r.getBigDecimal("precio"),
                        r.getInt("stock"));
            }
        }
    }
}
```

```bash
./gradlew run --args="4"
```

Con los datos iniciales:

```text
Ejemplo 4 - Consulta parametrizada
P001 | Cuaderno | 3.50 | 20
P002 | Lápiz | 0.75 | 40
```

Cambia `categoria` por `"Oficina"`, `"Accesorios"` o un nombre inexistente. Un resultado vacío es válido y el bucle no se ejecutará. Prueba un nombre que contenga comillas sencillas para comprobar que se trata como texto.

<a id="ejemplo5"></a>

### 3.2. Ejemplo 5 · INSERT con parámetros

Inserta una regla identificada con el código de demostración `P004`. La categoría se localiza a través de su nombre. Se utiliza `INSERT ... SELECT` para obtener su identificador en una sola sentencia.

```java
private static void runEjemplo5() throws SQLException {
    System.out.println("Ejemplo 5 - Insertar producto");

    String sql = """
            INSERT INTO producto(codigo, nombre, precio, stock, categoria_id)
            SELECT ?, ?, ?, ?, id
            FROM categoria
            WHERE nombre = ?
            ON CONFLICT (codigo) DO NOTHING
            """;

    try (Connection c = Conexion.abrir();
         PreparedStatement p = c.prepareStatement(sql)) {

        p.setString(1, "P004");
        p.setString(2, "Regla");
        p.setBigDecimal(3, new BigDecimal("1.50"));
        p.setInt(4, 15);
        p.setString(5, "Papelería");

        int filas = p.executeUpdate();
        System.out.println("Filas insertadas: " + filas);
    }
}
```

```bash
./gradlew run --args="5"
./gradlew run --args="4"
```

Resultado de la primera inserción si existe Papelería y P004 no existe: `Filas insertadas: 1`. La consulta muestra la nueva Regla con precio 1.50 y stock 15. Si repites el ejemplo, PostgreSQL ignora el código duplicado y devuelve cero filas. Si la categoría no existe, el SELECT tampoco aporta una fila para insertar. Una aplicación real puede distinguir estas situaciones mediante validaciones y reglas explícitas.

<a id="ejemplo6"></a>

### 3.3. Ejemplo 6 · UPDATE con parámetros

Modifica el precio y el stock del producto creado en el ejemplo 5.

```java
private static void runEjemplo6() throws SQLException {
    System.out.println("Ejemplo 6 - Actualizar producto");

    String sql = """
            UPDATE producto
            SET precio = ?, stock = ?
            WHERE codigo = ?
            """;

    try (Connection c = Conexion.abrir();
         PreparedStatement p = c.prepareStatement(sql)) {

        p.setBigDecimal(1, new BigDecimal("2.00"));
        p.setInt(2, 25);
        p.setString(3, "P004");

        int filas = p.executeUpdate();
        System.out.println("Filas actualizadas: " + filas);
    }
}
```

```bash
./gradlew run --args="6"
./gradlew run --args="4"
```

Si P004 existe, la salida indica una fila actualizada y la consulta muestra precio 2.00, stock 25. Si no existe, devuelve cero. No omitas el WHERE en operaciones que deben afectar un único registro.

<a id="ejemplo7"></a>

### 3.4. Ejemplo 7 · DELETE con parámetros

Elimina el producto de demostración, no los productos iniciales.

```java
private static void runEjemplo7() throws SQLException {
    System.out.println("Ejemplo 7 - Eliminar producto");

    String sql = "DELETE FROM producto WHERE codigo = ?";

    try (Connection c = Conexion.abrir();
         PreparedStatement p = c.prepareStatement(sql)) {

        p.setString(1, "P004");

        int filas = p.executeUpdate();
        System.out.println("Filas eliminadas: " + filas);
    }
}
```

```bash
./gradlew run --args="7"
./gradlew run --args="4"
```

Si P004 existe y no está referenciado por otras filas, se elimina y se obtiene 1. Una segunda ejecución devuelve 0. Si existen reservas relacionadas, la clave foránea impide su eliminación; no se debe desactivar la restricción para resolver ese error.

<a id="ejemplo8"></a>

### 3.5. Ejemplo 8 · Reserva con transacción

Una reserva requiere dos cambios:

- Descontar la cantidad solicitada del stock del producto.
- Insertar una fila en `reserva_stock`.

```mermaid
flowchart TD
    A[Iniciar transacción] --> B[UPDATE condicionado por stock]
    B --> C{Una fila afectada}
    C -->|No| D[Rollback y reserva rechazada]
    C -->|Sí| E[INSERT de la reserva]
    E --> F{Inserción correcta}
    F -->|Sí| G[Commit]
    F -->|No| H[Rollback y excepción]
```

```java
private static void runEjemplo8() throws Exception {
    System.out.println("Ejemplo 8 - Reservar existencias");

    String codigo = "P001";
    int cantidad = 2;

    // Validación antes de acceder a la base.
    if (cantidad <= 0) {
        throw new IllegalArgumentException("Cantidad inválida");
    }

    String sqlDescontar = """
            UPDATE producto
            SET stock = stock - ?
            WHERE codigo = ? AND stock >= ?
            """;

    String sqlReserva = """
            INSERT INTO reserva_stock(producto_id, cantidad)
            SELECT id, ? FROM producto WHERE codigo = ?
            """;

    try (Connection c = Conexion.abrir()) {
        // Crear la tabla de reservas con autoCommit activo.
        SqlScripts.ejecutar(c, "/db/05-reserva.sql");

        // Ambas operaciones siguientes comparten una única conexión.
        c.setAutoCommit(false);

        try {
            // Operación 1: descontar solo si hay suficientes unidades.
            try (PreparedStatement p = c.prepareStatement(sqlDescontar)) {
                p.setInt(1, cantidad);
                p.setString(2, codigo);
                p.setInt(3, cantidad);

                if (p.executeUpdate() != 1) {
                    c.rollback();
                    System.out.println("Producto inexistente o stock insuficiente");
                    return;
                }
            }

            // Operación 2: registrar la reserva del mismo producto.
            try (PreparedStatement p = c.prepareStatement(sqlReserva)) {
                p.setInt(1, cantidad);
                p.setString(2, codigo);

                if (p.executeUpdate() != 1) {
                    throw new SQLException("No se registró la reserva");
                }
            }

            // Confirmar únicamente cuando las dos operaciones terminan.
            c.commit();
            System.out.println("Reserva realizada: " + cantidad + " unidades");

        } catch (SQLException | RuntimeException e) {
            c.rollback();
            throw e;
        }
    }
}
```

Ejecuta:

```bash
./gradlew run --args="4"
./gradlew run --args="8"
./gradlew run --args="4"
```

Comprueba desde tu cliente PostgreSQL:

```sql
SELECT codigo, stock FROM producto WHERE codigo = 'P001';

SELECT p.codigo, r.cantidad, r.creada_en
FROM reserva_stock r
JOIN producto p ON p.id = r.producto_id
WHERE p.codigo = 'P001'
ORDER BY r.id;
```

Si P001 tenía 20 unidades, una reserva correcta deja 18 unidades y registra una nueva reserva de 2. Cada ejecución exitosa vuelve a descontar stock. Cambia `cantidad` por una cantidad superior al stock para comprobar que no hay modificaciones. Cambia temporalmente la línea `p.setInt(1, cantidad)` de la **segunda** sentencia por `p.setInt(1, -1)`: la restricción CHECK provoca un error y el rollback debe revertir también el descuento. Restablece el código después de la prueba.

### 3.6. Secuencia completa

| Ejemplo | Aprendizaje | Resultado en la base |
| --- | --- | --- |
| 1 a 3 | Conexión, scripts y consulta agrupada | Esquema preparado |
| 4 | SELECT parametrizado | Sin modificaciones |
| 5 | INSERT | Crea P004 si no existe |
| 6 | UPDATE | Modifica P004 |
| 7 | DELETE | Elimina P004 si no está referenciado |
| 8 | Transacción | Reserva unidades de P001 o revierte |

Ejecuta 5, 6 y 7 en ese orden para observar el ciclo de vida del producto. Usa el ejemplo 4 después de cada modificación.

<a id="otros"></a>

## 4. Otros lenguajes

La parametrización también se utiliza fuera de Java. Estos fragmentos son referencias comparativas; no requieren instalar otras bibliotecas en el proyecto de Java.

**Python con psycopg**, usando una conexión ya abierta:

```python
with conexion.cursor() as cursor:
    cursor.execute(
        "SELECT codigo, nombre FROM producto WHERE codigo = %s",
        ("P001",)
    )
    print(cursor.fetchall())
```

**TypeScript con pg**, usando un cliente ya conectado:

```typescript
const resultado = await cliente.query(
    "SELECT codigo, nombre FROM producto WHERE codigo = $1",
    ["P001"]
);
console.log(resultado.rows);
```

Los recursos y las transacciones se deben gestionar según la biblioteca utilizada.

<a id="practica"></a>

## 5. PC4.2.1 · Práctica de clase

Continúa el proyecto de 4.1 sin incorporar dependencias adicionales.

1. Implementa y ejecuta los ejemplos 4 a 8.
2. Amplía la consulta para filtrar productos por rango de precio mediante dos parámetros de tipo `BigDecimal`.
3. Registra un nuevo producto con un código propio, verifica el resultado con SELECT, modifica su precio y elimínalo. Documenta las filas afectadas y prueba un código inexistente.
4. Verifica tres escenarios de reserva: cantidad válida, stock insuficiente y error al registrar la reserva. Para cada uno registra el stock y el número de reservas antes y después. Valida también una cantidad no positiva.
5. Comprueba que una contraseña incorrecta o una variable de entorno ausente produce un error. Registra el diagnóstico sin exponer secretos y restablece tu configuración.

En `evidencias/PC4.2.1.md` registra archivos modificados, comandos, entradas, salidas, resultados SQL y enlace al commit. No subas `.env`.

```bash
git status
git add src evidencias
git commit -m "feat(pc4.2.1): jdbc-crud-y-transacciones"
git push
git log -1 --format=%H
```

<a id="esencial"></a>

## 6. Lo esencial

- JDBC permite ejecutar SQL usando la conexión configurada en 4.1.
- `PreparedStatement` separa instrucciones y valores.
- `ResultSet` recupera datos y `executeUpdate()` informa las filas afectadas.
- `try-with-resources` garantiza el cierre de recursos.
- Una transacción confirma o revierte conjuntamente operaciones realizadas en una misma conexión.
- En el siguiente apartado transformaremos los resultados en objetos y separaremos el SQL de la aplicación.

<a id="referencias"></a>

## 7. Referencias

[Guía de Java y Gradle](https://gist.github.com/PabloT18/5a9b6b23ee4a7434146347f50cbe0812)  
[Guía de PostgreSQL con Docker y clientes](https://gist.github.com/PabloT18/462fbf924e11fe9a8e5c560c17a12218)  
[API JDBC de Java 25](https://docs.oracle.com/en/java/javase/25/docs/api/java.sql/java/sql/package-summary.html)  
[Documentación PostgreSQL](https://www.postgresql.org/docs/current/)  
[Controlador JDBC PostgreSQL](https://jdbc.postgresql.org/documentation/)  
[Guía de Gradle 9.1](https://docs.gradle.org/9.1.0/release-notes.html)
