"""Demuestra una actualización perdida y una estrategia protegida en Python."""

import re
import threading

# El patrón de 2.2 reconoce el formato completo de una trama CampusMonitor.
PATRON_TRAMA = re.compile(
    r"(?P<sensor>[TO][0-9]{3});(?P<valor>-?[0-9]+(?:[.][0-9]+)?);(?P<unidad>C|PERSONAS)"
)

contador_compartido = 0
contador_seguro = 0
bloqueo = threading.Lock()
barrera = threading.Barrier(2)


def validar_trama(linea: str) -> None:
    """Valida el formato de la trama; las reglas de dominio son independientes."""
    if PATRON_TRAMA.fullmatch(linea) is None:
        raise ValueError(f"Formato de trama inválido: {linea}")


def procesar_trama(linea: str) -> None:
    """Valida una trama y actualiza dos contadores de formas distintas."""
    global contador_compartido, contador_seguro

    validar_trama(linea)

    # Ambos hilos guardan el mismo valor antes de que la barrera los libere.
    anterior = contador_compartido
    barrera.wait()

    # Esta escritura no está protegida: se pierde uno de los incrementos.
    contador_compartido = anterior + 1

    # El bloqueo protege la lectura y la escritura como una sección crítica.
    with bloqueo:
        contador_seguro += 1


if __name__ == "__main__":
    tramas = ["T001;23.5;C", "O001;12;PERSONAS"]
    hilos = [threading.Thread(target=procesar_trama, args=(trama,)) for trama in tramas]

    # Iniciar ambos hilos antes de esperar asegura que puedan llegar a la barrera.
    for hilo in hilos:
        hilo.start()
    for hilo in hilos:
        hilo.join()

    print(f"Sin protección: {contador_compartido}")
    print(f"Con Lock: {contador_seguro}")
