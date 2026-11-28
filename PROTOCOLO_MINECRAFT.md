# Protocolo de aceptación — Fase 0

**No ejecutado dentro de Minecraft.** Todos los resultados de este archivo son criterios esperados, no evidencia de aprobación. Requiere mundo nuevo, Java 21, Minecraft 1.21.1, NeoForge 21.1.267 y el JAR generado por compilación local. Véase README.

## Recinto de pruebas
Coordenadas de bloque X 0–31, Z 0–23, suelo Y=100 y NPC a Y=101. Muros de 3 bloques de altura. Los marcadores verdes son refugios protegidos; amarillos son cubierta; naranja es exposición. El norte es Z=0. A/B recorren la franja sur; C recorre cuatro puntos. El plano se genera por `LabLayout` y es deliberadamente no artístico. Ningún bloque tiene economía o permisos de vivienda.

```text
   0         1         2         3 
   01234567890123456789012345678901
00 ################################
01 #+++++                         #
02 #+++++                         #
03 #++C++                         #
04 #+++++                         #
05 #+++++                 o       #
06 #+++++  o                      #
07 #                              #
08 #              #               #
09 #              #               #
10 #              #               #
11 #              #               #
12 #            K # K             #
13 #              #               #
14 #              #               #
15 #              #               #
16 #                              #
17 #..............................#
18 #++++.....o............o...++++#
19 #++++.1...1.A......B.2...2.++++#
20 #++a+......................+b++#
21 #++++......................++++#
22 #++++......................++++#
23 ################################
```

Leyenda: `#` muro; `+` zona protegida; `.` calle; `C/a/b` refugios; `K` cobertura; `A/B` exposición; `o` ronda civil; `1/2` patrullas.

## Configuración y captura de evidencia

- Copia del mundo de prueba antes de cada caso que modifique bloques. No usar mundo existente.
- Anota versión Java, NeoForge, JAR SHA-256, CPU, RAM asignada, OS, número de jugadores, distancia de simulación y mods instalados. Para primera prueba: solo este mod, sin mods de rendimiento o armas. No usar packs que modifiquen colisiones.
- Graba 30–60 segundos de cada ensayo visual y conserva `latest.log` completo (no solo los mensajes CV). Ejecuta `/calleviva status` antes/después. Los tiempos especificados son ticks de simulación activa; 20 ticks = 1 s solo a 20 TPS. Los cambios de estado se evalúan cada 10 ticks, de modo que puede haber hasta 9 ticks adicionales de demora.
- En comandos de fixtures, permanecer en creativo volando a Y=105 o más, dentro del radio de observación y fuera de la trayectoria. Un jugador físico en el segmento bloquea el proyectil deliberadamente.
- Para no esperar al cooldown, cada escenario independiente puede comenzar con `reset`. No usar `reset` para fingir que el cooldown, retiro o recuperación se completaron.

## Matriz de pruebas físicas y funcionales

| ID | Procedimiento exacto | Criterio y evidencia | Estado |
|---|---|---|---|
| P00 | `test-core.ps1` y `gradle-local.ps1 build --stacktrace`; revisar JAR y `coreCheck`. | Gradle BUILD SUCCESSFUL, JAR presente, 59 controles Java. Conservar salida. | Core: aprobado aquí. Gradle: bloqueado. |
| P01 | `runClient`; crea mundo creativo plano; `/gamerule doMobSpawning false`; `/tp @s 16 105 12`; `/calleviva setup`; `/calleviva status`. | 3 NPC con nombres C/A/B, render sin crash, recinto 32×24, posición correcta, sin nuevos NPC espontáneos. | Pendiente |
| P02 | Con `armed=false`, observar 60 s y consultar status cada 10 s. | C recorre puntos y bordea muro; A/B patrullan su mitad; sin teleport ni daños ni romper bloques. Posiciones cambian según ruta. | Pendiente |
| P03 | `/calleviva fixture wall`, luego `/calleviva probe`. | `sightA=false sightB=false shotA=false shotB=false`, distancia 4. Pared conserva integridad. | Pendiente |
| P04 | `/calleviva fixture neutral`, luego `/calleviva probe`. | Ambos sight=true, ambos shot=false; civil bloquea la línea. Repetir con un jugador creativo en trayectoria de fixture open, comprobar autorización falsa en sentido interceptado. | Pendiente |
| P05 | `/calleviva fixture open`, luego `/calleviva probe`; jugador fuera de línea. | Ambos sight=true, ambos shot=true, distancia 7. Probe no dispara ni consume munición. | Pendiente |
| P06 | `/calleviva reset`; obtener posición C con status; `/execute as @e[type=calleviva:npc,name="C · Lio",limit=1] at @s run calleviva noise`; no más alertas. | `FLEE` y ruta a C(3,3); tras 400 ticks desde última alerta y alcanzar refugio, retoma WORK. Civil no ataca. Repetir con ruido a >12 bloques; no huye por ese evento. | Pendiente |
| P07 | `/calleviva reset`; observar paz 15 s; `/calleviva arm`; esperar encuentro sin intervenir. | `CV incident=... warning`, WARNING en ambos; no `shot` antes de 100 ticks desde inicio. C puede huir si observa. Un incidente simultáneo. | Pendiente |
| P08 | Continuar P07; filmar cobertura amarilla y puntos naranjas durante 60 s. | COVER y EXPOSE alternan, movimiento real, `CV shot`/`CV hit` si trayectoria válida; si no hay disparos o ambos se retiran inmediatamente sin obstáculo, registrar fallo, NO aprobar cobertura/combate. | Pendiente |
| P09 | En un incidente activo, `/calleviva ammo A 0 12`; observar estado/munición. | Busca cubierta y `RELOAD` durante al menos 40 ticks desde inicio de recarga; 0/12 → 6/6 sin crear munición. Si pierde cubierta, reinicia/retira. | Pendiente |
| P10 | Reset/arm; cuando haya incidente, `/calleviva wound A 6` o `/calleviva ammo B 0 0` en ensayo separado. | RETREAT antes de nuevo disparo; ruta a refugio; no persecución a zona segura. Permanecer 30 s fuera de combate; reposición al alcanzar 60 s seguros si baja salud/sin munición. | Pendiente |
| P11 | Durante P07/08, consultar status y buscar `CV alert sent`. | Un evento por actor/incident ID; receptor SIMULATED_ALLY aceptado y almacenado, spawn=0; 3 identidades máximo. No es prueba de ayuda física. | Pendiente |
| P12 | Reset; `/calleviva down B`; status al inicio, ~119 s y tras 120 s activos. | 2 NPC físicos, B incapacitado sin ítems; a 2400 ticks activos B vuelve en (28,101,20), 3 actores, nueva UUID física y mismo rol. Si refugio ocupado, esperar y liberar sin duplicar. | Pendiente |
| P13 | Bloquea ruta de C según instrucciones de jaula inferior. | `no path`, `RECALCULATE` tras ~100 ticks, `route blocked` tras otros ~100, espera 200 y reintento. Quitar paredes y comprobar retorno a ruta. No teleport ni romper bloque. | Pendiente |
| P14 | Continuar P07: dejar que el incidente termine; registrar tick final y siguiente inicio (si hay). | No inicia nuevo incidente antes de 2400 ticks desde fin; termina por retirada, seguridad o pérdida de contacto. No usar reset. | Pendiente |
| P15 | Dos jugadores en servidor dedicado real: conectarlos, ver los mismos 3 actores, status, uno desconecta y luego ambos. | Una sola instancia lógica, mismas posiciones y resultados, sin doble daño ni duplicados; si ambos salen del radio/servidor, reloj no avanza; al volver, reata UUID o pausa segura. Documentar errores de carga, no forzar éxito. | Pendiente |
| P16 | 10 min activo con 1 cliente y otros 10 con 2, idéntica configuración; comparar antes/después y log. | Registrar TPS y MSPT real, p95 tick completo con profiler externo si disponible; paths, fallos, decisiones, shots/hits, runtimeP95us interno. Objetivo preliminar ≥19 TPS y p95 de tick ≤50 ms, no extrapolar a 17 NPC. | Pendiente |
| P17 | Tras terminar una prueba, parar y reiniciar el servidor. `/calleviva status` y después `/calleviva reset`. | El estado del controlador se pierde (limitación esperada). Reset limpia actores del recinto y vuelve a 3. Persistencia completa no se aprueba. | Pendiente |

### P13: bloqueo de navegación reproducible

En el mundo de pruebas, ejecuta `/tick freeze`, luego `/calleviva reset`. Si el comando freeze no está disponible en tu configuración, usa la posición actual de C para rodearlo con cuatro paredes de 3 de altura. Para la posición inicial C=(8,101,6), instala:

```mcfunction
/fill 7 101 5 7 103 7 minecraft:stone_bricks
/fill 9 101 5 9 103 7 minecraft:stone_bricks
/fill 8 101 5 8 103 5 minecraft:stone_bricks
/fill 8 101 7 8 103 7 minecraft:stone_bricks
/tick unfreeze
```

C está dentro sin un destino alcanzable; observa status y log al menos 25 s. Para limpiar la jaula, repite los cuatro comandos `fill` con `minecraft:air`. No elimina el suelo ni muro principal. Si C no está dentro de la jaula, el caso no es válido; reposicionamiento admin solo con el juego congelado y documentándolo. Si la implementación vanilla considera parcial un camino, no aprobar navegación solo por `Path.canReach`; verificar movimiento real.

## Registro para ejecución real (completar)

```text
Fecha:
Versión Minecraft/NeoForge/Java:
SHA256 del JAR:
CPU/RAM/OS:
Distancia de simulación/visión:
Mods adicionales:
Jugadores conectados:
Ruta de logs/video:
ID | PASS / FAIL / BLOCKED | tick inicial/final | observación | evidencia
```

## Puerta de salida
P00–P15 deben aportar evidencia física y lógica, con fallos reproducibles resueltos o justificados; P16 debe demostrar un costo razonable para tres NPC y registrar limitaciones; P17 solo comprueba que reset no duplique actores, **no persistencia**. No se declara fase 0 superada por haber compilado o por superar controles Java. Si P02, P03, P04, P08 o P10 fallan, corregir antes de la fase 1. No cambiar el GDD para ocultar problemas técnicos.
