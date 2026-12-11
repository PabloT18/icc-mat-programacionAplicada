# Programación Aplicada

## 3.2a. Hilos, Runnable, estados e interrupción

![UPS · Carrera de Computación](../../../assets/logos/ups-computacion.png)

**Autor:** Ing. Pablo Torres, Mgtr.  
**Unidad:** 3. Programación concurrente  
**Proyecto de trabajo:** Recepción simulada de mediciones

[Inicio del curso](../../../README.md) · [Presentación editable](presentacion.pptx)

---

<a id="indice"></a>

## Índice

1. [Propósito](#proposito)
2. [Conceptos](#conceptos)
   1. [Runnable y Thread](#runnable-thread)
   2. [Estados del hilo](#estados-hilo)
   3. [Espera con join](#espera-join)
   4. [Interrupción cooperativa](#interrupcion-cooperativa)
   5. [Coordinación explícita](#coordinacion-explicita)
3. [Problema de aplicación](#problema-aplicacion)
4. [Guía de solución en Java](#guia-java)
5. [Análisis](#analisis)
6. [Lo esencial](#lo-esencial)
7. [Referencias](#referencias)

---

<a id="proposito"></a>

## 1. Propósito

Crear, iniciar y detener una tarea ejecutada en un hilo. El foco está en distinguir el trabajo de su mecanismo de ejecución, comprender el ciclo de vida y solicitar una cancelación cooperativa.

<a id="conceptos"></a>

## 2. Conceptos

<a id="runnable-thread"></a>

### 2.1. Runnable y Thread

`Runnable` es una interfaz funcional que describe un trabajo mediante `run()`. No crea un hilo, no inicia la ejecución concurrente y no devuelve un resultado. Su propósito es separar qué trabajo debe realizarse de quién lo ejecuta.

`Thread` es una clase que representa una ruta de ejecución. Puede asociarse a un `Runnable` y comenzar con `start()`. Al llamar `start()`, la JVM programa el hilo y ejecuta su tarea en ese hilo. Invocar `run()` directamente es una llamada ordinaria que se realiza en el hilo actual.

Un mismo objeto `Thread` solo puede iniciarse una vez. Para volver a ejecutar el trabajo, se crea otro `Thread` o se entrega una nueva tarea a un ejecutor.

<a id="estados-hilo"></a>

### 2.2. Estados del hilo

| Estado | Significado práctico |
|---|---|
| `NEW` | El hilo fue creado, pero todavía no se inició |
| `RUNNABLE` | Está ejecutándose o puede ser programado para ejecutarse |
| `BLOCKED` | Espera entrar a un monitor protegido con `synchronized` |
| `WAITING` | Espera indefinidamente una acción de otro hilo |
| `TIMED_WAITING` | Espera una acción o plazo limitado, por ejemplo durante `sleep()` |
| `TERMINATED` | Su ejecución terminó |

`RUNNABLE` no significa necesariamente que el hilo use la CPU en ese instante. Los estados describen lo que la JVM observa del ciclo de vida; no son un registro completo de cada causa de espera del sistema operativo.

<a id="espera-join"></a>

### 2.3. Espera con join

`join()` espera a que otro hilo termine. La variante con plazo puede regresar aunque el hilo siga activo; se revisa `isAlive()` para distinguirlo. Si el hilo terminó antes de que `join()` retorne, el hilo que esperaba puede continuar y consultar resultados producidos por el hilo terminado.

No bloquees el hilo de una interfaz gráfica con `join()` sobre una tarea larga. La ventana dejaría de responder. También evita dependencias circulares: si dos hilos se esperan mutuamente, ninguno podrá completar.

<a id="interrupcion-cooperativa"></a>

### 2.4. Interrupción cooperativa

`interrupt()` envía una solicitud de interrupción. No mata el hilo ni revierte las acciones realizadas. La tarea debe observar y atender la solicitud. Métodos como `sleep()`, `wait()` y `join()` responden lanzando `InterruptedException` si el hilo se interrumpe mientras espera.

Al lanzar esa excepción, el estado de interrupción se limpia. Si el método no propaga la excepción, normalmente debe restaurar la señal con `Thread.currentThread().interrupt()` y terminar el trabajo actual. Capturarla y continuar como si nada puede impedir la cancelación.

Los recursos deben cerrarse ante una salida normal o una interrupción. Utiliza `finally` o `try-with-resources`. No uses `stop()`, `suspend()` ni `resume()` para controlar un hilo.

<a id="coordinacion-explicita"></a>

### 2.5. Coordinación explícita

`CountDownLatch` permite comunicar que una etapa comenzó. El hilo coordinador puede esperar esa señal antes de solicitar la cancelación. Así no se depende de una demora calculada con `sleep()`.

La tarea también debe definir qué ocurre con una medición procesada parcialmente: se descarta, se reintenta o queda pendiente. El contador de trabajos completados se actualiza solo cuando la operación concluye correctamente.

### Mapa de conceptos

```mermaid
flowchart TD
    R[Runnable describe el trabajo] --> T[Thread representa la ejecución]
    T --> S[start inicia el hilo]
    S --> W[La tarea atiende interrupt]
    W --> J[join espera la terminación]
    J --> F[Verificar estado y resultado]
```

El flujo separa responsabilidades: la tarea define qué hacer; el hilo determina dónde se ejecuta; la interrupción comunica una solicitud; `join()` permite al coordinador esperar y verificar el resultado.

[Volver al índice](#indice)

---

<a id="problema-aplicacion"></a>

## 3. Problema de aplicación: detener una recepción simulada

Una recepción periódica debe iniciar, simular nuevas mediciones y detenerse cuando el programa lo solicite. La tarea debe confirmar que comenzó, permanecer en una espera que responda a interrupciones, cerrar ordenadamente y terminar dentro de un plazo.

El ejemplo crea un `Runnable` con la lógica de recepción y lo asocia a un hilo de plataforma. El programa observa el estado `NEW`, inicia el hilo, espera la señal de arranque, solicita la interrupción y usa una unión limitada para comprobar la terminación.

No se agrega un patrón de diseño. `Runnable`, `Thread` y `CountDownLatch` son las abstracciones necesarias para enseñar directamente la tarea, su ejecución y su cancelación. Un patrón GoF añadiría capas sin aclarar estos conceptos.

[Volver al índice](#indice)

---

<a id="guia-java"></a>

## 4. Guía de solución en Java

**Código completo de referencia:** [HilosDemo.java](ejemplos/HilosDemo.java).

### 4.1. Describir la tarea

La variable `recibir` tiene tipo `Runnable`, una interfaz funcional cuyo método `run()` contiene la tarea. La expresión lambda proporciona ese cuerpo: anuncia el inicio y ejecuta el ciclo de espera. Aquí se describe el trabajo; todavía no se está ejecutando en un hilo independiente.

`CountDownLatch iniciado = new CountDownLatch(1)` prepara una señal con una cuenta pendiente. Cuando `recibir` llama a `iniciado.countDown()`, comunica que comenzó. El hilo que ejecuta `main` puede esperar con `iniciado.await()` y así coordinarse con el trabajador sin calcular una demora arbitraria.

`CountDownLatch iniciado = new CountDownLatch(1)` crea una señal que falta por contar. Cuando la tarea llama a `iniciado.countDown()`, informa que ya arrancó. El hilo principal espera con `iniciado.await()` antes de solicitar la cancelación.

### 4.2. Representar e iniciar el hilo

`Thread.ofPlatform().name("receptor").unstarted(recibir)` crea un objeto de la clase `Thread`, le asigna el nombre y asocia el `Runnable`. `Thread` representa la ruta de ejecución; `Runnable` describe el trabajo que esa ruta ejecutará. El método `unstarted()` deja el hilo creado, pero todavía sin ejecutar; por eso `getState()` informa `NEW`.

La llamada `hilo.start()` inicia el hilo. La JVM programa la ejecución del `Runnable` en una ruta independiente. En este programa, `main` es el hilo principal: crea y configura el trabajador, lo inicia y luego espera su señal de arranque. Si el programa llamara a `recibir.run()` en vez de `start()`, ejecutaría el cuerpo en el hilo principal y no habría concurrencia.

### 4.3. Atender la interrupción

El bucle consulta `Thread.currentThread().isInterrupted()`. Mientras no haya una solicitud de cancelación, `Thread.sleep(1000)` representa una espera por la siguiente medición. La pausa es una simulación; la coordinación real se obtiene con el latch y la interrupción.

Cuando el hilo principal llama a `hilo.interrupt()`, el `sleep()` responde con `InterruptedException`. Como la excepción limpia el indicador, el `catch` lo restaura con `Thread.currentThread().interrupt()`. Luego la tarea abandona el bucle. El bloque `finally` informa el cierre y es el lugar para liberar recursos en una implementación real.

### 4.4. Esperar y confirmar la terminación

Después de enviar la interrupción, `hilo.join(2000)` espera como máximo dos segundos. El plazo evita una espera indefinida, pero por sí solo no demuestra que el hilo terminó. `hilo.isAlive()` realiza esa comprobación; si aún está activo, el ejemplo informa un error. Si ya terminó, `getState()` muestra `TERMINATED`.

La salida esperada es `NEW`, el mensaje de inicio, el mensaje de cierre y `TERMINATED`. El orden de ejecución está coordinado: el latch asegura el inicio antes de la interrupción y `join()` asegura la terminación antes del estado final.

Ejecución desde la raíz del repositorio con JDK 21 o superior:

```bash
java 03/3.2-hilos-ejecutables/01-hilos-runnable/ejemplos/HilosDemo.java
```

[Volver al índice](#indice)

---

<a id="analisis"></a>

## 5. Análisis

1. ¿Qué diferencia hay entre llamar `recibir.run()` e iniciar `hilo.start()`?
2. ¿Qué evita `CountDownLatch` en esta demostración?
3. ¿Por qué `isInterrupted()` no se comporta igual que `Thread.interrupted()`?
4. ¿Qué informa `isAlive()` después de un `join()` con plazo?
5. ¿Qué debe ocurrir con los recursos si el hilo recibe una interrupción mientras procesa una medición?

[Volver al índice](#indice)

---

<a id="lo-esencial"></a>

## 6. Lo esencial

- `Runnable` describe la tarea; `Thread` representa su ejecución.
- `start()` inicia un hilo; llamar `run()` directamente no lo hace.
- `interrupt()` solicita una cancelación que el trabajo debe atender.
- Una señal explícita coordina mejor que una demora arbitraria.
- Después de esperar con un plazo, verifica si el hilo terminó realmente.

[Volver al índice](#indice)

---

<a id="referencias"></a>

## 7. Referencias

- Oracle. [Thread, Java SE 25](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/lang/Thread.html).
- Oracle. [CountDownLatch, Java SE 25](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/util/concurrent/CountDownLatch.html).
- Oracle. [SwingWorker, Java SE 25](https://docs.oracle.com/en/java/javase/25/docs/api/java.desktop/javax/swing/SwingWorker.html).
