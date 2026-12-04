# ÉbanoTraining — Propuesta de proyecto

**Versión:** 0.1 · 29 de noviembre de 2026
**Autor:** propuesta técnica para Jesús F. (delegado, Federación Tinerfeña de Ajedrez)
**Estado:** documento para discutir, no cerrado

---

## 1. Qué es, en una frase

Una **app Android (APK) que funciona 100 % sin internet** para entrenar ajedrez: jugar contra Maia, analizar con Stockfish, resolver ejercicios de aperturas / medio juego / finales, **meter partidas a mano en un tablero virtual y compartirlas**, guardarlo todo en PGN y dejar el progreso de cada alumno en una carpeta de Drive que tú controlas.

No es "otra app de ajedrez": Mobile Maia y otras ya hacen tablero + motor. Lo que no existe es **un entrenador con programa, registro y seguimiento para un club o una federación**, en español y sin depender de servidores.

---

## 2. Cómo he interpretado tu dictado

Antes de nada, para que corrijas lo que haga falta:

| Lo que dijiste | Lo que creo que es | Por qué |
|---|---|---|
| "Maya" | **Maia** (maiachess.com, Universidad de Toronto) | Red neuronal que imita el juego humano por nivel, no un motor fuerte |
| "Stopfish" | **Stockfish** | El motor de análisis de referencia |
| "Dice" (de donde sacamos los ejercicios) | **Lichess** | Es la única fuente grande, gratuita, descargable y con licencia CC0 (6,19 millones de puzzles). Chess.com no permite descargar sus datos |
| "AG3" | Un entrenador **al estilo de los programas clásicos** (curso por temas + repetición de errores) | No he identificado "AG3"; si era otra cosa, dímelo |
| "todo el registro en un Drive que yo doy" | Carpeta de Drive tuya, donde cada alumno deja su informe | Se puede hacer de tres maneras distintas (punto 7) |

---

## 3. Los siete módulos

### 3.1 Jugar contra Maia

- Niveles de **600 a 2600** de "fuerza humana" (Maia-3 predice la jugada que haría un jugador de ese Elo, con sus errores incluidos).
- Reloj opcional, pausas "humanas" variables, deshacer, revancha, partidas a medias guardadas.
- Variedad de aperturas al principio (que no repita siempre lo mismo) y luego la línea que le hayas asignado al alumno.
- El modelo (23M por defecto) **no va dentro del APK**: se importa una vez como archivo `.onnx` y así el
  APK se queda en 36 MB. Sin conexión y sin telemetría (el proveedor de telemetría de ONNX Runtime se
  elimina en el manifiesto).

**Por qué Maia y no Stockfish con fuerza limitada:** Stockfish "a poca fuerza" comete errores que ningún humano comete (deja piezas colgadas, ignora planes). Maia juega como juega un niño de 1200. Para enseñar, es otra cosa.

### 3.2 Analizar la partida (Stockfish + Maia)

- **Stockfish:** gráfica de evaluación, precisión, jugadas marcadas (error, error grave, brillantez), variantes.
- **Maia:** qué jugaría un humano de tu nivel en esa posición, con qué probabilidad, y **qué jugaste tú**. Eso es lo que convierte el análisis en clase: "no es que fueras tonto, es que el 80 % de los de tu nivel juega esto".
- Comparador de dos niveles de Maia lado a lado (para que el alumno vea *por qué* su jugada es peor).
- Todo el análisis se queda en el móvil.

**El informe humano.** Además de la gráfica y los números de siempre, la app escribe un informe en
lenguaje llano con esta estructura: cómo fue la partida en una frase · los números (precisión con la
fórmula de Lichess) · **los momentos que más costaron**, cada uno con la jugada, cuánto bajó la
probabilidad de ganar, qué pedía la posición y **por qué** (pieza colgada, captura no vista, mate
permitido, rey sin enrocar) · dónde falló el rival y si se aprovechó · **lo que hiciste bien** ·
tu patrón de error de la temporada · y **un plan de tres o cuatro tareas** concretas para la semana.

Cómo se consigue sin inventar nada y sin internet:

| Capa | Qué aporta |
|---|---|
| Stockfish | la verdad objetiva: evaluación, mejor jugada, segunda mejor, mate a la vista |
| Reglas propias | los hechos: qué pieza quedó sin defensa, qué captura había, en qué fase se falló |
| Maia | el contexto humano: «esto lo juega el 80 % de tu nivel» o «tú juegas mejor que tu nivel aquí» |
| Plantillas en español | el texto, con concordancia y sin repetirse; no hay ningún modelo de lenguaje en el móvil |

La IA generativa no entra en el APK: un modelo de lenguaje no cabe en un móvil modesto y diría cosas
que el motor no respalda. Si algún día se quiere un informe «de profesor» más libre, se puede generar
en el ordenador a partir del mismo JSON de jugadas, sin cambiar la app.

**Prototipo ya funcionando:** `tools/informe.py` hace exactamente eso hoy con python-chess + Stockfish
sobre un PGN, y deja el informe en `.md`. Ejemplos reales en `informes/` (dos partidas de liga). La
lógica se porta a Kotlin en la fase 2 y el texto sale idéntico.


### 3.3 Ejercicios por fase del juego

Tres bloques, con la misma mecánica:

1. **Aperturas** — posiciones y líneas por familia (italiana, siciliana, francesa…), con el nombre de la variante y el plan, no solo la jugada.
2. **Medio juego** — táctica y temas: clavada, horquilla, descubierta, sacrificio, mate en 2/3, "posición ventajosa"…
3. **Finales** — finales básicos jugados contra el motor (rey y peón, Lucena, Philidor) y posiciones de mate práctico.

**De dónde salen:** de la base pública de Lichess (6.193.530 puzzles, licencia CC0, con 73 temas y etiquetas de apertura). Un script de Python filtra por tema, fase y rango de dificultad y genera **packs de ~2.000–5.000 ejercicios por bloque** (unos 10–20 MB). Se instalan como archivos: no hace falta internet para entrenar.

**Modo repetición espaciada:** los fallos vuelven a los 1, 3, 7, 21 días hasta que salen tres veces seguidas. Y un modo **"repite tus propios errores"**: las posiciones donde perdiste material o la ventaja en tus partidas se convierten en ejercicios.

### 3.4 Registro de partidas y PGN

- Biblioteca local: partidas contra Maia, partidas importadas y ejercicios resueltos.
- **Importar/exportar PGN** estándar, con comentarios y variantes (compatible con Lichess, ChessBase, En Croissant, y con **Planilla2PGN**).
- Fichas por partida: rival, nivel, resultado, apertura, fecha, etiquetas.
- Exportación individual o de todo el historial.

### 3.5 Tablero virtual: meter partidas a mano y compartirlas

- **Modo introducir**: tablero grande donde se juega la partida moviendo las dos partes (o tecleando la notación), rechazando jugadas ilegales y permitiendo comentar jugada a jugada. Pensado para pasar a limpio la libreta del club: partidas de torneo en papel, partidas de clase, partidas de amigos.
- Al guardar escribe un **PGN completo**: blancas, negras, Elo, evento, ronda, resultado, fecha, y la apertura detectada sola.
- **Compartir con otras apps**: hoja «Compartir» de Android con el `.pgn` (Lichess, ChessBase, En Croissant, WhatsApp, correo), copiar el PGN al portapapeles y **código QR** para partidas cortas.
- También **corrige** lo que Planilla2PGN no leyó bien: abres el PGN, mueves la pieza a mano, guardas.
- **Importar**: `.pgn` de cualquier programa y los `.ebono` que genere Planilla2PGN.
- **Repasar la partida**: ⏮ ◀ ▶ ⏭ con contador de jugada, o tocando directamente cualquier jugada de
  la lista. Al mover en una posición anterior la jugada entra como **variante** sin perder la
  original, y la lista muestra el árbol entero con las variantes entre paréntesis. Pulsación larga
  sobre una jugada abre el menú de Lichess: ir a ella, **subir la variante a principal**, **fusionar**
  (quitar solo esa jugada y empalmar la continuación) o **borrar desde ahí**. El PGN sale con
  variantes (`1. e4 (1. d4) 1... e5`) y al importar se reconstruye el árbol completo. Notación con
  **figurinas** en pantalla (idioma-neutral) y PGN con letras. Las piezas se pueden **arrastrar**.
- **Flechas y marcas**: pulsación larga y arrastre para dibujar una flecha entre dos casillas, como
  en el tablero de análisis de Lichess.

### 3.6 Piezas y tableros, como en Lichess

- Catálogo de **conjuntos de piezas** y **tableros** con vista previa, y un modo «sorpresa del día».
- De serie, solo con licencias compatibles: `cburnett`, `merida`, `chessnut`, `celtic`, `fantasy`, `spatial`, `rhosgfx` (CC0), `kiwen-suwi`, `papercut`, `totoy` + los tableros de Lichess (AGPL). Todos pesan entre 50 y 300 KB: el catálogo entero son ~1,5 MB.
- **Importar sets propios**: una carpeta con 12 SVG (o un `.zip`); la app valida y los añade. Así cada alumno puede llevar su estilo sin tocar el código.
- **Fuera de serie**: los sets con licencia «no comercial» de Lichess (maestro, fresca, caliente, staunty, anarcandy…) porque el proyecto se publica con licencia libre y podría acabar en una tienda.

### 3.7 Progreso y seguimiento

- **Perfil local** por alumno (alias + grupo; el correo es opcional y solo si activas Drive).
- Panel de progreso: precisión media, errores por fase, temas flojos, rachas, minutos de entrenamiento, evolución del Elo estimado.
- **Informe semanal** automático en `.md` (y `.pgn`/`.csv`), pensado para que lo lea un padre, un entrenador o tú.
- Un **panel del profesor** (script de Python en tu ordenador) que lee la carpeta de Drive y genera el informe del grupo entero en una sola tabla.

---

## 4. Cómo se ve (esbozo de pantallas)

```
Inicio
├── Entrenar hoy        → rutina del día (10 puzzles + 1 final + 1 partida)
├── Jugar               → vs Maia (nivel, color, reloj)
├── Analizar            → cargar PGN / última partida
├── Ejercicios          → Aperturas · Medio juego · Finales · Mis errores
├── Mis partidas        → biblioteca + PGN
└── Mi progreso         → gráficas, informe, compartir en Drive

Ajustes
├── Perfil y grupo      → alias, grupo, nivel Maia por defecto
├── Motores             → Maia (5M/23M), Stockfish (fuerza)
├── Packs               → importar/eliminar packs de ejercicios
└── Datos               → exportar todo, borrar todo, sin telemetría
```

---

## 5. Cómo se construye

| Pieza | Tecnología | Por qué |
|---|---|---|
| App | **Kotlin + Jetpack Compose**, Android 7.0+ | Es lo que usan las apps de ajedrez serias en Android; máximo rendimiento con los motores |
| Maia | **ONNX Runtime Mobile** con Maia-3 exportado a ONNX | Ya está resuelto y probado: `grid-chess` (GPL-3, Kotlin) lo hace con 4–8 ms por jugada en un Pixel 7 |
| Stockfish | Binario **compilado con JNI**, red NNUE pequeña embebida (~3 MB) | Fuerza de sobra para enseñar sin inflar el APK (la red grande son ~100 MB) |
| Datos | **SQLite (Room)**, todo local | Offline real, sin servidor |
| Packs de ejercicios | Script **Python** (reutiliza `python-chess`, como Planilla2PGN) | Tú ya tienes ese flujo montado; los packs se regeneran cuando Lichess actualiza |
| Informes | Markdown + CSV + PGN | Legibles sin la app, se abren en el móvil o en el ordenador |
| Panel del profesor | Script Python + HTML estático | Cero servidores, cero cuotas |

**Nada de backend.** Ni Firebase, ni Supabase, ni cuentas en la nube. Es la única forma de que "totalmente offline" sea verdad y de que el coste sea 0 €.

### Tamaño del APK

| Configuración | Tamaño aproximado |
|---|---|
| Base (tablero, Stockfish red pequeña, ejercicios de muestra) | ~25–30 MB |
| + pack Maia-3 5M (~22 MB ONNX) | ~50 MB |
| + pack Maia-3 23M (~92 MB ONNX), opcional | +90 MB |

Recomendación: **APK base + packs importables**. El modelo bueno se distribuye una vez por Drive y no engorda la instalación de todos.

---

## 6. Licencias (esto condiciona el proyecto)

| Componente | Licencia | Consecuencia |
|---|---|---|
| **Maia-3** (pesos y código) | **AGPL-3.0** | Si empaquetamos Maia-3, la app entera debe ser **AGPL-3.0** |
| Maia-2 (alternativa) | MIT (pesos y código) | Permitiría GPL-3.0, pero es el modelo antiguo y juega peor |
| Stockfish | GPL-3.0 | Compatible con AGPL-3.0 |
| Puzzles y aperturas de Lichess | CC0 | Uso libre, incluso comercial; solo pide no insinuar que Lichess lo respalda |
| Tablas de finales Syzygy (opcional) | Libres | Descarga aparte, 3–4–5 piezas ~1 GB |

**Decidido: AGPL-3.0** para todo el proyecto, con Maia-3. Maia-2 queda descartado. El código se publica completo en GitHub, que es exactamente lo que la licencia pide, y con eso la obligación queda cumplida.

---

## 7. El tema del Drive (la parte delicada)

"Totalmente offline" y "que el registro esté en un Drive" son cosas opuestas: alguien tiene que subir el archivo. Hay tres niveles; propongo hacerlos **en este orden**, no todos a la vez.

### Nivel A — Compartir (fase 3, obligatorio)

La app genera un informe `.md` + `.pgn` + `.csv` y abre el menú **Compartir** de Android. El alumno lo manda a Drive, WhatsApp o correo, como cualquier foto.

- ✅ Cero login, cero permisos, cero backend, funciona en cualquier móvil.
- ❌ Un paso manual por sesión.

### Nivel B — Subida automática a tu carpeta (fase 4, recomendado)

1. Tú creas en tu Drive la carpeta **`ÉbanoTraining 2026-27`** y la compartes como editor con la cuenta de cada alumno (o con una cuenta del club por tablet).
2. En la app, Ajustes → **Conectar con Drive** (login de Google, permiso mínimo `drive.file`) + **código de grupo** que tú generas.
3. Al terminar una sesión, la app sube `apellido_nombre/2026-11-29_sesion.md` a esa carpeta.
4. Tú ves todo; cada alumno solo ve lo suyo. No hay servidor nuestro en ningún momento.

Estructura de la carpeta:

```
ÉbanoTraining 2026-27/
├── 00_Informe_del_grupo.md          ← lo genera tu panel del profesor
├── 01_Alumnos/
│   └── Perez_Juan/
│       ├── 2026-11-29_sesion.md
│       └── progreso.csv
├── 02_Partidas_PGN/
│   └── 2026-11-29_Perez_Juan_vs_Maia1400.pgn
└── 03_Packs/
    ├── maia3-23m.onnx
    └── finales_basicos.ebono
```

### Nivel C — Backend propio (descartado por ahora)

Supabase/Firebase con cuentas y base de datos central. Da sincronización perfecta, pero rompe el "offline", añade coste mensual, mantenimiento y responsabilidad legal sobre datos de menores. No lo veo necesario.

> Nota: si algún día quieres que las familias lo vean desde el navegador, la vía barata es un **panel HTML estático** que lea los `.md` de la carpeta. Sin servidores.

---

## 8. Qué se mide exactamente

| Métrica | Cómo se calcula | Para qué sirve |
|---|---|---|
| Partidas y resultado | Registro de la app | Volumen y constancia |
| Precisión (%) | Media de pérdida de evaluación (Stockfish, profundidad fija) | Progreso real, no sensación |
| Errores por fase | Apertura / medio juego / final, por número de jugada | Dónde está el agujero |
| "Jugadas humanas" | % de jugadas con alta probabilidad en Maia del nivel del alumno | Detectar si juega por encima o por debajo de su nivel |
| Ejercicios: acierto por tema | % aciertos / intentos por tema | Temas flojos para el plan de la semana |
| Tiempo por ejercicio | ms desde que aparece la posición | Impulsividad (falla rápido = no calcula) |
| Repetición espaciada | Fallos pendientes de hoy | Rutina diaria automática |
| Apertura de repertorio | % de partidas en la línea asignada y resultado | Si el trabajo de aperturas se aplica |
| Constancia | Sesiones y minutos por semana | Lo que más correlaciona con mejorar |

Con eso sale una **ficha de alumno** de una página: 5 números, 3 temas flojos, 3 objetivos para la semana.

---

## 9. Plan por fases

| Fase | Contenido | Entregable verificable | Estimación |
|---|---|---|---|
| **0. Esqueleto** | Proyecto Kotlin, tablero, reglas, Stockfish integrado, PGN import/export, **tablero virtual para meter partidas a mano y compartirlas**, **catálogo de piezas y tableros** | APK que juega, introduce una partida de la libreta y la comparte en PGN | 2–3 semanas |
| **1. Jugar con Maia** | ONNX + Maia-3 5M, niveles 600–2600, reloj, partidas guardadas | APK que juega contra Maia offline y exporta PGN | 2–3 semanas |
| **2. Análisis** | Stockfish + Maia en la misma pantalla, gráfica, precisión, errores y **el informe humano** (portado del prototipo `tools/informe.py`) | Revisar una partida importada y leer el informe en el móvil | 2–3 semanas |
| **3. Ejercicios** | Packs de Lichess (aperturas/medio/finales), repetición espaciada, "mis errores" | Entrenar 30 min sin internet y ver el registro | 2–3 semanas |
| **4. Seguimiento** | Perfiles, progreso, informes `.md/.csv`, compartir | Informe semanal real de un alumno | 1–2 semanas |
| **5. Drive directo** | Login Google `drive.file`, código de grupo, subida | Archivo que aparece solo en tu carpeta | 1–2 semanas |
| **6. Publicación** | README en español, licencia, APK firmado, GitHub + F-Droid | Repo público y APK descargable | 1 semana |

**MVP utilizable en el club: al terminar la fase 3 (unas 8–10 semanas de trabajo dirigido).**

**Siguiente bloque acordado (29-11-2026):** jugar contra Maia desde la posición inicial y desde
posiciones guardadas, análisis con informe, ejercicios y biblioteca de posiciones. Detalle y
criterios de «hecho» en `ROADMAP.md`.

**Estado (29-11-2026):** fases 0, 1 y 3 (ejercicios) hechas; **fase 2 funcionando**: Stockfish 19 compilado
para Android analiza la partida en el teléfono (38 jugadas en ~30 s) y escribe el informe humano.
Fase 1 empezada: ya se juega contra Maia-3 desde
la posición inicial, con niveles 600-2400 y modelos 5M/23M en el móvil (34 ms y 53 ms por jugada en el
emulador). Faltan de la fase 1 el reloj, las posiciones de salida guardadas y el abandono/resultado.

**Estado anterior (fase 0):** hecha y verificada en un emulador Android 14. APK de 964 KB (`apk/EbanoTraining-0.1.0-fase0.apk`), 8 pruebas JUnit en verde: tablero táctil con reglas completas (enroque, al paso, promoción, mate), entrada manual de partidas, giro, deshacer, guardado en `.pgn`, importación y compartir. Capturas en `capturas/`. El motor (Maia/Stockfish) entra en la fase 1.

Coste económico: **0 €** de infraestructura. Solo 25 € (pago único) si quieres publicar en Google Play; en F-Droid y en GitHub es gratis.

---

## 10. Riesgos y cómo los ataco

| Riesgo | Realidad | Mitigación |
|---|---|---|
| Maia lenta en móviles modestos | Ya medido: 4–8 ms/jugada en un Pixel 7 | Modelo 5M por defecto; 23M opcional; medir en un móvil de gama baja antes de la fase 1 |
| APK enorme | Maia-3 79M son ~313 MB en ONNX | Packs separados; 5M por defecto |
| AGPL | Obliga a publicar el código | Ya lo íbamos a hacer; se avisa en el README |
| "Offline" contra "Drive" | Son incompatibles sin red | Niveles A y B (punto 7); la app nunca depende de Drive para funcionar |
| Datos de menores (RGPD) | Nombres, partidas, progreso | Alias en vez de nombre real, correo opcional, cero telemetría, todo local, consentimiento familiar por escrito, borrado con un botón |
| Ejercicios con derechos de autor | Los libros de táctica están protegidos | Solo Lichess (CC0) y posiciones propias; nada escaneado |
| Alcance | Es una app grande | Fases cerradas: no se empieza la siguiente sin la anterior funcionando en un móvil real |

---

## 11. Consistencia con lo que ya estás haciendo

Esto no es un proyecto suelto; es la pata que le falta a lo que ya tienes:

- **Mismas convenciones que Planilla2PGN:** carpeta en `~/Documentos`, documentos en `.md`, todo en español, licencia libre, sin telemetría, PGN estándar, publicación en GitHub con README en español.
- **Se conectan:** partidas de torneo en papel → Planilla2PGN (foto de planilla → PGN) → Ebonotraining (analizar, convertir tus propios errores en ejercicios).
- **Se reutiliza:** `python-chess` y Stockfish ya están en tu máquina; los scripts que generan los packs de ejercicios son Python, tu terreno.
- **Mismo enfoque de trabajo:** tú describes qué falla, se prueba en un móvil real, se corrige.
- **Nombre:** «ÉbanoTraining» no aparece como proyecto de ajedrez en la web; conviene comprobar dominio y marca antes de publicar.
- **Escudo propio:** ya generado a partir de piezas libres; si el club tiene escudo registrado, el de la app es una obra distinta inspirada en él, sin copiar el original.

---

## 12. Identidad gráfica (ya hecha)

- **Nombre:** ÉbanoTraining (una sola palabra en el escudo; en texto, ÉbanoTraining).
- **Escudo:** caballo + rey, dos estrellas, doble aro y leyenda «CLUB AJEDREZ ÉBANO», en negro sobre blanco como el escudo del club. Dibujado de cero inspirado en él, **sin copiarlo**: el escudo del club es del club.
- **Piezas del escudo:** caballo del conjunto `cburnett` (Colin M.L. Burnett, GPLv2+) y rey del conjunto `celtic` (Maurizio Monge, MIT). Ambas libres y compatibles con la licencia del proyecto.
- **Archivos:** `logo-ebonotraining.svg` (vectorial, texto trazado), `logo-1024/512/192.png`, `logo-fondo-blanco.png` (para imprimir), `icono-1024/512/192.png` (icono de app, caballo solo: a 48 px dos piezas no se leen), `icono-claro-512.png`, `construir-logo.py` (regenera todo) y `piezas/` con los originales y sus licencias.
- **Pendiente:** versión horizontal para cabecera, versión invertida para fondo oscuro y, si quieres, el año en la parte de abajo del escudo.

## 13. Decisiones

**Cerradas**

| Tema | Decisión |
|---|---|
| Nombre y escudo | **ÉbanoTraining**, escudo con leyenda «CLUB AJEDREZ ÉBANO» |
| Licencia | **AGPL-3.0**, con Maia-3 (Maia-2 descartado) |
| Alcance | **Solo club**, con sus categorías. Sin aula escolar en esta primera versión |
| Modelo de Maia | **Maia-3 23M** (~92 MB en ONNX) |
| Drive | **Nivel A** (compartir a mano) este curso, **Nivel B** (subida automática) el siguiente |

**Abierta**

1. **Dispositivos:** ¿tablets del club, móviles personales o ambos? Solo afecta al tamaño del APK y al modelo opcional de 5M para móviles modestos.

---

## Anexo — Glosario mínimo

- **Maia:** red neuronal entrenada con millones de partidas humanas; devuelve la probabilidad de cada jugada según el nivel. No busca jugar bien, busca jugar *como un humano*.
- **Stockfish:** el mejor motor libre; sirve para saber si una jugada es buena o mala de verdad.
- **NNUE:** red neuronal que usa Stockfish para evaluar.
- **ONNX:** formato estándar para ejecutar redes neuronales en el móvil.
- **PGN:** el formato de texto estándar de las partidas de ajedrez.
- **CC0:** licencia que renuncia a todos los derechos; se puede usar sin pedir permiso.
- **AGPL/GPL:** licencias libres que obligan, si distribuyes la app, a publicar el código fuente.
