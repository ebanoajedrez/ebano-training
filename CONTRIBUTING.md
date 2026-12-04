# Cómo ayudar

No hace falta saber programar. La mitad de lo que necesita este proyecto es de ajedrez, no de código.

## Sin programar

- **Probar la app y contar qué falla.** Abre un *issue* con: qué hacías, qué esperabas y qué pasó. Con
  captura, mejor.
- **Revisar ejercicios.** Si un ejercicio tiene dos soluciones, el tema está mal puesto o la posición
  no es la que dice, manda el número de ejercicio y qué pasa.
- **Aportar PGN.** Clases del club, partidas comentadas, estudios: se meten en «Aprende» como un pack
  más. Si el material es tuyo, dinos con qué licencia lo compartes.
- **Corregir el castellano** de la app y de los documentos. Hay textos que se entienden regular.
- **Traducir** a otro idioma: la app está solo en castellano y todos los textos están en
  `app-android/app/src/main/res/values/strings.xml`.

## Programando

- **Kotlin/Android**: la app está en `app-android/` (vistas clásicas, sin AndroidX). Lo que más falta:
  variantes en los estudios y progreso del alumno (ver [ROADMAP.md](ROADMAP.md)).
- **Python**: los generadores de `tools/` (ejercicios, biblioteca, finales, estudios, informes).
- **Pruebas**: hay muy pocas automáticas. Cualquier prueba nueva sobre `Partida`, `Pgn` o `Analisis` es
  bienvenida.

Antes de mandar un cambio:

```bash
cd app-android
./gradlew :app:testDebugUnitTest --console=plain
```

Y si tocas datos:

```bash
python3 tools/comprobar_temas.py
```

## Cómo se pide un cambio

1. Abre un *issue* explicando qué quieres cambiar y por qué (en castellano, sin prisa).
2. Si es código: haz un *fork*, una rama con nombre claro (`arreglo-pista-ejercicios`) y un *pull
   request* pequeño. Un cambio por PR se revisa; cinco mezclados no.
3. Cuenta cómo lo has probado. «Compila» no es probar: di en qué móvil o emulador, qué hiciste y qué
   salió.

## Lo que no se acepta

- Telemetría, analítica o publicidad.
- Dependencias que necesiten cuenta o servidor para funcionar.
- Cambiar la licencia o meter código con licencia incompatible con AGPL-3.0.
- Ejercicios o PGN sin licencia clara.

## Licencia de lo que aportas

Al mandar un *pull request* aceptas que tu aportación se publique con la misma licencia del proyecto,
**AGPL-3.0**, y aparecer en [CREDITOS.md](CREDITOS.md) si quieres.
