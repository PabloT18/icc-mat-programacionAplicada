# Programación Aplicada

## 4.2.2. JavaBeans, mapeo y transferencia de datos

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

**Continuidad.** Continúa el proyecto de [4.2.1](../01-jdbc-configuracion/material.md). Ya disponemos de la conexión JDBC de 4.1 y de operaciones SELECT, INSERT, UPDATE, DELETE y reservas transaccionales implementadas directamente en `App.java`. No se reemplazan esos ejemplos: ahora se transforman las filas en objetos y se reorganizan las operaciones en clases con responsabilidades específicas.

**Objetivo.** Representar, validar, transformar y transferir datos procedentes de PostgreSQL mediante objetos Java; separar acceso a datos, reglas de negocio y presentación, sin nuevas dependencias.

<a id="conceptos"></a>

## 1. Conceptos

### 1.1. JavaBeans

Un JavaBean sigue convenciones que permiten descubrir y utilizar sus propiedades. En esta guía se utiliza una clase con campos privados, un constructor público sin parámetros y métodos de acceso.

| Método | Propiedad o responsabilidad |
| --- | --- |
| `getNombre()` | Leer la propiedad nombre. |
| `setNombre(String nombre)` | Modificar la propiedad nombre. |
| `isActivo()` | Leer una propiedad booleana. |
| Constructor sin argumentos | Permitir construir el objeto antes de completar sus propiedades. |

Estas convenciones son útiles para bibliotecas y herramientas que acceden a objetos mediante sus propiedades. Un JavaBean no se guarda automáticamente en una base de datos.

### 1.2. Encapsulamiento y validación

Los campos privados protegen el estado de los objetos. Los setters pueden validar los datos antes de asignarlos; por ejemplo, rechazar un nombre vacío, un precio negativo o un stock negativo.

El constructor vacío permite que el objeto esté temporalmente incompleto. Por ello deben asignarse todas las propiedades necesarias antes de utilizarlo. Las reglas que dependen de varios datos o de la base de datos corresponden a la capa de servicio y a las restricciones SQL. Un objeto mutable no debe compartirse entre hilos sin la coordinación correspondiente.

### 1.3. Mapeo de resultados JDBC

El mapeo transforma una fila de SQL en una instancia de una clase Java. Los tipos deben corresponder al esquema, no solamente al texto mostrado por la consola.

| Columna SQL | Tipo Java | Lectura JDBC |
| --- | --- | --- |
| id BIGINT | long | `getLong("id")` |
| codigo VARCHAR | String | `getString("codigo")` |
| nombre VARCHAR | String | `getString("nombre")` |
| precio NUMERIC | BigDecimal | `getBigDecimal("precio")` |
| stock INTEGER | int | `getInt("stock")` |
| categoria VARCHAR | String | `getString("categoria")` |

```mermaid
flowchart LR
    A[(PostgreSQL)] --> B[ResultSet]
    B --> C[Mapear fila]
    C --> D[ProductoBean]
    D --> E[Lista de productos]
```

Una vez copiados los datos, los objetos existen independientemente del cursor y de la conexión. Por ello podemos cerrar los recursos JDBC y continuar trabajando con la lista en memoria.

### 1.4. Modelo, JavaBean, entidad, DTO y record

Los conceptos no son excluyentes; describen roles o representaciones diferentes.

| Concepto | Propósito | Ejemplo |
| --- | --- | --- |
| Modelo | Representar información y conceptos del sistema. | Producto |
| JavaBean | Exponer propiedades con convenciones de acceso. | ProductoBean |
| Entidad | Representar un objeto con identidad propia. | Producto identificado por id |
| DTO | Transferir un conjunto de datos entre componentes. | ProductoDTO |
| Record | Definir una representación compacta con componentes finales. | ProductoDTO como record |
| Mapper | Transformar una representación en otra. | ProductoMapper |

El JavaBean de esta guía representa el resultado de una consulta de inventario. Posee id y atributos de producto, incluyendo el nombre de su categoría obtenido con JOIN. No es una entidad administrada por un framework de persistencia.

Un DTO puede estar implementado mediante un JavaBean, un record u otra clase. Un record se construye con sus componentes y ofrece accesores como `codigo()` y `precio()`, sin setters. Sus componentes son finales; si contienen referencias mutables, el record no las vuelve profundamente inmutables. En nuestro DTO, los tres componentes son de tipos inmutables.

### 1.5. Patrón DAO

DAO significa Data Access Object. Un DAO concentra el acceso a una fuente de datos: sentencias SQL, asignación de parámetros, ejecución y mapeo. Así la aplicación deja de conocer las consultas específicas.

En la implementación de esta guía, el DAO recibe una conexión desde el exterior. Cierra sus sentencias y resultados, pero no cierra ni confirma la conexión que recibió. De este modo, varios DAO pueden colaborar en una única transacción.

### 1.6. Capa de servicios y transacciones

La capa de servicio representa las operaciones que necesita la aplicación. Valida datos, coordina DAO y administra los límites de las conexiones y transacciones. Si necesita realizar dos modificaciones de manera atómica, entrega la misma conexión a ambos DAO y confirma o revierte al finalizar.

```mermaid
flowchart TD
    A[App] --> B[ProductoServicio]
    B --> C[ProductoDao]
    B --> D[CategoriaDao]
    B --> E[ReservaDao]
    B --> F[Conexion.abrir]
    F --> G[(PostgreSQL)]
    C -->|Usa la conexión recibida| G
    D -->|Usa la conexión recibida| G
    E -->|Usa la conexión recibida| G
    C --> H[ProductoBean]
    H --> I[ProductoMapper]
    I --> J[ProductoDTO]
    J --> A
```

El patrón DAO no sustituye JDBC. Internamente sigue usando las mismas operaciones estudiadas en 4.2.1.

### 1.7. Introspección de propiedades · Opcional

`java.beans.Introspector` descubre propiedades de una clase a partir de sus convenciones. Por ejemplo, permite localizar el método `getPrecio()` sin escribir directamente su nombre. Esto se utiliza en algunas herramientas de interfaz gráfica, serialización y manejo de objetos.

No debemos confundir introspección con persistencia o mapeo automático: el mapeo de esta guía se realiza explícitamente.

<a id="configuracion"></a>

## 2. Continuar el proyecto

No modifiques Gradle, YAML, las credenciales, el controlador, `Configuracion`, `Conexion` ni `SqlScripts`. Continúa con `DriverManager` y `try-with-resources`.

Ejecuta los ejemplos 2 y 4 de las guías anteriores. Para la demostración de reservas posterior, ejecuta también el ejemplo 8 si todavía no existe `reserva_stock`, o ejecuta su script de creación desde el cliente SQL. El ejemplo 14 de esta guía también crea esa tabla si falta.

En esta etapa todos los archivos Java permanecen bajo el paquete `edu.ups.pap.u04`, igual que en 4.1. Se crean a medida que se avanza por los ejemplos. No se necesita mover los archivos existentes a otros paquetes.

<a id="ejemplos"></a>

## 3. Ejemplos incrementales en Java

En `App.java` conserva los imports existentes y añade:

```java
import java.util.ArrayList;
import java.util.List;
```

Amplía `main` incorporando los casos siguientes antes de `default` y modifica el mensaje de ese caso. No copies estos casos hasta que hayas agregado sus respectivos métodos si deseas compilar después de cada paso.

```java
case "9" -> runEjemplo9();
case "10" -> runEjemplo10();
case "11" -> runEjemplo11();
case "12" -> runEjemplo12();
case "13" -> runEjemplo13();
case "14" -> runEjemplo14();
default -> throw new IllegalArgumentException("Elige un ejemplo del 1 al 14");
```

<a id="ejemplo9"></a>

### 3.1. Ejemplo 9 · Representar un producto con un JavaBean

#### `src/main/java/edu/ups/pap/u04/ProductoBean.java`

```java
package edu.ups.pap.u04;

import java.math.BigDecimal;

public class ProductoBean {
    private long id;
    private String codigo;
    private String nombre;
    private BigDecimal precio;
    private int stock;
    private String categoria;

    public ProductoBean() {}

    public long getId() {
        return id;
    }

    public void setId(long id) {
        if (id <= 0) {
            throw new IllegalArgumentException("ID inválido");
        }
        this.id = id;
    }

    public String getCodigo() {
        return codigo;
    }

    public void setCodigo(String codigo) {
        if (codigo == null || codigo.isBlank()) {
            throw new IllegalArgumentException("Código requerido");
        }
        this.codigo = codigo;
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

    public int getStock() {
        return stock;
    }

    public void setStock(int stock) {
        if (stock < 0) {
            throw new IllegalArgumentException("Stock inválido");
        }
        this.stock = stock;
    }

    public String getCategoria() {
        return categoria;
    }

    public void setCategoria(String categoria) {
        if (categoria == null || categoria.isBlank()) {
            throw new IllegalArgumentException("Categoría requerida");
        }
        this.categoria = categoria;
    }

    @Override
    public String toString() {
        return codigo + " | " + nombre + " | " +
                precio + " | " + stock + " | " + categoria;
    }
}
```

Un objeto que representa una fila existente necesita un id positivo. Para crear un producto nuevo en la base no asignaremos manualmente el id: PostgreSQL lo genera.

En `App.java` agrega:

```java
private static void runEjemplo9() {
    System.out.println("Ejemplo 9 - JavaBeans");

    // Objeto en memoria: todavía no se consulta ni modifica la base.
    ProductoBean producto = new ProductoBean();
    producto.setId(1);
    producto.setCodigo("P001");
    producto.setNombre("Cuaderno");
    producto.setPrecio(new BigDecimal("3.50"));
    producto.setStock(20);
    producto.setCategoria("Papelería");

    System.out.println(producto);

    // El setter rechaza el cambio y conserva el valor anterior.
    try {
        producto.setStock(-5);
    } catch (IllegalArgumentException e) {
        System.out.println("Error: " + e.getMessage());
    }

    System.out.println("Stock conservado: " + producto.getStock());
}
```

```bash
./gradlew run --args="9"
```

```text
Ejemplo 9 - JavaBeans
P001 | Cuaderno | 3.50 | 20 | Papelería
Error: Stock inválido
Stock conservado: 20
```

<a id="ejemplo10"></a>

### 3.2. Ejemplo 10 · Mapear ResultSet a una lista de objetos

Reutiliza la consulta JOIN de 4.2.1, pero ahora construye un objeto por cada fila. Todavía se realiza en `App.java` para observar el cambio respecto al ejemplo 4.

```java
private static void runEjemplo10() throws SQLException {
    System.out.println("Ejemplo 10 - Mapeo JDBC a objetos");

    String sql = """
            SELECT p.id, p.codigo, p.nombre, p.precio, p.stock,
                   cat.nombre AS categoria
            FROM producto p
            JOIN categoria cat ON cat.id = p.categoria_id
            WHERE cat.nombre = ?
            ORDER BY p.codigo
            """;

    List<ProductoBean> productos = new ArrayList<>();

    try (Connection c = Conexion.abrir();
         PreparedStatement p = c.prepareStatement(sql)) {

        p.setString(1, "Papelería");

        try (ResultSet r = p.executeQuery()) {
            while (r.next()) {
                // Una instancia independiente por cada fila.
                ProductoBean producto = new ProductoBean();
                producto.setId(r.getLong("id"));
                producto.setCodigo(r.getString("codigo"));
                producto.setNombre(r.getString("nombre"));
                producto.setPrecio(r.getBigDecimal("precio"));
                producto.setStock(r.getInt("stock"));
                producto.setCategoria(r.getString("categoria"));

                productos.add(producto);
            }
        }
    }

    // Los recursos JDBC están cerrados, pero la lista sigue disponible.
    productos.forEach(System.out::println);
    System.out.println("Total de objetos: " + productos.size());
}
```

```bash
./gradlew run --args="10"
```

Con los datos iniciales se obtienen Cuaderno y Lápiz. Sus precios y stock reflejan las modificaciones anteriores. Es importante crear el bean dentro del bucle para no reutilizar la misma instancia en todas las posiciones de la lista.

<a id="ejemplo11"></a>

### 3.3. Ejemplo 11 · Crear un DTO y un mapper

Para un catálogo solo necesitamos código, nombre y precio. No es necesario transferir el identificador interno, el stock ni la categoría.

#### `src/main/java/edu/ups/pap/u04/ProductoDTO.java`

```java
package edu.ups.pap.u04;

import java.math.BigDecimal;

public record ProductoDTO(
        String codigo,
        String nombre,
        BigDecimal precio
) {}
```

#### `src/main/java/edu/ups/pap/u04/ProductoMapper.java`

```java
package edu.ups.pap.u04;

import java.sql.ResultSet;
import java.sql.SQLException;

public final class ProductoMapper {
    private ProductoMapper() {}

    // Transforma la fila actual; no avanza ni cierra el ResultSet.
    public static ProductoBean desdeFila(ResultSet r) throws SQLException {
        ProductoBean producto = new ProductoBean();
        producto.setId(r.getLong("id"));
        producto.setCodigo(r.getString("codigo"));
        producto.setNombre(r.getString("nombre"));
        producto.setPrecio(r.getBigDecimal("precio"));
        producto.setStock(r.getInt("stock"));
        producto.setCategoria(r.getString("categoria"));
        return producto;
    }

    // Selecciona solo la información que necesita el consumidor.
    public static ProductoDTO aDTO(ProductoBean producto) {
        return new ProductoDTO(
                producto.getCodigo(),
                producto.getNombre(),
                producto.getPrecio()
        );
    }
}
```

`desdeFila()` centraliza el mapeo mostrado en el ejemplo 10. Se empleará en el DAO. `aDTO()` transforma el modelo en un objeto de transferencia.

En `App.java`:

```java
private static void runEjemplo11() {
    System.out.println("Ejemplo 11 - DTO y mapper");

    ProductoBean producto = new ProductoBean();
    producto.setId(1);
    producto.setCodigo("P001");
    producto.setNombre("Cuaderno");
    producto.setPrecio(new BigDecimal("3.50"));
    producto.setStock(20);
    producto.setCategoria("Papelería");

    ProductoDTO dto = ProductoMapper.aDTO(producto);

    System.out.println(dto);
    System.out.println("Código del DTO: " + dto.codigo());
}
```

```bash
./gradlew run --args="11"
```

```text
Ejemplo 11 - DTO y mapper
ProductoDTO[codigo=P001, nombre=Cuaderno, precio=3.50]
Código del DTO: P001
```

Compara los accesores `getCodigo()` y `codigo()`. Una API REST también podría enviar un DTO como JSON utilizando su biblioteca de serialización; aquí no se necesita configurar una API ni un serializador.

<a id="ejemplo12"></a>

### 3.4. Ejemplo 12 · Crear el DAO de productos

Extrae del ejemplo 10 la consulta y delega el mapeo a `ProductoMapper`. Para comenzar, crea un DAO de lectura que liste los productos de una categoría.

#### `src/main/java/edu/ups/pap/u04/ProductoDao.java`

```java
package edu.ups.pap.u04;

import java.sql.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ProductoDao {

    public List<ProductoBean> listarPorCategoria(Connection c, String categoria)
            throws SQLException {

        String sql = """
                SELECT p.id, p.codigo, p.nombre, p.precio, p.stock,
                       cat.nombre AS categoria
                FROM producto p
                JOIN categoria cat ON cat.id = p.categoria_id
                WHERE cat.nombre = ?
                ORDER BY p.codigo
                """;

        List<ProductoBean> productos = new ArrayList<>();

        try (PreparedStatement p = c.prepareStatement(sql)) {
            p.setString(1, categoria);

            try (ResultSet r = p.executeQuery()) {
                while (r.next()) {
                    productos.add(ProductoMapper.desdeFila(r));
                }
            }
        }
        return productos;
    }

    public Optional<ProductoBean> buscar(Connection c, String codigo)
            throws SQLException {
        String sql = """
                SELECT p.id, p.codigo, p.nombre, p.precio, p.stock,
                       cat.nombre AS categoria
                FROM producto p
                JOIN categoria cat ON cat.id = p.categoria_id
                WHERE p.codigo = ?
                """;

        try (PreparedStatement p = c.prepareStatement(sql)) {
            p.setString(1, codigo);
            try (ResultSet r = p.executeQuery()) {
                return r.next()
                        ? Optional.of(ProductoMapper.desdeFila(r))
                        : Optional.empty();
            }
        }
    }
}
```

La consulta por código devuelve `Optional<ProductoBean>`: si existe una fila, contiene el objeto; si no existe, está vacío. El código es único en el esquema original, por lo que la consulta retorna como máximo una fila.

En `App.java`:

```java
private static void runEjemplo12() throws SQLException {
    System.out.println("Ejemplo 12 - DAO de productos");

    ProductoDao dao = new ProductoDao();
    List<ProductoBean> productos;

    try (Connection c = Conexion.abrir()) {
        productos = dao.listarPorCategoria(c, "Papelería");
        System.out.println("Búsqueda de P001: " + dao.buscar(c, "P001"));
        System.out.println("Búsqueda inexistente: " + dao.buscar(c, "NO-EXISTE"));
    }

    productos.forEach(System.out::println);
}
```

```bash
./gradlew run --args="12"
```

El DAO encapsula JDBC; `App` todavía abre y cierra la conexión. Observa que el DAO no llama a `Conexion.abrir()` ni a `c.close()`.

<a id="ejemplo13"></a>

### 3.5. Ejemplo 13 · Crear la capa de servicio

La aplicación necesita consumir un catálogo, pero no debe administrar los detalles de conexión, SQL ni mapeo del resultado. Introduce un servicio que coordine el DAO y el mapper.

#### `src/main/java/edu/ups/pap/u04/ProductoServicio.java`

```java
package edu.ups.pap.u04;

import java.sql.Connection;
import java.sql.SQLException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ProductoServicio {

    private final ProductoDao productos = new ProductoDao();

    public List<ProductoDTO> listarCatalogo(String categoria)
            throws SQLException {

        List<ProductoBean> filas;
        try (Connection c = Conexion.abrir()) {
            filas = productos.listarPorCategoria(c, categoria);
        }

        // Los objetos ya son independientes de los recursos JDBC.
        List<ProductoDTO> catalogo = new ArrayList<>();
        for (ProductoBean producto : filas) {
            catalogo.add(ProductoMapper.aDTO(producto));
        }
        return catalogo;
    }

    public Optional<ProductoBean> buscar(String codigo) throws SQLException {
        try (Connection c = Conexion.abrir()) {
            return productos.buscar(c, codigo);
        }
    }
}
```

En `App.java`:

```java
private static void runEjemplo13() throws SQLException {
    System.out.println("Ejemplo 13 - Capa de servicio");

    ProductoServicio servicio = new ProductoServicio();

    List<ProductoDTO> catalogo = servicio.listarCatalogo("Papelería");
    catalogo.forEach(System.out::println);
}
```

```bash
./gradlew run --args="13"
```

El servicio devuelve exclusivamente la información necesaria para el catálogo. La aplicación ya no tiene que gestionar recursos JDBC para esta operación.

<a id="ejemplo14"></a>

### 3.6. Ejemplo 14 · Refactorizar el CRUD y las transacciones

Ahora aplica la misma separación a las modificaciones y reservas implementadas en 4.2.1. No elimines los ejemplos 5, 6, 7 y 8, de forma que puedas comparar sus implementaciones originales con la refactorización.

#### Paso 1 · Completar `ProductoDao.java`

Agrega los siguientes métodos dentro de la clase existente, antes de su llave final. Conserva los métodos de lectura.

```java
public boolean insertar(Connection c, String codigo, String nombre,
                        BigDecimal precio, int stock, long categoriaId)
        throws SQLException {
    String sql = """
            INSERT INTO producto(codigo, nombre, precio, stock, categoria_id)
            VALUES (?, ?, ?, ?, ?)
            ON CONFLICT (codigo) DO NOTHING
            """;

    try (PreparedStatement p = c.prepareStatement(sql)) {
        p.setString(1, codigo);
        p.setString(2, nombre);
        p.setBigDecimal(3, precio);
        p.setInt(4, stock);
        p.setLong(5, categoriaId);
        return p.executeUpdate() == 1;
    }
}

public boolean actualizar(Connection c, String codigo, BigDecimal precio, int stock)
        throws SQLException {
    String sql = "UPDATE producto SET precio = ?, stock = ? WHERE codigo = ?";
    try (PreparedStatement p = c.prepareStatement(sql)) {
        p.setBigDecimal(1, precio);
        p.setInt(2, stock);
        p.setString(3, codigo);
        return p.executeUpdate() == 1;
    }
}

public boolean eliminar(Connection c, String codigo) throws SQLException {
    String sql = "DELETE FROM producto WHERE codigo = ?";
    try (PreparedStatement p = c.prepareStatement(sql)) {
        p.setString(1, codigo);
        return p.executeUpdate() == 1;
    }
}

public boolean descontarStock(Connection c, String codigo, int cantidad)
        throws SQLException {
    String sql = """
            UPDATE producto
            SET stock = stock - ?
            WHERE codigo = ? AND stock >= ?
            """;
    try (PreparedStatement p = c.prepareStatement(sql)) {
        p.setInt(1, cantidad);
        p.setString(2, codigo);
        p.setInt(3, cantidad);
        return p.executeUpdate() == 1;
    }
}
```

#### Paso 2 · Crear `CategoriaDao.java`

Este DAO localiza la clave foránea de una categoría. A diferencia del INSERT ... SELECT del ejemplo 5, la operación de búsqueda ahora se encuentra en un DAO especializado.

```java
package edu.ups.pap.u04;

import java.sql.*;
import java.util.OptionalLong;

public class CategoriaDao {

    public OptionalLong buscarId(Connection c, String nombre)
            throws SQLException {

        String sql = "SELECT id FROM categoria WHERE nombre = ?";

        try (PreparedStatement p = c.prepareStatement(sql)) {
            p.setString(1, nombre);
            try (ResultSet r = p.executeQuery()) {
                return r.next() ? OptionalLong.of(r.getLong("id"))
                        : OptionalLong.empty();
            }
        }
    }
}
```

#### Paso 3 · Crear `ReservaDao.java`

```java
package edu.ups.pap.u04;

import java.sql.*;

public class ReservaDao {

    public void insertar(Connection c, String codigo, int cantidad)
            throws SQLException {
        String sql = """
                INSERT INTO reserva_stock(producto_id, cantidad)
                SELECT id, ? FROM producto WHERE codigo = ?
                """;

        try (PreparedStatement p = c.prepareStatement(sql)) {
            p.setInt(1, cantidad);
            p.setString(2, codigo);
            if (p.executeUpdate() != 1) {
                throw new SQLException("No se registró la reserva");
            }
        }
    }
}
```

#### Paso 4 · Completar `ProductoServicio.java`

Agrega los siguientes atributos debajo de `productos`:

```java
private final CategoriaDao categorias = new CategoriaDao();
private final ReservaDao reservas = new ReservaDao();
```

Agrega los métodos siguientes dentro de la clase:

```java
public boolean crear(String codigo, String nombre, BigDecimal precio,
                     int stock, String categoria) throws SQLException {

    // Reglas de los datos antes de acceder a la base.
    if (codigo == null || codigo.isBlank() || nombre == null || nombre.isBlank()
            || categoria == null || categoria.isBlank()) {
        throw new IllegalArgumentException("Código, nombre y categoría requeridos");
    }
    validarPrecioStock(precio, stock);

    try (Connection c = Conexion.abrir()) {
        c.setAutoCommit(false);

        try {
            long categoriaId = categorias.buscarId(c, categoria)
                    .orElseThrow(() -> new IllegalArgumentException("Categoría inexistente"));

            boolean creado = productos.insertar(
                    c, codigo, nombre, precio, stock, categoriaId);
            c.commit();
            return creado;
        } catch (SQLException | RuntimeException e) {
            c.rollback();
            throw e;
        }
    }
}

public boolean actualizar(String codigo, BigDecimal precio, int stock)
        throws SQLException {
    validarPrecioStock(precio, stock);
    try (Connection c = Conexion.abrir()) {
        return productos.actualizar(c, codigo, precio, stock);
    }
}

public boolean eliminar(String codigo) throws SQLException {
    try (Connection c = Conexion.abrir()) {
        return productos.eliminar(c, codigo);
    }
}

public boolean reservar(String codigo, int cantidad) throws SQLException {
    if (cantidad <= 0) {
        throw new IllegalArgumentException("Cantidad inválida");
    }

    // El servicio controla los límites de la transacción.
    try (Connection c = Conexion.abrir()) {
        c.setAutoCommit(false);

        try {
            // Los dos DAO reciben exactamente la misma conexión.
            if (!productos.descontarStock(c, codigo, cantidad)) {
                c.rollback();
                return false;
            }

            reservas.insertar(c, codigo, cantidad);
            c.commit();
            return true;

        } catch (SQLException | RuntimeException e) {
            c.rollback();
            throw e;
        }
    }
}

private static void validarPrecioStock(BigDecimal precio, int stock) {
    if (precio == null || precio.signum() < 0 || stock < 0) {
        throw new IllegalArgumentException("Precio o stock inválido");
    }
}
```

En las operaciones simples de actualización y eliminación, la conexión utiliza confirmación automática. En las operaciones compuestas, el servicio controla la transacción. No debe abrirse una conexión distinta dentro de cada DAO para una misma reserva.

El parámetro `stock` de la actualización representa una corrección administrativa del inventario; una reserva no usa esa operación para descontar stock. Para reservas se utiliza la actualización condicionada de `descontarStock()`.

#### Paso 5 · Demostrar el servicio desde `App.java`

```java
private static void runEjemplo14() throws Exception {
    System.out.println("Ejemplo 14 - CRUD y reservas con DAO y servicio");

    // Preparar el esquema de reservas si falta.
    try (Connection c = Conexion.abrir()) {
        SqlScripts.ejecutar(c, "/db/05-reserva.sql");
    }

    ProductoServicio servicio = new ProductoServicio();

    // Usar un código único para no modificar los productos iniciales.
    String codigo = "E" + java.util.UUID.randomUUID()
            .toString().replace("-", "").substring(0, 12);

    boolean creado = servicio.crear(codigo, "Regla",
            new BigDecimal("1.50"), 10, "Papelería");

    if (!creado) {
        throw new IllegalStateException("Código de prueba duplicado");
    }

    try {
        System.out.println("Creado: " + servicio.buscar(codigo).orElseThrow());

        System.out.println("Actualizado: " +
                servicio.actualizar(codigo, new BigDecimal("1.75"), 12));

        System.out.println("Nuevo estado: " + servicio.buscar(codigo).orElseThrow());

    } finally {
        // Este producto temporal no tiene reservas relacionadas.
        System.out.println("Eliminado: " + servicio.eliminar(codigo));
    }

    // Probar la reserva de un producto original, no del temporal eliminado.
    System.out.println("Reserva P001: " + servicio.reservar("P001", 2));
    System.out.println("Stock actual: " +
            servicio.buscar("P001").map(ProductoBean::getStock).orElse(-1));
}
```

```bash
./gradlew run --args="14"
```

La salida debe mostrar el producto temporal creado y luego actualizado, su eliminación y el resultado de la reserva. Si P001 existe y dispone de al menos dos unidades, la reserva se confirma y su stock disminuye en dos. Si no tiene unidades suficientes, se devuelve `false`. La reserva válida queda registrada; repetir el ejemplo vuelve a descontar stock.

Comprueba ambas tablas con las consultas de verificación del ejemplo 8. Así se observa que separar las responsabilidades no cambia las reglas del CRUD ni de la transacción.

### 3.7. Ampliación opcional · Introspección

Agrega temporalmente las siguientes líneas al final de `runEjemplo9()`, donde existe la variable `producto`, y añade `throws Exception` a la firma del método:

```java
var propiedades = java.beans.Introspector
        .getBeanInfo(ProductoBean.class, Object.class)
        .getPropertyDescriptors();

for (var propiedad : propiedades) {
    if (propiedad.getReadMethod() != null) {
        System.out.println(propiedad.getName() + "="
                + propiedad.getReadMethod().invoke(producto));
    }
}
```

El límite `Object.class` excluye la propiedad derivada de `getClass()`. `getReadMethod()` obtiene el getter e `invoke()` lo ejecuta sobre el objeto. No se requieren dependencias, pues JavaBeans forma parte del JDK.

### 3.8. Estructura al finalizar

```text
src/main/
├── java/edu/ups/pap/u04/
│   ├── App.java
│   ├── Configuracion.java
│   ├── Conexion.java
│   ├── SqlScripts.java
│   ├── ProductoBean.java
│   ├── ProductoDTO.java
│   ├── ProductoMapper.java
│   ├── ProductoDao.java
│   ├── CategoriaDao.java
│   ├── ReservaDao.java
│   └── ProductoServicio.java
└── resources/
    ├── application.yml
    └── db/
        ├── 01-categoria.sql
        ├── 02-producto.sql
        ├── 03-categorias.sql
        ├── 04-productos.sql
        └── 05-reserva.sql
```

| Clase | Responsabilidad final |
| --- | --- |
| App | Ejecutar los ejemplos y mostrar resultados. |
| Configuracion y Conexion | Cargar propiedades y abrir conexiones JDBC. |
| ProductoBean | Representar los datos de una consulta. |
| ProductoDTO | Transferir los campos del catálogo. |
| ProductoMapper | Realizar mapeos de datos. |
| ProductoDao, CategoriaDao y ReservaDao | Ejecutar SQL y manejar sus sentencias/resultados. |
| ProductoServicio | Coordinar operaciones, conexiones y reglas de negocio. |

En un proyecto más grande se pueden separar clases en paquetes `model`, `dto`, `mapper`, `dao`, `service` y `config`. No es un requisito para esta práctica; mover las clases exigiría actualizar sus paquetes e imports.

<a id="otros"></a>

## 4. Otros lenguajes

La representación y validación de propiedades también existe en otros ecosistemas, aunque JavaBeans es una convención de Java.

**Python:** una clase puede controlar la asignación mediante `property`.

```python
class Producto:
    def __init__(self, precio):
        self.precio = precio

    @property
    def precio(self):
        return self._precio

    @precio.setter
    def precio(self, valor):
        if valor < 0:
            raise ValueError("Precio inválido")
        self._precio = valor
```

**TypeScript:** los métodos get y set permiten validar asignaciones.

```typescript
class Producto {
    private valor = 0;

    get precio(): number { return this.valor; }

    set precio(nuevo: number) {
        if (nuevo < 0) throw new Error("Precio inválido");
        this.valor = nuevo;
    }
}
```

Los patrones DAO y DTO pueden aplicarse en diferentes lenguajes, independientemente de su mecanismo de propiedades.

<a id="practica"></a>

## 5. PC4.2.2 · Práctica de clase

1. Implementa y ejecuta los ejemplos 9 a 14.
2. Añade un método `listarPorRangoPrecio()` en `ProductoDao`, reutilizando el mapper. Expón el catálogo filtrado mediante el servicio y verifica los DTO devueltos.
3. Verifica las validaciones del bean mediante un precio negativo, un nombre vacío y stock negativo. Comprueba que conservan el estado anterior.
4. Comprueba una operación CRUD completa a través de `ProductoServicio`. Verifica una categoría inexistente, un código duplicado y una búsqueda sin resultados.
5. Prueba una reserva válida y otra con stock insuficiente. Simula temporalmente un error en `ReservaDao` después del descuento, comprueba el rollback con una consulta SQL y restaura el código correcto.
6. Explica cuáles son las responsabilidades de `App`, el bean, el DTO, el mapper, los DAO y el servicio. Compara el ejemplo 8 con el ejemplo 14.

**Ampliación opcional:** añade una propiedad descripción mediante una migración SQL y actualiza las consultas, el bean y el mapper. Decide si el catálogo necesita exponer esa propiedad.

En `evidencias/PC4.2.2.md` registra archivos modificados, comandos, salidas válidas e inválidas, consultas de verificación y enlace al commit. No subas credenciales.

```bash
git status
git add src evidencias
git commit -m "feat(pc4.2.2): javabeans-dto-dao-y-servicios"
git push
git log -1 --format=%H
```

<a id="esencial"></a>

## 6. Lo esencial

Un JavaBean representa propiedades; un DTO selecciona datos que se transfieren. El mapper construye objetos a partir de filas y transforma modelos en DTO. Los DAO concentran SQL, el servicio administra la conexión y las transacciones. JDBC sigue siendo el mecanismo de acceso subyacente.

El siguiente tema mostrará una alternativa: en lugar de escribir manualmente las sentencias CRUD, se utilizará una API de persistencia de objetos.

<a id="referencias"></a>

## 7. Referencias

[API JavaBeans de Java 25](https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/java/beans/package-summary.html)  
[Introspector](https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/java/beans/Introspector.html)  
[Records de Java](https://docs.oracle.com/en/java/javase/25/language/records.html)  
[Guía de repositorios y persistencia](https://github.com/PabloT18/icc-ppw-frameworks-backend/blob/main/spring-boot/05_repositorios_persistencia.md)  
[Guía de Java y Gradle](https://gist.github.com/PabloT18/5a9b6b23ee4a7434146347f50cbe0812)  
[Guía de PostgreSQL con Docker y clientes](https://gist.github.com/PabloT18/462fbf924e11fe9a8e5c560c17a12218)  
[API JDBC de Java 25](https://docs.oracle.com/en/java/javase/25/docs/api/java.sql/java/sql/package-summary.html)  
[Documentación PostgreSQL](https://www.postgresql.org/docs/current/)
