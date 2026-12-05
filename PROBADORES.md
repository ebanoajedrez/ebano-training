# Guía para quien va a probar ÉbanoTraining

Gracias por probarla. Son 15 minutos y lo que me interesa es que **la rompas**: lo que falla es lo
que me dice qué arreglar.

## 1. Instalarla (3 minutos)

1. Abre en el móvil: **https://github.com/ebanoajedrez/ebano-training/releases/latest**
2. Descarga **`EbanoTraining-0.27.0-arm64.apk`** (el otro, `x86_64`, es solo para emuladores).
3. Ábrelo. Android dirá que es de origen desconocido: **Ajustes → permitir** solo para esta
   instalación. Si sale el aviso de Play Protect («app no reconocida»), pulsa **Instalar de todos
   modos**: no está en la tienda porque se reparte por el club.
4. Al abrirla, deja que **descargue** lo que necesita (unos 300 MB con wifi; tarda unos minutos).
   Si no tienes wifi, pulsa «Seguir sin descargar» y lo haces luego desde Ajustes ⚙.

## 2. Qué probar, por orden

Marca lo que vayas probando. Si algo no sale como dice, apúntalo con la pantalla y lo que esperabas.

**Portada y ajustes**
- [ ] Abre Ajustes ⚙ y pon tu nombre.
- [ ] Pon tu **FIDE ID** y pulsa *Buscar*: ¿trae tu nombre y tus Elo de clásico, rápido y blitz?
- [ ] Prueba **buscar por apellidos y nombre** (por ejemplo «VALLEJO PONS»): ¿sale una lista con tu
      federación y tus Elo? ¿Te encuentras y se rellenan los campos al elegirte?
- [ ] Guarda, y comprueba que tu nombre sale al guardar una partida.

**Gamificación (nuevo)**
- [ ] Mira la tarjeta de la portada: EBANELO y peones del día. Tócala.
- [ ] Resuelve un ejercicio y vuelve: ¿ha subido el EBANELO?
- [ ] Falla uno a propósito: ¿baja solo un poco?
- [ ] Juega una partida y analízala: ¿aparecen los peones del día?
- [ ] ¿Te parece justo el número que sube o baja? Es lo que más quiero saber.

**Jugar**
- [ ] Juega 6-8 jugadas contra Maia. ¿Mueve con ritmo humano (1-2 s)?
- [ ] Cambia el nivel y nota la diferencia.
- [ ] Botón **Oponente** → Stockfish: ¿sigue la partida sin romperse?
- [ ] Mueve arrastrando y tocando. ¿Se oye la pieza, la captura y el jaque?
- [ ] Da un jaque mate y mira el rey con la bandera roja.

**Análisis**
- [ ] Pulsa **Analizar** en esa partida. ¿Sale la barra con número, la lista de jugadas y el
  comentario en castellano?
- [ ] Mueve una pieza en el tablero del análisis: ¿se crea una variante y la evalúa el motor?
- [ ] Pulsa **Informe** y léelo entero. ¿Se entiende? ¿Hay algo que suene a máquina?

**Ejercicios**
- [ ] Ejercicios → Mate en 1 → dificultad *Todas*. Resuelve 5 y dale a **Siguiente** hasta pasar de
  40: tienen que seguir saliendo ejercicios nuevos (no se acaba la tanda).
- [ ] Usa la **bombilla** dos veces: aro y flecha. ¿Acierta la jugada?
- [ ] Pulsa **Ver solución**: ¿acaba en mate?
- [ ] Prueba **Mate en 2** y **Táctica → Horquilla**.
- [ ] Botón **Analizar** dentro de un ejercicio: ¿lleva bien la posición?

**Finales y Aprende**
- [ ] Practicar posiciones → abre un final → *Jugar contra el motor*.
- [ ] Aprende → abre un pack → un capítulo → avanza con ▶. ¿Se lee el comentario del autor?
- [ ] Añade un PGN propio si tienes uno a mano.

**Registrar partidas**
- [ ] Importa un PGN (o escribe 4-5 jugadas en el tablero) y analízalo.

## 3. Cómo contar lo que falla

Lo más útil es un **issue** en GitHub (2 minutos, hace falta cuenta):

**https://github.com/ebanoajedrez/ebano-training/issues/new**

Cuenta: qué hacías, qué esperabas y qué pasó. Si puedes, añade una captura. Si es de un ejercicio,
apunta el número que sale abajo (por ejemplo «Mate en 1, 12 de 30»).

Si no tienes cuenta, mándame un mensaje con la captura y el mismo detalle.

## 4. Lo que ya sé que no hace (no hace falta reportarlo)

- Las **variantes** de los estudios no se pueden recorrer (solo la línea principal).
- El informe **no explica estrategia**: dice hechos medidos (material, piezas colgadas, jaques).
- **No hay cuentas ni sincronización**: las partidas se quedan en el móvil.
- Solo **Android** y solo en **castellano**.

La lista completa está en [LIMITACIONES.md](LIMITACIONES.md).

## 5. Lo que más me interesa saber

1. ¿Se entiende el **informe** del análisis? ¿O suena a robot?
2. ¿La **bombilla** y la **solución** de los ejercicios aciertan siempre?
3. ¿Cuánto tarda en **analizar** una partida en tu móvil? (mira el reloj)
4. ¿Se calienta o se pone lento el móvil con Maia?
5. ¿Algún ejercicio que diga un tema y no lo sea?

Con eso tengo para una buena temporada de arreglos.
