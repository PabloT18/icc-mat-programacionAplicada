/** Demuestra intercalado asíncrono y una agregación sin estado compartido. */

// El patrón de 2.2 reconoce el formato completo de una trama CampusMonitor.
const PATRON_TRAMA = /^(?<sensor>[TO][0-9]{3});(?<valor>-?[0-9]+(?:[.][0-9]+)?);(?<unidad>C|PERSONAS)$/u;

let contadorCompartido = 0;

function validarTrama(linea: string): void {
  // El formato se valida por completo; las reglas del dominio van aparte.
  if (!PATRON_TRAMA.test(linea)) {
    throw new Error(`Formato de trama inválido: ${linea}`);
  }
}

function crearBarrera(participantes: number): () => Promise<void> {
  let llegadas = 0;
  let liberar!: () => void;
  const todosLlegaron = new Promise<void>((resolve) => {
    liberar = resolve;
  });

  // Cada tarea espera hasta que todas hayan leído el valor compartido.
  return async () => {
    llegadas += 1;
    if (llegadas === participantes) {
      liberar();
    }
    await todosLlegaron;
  };
}

async function procesarTrama(linea: string, esperar: () => Promise<void>): Promise<number> {
  validarTrama(linea);

  // Cada promesa guarda el mismo valor antes de ceder el control.
  const anterior = contadorCompartido;
  await esperar();

  // Las dos continuaciones escriben el valor 1: se pierde una actualización.
  contadorCompartido = anterior + 1;

  // Devuelve un resultado local para sumar después, sin compartir otro contador.
  return 1;
}

async function main(): Promise<void> {
  const tramas = ["T001;23.5;C", "O001;12;PERSONAS"];
  const esperar = crearBarrera(tramas.length);

  // Promise.all coordina tareas asíncronas; no crea hilos paralelos.
  const resultados = await Promise.all(tramas.map((trama) => procesarTrama(trama, esperar)));

  // La reducción se hace al terminar las tareas y produce el total correcto.
  const totalAgregado = resultados.reduce((total, cantidad) => total + cantidad, 0);

  console.log(`Sin protección: ${contadorCompartido}`);
  console.log(`Con agregación local: ${totalAgregado}`);
}

void main();
