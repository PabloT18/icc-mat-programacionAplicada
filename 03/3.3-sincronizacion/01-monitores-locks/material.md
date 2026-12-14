# Programación Aplicada

## 3.3a. Sincronización con monitores y locks

![UPS · Carrera de Computación](../../../assets/logos/ups-computacion.png)

**Autor:** Ing. Pablo Torres, Mgtr.  
**Unidad:** 3. Programación concurrente  
**Proyecto de trabajo:** CampusMonitor

[Inicio del curso](../../../README.md) · [Presentación editable](presentacion.pptx)

---

<a id="indice"></a>

## Índice

1. [Conceptos](#conceptos)
   1. [Sección crítica e invariante](#seccion-critica-invariante)
   2. [Monitor y `synchronized`](#monitor-synchronized)
   3. [`ReentrantLock` y liberación](#reentrantlock-liberacion)
   4. [Deadlock y orden de adquisición](#deadlock-orden)
2. [Problema y aplicación](#problema-aplicacion)
   1. [Java: guía detallada](#java-guia)
   2. [Python: fragmento esencial](#python-fragmento)
   3. [TypeScript: coordinación en el event loop](#typescript-fragmento)
   4. [Comparación](#comparacion)
3. [PC3.3a · Práctica de clase](#pc)
4. [Lo esencial](#lo-esencial)
5. [Referencias](#referencias)

---

<a id="conceptos"></a>

## 1. Conceptos

Varias tareas pueden intentar registrar el mismo identificador o actualizar un resumen. El reto no consiste solo en proteger una escritura: cuando una regla depende de una comprobación y una modificación, ambas deben ejecutarse como una sola operación lógica.

<a id="seccion-critica-invariante"></a>

### 1.1. Sección crítica e invariante

Una **sección crítica** agrupa operaciones sobre un estado compartido que deben coordinarse. En una reserva de capacidad, comprobar que queda espacio y descontarlo forman una única sección crítica. Si se protege solo el descuento, dos tareas podrían aprobar la misma última plaza.

Una **invariante** es una regla que debe mantenerse antes y después de las operaciones. Para un registro de sensores puede ser: cada ID aparece una sola vez y el total del catálogo coincide con la cantidad de IDs únicos. La sincronización debe proteger todas las lecturas y escrituras que participan en esa regla. Si un método usa el lock y otro modifica el campo directamente, el protocolo no está completo.

Antes de agregar un lock, identifica el estado que debe preservar la regla, quién lo lee y quién lo modifica. No devuelvas una colección mutable interna que permita evitar el protocolo.

<a id="monitor-synchronized"></a>

### 1.2. Monitor y `synchronized`

En Java cada objeto puede actuar como **monitor**. Un hilo que entra en un bloque `synchronized (objeto)` adquiere el monitor de ese objeto; otro hilo que intente adquirir el mismo monitor debe esperar. Al salir del bloque, incluso por una excepción, el monitor se libera. La salida también establece visibilidad para un hilo que luego adquiera ese mismo monitor.

Un método de instancia `synchronized` utiliza como monitor `this`. Un método `static synchronized` usa el objeto `Class` de esa clase. Dos instancias distintas tienen monitores de instancia distintos. Por eso, sincronizar un método no protege automáticamente datos compartidos por varias instancias.

Un bloque explícito permite proteger solo el fragmento necesario con un lock privado:

```java
private final Object lock = new Object();

boolean registrar(String id) {
    synchronized (lock) {
        if (ids.contains(id)) return false;
        ids.add(id);
        return true;
    }
}
```

La comprobación y la inserción están dentro del mismo bloque. No uses como lock una cadena internada, `this` público u otro objeto cuyo uso no controles. Los monitores son reentrantes: el mismo hilo puede adquirir de nuevo el monitor que ya posee.

<a id="reentrantlock-liberacion"></a>

### 1.3. `ReentrantLock` y liberación garantizada

`ReentrantLock` ofrece un lock explícito con operaciones como `tryLock()`, adquisición con plazo y `lockInterruptibly()`. Permite decidir cómo responder si el recurso no está disponible o si el hilo es interrumpido mientras espera.

La regla de uso es adquirir primero y liberar en `finally`:

```java
lock.lock();
try {
    // Comprobación y modificación protegidas como una unidad
} finally {
    lock.unlock();
}
```

El `finally` garantiza la liberación al terminar normalmente o al lanzarse una excepción. Si se usa `tryLock()`, solo se debe llamar a `unlock()` cuando la adquisición haya tenido éxito. El lock no protege por existir: todos los métodos que comparten el estado deben respetar el mismo lock.

La equidad puede cambiar el orden de espera, pero no garantiza más rendimiento. Mantén breve la sección crítica y evita hacer operaciones lentas de entrada/salida mientras el lock está retenido.

<a id="deadlock-orden"></a>

### 1.4. Deadlock y orden de adquisición

Un **deadlock** ocurre cuando varias tareas esperan recursos retenidos entre sí y ninguna puede continuar. Una prevención práctica consiste en establecer un orden global para adquirir varios locks. Por ejemplo, al bloquear dos sensores, adquirir primero el lock del ID menor y luego el del ID mayor en todos los caminos del programa.

Un timeout puede ayudar a detectar una espera prolongada, pero no vuelve correcto un protocolo inconsistente. También conviene reducir la cantidad de locks y la duración de cada sección crítica.

---

<a id="problema-aplicacion"></a>

## 2. Problema y aplicación: registrar IDs sin duplicados

Dos tareas intentan registrar el mismo ID `S01`. La operación debe aceptar exactamente una inserción. La invariante es: el catálogo contiene un único `S01` y el número de inserciones exitosas es uno. Qué hilo gana depende del planificador; los valores finales no.

<a id="java-guia"></a>

### 2.1. Java: guía detallada

**Ejemplo completo:** [MonitoresDemo.java](ejemplos/MonitoresDemo.java).

El ejemplo combina un monitor para proteger el catálogo y un `AtomicInteger` para contar éxitos. Sigue el recorrido desde `main` hasta el estado final.

#### Definir el estado y su monitor

```java
private final Object lock = new Object();
private final Set<String> ids = new HashSet<>();
```

`ids` guarda los identificadores registrados. `lock` es un objeto privado y estable que se usa solo para coordinar el acceso a esa colección. Al ser `final`, la referencia del lock no cambia durante la vida de `Registro`.

#### Hacer atómica la regla de negocio

```java
boolean registrar(String id) {
    synchronized (lock) {
        if (ids.contains(id)) return false;
        ids.add(id);
        return true;
    }
}
```

`registrar` adquiere el monitor antes de consultar el conjunto. La llamada `contains` y la llamada `add` quedan dentro de la misma sección crítica; otra tarea no puede intercalarse entre comprobar e insertar. Si el ID ya estaba, retorna `false`. Si no estaba, lo agrega y retorna `true`. El `return` tampoco omite la liberación: Java libera el monitor al salir del bloque.

La consulta de cantidad también usa el mismo protocolo:

```java
int cantidad() {
    synchronized (lock) { return ids.size(); }
}
```

Así la lectura no observa una modificación concurrente sin coordinarse. La colección no se entrega al exterior.

#### Preparar el trabajo concurrente

```java
Registro registro = new Registro();
AtomicInteger exitos = new AtomicInteger();
Runnable insertar = () -> {
    if (registro.registrar("S01")) exitos.incrementAndGet();
};
```

`main` se ejecuta inicialmente en el hilo principal de Java. Crea un solo `Registro`, por lo que ambas tareas comparten el mismo conjunto y el mismo monitor. `Runnable` describe el trabajo que realizará cada hilo; no inicia un hilo por sí solo. La lambda llama a `registrar` y aumenta `exitos` únicamente cuando la inserción fue aceptada. `AtomicInteger` hace seguro ese incremento concurrente.

#### Iniciar, esperar y comprobar

```java
Thread a = new Thread(insertar);
Thread b = new Thread(insertar);
a.start();
b.start();
a.join();
b.join();
```

Cada `Thread` representa una ruta de ejecución para el mismo `Runnable`. `start()` solicita a la JVM que ejecute la tarea en ese hilo. Si se llamara `insertar.run()` directamente, el cuerpo correría como una llamada normal en el hilo actual.

Después de iniciar ambas tareas, `main` llega a `join()`. Cada llamada hace que el hilo principal espere la terminación del trabajador correspondiente. Por eso las consultas finales se hacen cuando los dos intentos ya terminaron.

```java
System.out.println("Registros: " + registro.cantidad());
System.out.println("Inserciones exitosas: " + exitos.get());
```

La salida esperada es `Registros: 1` e `Inserciones exitosas: 1`. No se afirma cuál hilo insertó primero: la invariante, y no el orden de impresión, demuestra la corrección.

Ejecución desde la raíz del repositorio, con JDK 25:

```bash
java 03/3.3-sincronizacion/01-monitores-locks/ejemplos/MonitoresDemo.java
```

También se puede ejecutar desde el proyecto Gradle de demostraciones:

```bash
cd demostraciones
./gradlew runDemo -Pdemo=3.3a
```

En Windows usa `gradlew.bat`.

<a id="python-fragmento"></a>

### 2.2. Python: fragmento esencial

Python ofrece `threading.Lock` para proteger una sección crítica entre hilos. `with` adquiere el lock al entrar y lo libera al salir, también si ocurre una excepción.

```python
from threading import Lock

class Registro:
    def __init__(self):
        self._lock = Lock()
        self._ids = set()

    def registrar(self, sensor_id):
        with self._lock:
            if sensor_id in self._ids:
                return False
            self._ids.add(sensor_id)
            return True
```

La consulta y la inserción están dentro del mismo `with`; esa región representa la sección crítica. Las tareas deben usar la misma instancia de `Registro` para coordinarse sobre el mismo catálogo. El fragmento muestra el protocolo del lock; no incluye la creación y unión de los hilos.

<a id="typescript-fragmento"></a>

### 2.3. TypeScript: coordinación en el event loop

En un programa Node.js que usa un solo event loop, este fragmento síncrono no cede el control entre la comprobación y la inserción:

```typescript
const ids = new Set<string>();

function registrar(id: string): boolean {
  if (ids.has(id)) return false;
  ids.add(id);
  return true;
}
```

En este caso, las llamadas síncronas se ejecutan hasta terminar antes de que el event loop atienda otra tarea. No se está usando un monitor ni un lock. Si la operación se convierte en asíncrona y se intercala un `await` entre `has` y `add`, el estado podría cambiar antes de insertar. Para esa operación asíncrona se debe serializar la sección crítica con una cola/mutex compatible con promesas o mover la regla de unicidad a una operación transaccional de la base de datos.

Un `Set` normal no se comparte entre `Worker Threads`. Si varios workers deben modificar memoria compartida, se diseña el estado con `SharedArrayBuffer` y `Atomics`, o se delega la modificación a un único worker coordinador.

<a id="comparacion"></a>

### 2.4. Comparación

| Entorno | Mecanismo del ejemplo | Qué protege o garantiza |
|---|---|---|
| Java | `synchronized (lock)` | Exclusión mutua y visibilidad al usar el mismo monitor |
| Python | `threading.Lock` | Exclusión mutua entre hilos que adquieren el mismo lock |
| TypeScript en Node.js | Tramo síncrono sin `await` | Evita intercalado dentro de ese tramo en el event loop; no es un lock |

No se debe asumir que una API con nombre parecido ofrece las mismas garantías. Primero identifica si hay hilos que comparten memoria, tareas asíncronas o una operación de base de datos; luego elige el mecanismo que cubra la invariante.

[Volver al índice](#indice)

---

<a id="pc"></a>

## 3. PC3.3a · Práctica de clase

<a id="ampliacion"></a>

### 3.1. Ampliación del proyecto

Resuelve la actividad en tu repositorio `icc-pap-campusmonitor-apellido`. Mantén la funcionalidad anterior y no reemplaces tu solución con los archivos de demostración.

1. Protege el registro de sensores contra inserciones concurrentes del mismo ID. La comprobación y la inserción deben compartir sección crítica.
2. Implementa una segunda versión con `ReentrantLock` y liberación en `finally`. Mantén la misma interfaz y los mismos casos de prueba.
3. Ejecuta cien intentos sobre diez IDs. La cantidad final debe ser diez y ningún método debe exponer la estructura mutable interna.

<a id="comprobacion"></a>

### 3.2. Comprobación y evidencia

Prueba los casos y registra entradas, salida real y explicación. Incluye una ejecución normal y un caso de error. La evidencia debe permitir repetir el resultado desde el commit entregado.

| Caso | Comportamiento requerido |
|---|---|
| 100 intentos sobre 10 IDs | 10 registros únicos |
| Excepción durante la operación con `ReentrantLock` | El lock queda liberado |
| Consulta durante inserciones | Estado consistente según el contrato |

En `evidencias/PC3.3a.md` agrega el cambio realizado, archivos principales, comandos de ejecución, tabla de pruebas y enlace al commit final. No añadas una rúbrica a esta PC.

<a id="commits"></a>

### 3.3. Commits de la actividad

```bash
git status
git add src evidencias
git commit -m "feat(pc3.3a): sincronizacion-con-monitores-y-locks"
git push
git log -1 --format=%H
```

Ajusta las rutas de `git add` a los archivos que realmente creaste. Incluye también configuración o SQL si cambiaste esos archivos. El último comando muestra el hash real que debes enlazar en tu evidencia.

<a id="lo-esencial"></a>

## 4. Lo esencial

- La sección crítica protege una invariante, no una línea aislada.
- `synchronized` adquiere el monitor del objeto especificado.
- Todos los accesos al estado deben respetar el mismo protocolo.
- `ReentrantLock.unlock()` debe quedar en `finally` después de adquirir el lock.
- El orden global de adquisición reduce el riesgo de deadlock.

<a id="referencias"></a>

## 5. Referencias

- Oracle. [Concurrency Utilities, Java SE 25](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/util/concurrent/package-summary.html).
- Oracle. [Object monitors, Java Language Specification](https://docs.oracle.com/javase/specs/jls/se25/html/jls-17.html#jls-17.1).
- Oracle. [ReentrantLock, Java SE 25](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/util/concurrent/locks/ReentrantLock.html).
