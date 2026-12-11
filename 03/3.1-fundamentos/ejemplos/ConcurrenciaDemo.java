import java.util.concurrent.BrokenBarrierException;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;

/**
 * Demuestra una actualización perdida y una estrategia atómica en Java.
 */
public final class ConcurrenciaDemo {
    // El patrón de 2.2 reconoce el formato completo de una trama CampusMonitor.
    private static final Pattern TRAMA = Pattern.compile(
            "(?<sensor>[TO][0-9]{3});(?<valor>-?[0-9]+(?:[.][0-9]+)?);(?<unidad>C|PERSONAS)"
    );

    // Este campo se comparte sin protección en la primera parte de la demo.
    private static int contadorCompartido;

    private ConcurrenciaDemo() {
    }

    public static void main(String[] args) throws InterruptedException {
        CyclicBarrier barrera = new CyclicBarrier(2);
        AtomicInteger contadorAtomico = new AtomicInteger();

        // Cada hilo valida una trama, reproduce la carrera y actualiza el contador atómico.
        Runnable tarea = () -> {
            validarTrama("T001;23.5;C");

            // Lectura separada: los dos hilos pueden conservar el mismo valor anterior.
            int anterior = contadorCompartido;

            try {
                // No se escribe hasta que ambos hilos hayan leído el contador.
                barrera.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            } catch (BrokenBarrierException e) {
                throw new IllegalStateException("La coordinación falló", e);
            }

            // Ambos hilos escriben anterior + 1; una actualización se pierde.
            contadorCompartido = anterior + 1;

            // La operación atómica conserva ambos incrementos.
            contadorAtomico.incrementAndGet();
        };

        Thread primero = new Thread(tarea, "lector-1");
        Thread segundo = new Thread(tarea, "lector-2");

        primero.start();
        segundo.start();
        primero.join();
        segundo.join();

        System.out.println("Sin protección: " + contadorCompartido);
        System.out.println("Con AtomicInteger: " + contadorAtomico.get());
    }

    /** Valida la forma de la trama; la regex no sustituye las reglas del dominio. */
    private static void validarTrama(String linea) {
        if (!TRAMA.matcher(linea).matches()) {
            throw new IllegalArgumentException("Formato de trama inválido: " + linea);
        }
    }
}
