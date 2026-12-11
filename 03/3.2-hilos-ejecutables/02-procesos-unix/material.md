# Programación Aplicada

## 3.2b. Procesos y ejecutables Unix

![UPS · Carrera de Computación](../../../assets/logos/ups-computacion.png)

**Autor:** Ing. Pablo Torres, Mgtr.  
**Unidad:** 3. Programación concurrente  
**Proyecto de trabajo:** Herramienta de diagnóstico

[Inicio del curso](../../../README.md) · [Presentación editable](presentacion.pptx)

---

<a id="indice"></a>

## Índice

1. [Propósito](#proposito)
2. [Conceptos](#conceptos)
   1. [Proceso, hilo y ejecutable](#proceso-hilo-ejecutable)
   2. [Comando y argumentos](#comando-argumentos)
   3. [Flujos y código de terminación](#flujos-codigo-terminacion)
   4. [Plazos y limpieza](#plazos-limpieza)
   5. [Portabilidad](#portabilidad)
3. [Problema de aplicación](#problema-aplicacion)
4. [Guía de solución en Java](#guia-java)
5. [Análisis](#analisis)
6. [Lo esencial](#lo-esencial)
7. [Referencias](#referencias)

---

<a id="proposito"></a>

## 1. Propósito

Distinguir una tarea Java de un proceso externo y aprender a iniciarlo con argumentos definidos, controlar sus flujos, aplicar un plazo y limpiar los recursos utilizados.

<a id="conceptos"></a>

## 2. Conceptos

<a id="proceso-hilo-ejecutable"></a>

### 2.1. Proceso, hilo y ejecutable

Un **proceso** es una instancia de un programa administrada por el sistema operativo. Tiene recursos propios, como memoria y flujos de entrada y salida. Un **hilo** es una ruta de ejecución dentro de un proceso; los hilos de un mismo proceso pueden compartir memoria.

Un **ejecutable** es un programa que el sistema operativo puede iniciar. Al lanzarlo desde Java se crea otro proceso; no se convierte en un objeto `Runnable` ni en un hilo de la JVM.

`Runnable` describe trabajo que ejecutará un hilo Java. `ProcessBuilder` configura la invocación de un programa externo y `Process` representa el proceso que se inició. Son abstracciones de niveles distintos.

<a id="comando-argumentos"></a>

### 2.2. Comando y argumentos

`ProcessBuilder` recibe el programa y sus argumentos como elementos separados. Por ejemplo, `new ProcessBuilder("uname", "-s")` ejecuta `uname` con el argumento `-s`.

No se inicia una shell automáticamente. Las tuberías, comodines, redirecciones y variables de entorno de una terminal no se procesan como una shell. Una cadena única como `"uname -s"` se interpreta como el nombre de un ejecutable y normalmente no se encuentra.

Evita construir `sh -c` o `cmd /c` con texto ingresado por una persona. Si se necesita una shell, el comando debe estar controlado y sus argumentos validados para impedir que datos se conviertan en instrucciones.

<a id="flujos-codigo-terminacion"></a>

### 2.3. Flujos y código de terminación

El proceso hijo puede escribir en stdout y stderr. Si el proceso padre crea tuberías y no consume esos flujos, sus buffers pueden llenarse y detener al proceso hijo. `redirectErrorStream(true)` combina stderr con stdout; se pierde la distinción entre ambos canales.

El **código de salida** es el valor que el programa devuelve al terminar. El cero suele indicar éxito y otro valor suele indicar error, según el contrato del ejecutable. La salida de texto no demuestra por sí sola que la operación terminó correctamente: primero confirma la terminación y revisa el código.

<a id="plazos-limpieza"></a>

### 2.4. Plazos y limpieza

`waitFor(plazo, unidad)` espera hasta un límite. Si vence el plazo, el método retorna, pero el proceso no se detiene automáticamente. La aplicación puede solicitar `destroy()` y, si continúa activo, `destroyForcibly()`. Después debe esperar su terminación.

Una herramienta también puede iniciar procesos hijos. Finalizar el proceso principal no siempre detiene todo el árbol; la aplicación debe definir cómo identificarlos y terminarlos si corresponde.

Si se usa un archivo temporal para guardar la salida, se elimina en `finally`, tanto si el proceso termina correctamente como si falla. El mismo principio se aplica a flujos y otros recursos del sistema.

<a id="portabilidad"></a>

### 2.5. Portabilidad

Los nombres de comandos, opciones, rutas y permisos dependen del sistema operativo. `uname` está disponible en muchos sistemas Unix, pero no es una instrucción universal. Para que el ejemplo también funcione en Windows, ejecuta la JVM actual con `--version`.

Una herramienta de diagnóstico debe declarar qué comando requiere, detectar la plataforma y reportar errores de inicio o terminación. No asumas rutas de dispositivos como `/dev/ttyUSB0` en todos los equipos.

### Mapa de conceptos

```mermaid
flowchart TD
    J[Aplicación Java] --> B[ProcessBuilder configura ejecutable y argumentos]
    B --> P[Process representa al proceso externo]
    P --> O[Capturar o redirigir salida]
    P --> W[Esperar con plazo y revisar código]
    W --> C[Terminar si excede el plazo]
    O --> F[Limpiar archivos y recursos]
    C --> F
```

El mapa resume el ciclo de control desde Java: definir el comando, iniciar el proceso, ocuparse de su salida, verificar cómo terminó y limpiar lo que se creó. `ProcessBuilder` no reemplaza a un ejecutor de tareas Java; inicia un programa administrado por el sistema operativo.

[Volver al índice](#indice)

---

<a id="problema-aplicacion"></a>

## 3. Problema de aplicación: ejecutar un diagnóstico breve

Una herramienta debe mostrar información básica del sistema durante un diagnóstico. Se desea ejecutar una instrucción conocida, capturar su salida, esperar como máximo tres segundos y reportar si el proceso terminó con error. El ejemplo ejecuta `uname -s` en Linux o macOS y la JVM actual con `--version` en Windows.

La solución evita procesar una cadena de shell: el ejecutable y sus argumentos se pasan por separado. La salida estándar y la salida de error se redirigen a un archivo temporal para evitar que el proceso hijo se bloquee al llenar una tubería. La aplicación presenta la salida después de confirmar que el proceso terminó con código cero.

No se agrega un patrón GoF. El objetivo es entender directamente el contrato de `ProcessBuilder` y `Process`, controlar el ciclo de vida y limpiar recursos. Un patrón de diseño para lanzar un comando fijo sumaría estructura sin resolver una variación relevante.

[Volver al índice](#indice)

---

<a id="guia-java"></a>

## 4. Guía de solución en Java

**Código completo de referencia:** [ProcesosDemo.java](ejemplos/ProcesosDemo.java).

### 4.1. Determinar el comando

El programa consulta `os.name` para distinguir Windows y calcula la ruta del ejecutable Java a partir de `java.home`. En Windows crea una invocación a Java con `--version`; en Linux o macOS utiliza `uname` con `-s`.

`ProcessBuilder` representa la configuración del proceso externo que se va a iniciar; no es una tarea `Runnable` ni un hilo de la JVM. El nombre del programa y cada argumento son valores separados. No se necesita construir una cadena de terminal ni escapar espacios como si se ejecutara dentro de una shell.

### 4.2. Preparar y redirigir la salida

`Files.createTempFile(...)` crea el destino temporal. `redirectErrorStream(true)` combina stdout y stderr para que ninguno de los dos canales quede sin atender. `redirectOutput(salida.toFile())` hace que el sistema operativo escriba el resultado en el archivo.

Después de configurar las redirecciones, `start()` crea el proceso externo y devuelve un objeto `Process`. Ese objeto permite esperar, consultar su código de salida y solicitar su terminación.

### 4.3. Esperar con un plazo y revisar el resultado

`waitFor(3, TimeUnit.SECONDS)` devuelve `true` si el proceso terminó dentro del plazo. Si devuelve `false`, el programa solicita primero `destroy()`, espera un segundo y usa `destroyForcibly()` si continúa activo. La espera posterior confirma que el proceso forzado terminó.

Si terminó a tiempo, `exitValue()` obtiene el código. Solo se lee y muestra el archivo cuando ese código es cero. Así se distingue entre “el proceso produjo texto” y “el diagnóstico terminó correctamente”.

### 4.4. Cerrar el ciclo de vida

El bloque `finally` se ejecuta tanto al terminar normalmente como ante una excepción. Si el proceso todavía sigue activo, el código solicita su terminación forzada. Luego elimina el archivo temporal con `Files.deleteIfExists(...)`.

Esta estructura deja explícita la responsabilidad de la aplicación: iniciar el proceso, no esperar indefinidamente, interpretar el resultado y limpiar los recursos. El patrón no reemplaza la política necesaria para procesos hijos que la herramienta pudiera crear.

Ejecución desde la raíz del repositorio con JDK 17 o superior:

```bash
java 03/3.2-hilos-ejecutables/02-procesos-unix/ejemplos/ProcesosDemo.java
```

En Linux o macOS, la salida depende de `uname -s`. En Windows, depende de la versión instalada de Java.

[Volver al índice](#indice)

---

<a id="analisis"></a>

## 5. Análisis

1. ¿Por qué `new ProcessBuilder("uname -s")` no equivale a `new ProcessBuilder("uname", "-s")`?
2. ¿Qué riesgo se evita al redirigir los flujos del proceso hijo a un archivo?
3. ¿Qué diferencia hay entre agotar el plazo de `waitFor()` y terminar el proceso?
4. ¿Por qué la salida solo se presenta después de revisar el código de terminación?
5. ¿Qué recursos deben limpiarse si no se puede iniciar el ejecutable?
6. ¿Por qué `ProcessBuilder` no sustituye a `Thread` ni a `ExecutorService`?

[Volver al índice](#indice)

---

<a id="lo-esencial"></a>

## 6. Lo esencial

- Un proceso externo y un hilo Java son unidades de ejecución distintas.
- `ProcessBuilder` recibe el ejecutable y los argumentos por separado; no inicia una shell automáticamente.
- La salida del proceso debe consumirse o redirigirse.
- Un plazo no termina por sí solo el proceso.
- La aplicación debe comprobar el resultado y limpiar archivos y procesos.

[Volver al índice](#indice)

---

<a id="referencias"></a>

## 7. Referencias

- Oracle. [ProcessBuilder, Java SE 25](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/lang/ProcessBuilder.html).
- Oracle. [Process, Java SE 25](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/lang/Process.html).
- Oracle. [TimeUnit, Java SE 25](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/util/concurrent/TimeUnit.html).
