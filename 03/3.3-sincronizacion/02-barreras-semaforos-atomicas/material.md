# Programación Aplicada

## 3.3b. Barreras, semáforos y variables atómicas

![UPS · Carrera de Computación](../../../assets/logos/ups-computacion.png)

**Autor:** Ing. Pablo Torres, Mgtr.  
**Unidad:** 3. Programación concurrente  
**Proyecto de trabajo:** CampusMonitor

[Inicio del curso](../../../README.md) · [Presentación editable](presentacion.pptx)

---

<a id="indice"></a>

## Índice

1. [Conceptos](#conceptos)
   1. [Semáforo y capacidad](#semaforo-capacidad)
   2. [Barrera reutilizable y señal de finalización](#barrera-latch)
   3. [Variables atómicas y operaciones compuestas](#atomicas-compuestas)
   4. [Combinar mecanismos y ordenar esperas](#coordinacion-combinada)
2. [Problema y aplicación](#problema-aplicacion)
   1. [Java: guía detallada](#java-guia)
   2. [Python: demostración breve](#python-fragmento)
   3. [TypeScript: promesas y workers](#typescript-fragmento)
   4. [Comparación](#comparacion)
3. [PC3.3b · Práctica de clase](#pc)
4. [Lo esencial](#lo-esencial)
5. [Referencias](#referencias)

---

<a id="conceptos"></a>

## 1. Conceptos

CampusMonitor puede limitar cuántas conexiones se procesan al mismo tiempo, esperar que un grupo llegue a una etapa y contar tareas terminadas. Son problemas distintos; cada mecanismo debe tener una responsabilidad precisa.

<a id="semaforo-capacidad"></a>

### 1.1. Semáforo y capacidad

`Semaphore` administra permisos. `acquire()` obtiene un permiso y puede hacer que el hilo espere si no hay ninguno disponible. `release()` devuelve el permiso. Con dos permisos, como máximo dos tareas pueden estar dentro de la región limitada.

El semáforo limita capacidad, pero no representa por sí solo la identidad del recurso. Libera solo permisos que se adquirieron correctamente. Si `acquire()` lanza `InterruptedException`, no debe ejecutarse un `release()` incondicional que aumente la capacidad. Coloca el trabajo protegido dentro de `try` y devuelve el permiso en `finally`.

<a id="barrera-latch"></a>

### 1.2. Barrera reutilizable y señal de finalización

`CyclicBarrier` reúne un número fijo de participantes en un punto de una fase. Cada uno llama a `await()`; cuando llega el último, los participantes pueden continuar. La barrera puede reutilizarse en otra fase. Si uno falla o se interrumpe durante la espera, puede romperse y los demás reciben `BrokenBarrierException`.

`CountDownLatch` sirve para que un hilo espere a que un contador llegue a cero. Cada participante llama a `countDown()` cuando termina su etapa; el coordinador llama a `await()`. El latch no se reinicia. No es lo mismo que una barrera: el latch comunica finalización hacia un coordinador y no requiere que los participantes avancen juntos en una fase reutilizable.

Relaciona la cantidad de participantes con la capacidad del ejecutor. Si una barrera espera cuatro tareas dentro de un pool de dos hilos y las dos primeras ocupan los hilos esperando a las otras, el programa queda detenido: las tareas restantes no pueden empezar.

<a id="atomicas-compuestas"></a>

### 1.3. Variables atómicas y operaciones compuestas

`AtomicInteger` ofrece operaciones indivisibles sobre un entero, como `incrementAndGet()` y `compareAndSet()`. Son útiles para contadores y actualizaciones puntuales sin un lock explícito.

Una variable atómica no convierte en transacción un conjunto de campos. Si una regla requiere actualizar saldo y contador juntos, hacen falta una sección crítica, un objeto inmutable publicado como unidad o un diseño distinto. Las funciones que se entregan a métodos como `updateAndGet` pueden evaluarse más de una vez; no deben producir efectos externos como enviar mensajes.

`LongAdder` puede ayudar con estadísticas de alta contención, pero su suma no debe usarse como una instantánea atómica para decidir una regla de control durante actualizaciones concurrentes.

<a id="coordinacion-combinada"></a>

### 1.4. Combinar mecanismos y ordenar esperas

Una tarea puede esperar una fase, adquirir un permiso, hacer trabajo y actualizar una métrica. El orden importa. En la demostración, las cuatro tareas esperan en la barrera antes de adquirir uno de los dos permisos. Así ninguna retiene un permiso mientras las demás intentan llegar a la barrera.

Asegura que cada permiso se devuelva en `finally`, que las interrupciones se atiendan y que las fallas no se contabilicen como completadas. Un mecanismo coordina una condición concreta; combinar herramientas sin describir el orden puede crear bloqueos o métricas incorrectas.

---

<a id="problema-aplicacion"></a>

## 2. Problema y aplicación: procesar un lote coordinado

Cuatro tareas simulan validaciones de CampusMonitor. Deben iniciar una fase juntas, procesar como máximo dos validaciones simultáneamente y contar cuántas terminaron correctamente. La invariante del ejemplo es: al finalizar las cuatro tareas, `completas` vale cuatro y todos los permisos están disponibles otra vez.

<a id="java-guia"></a>

### 2.1. Java: guía detallada

**Ejemplo completo:** [CoordinacionDemo.java](ejemplos/CoordinacionDemo.java).

#### Crear los mecanismos con sus responsabilidades

```java
CyclicBarrier listas = new CyclicBarrier(4);
Semaphore capacidad = new Semaphore(2);
AtomicInteger completas = new AtomicInteger();
Thread[] tareas = new Thread[4];
```

`listas` espera a cuatro participantes en la fase de inicio. `capacidad` entrega dos permisos, por lo que dos tareas como máximo procesan a la vez. `completas` cuenta las tareas que terminan correctamente. El arreglo conserva los cuatro hilos para poder esperarlos al final.

#### Crear una tarea por participante

```java
for (int i = 0; i < tareas.length; i++) {
    tareas[i] = new Thread(() -> {
        try {
            listas.await();
            capacidad.acquire();
            try {
                Thread.sleep(20);
                completas.incrementAndGet();
            } finally {
                capacidad.release();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (BrokenBarrierException e) {
            System.err.println("Fase cancelada");
        }
    });
    tareas[i].start();
}
```

Cada `new Thread(...)` recibe una tarea, expresada con una lambda. `start()` inicia ese trabajo en un hilo distinto del hilo principal que ejecuta `main`.

`listas.await()` obliga a cada hilo a llegar a la misma fase. Ninguno pasa antes de que lleguen los cuatro. Después, `capacidad.acquire()` obtiene uno de los dos permisos; si ambos están ocupados, los demás hilos esperan.

El `try` interno delimita el tiempo durante el que la tarea posee un permiso. `Thread.sleep(20)` solo simula trabajo. El incremento ocurre tras ese trabajo, por eso una tarea interrumpida antes no se cuenta como completada. El `finally` devuelve el permiso aun si la simulación falla.

El `catch` de `InterruptedException` restaura la señal de interrupción, porque recibir la excepción limpia el indicador. El `catch` de `BrokenBarrierException` informa que la fase fue cancelada o quedó rota. En una aplicación real, esos casos también deben reflejarse en el resultado del lote.

#### Esperar a los participantes y revisar las invariantes

```java
for (Thread tarea : tareas) {
    tarea.join();
}
System.out.println("Completas: " + completas.get());
System.out.println("Permisos: " + capacidad.availablePermits());
```

`join()` hace que `main` espere cada hilo. Solo cuando el ciclo termina se muestran los resultados. `AtomicInteger.get()` lee el contador protegido por la operación atómica. `availablePermits()` permite verificar que los dos permisos se devolvieron.

La salida esperada es `Completas: 4` y `Permisos: 2`. El orden de finalización de los cuatro hilos puede cambiar; las invariantes finales deben mantenerse.

Ejecución desde la raíz del repositorio, con JDK 25:

```bash
java 03/3.3-sincronizacion/02-barreras-semaforos-atomicas/ejemplos/CoordinacionDemo.java
```

También se puede usar el proyecto Gradle de demostraciones:

```bash
cd demostraciones
./gradlew runDemo -Pdemo=3.3b
```

En Windows usa `gradlew.bat`.

<a id="python-fragmento"></a>

### 2.2. Python: demostración breve

`threading.Semaphore(2)` limita a dos los hilos dentro del trabajo. `threading.Barrier(4)` reúne cuatro participantes antes de empezar. Para actualizar el contador compartido se usa un `Lock`.

```python
from threading import Barrier, Lock, Semaphore, Thread

inicio = Barrier(4)
capacidad = Semaphore(2)
lock = Lock()
completas = 0

def procesar():
    global completas
    inicio.wait()
    with capacidad:
        # Simular la validación
        with lock:
            completas += 1

tareas = [Thread(target=procesar) for _ in range(4)]
for tarea in tareas:
    tarea.start()
for tarea in tareas:
    tarea.join()
print(completas)
```

El `with capacidad` devuelve el permiso al salir del bloque. El `Lock` protege la actualización del entero; el semáforo no convierte esa actualización en atómica. `join()` hace que el hilo principal espere a todos los participantes. Este ejemplo usa `Barrier` para la fase común; Python no ofrece en `threading` un `CountDownLatch` con la misma API de Java, aunque una `Event` y un contador protegido pueden modelar esa señal.

<a id="typescript-fragmento"></a>

### 2.3. TypeScript: promesas y workers

En Node.js, una operación asíncrona suele coordinarse con promesas. Este fragmento limita a dos validaciones concurrentes sin crear un semáforo de hilos: dos trabajadores consumen tareas desde un índice compartido en el event loop.

```typescript
const tareas = [validarA, validarB, validarC, validarD];
const resultados: boolean[] = new Array(tareas.length);
let siguiente = 0;

async function trabajador(): Promise<void> {
  while (true) {
    const indice = siguiente++;
    if (indice >= tareas.length) return;
    resultados[indice] = await tareas[indice]();
  }
}

await Promise.all([trabajador(), trabajador()]);
const completas = resultados.filter(Boolean).length;
```

Cada trabajador toma un índice antes de alcanzar `await`; el incremento y la lectura de `siguiente` se ejecutan sin ceder el event loop. `Promise.all()` espera que ambos terminen. La concurrencia de promesas permite coordinar esperas de entrada/salida; no implica que las validaciones se ejecuten simultáneamente en varios núcleos.

Para trabajo paralelo con `Worker Threads`, la memoria ordinaria no se comparte. Un contador basado en memoria compartida requiere `SharedArrayBuffer` y `Atomics`, por ejemplo:

```typescript
const contador = new Int32Array(new SharedArrayBuffer(4));
Atomics.add(contador, 0, 1);
```

`Atomics.add` actualiza una posición compartida de forma atómica. Este contador no reemplaza una barrera ni administra permisos: cada mecanismo resuelve una condición distinta. Node.js tampoco incluye una `CyclicBarrier` de uso general en sus APIs básicas; una coordinación por promesas debe definir explícitamente cuántos participantes deben llegar y qué ocurre si alguno falla.

<a id="comparacion"></a>

### 2.4. Comparación

| Necesidad | Java | Python | TypeScript / Node.js |
|---|---|---|---|
| Limitar entradas simultáneas | `Semaphore` | `threading.Semaphore` | Pool de promesas o semáforo asíncrono |
| Coordinar una fase de N hilos | `CyclicBarrier` | `threading.Barrier` | Coordinación explícita con promesas; para workers se requiere diseñar el protocolo |
| Señalar finalización | `CountDownLatch` | `Event` más contador protegido, o `join()` | `Promise.all()` para esperar un conjunto conocido |
| Contador compartido | `AtomicInteger` | Lock alrededor de la actualización | `Atomics` con `SharedArrayBuffer` entre workers; reducción local para promesas |

Elige el mecanismo según el contrato. Limitar capacidad, esperar a todos y actualizar un contador son responsabilidades distintas; una sola herramienta no necesariamente cubre las tres.

[Volver al índice](#indice)

---

<a id="pc"></a>

## 3. PC3.3b · Práctica de clase

<a id="ampliacion"></a>

### 3.1. Ampliación del proyecto

Resuelve la actividad en tu repositorio `icc-pap-campusmonitor-apellido`. Mantén la funcionalidad anterior y no reemplaces tu solución con los archivos de demostración.

1. Limita a dos las validaciones externas simuladas simultáneas de CampusMonitor utilizando `Semaphore`.
2. Usa `CountDownLatch` para esperar la finalización de un lote de seis tareas, incluyendo las que fallan. Lleva contadores separados de completadas y fallidas.
3. Documenta por qué una barrera requiere suficientes participantes activos y prueba la cancelación antes de adquirir un permiso.

<a id="comprobacion"></a>

### 3.2. Comprobación y evidencia

Prueba los casos y registra entradas, salida real y explicación. Incluye una ejecución normal y un caso de error. La evidencia debe permitir repetir el resultado desde el commit entregado.

| Caso | Comportamiento requerido |
|---|---|
| 6 tareas, capacidad 2 | Nunca más de 2 tareas dentro de la región |
| Falla de una tarea | El latch se libera en `finally` y la falla se contabiliza |
| Interrupción durante `acquire()` | No aumenta el total de permisos |

En `evidencias/PC3.3b.md` agrega el cambio realizado, archivos principales, comandos de ejecución, tabla de pruebas y enlace al commit final. No añadas una rúbrica a esta PC.

<a id="commits"></a>

### 3.3. Commits de la actividad

```bash
git status
git add src evidencias
git commit -m "feat(pc3.3b): barreras-semaforos-y-variables-atomicas"
git push
git log -1 --format=%H
```

Ajusta las rutas de `git add` a los archivos que realmente creaste. Incluye también configuración o SQL si cambiaste esos archivos. El último comando muestra el hash real que debes enlazar en tu evidencia.

<a id="lo-esencial"></a>

## 4. Lo esencial

- `Semaphore` limita capacidad concurrente y requiere devolver solo permisos adquiridos.
- `CyclicBarrier` coordina una fase; `CountDownLatch` comunica que terminó un conjunto de tareas.
- `AtomicInteger` protege una operación sobre un valor, no una transacción con varios campos.
- El número de participantes y el orden de las esperas determinan si el diseño puede avanzar.
- En TypeScript, promesas coordinan trabajo asíncrono; workers y memoria compartida requieren `Atomics` cuando comparten datos.

<a id="referencias"></a>

## 5. Referencias

- Oracle. [Concurrency Utilities, Java SE 25](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/util/concurrent/package-summary.html).
- Oracle. [Semaphore, Java SE 25](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/util/concurrent/Semaphore.html).
- Oracle. [CyclicBarrier y CountDownLatch, Java SE 25](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/util/concurrent/package-summary.html).
- Python. [threading — Thread-based parallelism](https://docs.python.org/3/library/threading.html).
- Node.js. [Worker threads](https://nodejs.org/api/worker_threads.html).
- MDN. [Atomics](https://developer.mozilla.org/en-US/docs/Web/JavaScript/Reference/Global_Objects/Atomics).
