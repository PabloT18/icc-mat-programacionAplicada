# Programación Aplicada

## 3.1. Fundamentos de concurrencia

![UPS · Carrera de Computación](../../assets/logos/ups-computacion.png)

**Autor:** Ing. Pablo Torres, Mgtr.  
**Unidad:** 3. Programación concurrente  
**Tema:** 3.1. Fundamentos de concurrencia  

[Inicio del curso](../../README.md)

---

<a id="indice"></a>

## Índice

Propósito: comprender la ejecución concurrente, reconocer errores por estado compartido y aplicar soluciones seguras al mismo problema en Java, Python y TypeScript.

1. [Conceptos](#conceptos)
   1. [Tarea, concurrencia y paralelismo](#tarea-concurrencia-paralelismo)
   2. [Estado compartido y condición de carrera](#estado-compartido-condicion-carrera)
   3. [Atomicidad, visibilidad y orden](#atomicidad-visibilidad-orden)
   4. [Sección crítica e invariantes](#seccion-critica-invariantes)
   5. [Mapa de conceptos](#mapa-conceptos)
2. [Problema y aplicación](#problema-aplicacion)
   1. [Java: lectura guiada](#java-lectura-guiada)
   2. [Python: fragmentos clave](#python-fragmentos-clave)
   3. [TypeScript: fragmentos clave](#typescript-fragmentos-clave)
   4. [Comparación de las soluciones](#comparacion)
3. [Análisis](#analisis)
4. [Lo esencial](#lo-esencial)
5. [Referencias](#referencias)

---

<a id="conceptos"></a>

## 1. Conceptos

<a id="tarea-concurrencia-paralelismo"></a>

### 1.1. Tarea, concurrencia y paralelismo

Una **tarea** es una unidad de trabajo que puede describirse y ejecutarse, por ejemplo, validar una medición, guardar un archivo o atender una solicitud.

Hay **concurrencia** cuando varias tareas progresan durante un mismo intervalo. El sistema puede alternarlas: ejecuta una por un momento, la pausa y continúa otra. No exige que las instrucciones ocurran al mismo tiempo.

Hay **paralelismo** cuando dos o más tareas se ejecutan simultáneamente, por ejemplo, en núcleos distintos. Una aplicación puede ser concurrente y no paralela. El paralelismo es una forma posible de ejecutar trabajo concurrente.

Imagina una aplicación que recibe una medición mientras consulta un historial. Si la consulta espera una respuesta de disco, el programa puede avanzar con otra tarea. Si ambas operaciones ejecutan instrucciones en núcleos diferentes al mismo tiempo, además hay paralelismo.

**Criterio de diseño:** identifica qué espera cada tarea. La concurrencia ayuda a coordinar esperas y responder a varias actividades; el paralelismo puede reducir el tiempo de trabajo intensivo en CPU. Crear más tareas no garantiza acelerar una operación: también hay costos de planificación, comunicación y coordinación.

<a id="estado-compartido-condicion-carrera"></a>

### 1.2. Estado compartido y condición de carrera

El **estado** es la información que un programa conserva y modifica, como un contador, una colección de mediciones o el estado de una conexión. Cuando dos tareas acceden al mismo estado, el resultado puede depender de cómo se intercalen sus operaciones.

Una **condición de carrera** ocurre cuando el resultado de una operación depende del orden o momento de esos accesos. Por ejemplo, `contador = contador + 1` parece una sola instrucción, pero conceptualmente incluye:

1. Leer el valor actual.
2. Calcular el valor siguiente.
3. Guardar el resultado.

Si el contador comienza en `0` y dos tareas leen ese valor antes de escribir, ambas calculan `1`. La última escritura deja `1`, aunque se solicitaron dos incrementos. Se perdió una actualización.

| Intercalado | Resultado |
|---|---:|
| A lee 0 y escribe 1; luego B lee 1 y escribe 2 | 2 |
| A lee 0; B lee 0; A escribe 1; B escribe 1 | 1 |

El defecto no aparece necesariamente en todas las ejecuciones. Puede depender de los tiempos o la carga. Agregar `sleep()` o imprimir mensajes puede cambiar el orden observado, pero no establece una garantía de sincronización.

<a id="atomicidad-visibilidad-orden"></a>

### 1.3. Atomicidad, visibilidad y orden

Estas propiedades describen garantías diferentes entre tareas que comparten información.

- **Atomicidad:** una operación se completa como una unidad indivisible. Ninguna tarea observa una parte intermedia. Un incremento atómico evita que dos tareas sobrescriban el resultado de la otra.
- **Visibilidad:** una tarea puede observar de forma fiable un valor escrito por otra. Si una tarea solicita detener una recepción y la receptora nunca observa el cambio, podría continuar trabajando.
- **Orden:** establece qué operaciones deben ocurrir antes que otras desde el punto de vista de las tareas participantes. Por ejemplo, una tarea prepara los datos antes de señalar que están listos para que otra los lea.

Una propiedad no reemplaza a las otras. Hacer visible un campo no convierte en atómica la secuencia de leer, sumar y escribir. Tampoco basta con que el resultado “normalmente salga bien”: la solución debe basarse en la garantía documentada del mecanismo utilizado.

<a id="seccion-critica-invariantes"></a>

### 1.4. Sección crítica e invariantes

Una **sección crítica** es el fragmento que accede a un dato compartido y debe cumplir una regla de coordinación. Para un contador, la sección crítica incluye la lectura, el cálculo y la escritura, no solo la última línea.

Una **invariante** es una condición que debe cumplirse al finalizar una operación o etapa. Algunos ejemplos son: “se completaron dos operaciones válidas”, “ningún identificador se contó dos veces” y “el total nunca es menor que cero”. Las invariantes permiten comprobar la corrección sin exigir un orden fijo de mensajes.

Antes de proteger un dato con un bloqueo, considera si puedes evitar compartirlo. Cada tarea puede producir su propio resultado y una tarea coordinadora sumarlos al final. También se pueden usar objetos inmutables, colas de mensajes o una operación atómica para el dato que necesariamente se comparte.

<a id="mapa-conceptos"></a>

### 1.5. Mapa de conceptos

```mermaid
flowchart TD
    T[Varias tareas progresan] --> C[Concurrencia]
    C --> P{¿Comparten estado mutable?}
    P -->|Sí| R[Analizar accesos e invariantes]
    R -->|Hay riesgo| S[Coordinar o usar operaciones seguras]
    P -->|No| L[Combinar resultados al finalizar]
    S --> V[Verificar el resultado esperado]
    L --> V
```

El mapa resume una decisión de diseño. Primero identifica las tareas concurrentes; después determina si modifican información común. Si la comparten, define qué operaciones deben coordinarse y qué invariante se comprobará. Si cada tarea puede devolver un resultado independiente, combinarlos al final reduce la necesidad de proteger estado compartido.

[Volver al índice](#indice)

---

<a id="problema-aplicacion"></a>

## 2. Problema y aplicación: conteo concurrente de mediciones

Un servicio recibe dos cadenas de medición con formato `T001;23.5;C`. Dos tareas deben validar una cadena y registrar que la operación se procesó. La expresión regular valida el formato; el problema de concurrencia es asegurar que el total refleje las dos operaciones.

La versión defectuosa comparte un contador y deja que ambas tareas lean antes de actualizarlo. Una barrera coordina la demostración: ninguna escribe hasta que las dos hayan leído el valor inicial. Así se reproduce la actualización perdida de forma controlada.

La salida esperada es:

```text
Sin protección: 1
Con AtomicInteger: 2
```

En Python, la segunda línea indica el contador protegido con `Lock`. En TypeScript, indica el total obtenido al agregar los resultados locales. Las técnicas cambian, pero la invariante es la misma: dos operaciones válidas deben producir un total de dos.

[Volver al índice](#indice)

---

<a id="aplicacion-conceptos"></a>

## 2. Aplicación de los conceptos

El mismo problema permite observar cómo cada entorno organiza la ejecución y protege o evita el estado compartido. Relaciona las instrucciones con los conceptos de la sección 1: tareas concurrentes, estado compartido, condición de carrera, sección crítica e invariantes. La explicación guía la lectura del ejemplo completo; no lo reemplaza.

<a id="java-lectura-guiada"></a>

### 2.1. Java: lectura guiada

**Ejemplo completo y comentado:** [ConcurrenciaDemo.java](ejemplos/ConcurrenciaDemo.java).

### 4.1. Qué representan Runnable y Thread

`Runnable` es una interfaz funcional de Java que representa una tarea. Su método `run()` contiene el trabajo que se desea ejecutar; no crea por sí mismo un hilo, no lo inicia y no devuelve un valor.

`Thread` es la clase que representa una ruta de ejecución independiente. Se puede construir con un `Runnable` y comenzar con `start()`. Al llamar `start()`, la JVM programa el hilo y ejecuta la tarea en él. Si se invoca `run()` directamente, el método se ejecuta como una llamada ordinaria dentro del hilo actual.

En `main`, el programa comienza en el hilo principal de Java. La variable `tarea` contiene el trabajo que ejecutarán dos instancias diferentes de `Thread`; cada hilo ejecuta ese trabajo mientras `main` coordina el experimento. Ambos hilos pueden acceder a los campos compartidos y al contador atómico.

Sigue esta secuencia al leer el ejemplo: `main` prepara los datos y la tarea; cada `Thread` recibe la tarea; `start()` habilita la ejecución independiente; `join()` hace que `main` espere; finalmente, `main` muestra los resultados. Esa secuencia ubica qué instrucción define el trabajo, cuál lo ejecuta y cuál coordina su finalización.

### 4.2. Reconocer el formato antes de contarlo

El patrón se compila una sola vez en `TRAMA`. `Pattern` representa la expresión regular reutilizable; `TRAMA.matcher(linea).matches()` comprueba que toda la cadena cumpla el formato. El método `validarTrama()` detiene la tarea con una excepción si la entrada no es válida.

La expresión regular valida la estructura de la cadena, no las reglas del dominio. Por ejemplo, que la cadena tenga el formato esperado no demuestra que el sensor exista o que su medición esté dentro de un rango permitido.

### 4.3. Forzar la actualización perdida

`contadorCompartido` es un campo `static`, así que las dos tareas acceden a la misma variable. La instrucción `int anterior = contadorCompartido` lee y guarda el valor en una variable local. Esa copia local es importante: después de la barrera cada hilo escribirá con el valor que ya había leído.

`CyclicBarrier(2)` representa una barrera que requiere la llegada de dos participantes. Cada tarea llama `await()` después de leer el contador. La primera queda esperando; la segunda llega y libera a ambas. Como las dos lecturas ocurrieron antes de continuar, ambas conservan `0` y ejecutan `contadorCompartido = anterior + 1`. El campo termina en `1`.

La barrera no corrige el contador. Se utiliza aquí para garantizar el intercalado que permite estudiar el defecto. Si la tarea es interrumpida mientras espera, restaura el estado de interrupción y termina. Si la barrera se rompe, el ejemplo informa el fallo de coordinación.

### 4.4. Corregir el contador

`AtomicInteger` encapsula el valor que se actualiza de manera atómica. Cada tarea ejecuta `incrementAndGet()`, que combina la lectura y la actualización como una operación segura frente a otras llamadas concurrentes. Los dos incrementos producen `2`.

El contador ordinario y el atómico se muestran a la vez para contrastar el resultado. Hacer el campo ordinario `volatile` no resolvería el problema: mejora garantías de visibilidad y orden, pero no convierte `leer + sumar + escribir` en una sola operación atómica.

### 4.5. Esperar a que los hilos terminen

`primero.start()` y `segundo.start()` solicitan el inicio de cada hilo. A continuación, `join()` hace que el hilo principal espere la terminación de ambos. Por eso los `println` finales se ejecutan después de las actualizaciones y pueden mostrar los valores resultantes.

Ejecución desde la raíz del repositorio con JDK 17 o superior:

```bash
java 03/3.1-fundamentos/ejemplos/ConcurrenciaDemo.java
```

[Volver al índice](#indice)

---

<a id="python-fragmentos-clave"></a>

### 2.2. Python: fragmentos clave

**Ejemplo completo y comentado:** [concurrencia_demo.py](ejemplos/concurrencia_demo.py).

`threading.Thread` representa cada hilo y recibe la función que realizará el trabajo. `main` es el flujo inicial del programa; al iniciar los hilos, el programa puede coordinar varias actividades. `threading.Barrier(2)` permite que ambas tareas lean el valor antes de escribir. La función `procesar_trama()` conserva esa lectura en `anterior`; al salir de `barrera.wait()`, las dos ejecutan la escritura basada en la misma copia. Así se reproduce la actualización perdida.

Para la versión segura, el bloque `with bloqueo` encierra la lectura y escritura del contador `contador_seguro`. `threading.Lock` permite que solo un hilo entre a esa sección crítica a la vez. El gestor `with` libera el bloqueo incluso si ocurre un error.

```python
anterior = contador_compartido
barrera.wait()
contador_compartido = anterior + 1

with bloqueo:
    contador_seguro += 1
```

En el primer bloque, `anterior` conserva una copia local del contador antes de la barrera; las dos llamadas pueden conservar el mismo valor y sobrescribirse. En el segundo, `with bloqueo` adquiere el bloqueo antes de leer y lo libera después de actualizar, por lo que toda la operación forma la sección crítica. La demostración enseña el intercalado entre hilos y no depende de asumir que las instrucciones Python se ejecutan en paralelo.

Ejecución:

```bash
python3 03/3.1-fundamentos/ejemplos/concurrencia_demo.py
```

[Volver al índice](#indice)

---

<a id="typescript-fragmentos-clave"></a>

### 2.3. TypeScript: fragmentos clave

**Ejemplo completo y comentado:** [concurrencia_demo.ts](ejemplos/concurrencia_demo.ts).

En el entorno habitual de Node.js, las promesas representan operaciones asíncronas coordinadas por el event loop. `async` permite usar `await` para suspender una función mientras espera otra operación; la espera cede el control y deja que el entorno atienda otras tareas. En este ejemplo eso produce un intercalado, pero no trabajo simultáneo de CPU en varios hilos. La función `procesarTrama()` guarda el contador en `anterior` y cede el control al ejecutar `await esperar()`. La barrera basada en promesas solo se libera cuando las dos tareas ya hicieron la lectura. Por ello, ambas continúan con la misma copia y escriben `1`.

La solución correcta no comparte un segundo contador mutable. Cada llamada valida una medición y devuelve `1` como resultado local; `Promise.all()` espera a que las llamadas finalicen y entrega sus resultados en una colección. `reduce()` combina esas cantidades en el hilo coordinador:

```typescript
const resultados = await Promise.all(
  tramas.map((trama) => procesarTrama(trama, esperar))
);
const totalAgregado = resultados.reduce((total, cantidad) => total + cantidad, 0);
```

En `tramas.map(...)`, se crea una promesa por medición; `await Promise.all(...)` espera el conjunto; `reduce(...)` combina valores independientes sin que las tareas modifiquen un contador común. Las promesas pueden intercalarse, pero este ejemplo no ejecuta JavaScript simultáneamente en varios hilos. El paralelismo de CPU requiere otro mecanismo, como `Worker Threads`. Si los workers comparten memoria, se necesita una estrategia adicional de sincronización.

Ejecución con Node.js y `tsx`:

```bash
npx tsx 03/3.1-fundamentos/ejemplos/concurrencia_demo.ts
```

[Volver al índice](#indice)

---

<a id="comparacion"></a>

### 2.4. Comparación de las soluciones

| Aspecto | Java | Python | TypeScript en Node.js |
|---|---|---|---|
| Unidad de ejecución del ejemplo | Hilo con `Thread` | Hilo con `threading.Thread` | Tarea asíncrona con promesa |
| Coordinación del intercalado | `CyclicBarrier` | `threading.Barrier` | Barrera basada en promesas |
| Corrección del total | `AtomicInteger` | `threading.Lock` | Resultados locales y agregación posterior |
| Qué muestra | Hilos con memoria compartida | Carrera controlada entre hilos | Intercalado asíncrono en el event loop |

No traslades nombres de API como si sus garantías fueran idénticas. Identifica si son hilos o tareas asíncronas, si existe memoria compartida y qué garantía hace falta: atomicidad, visibilidad, orden o aislamiento del estado.

[Volver al índice](#indice)

---

<a id="analisis"></a>

## 3. Análisis

1. ¿Qué valor lee cada tarea antes de llegar a la barrera?
2. ¿Por qué el contador sin protección termina en `1` aunque las dos tareas hayan procesado una entrada válida?
3. ¿Qué parte de la actualización protege `AtomicInteger` en Java y qué región protege `Lock` en Python?
4. ¿Por qué puede existir una carrera lógica en TypeScript aunque el ejemplo no use varios hilos?
5. ¿Qué invariante permite verificar el total sin depender del orden de impresión?
6. ¿Cómo cambiaría la solución si cada tarea devolviera una cantidad y el programa principal sumara las respuestas?

[Volver al índice](#indice)

---

<a id="lo-esencial"></a>

## 4. Lo esencial

- Concurrencia significa progreso de varias tareas en un mismo intervalo; paralelismo significa ejecución simultánea.
- Una condición de carrera puede hacer que el resultado dependa del intercalado.
- Atomicidad, visibilidad y orden son garantías distintas.
- Coordinar una sección crítica o reducir el estado compartido evita actualizaciones perdidas.
- Las invariantes permiten comprobar la solución sin imponer un orden accidental.

[Volver al índice](#indice)

---

<a id="referencias"></a>

## 5. Referencias

- Oracle. [Concurrency Utilities, Java SE 25](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/util/concurrent/package-summary.html).
- Python. [Thread-based parallelism](https://docs.python.org/3/library/threading.html).
- Node.js. [Worker threads](https://nodejs.org/api/worker_threads.html).
- TC39. [ECMAScript Language Specification](https://tc39.es/ecma262/).
