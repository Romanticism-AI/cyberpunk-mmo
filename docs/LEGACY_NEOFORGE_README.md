# NEON DISTRICT · Cyberpunk MMO

**Rama oficial: `main`.** Esta es la única línea de desarrollo del juego. Incluye la integración acumulada de Distrito 01, organizaciones, profesiones, District Link, vivienda, clínica, RPG, arsenal, fauna, agricultura y economía industrial V4.3. Las antiguas ramas se conservan únicamente como archivo histórico; no son versiones alternativas ni objetivos de desarrollo.

**Estado:** desarrollo oficial consolidado, alfa en validación, no lanzamiento estable. La revisión histórica `9bd4517` superó 115/116/119 GameTests (base/FramedBlocks/TaCZ) y la vinculación completa del distrito. El HEAD actual requiere sus propios resultados; no se ha certificado una sesión simultánea con dos cuentas reales. Para probar la alfa desde cero, sigue [la instalación y recorrido de aceptación](modpack/PLAYTEST.md); los comandos `/cyberspace` descritos más abajo pertenecen al laboratorio histórico. Consultar [estado y recuperación de CI](docs/CI_RECOVERY.md), [política de desarrollo](docs/DEVELOPMENT_CHARTER.md), [traspaso central](docs/CENTRAL_HANDOFF.md) y [GDD 02](docs/GDD_02_DISTRITO_01.md). El éxito de una CI histórica no certifica el HEAD actual.

Identidad técnica: [IDENTITY.md](docs/IDENTITY.md). Los comandos `/district` y `/cyberware` corresponden al distrito; `/cyberspace` al laboratorio histórico. Usar mundos nuevos desechables. [Modpack y perfiles de compatibilidad](modpack/README.md): comparten el mismo código oficial, no son ramas del juego.

Minecraft Java 1.21.1 / NeoForge 21.1.267 / Java 21 / ModDevGradle 2.0.148 / Gradle 9.2.1. Python 3.11+ para herramientas y pruebas. No se redistribuyen dependencias externas ni se publica un lanzamiento sin aprobación. El proyecto es un desarrollo fan no oficial, sin afiliación ni respaldo de los titulares de las franquicias mencionadas. Las licencias de terceros se mantienen; la visibilidad del código no declara una licencia general de código abierto.

**Ciclo jugable vigente:** [inicio, recompensa de mochila, especialización y metas de distrito](docs/DISTRICT_PLAY_LOOP_V3.md) y [campaña compartida por hitos](docs/DISTRICT_STORIES_V4.md). La primera mochila se gana con Mara, una por jugador sin límite global. La especialización es única y definitiva. Las oportunidades consultan demanda y reservas reales.

## 1. Qué se entrega

- `src/main/java/dev/cyberspace/core/`: política de estados, temporizadores, autorización y geometría estática, Java puro.
- `src/main/java/dev/cyberspace/game/`: entidad propia, adaptador Minecraft, arena, rutas nativas, percepción, incidentes, proyectil ficticio por segmentos, comandos y logs.
- `src/main/java/dev/cyberspace/client/`: renderer humanoide provisional, exclusivamente cliente.
- `docs/INFORME_TECNICO.md`: investigación, decisiones, trazabilidad, resultados y límites.
- `docs/PROTOCOLO_MINECRAFT.md`: pruebas manuales exactas, resultados esperados y tabla para evidencias.
- `docs/GDD_01_referencia.md`: copia del documento original suministrado.
- `evidence/`: salida real de los 59 controles offline, parseo Java y bloqueo de compilación completa.
- `test-core.ps1` y `test-core.sh`: reproducir offline el núcleo con JDK 21, sin Gradle ni librerías.
- `gradle-local.ps1` y `gradle-local.sh`: descargar Gradle 9.2.1 desde el servidor oficial, verificar SHA-256 y ejecutar las tareas del proyecto. No se incluye el wrapper binario porque el entorno no pudo descargarlo. Scripts de bootstrap no ejecutados aquí con éxito.

## 2. Windows: reproducir

1. Instala un **JDK 21** (no solamente JRE), por ejemplo Temurin desde https://adoptium.net/temurin/releases/?version=21. Abre PowerShell en el directorio extraído. `java -version` y `javac -version` deben indicar 21.
2. Verifica el núcleo:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\test-core.ps1
```

3. Compila el mod (necesita internet en el primer uso):

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\gradle-local.ps1 build --stacktrace
```

Alternativa: instala Gradle 9.2.1 desde https://gradle.org/releases/ y ejecuta `gradle build --stacktrace`. Si se completa con éxito, el JAR previsto es `build/libs/cyberspace-0.1.0-spike.jar`. Los JAR de las ejecuciones exitosas están disponibles en los artefactos privados de GitHub Actions. `build` ejecuta también `coreCheck`.

4. Ejecuta el cliente de desarrollo:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\gradle-local.ps1 runClient
```

5. Crea un mundo **nuevo**, plano, creativo, comandos habilitados. Nunca usar un mundo real: la herramienta construye un recinto fijo sobre X=0..31, Z=0..23, Y=100 y modifica bloques solo en esa caja inicialmente vacía. Introduce:

```mcfunction
/gamerule doMobSpawning false
/tp @s 16 105 12
/cyberspace setup
/cyberspace status
```

Observa en vuelo; no te interpongas entre combatientes salvo en pruebas de trayectoria. Al principio los NPC tienen rutas pero no incidentes. Tras comprobar el desplazamiento, usa `/cyberspace arm`. Los encuentros se inician automáticamente por sus reglas; no se invoca un combate con un clic del jugador.

6. Sigue `docs/PROTOCOLO_MINECRAFT.md`. El log de cliente integrado debe aparecer en `runs/client/logs/latest.log`, y el de servidor dedicado en `runs/server/logs/latest.log`. Busca el prefijo `CV`.

## 3. Linux/macOS

`bash test-core.sh` y `bash gradle-local.sh build --stacktrace`. El bootstrap Bash usa `curl`, `unzip` y `sha256sum` (en macOS, usa Gradle instalado manualmente si no tienes GNU coreutils). Ejecuta `bash gradle-local.sh runClient` para el cliente.

## 4. Servidor dedicado

Abre otra terminal y ejecuta `gradle-local.ps1 runServer` usando el mismo prefijo de PowerShell del paso 3. El primer arranque puede cerrarse por la EULA. Lee https://www.minecraft.net/eula; solo si estás de acuerdo, modifica `runs/server/eula.txt` a `eula=true`. Usa un mundo nuevo. En `server.properties` del laboratorio, establece `level-type=minecraft:flat` antes de generar el mundo, `gamemode=creative` y `enable-command-block=false` (no se necesitan command blocks). El servidor local de desarrollo no sustituye a una prueba con clientes reales autenticados; no cambies `online-mode` para publicar un servidor. Para pruebas de dos jugadores con cuentas legítimas, instala el JAR compilado en servidor y ambos clientes NeoForge 21.1.267 y verifica que son idénticos mediante SHA-256. Concede OP temporalmente solo al administrador del laboratorio.

## 5. Comandos administrativos (OP nivel 2)

| Comando | Función |
|---|---|
| `/cyberspace setup` | Crea recinto vacío y 3 NPC. No sobrescribe bloques existentes. |
| `/cyberspace reset` | Descarta NPC del laboratorio y reinicia censo, reloj y estado. No restaura paredes modificadas. |
| `/cyberspace arm` | Habilita encuentros por proximidad y visión. |
| `/cyberspace peace` | Deshabilita nuevos encuentros y termina el actual. |
| `/cyberspace status` | Estado, salud, posición, destino, memoria, cobertura, munición, ayuda simulada y métricas. |
| `/cyberspace noise` | Alerta sonora simulada desde posición del comando. No identifica autor. |
| `/cyberspace wound A 6` | Fija salud de prueba a 6/20. También B/C. |
| `/cyberspace ammo A 0 12` | Cargador vacío, reserva de 12; A o B. |
| `/cyberspace ammo B 0 0` | Sin munición. |
| `/cyberspace down B` | Incapacita administrativamente, sin botín, temporizador de reaparición. |
| `/cyberspace fixture wall` | Posiciona y detiene NPC para medir línea de visión con pared. |
| `/cyberspace fixture neutral` | Civil interpuesto entre A y B. |
| `/cyberspace fixture open` | Trayectoria despejada. |
| `/cyberspace probe` | Consulta línea de visión y autorización geométrica actuales; no dispara. |

Los fixtures son teletransportes **administrativos explícitos**, registrados, y no forman parte de la IA. Usa `reset` para regresar al ensayo autónomo. Mantén los tres NPC dentro del recinto. Si reinicias el servidor, usa `reset`; la continuidad del reloj/munición e identidades lógicas en reinicios pertenece a fase 1. Nunca se fuerza la carga de chunks.

## 6. Condición para continuar

El núcleo pasa 59/59 comprobaciones Java; ello NO equivale a navegación real, compilación de NeoForge, arranque del cliente o funcionamiento multijugador. La fase 0 queda abierta hasta ejecutar la matriz de pruebas y adjuntar evidencia de juego. No incorporar más contenido antes de resolver los fallos de integración.

## Incremento CI
Consulta [AUTOMATIZACION.md](docs/AUTOMATIZACION.md) para el flujo de validación automática y los tres primeros GameTests. El workflow se ejecuta remotamente; consulta el run del commit actual para conocer los resultados. Las pruebas manuales y multijugador siguen pendientes.

### Distrito urbano V6
La instalación fresca incluye un anillo urbano de 256×224 bloques alrededor del núcleo, cuatro controles físicos y eventos de abastecimiento conectados con la economía. Véase [diseño y criterios de aceptación](docs/DISTRICT_URBAN_SYSTEM_V6.md). El mapa es una primera ampliación operativa, no una ciudad terminada.
