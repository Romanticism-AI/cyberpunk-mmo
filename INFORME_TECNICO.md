# UNA CALLE VIVA | Informe técnico de viabilidad
**Fase 0 · 28-11-2026 · 0.1.0-spike · Estado: evidencia offline parcial, integración pendiente.**

## Resumen de decisión
La arquitectura recomendada es entidad `PathfinderMob` propia, navegación terrestre vanilla `PathNavigation`, política FSM pura Java y adaptador servidor. No se recomienda incorporar un mod completo de NPC como dependencia primaria. SmartBrainLib es la alternativa preferida si el crecimiento de comportamientos justifica cambiar de FSM a sensores/memorias/actividades. Ninguna dependencia externa de IA ha sido ejecutada ni integrada. Las características de terceros se clasifican como declaradas por sus autores, no verificadas en ejecución.

GDD 01, §§06, 12, 14: prueba 32×24 con C=N06, A=A03 y B=B03; ruta, percepción, cobertura, retirada, ayuda simulada y logs. No se implementan economía, recursos, contratos, propiedades, diálogos, ciberware, mapa final, 17 actores ni persistencia de fase 1. El combate es ficticio y exclusivo entre los dos combatientes; no existe ataque contra jugadores ni participación voluntaria de éstos en el spike.

## 1. Investigación documental
Fecha de consulta: 28 noviembre 2026. Se priorizaron repositorios, fichas de versiones exactas y documentación. La compatibilidad se refiere al juego 1.21.1 **y** NeoForge, no a 1.21.x en abstracto. No se extrapola licencia del código a texturas, sonido o modelos. Licencias indicadas no son asesoría legal. Las dependencias que no se verificaron explícitamente para la versión concreta quedan como no confirmadas. Ninguna alternativa fue instalada aquí.

| Candidato y versión comprobada documentalmente | Licencia / dependencias / entorno | API y ajuste al objetivo | Decisión |
|---|---|---|---|
| NeoForge 21.1.267 + Minecraft 1.21.1 | Java 21; MDK ModDevGradle 2.0.148 / Gradle 9.2.1; cliente y servidor. NeoForge LGPL-2.1; Minecraft y mappings sujetos a sus términos propios. | `PathfinderMob`, `PathNavigation.createPath`, `Path.canReach`, `moveTo`, `hasLineOfSight`, `ClipContext`, registro de atributos y renderer. Control de política y estado separado. | Adoptar; prueba física pendiente. |
| SmartBrainLib 1.16.11 (NeoForge 1.21.1) | MPL-2.0; coordenada Maven `net.tslat.smartbrainlib:SmartBrainLib-neoforge-1.21.1:1.16.11`. Dependencias transitivas y lado exacto del artefacto no auditados aquí; instalar en ambos lados en un ensayo separado hasta verificar metadatos. | Biblioteca de IA y memorias/sensores. No garantiza navegación asíncrona, cobertura ni reglas de fuego. Adaptar políticas mediante sensores y actividades, evitando doble autoridad FSM/Brain. | Primera alternativa si escala la complejidad. |
| Easy NPC Bundle 7.16.0 / Core 7.16.0 | Archivo NeoForge específico. Repositorio bundle consultado: código MIT, assets excluidos; fichas CF licencia personalizada. Core y Config UI son módulos separados. Las notas consultadas difieren sobre mínimo de Easy Model Entities (2.4, 2.5 o 2.6 según ficha/release y si es core/bundle); Core lo declara opcional. Resolver manifest de cada JAR antes de instalar; mismo build en cliente/servidor. | API pública `EasyNPCEntityHandler` y `ModelPoseAPI`, diálogo/acciones, backup; no se comprobó mecanismo soportado para reemplazar por completo su controlador de movimiento ni garantías de colisión, prioridad y autoridad. | Candidato para presentación/interacción, no núcleo. |
| CustomNPCs-Unofficial NeoForge 1.21.1.20251230 | CC BY-NC 3.0 declarada; cliente y servidor. Dependencias exactas del archivo NeoForge no confirmadas. | Scripting y NPC configurables; API documentada desde 1.18.2. No demuestra compatibilidad de API binaria, acceso al pathfinder, ni reglas de interrupción en este build. Restricción no comercial relevante para eventual redistribución/monetización. | No adoptar como núcleo. |
| MineColonies 1.1.1426, MC 1.21.1 | GPL-3.0. Release señala Structurize 1.0.837-1.21.1-snapshot+, BlockUI 1.0.199-1.21.1-snapshot+, Domum Ornamentum 1.0.223-snapshot+; revisar resto del manifest, no se afirma cierre transitivo. Cliente/servidor. | Ciudadanos, trabajos, rutas, pedidos y colonias; no reutilizar código sin revisar GPL y otros derechos. El modelo de colonias es demasiado invasivo para nuestro censo y futuro cargo transferible. | Estudiar diseño, no copiar. |
| Villager Recruits 1.15.2 | NeoForge 1.21.1; derechos reservados; cliente/servidor, manifest de dependencias no auditado. | Órdenes, grupos y diplomacia; no se verificó API para reemplazar combate/rutas ni cesión de derechos. El enfoque militar no representa civiles. | Referencia conceptual. |
| Human Companions Revived (rama NeoForge 1.21.1) | GPL-3.0; release y dependencias exactas no auditadas. | Entidad de compañero, vinculación a cama/reaparición. IA centrada en seguir al jugador, no mundo autónomo. | Referencia de arquitectura de entidades. |
| AutonomeNPC 0.2.2 / PathEngine 0.1.x | NeoForge 1.21.1, Java 21; ambos derechos reservados, cliente/servidor; dependencia PathEngine obligatoria. PathEngine 0.1.2 aparece publicado. | A* asíncrono, caché de snapshots, locomoción, minería y puentes. No hay API pública verificada para impedir romper/colocar bloques; licencia no permite modificar ni redistribuir salvo inclusión en modpack en los términos del autor. | No adoptar; evaluar conceptualmente navegación con snapshots. |
| PerViamInvenire 0.1.63 para 1.19.2 | LGPL-3.0; se verificó publicación Forge 1.19.2, no artefacto NeoForge 1.21.1. Dependencias/entorno 1.21.1 no verificables. | Sustitución de navegación terrestre, multihilo, caché. Un port requiere revisar threading, APIs y licencia. | Descartado como dependencia inmediata. |
| Baritone, rama/releases 1.21.1 | LGPL-3.0. No se verificó combinación exacta NeoForge 1.21.1 + servidor dedicado. | API orientada a bot/cliente jugador (`IPlayerContext`), movimiento y minería; no es motor de entidades servidor listo para usar. | No adoptar. |
| GeckoLib 4.7 (artefacto 1.21.1 NeoForge) | MIT; cliente/servidor según ficha, dependencias exactas no auditadas. | Render y animación, no IA; posible adaptación futura para skin y gestos. | Diferir hasta comprobar comportamiento. |
| TaCZ oficial 1.2.0-neoforge-1.21.1 | Release oficial declara Java 21 y 1.21.1. La licencia exacta del tag oficial y manifest no se verificaron completamente. Port MUKSC separado declara GPL-3.0. | API/script y items migrados a componentes; no se verificó cancelación fiable de daño/proyectiles en todas las zonas. | Diferir; preferir oficial frente a port si un adaptador pasa tests. |
| TACZ: NPCs 2.1.0 | NeoForge 1.21.1, MIT según CurseForge; cliente/servidor; requiere TaCZ. No se verificó compatibilidad con el release oficial posterior 1.2.0. | NPC neutrales/hostiles, plantillas y animaciones. No se demuestra API de permisos/agenda, sin generación adicional, ni adaptabilidad a nuestra FSM. | Referencia; no dependencia. |
| TaCZ CustomNPCs | Ficha Modrinth confirma integración de dos mods; versión y dependencias exactas 1.21.1 NeoForge no cerradas, licencia específica no auditada. | Puente de armamento para CustomNPCs; hereda limitaciones y licencias del stack. | No adoptar. |
| Taterzens / Citizens | Taterzens publicado para Fabric; Citizens orientado a ecosistema Bukkit/Paper. No se comprobó artefacto NeoForge 1.21.1 equivalente. | NPC tipo jugador con scripting y plugins; no confundir servidores híbridos con compatibilidad certificada. | Fuera de plataforma. |
| Player2 AI NPC 1.4.0 | Artefacto NeoForge 1.21.1 y MIT declarados; incluye infraestructura adicional de compañero/servicio; cierre de dependencias no comprobado. | Conversación/compañeros; no satisface la FSM determinista ni exclusión de IA generativa del GDD. | Descartado. |

### Fuentes primarias y referencias de API
- MDK: https://github.com/NeoForgeMDKs/MDK-1.21.1-ModDevGradle ; https://github.com/NeoForgeMDKs/MDK-1.21.1-ModDevGradle/blob/main/gradle.properties ; https://github.com/NeoForgeMDKs/MDK-1.21.1-ModDevGradle/blob/main/build.gradle ; https://github.com/NeoForgeMDKs/MDK-1.21.1-ModDevGradle/blob/main/gradle/wrapper/gradle-wrapper.properties
- NeoForge: https://docs.neoforged.net/docs/1.21.1/gettingstarted/ ; https://docs.neoforged.net/docs/1.21.1/gettingstarted/modfiles/ ; https://docs.neoforged.net/toolchain/docs/plugins/mdg/ ; https://github.com/neoforged/NeoForge
- API y mappings 1.21.1: https://mappings.dev/1.21.1/net/minecraft/world/entity/EntityType$Builder.html ; https://mappings.dev/1.21.1/net/minecraft/world/entity/ai/navigation/PathNavigation.html ; https://lexxie.dev/neoforge/1.21.1/net/neoforged/neoforge/event/tick/ServerTickEvent.html ; https://lexxie.dev/neoforge/1.21.1/net/neoforged/neoforge/client/event/EntityRenderersEvent.html
- SmartBrainLib: https://github.com/Tslat/SmartBrainLib ; https://github.com/Tslat/SmartBrainLib/wiki ; https://www.curseforge.com/minecraft/mc-mods/smartbrainlib/files/7055149 ; https://cloudsmith.io/~tslat/repos/sbl/packages/
- Easy NPC: https://github.com/MarkusBordihn/BOs-Easy-NPC ; https://www.curseforge.com/minecraft/mc-mods/easy-npc/files/9224624 ; https://www.curseforge.com/minecraft/mc-mods/easy-npc-core/files/9224599/dependencies ; https://modrinth.com/mod/easy-npc-core/version/XFWXw2Iw
- CustomNPCs: https://modrinth.com/project/customnpcs-unofficial ; https://www.curseforge.com/minecraft/mc-mods/customnpcs-unofficial ; https://www.kodevelopment.nl/minecraft/customnpcs/
- MineColonies: https://github.com/ldtteam/minecolonies ; https://github.com/ldtteam/minecolonies/releases ; https://www.curseforge.com/minecraft/mc-mods/minecolonies
- Recruits: https://www.curseforge.com/minecraft/mc-mods/recruits/files/all ; Human Companions: https://github.com/shadowedblue/HumanCompanions-Revived
- AutonomeNPC: https://www.curseforge.com/minecraft/mc-mods/autonomenpc/license ; https://modrinth.com/mod/pathengine ; https://www.curseforge.com/minecraft/mc-mods/pathengine/gallery
- PerViamInvenire: https://github.com/ldtteam/PerViamInvenire ; https://www.curseforge.com/minecraft/mc-mods/perviaminvenire
- Baritone: https://github.com/cabaletta/baritone/releases ; https://github.com/cabaletta/baritone ; GeckoLib: https://modrinth.com/mod/geckolib/version/qHj5WJHI ; https://www.curseforge.com/minecraft/mc-mods/geckolib/license
- TaCZ: https://github.com/MCModderAnchor/TACZ/releases ; https://github.com/MUKSC/TACZ-1.21.1 ; https://www.curseforge.com/minecraft/mc-mods/tacz-npcs ; https://modrinth.com/project/tacz-customnpcs
- Taterzens: https://www.curseforge.com/minecraft/mc-mods/taterzens ; Player2: https://www.curseforge.com/minecraft/mc-mods/player2npc/license

## 2. Comparación de enfoques
Puntuación analítica (1=bajo, 5=alto), no benchmark. Peso: control IA 35%, integración servidor 20%, extensibilidad 20%, rendimiento previsible 15%, licencia/mantenibilidad 10%. Puntuaciones de integración reflejan plausibilidad documental, no ejecución. Se evita falsa precisión: el total es orientativo.

| Enfoque | Control | Servidor | Extensión | Rendimiento | Licencia/mant. | Total / 5 |
|---|---:|---:|---:|---:|---:|---:|
| Entidad propia + navegación vanilla + FSM | 5 | 4 | 5 | 4 | 5 | 4.65 |
| Entidad propia + SmartBrainLib | 5 | 4 | 5 | 3 | 4 | 4.40 |
| Easy NPC + extensión | 3 | 4 | 3 | 3 | 3 | 3.20 |
| CustomNPCs scripting | 3 | 3 | 2 | 3 | 2 | 2.70 |
| MineColonies adaptado | 2 | 4 | 2 | 2 | 2 | 2.40 |
| Motor de navegación propio desde cero | 5 | 2 | 5 | 2 | 3 | 3.75 |

Criterio: maximizar el control de invariantes con mínimo número de sistemas. La diferencia entre Vanilla y SBL es el costo de integración, no una afirmación de que una sea más rápida en runtime. No hay razón para programar A* propio antes de medir el nativo. Si falla la navegación en terreno plano por colisiones, primero depurar marcadores, dimensiones, `Path.canReach`, rutas parciales y recuperación; si falla de forma sistemática, ensayar un adaptador de grafo local y luego biblioteca, con la misma suite.

## 3. Arquitectura implementada en código fuente

- `Rules`: FSM sin dependencias, estados prioritarios de incapacitación, huida/retirada, advertencia/cobertura/exposición/recarga, rutina; `Incident` controla un incidente; `RouteWatch` detecta ausencia de movimiento; `AlertGate` deduplica; `HelpEvent` valida receptor virtual.
- `LabLayout`: geometría del recinto, refugios, marcadores. Permite pruebas puras de conectividad de cuadrícula sin simular Minecraft.
- `StreetNpc`: subtipo de `PathfinderMob` sin goals competidores, atributos, rol persistido en NBT y filtro de daño. No usa FakePlayer, ni identidad de cuenta real. La salud está en la entidad y la política en `Actor` del controlador.
- `StreetRuntime`: estado por nivel, reloj activo, navegación, percepción y autoridad del servidor. El cliente nunca calcula daño, munición ni incidentes. `ServerTickEvent.Post` evalúa cada actor cada 10 ticks con desplazamientos 0/3/6; las comprobaciones de inicio de incidente se hacen cada 10 ticks. Cada actor consulta la ruta nativa solo bajo presupuesto explícito de dos solicitudes `createPath` por tick del distrito. Eso no incluye recalculados internos vanilla; medirlos antes de escalar.
- Proyectil ficticio: segmento de 1.4 bloques/tick, trazado de bloques y primera entidad viva mediante AABB. Antes de emitir se revalida rival, distancia, visibilidad y trayectoria; en vuelo se vuelve a comprobar colisión y zona. Civil/jugadores bloquean la trayectoria sin recibir daño. Un disparo no consume munición hasta la confirmación del servidor. Se usan partículas END_ROD como visualización; no es una entidad de proyectil registrada y el daño usa fuente genérica de mob. No se copia un mod de armas. La colisión es deliberadamente conservadora si pared y blanco coinciden en un mismo segmento.
- Cobertura: dos marcadores ordenados por distancia, ocupación y reserva exclusiva, raycast contra la última posición ocular observada; prueba de alcanzabilidad, ventana cubierta 60 ticks y exposición 40 ticks sincronizadas para hacer observable el primer ensayo. No se usa posición actual oculta para seleccionar cobertura. Durante pérdida de visión se usa estimación de memoria, no seguimiento por paredes; al disparar siempre requiere visión real. Si no hay cubierta, retirada. La validación periódica se cachea 40 ticks; si el entorno cambia entre muestras, el disparo vuelve a verificarse. No existe selección geométrica automática de posiciones.
- `ClientEvents`: renderer humanoide provisional con modelo y textura vanilla, sin assets externos redistribuidos; nombre permite distinguir NPC. No hay gestos o poses especiales. La separación `Dist.CLIENT` pretende impedir carga de clases gráficas en servidor; aún por verificar en arranque dedicado.
- `status`, logs CV y `fixture`/`probe`: comandos OP 2; los fixtures son escenarios manuales con teleportación explícita y parada del reloj. `reset` reconstruye solo las identidades de prueba (no repara paredes). No hay acciones de usuario no autorizadas.

## 4. Trazabilidad frente al GDD 01
| Regla GDD | Realización fuente / pruebas offline | Estado juego |
|---|---|---|
| 3 NPC; calle 32×24 | layout, registro y setup, BFS 2D | Pendiente |
| Rutina civil y patrullas | 3 rutas marcadas; FSM trabajo/patrulla | Pendiente |
| Vista 16, ruido 12 | adaptador LOS y evento posicional; umbrales fuente | Pendiente |
| Memoria 8 s, persecución 12 s / 24 bloques | `remembers`, `pursuit`, test de umbrales | Pendiente |
| Huida civil y espera 20 s | FSM, temporizadores verificados en Java | Pendiente |
| Aviso 5 s, incidente único y cooldown global 120 s | política `Incident`, tests | Pendiente |
| 6+12 munición, 2 s recarga, 1 s intervalo, 4 HP | política y autorización offline; daño y raycast fuente | Pendiente |
| Cobertura libre y alcanzable | marcadores, geometría estática y reserva; movimiento real no comprobado | Pendiente |
| Retirada ≤30% o sin munición; reposo 30 s / reposición 60 s | FSM y adaptador; temporizadores offline | Pendiente |
| Alerta ≤24, cooldown 45 s, no crear aliados | evento de receptor virtual con datos sintéticos, gate y tests; no NPC extra | Pendiente |
| Sin progreso 5+5 s / espera 10 s | watchdog y tests; ejecución real pendiente | Pendiente |
| Incapacitado sin botín, retorno 120 s | discard y respawn en punto seguro, autorización offline | Pendiente |
| Reloj activo sin forzar chunks | presencia jugador + checks chunk, rebind UUID si vuelve a cargar | Pendiente |
| Rendimiento y log | contador decisiones/rutas, p95 duración controlador | Pendiente |

## 5. Evidencia producida y bloqueo

`evidence/core-tests.txt`: salida real de `javac --release 21` y ejecución de `RulesTest`, 59/59 controles. Incluye 504 combinaciones exhaustivas de la política de disparo y cinco comprobaciones geométricas estáticas. No se simularon entidades Minecraft, colisiones vanilla, network ni FPS.

`evidence/syntax.txt`: el parser del JDK aceptó la gramática de 7 archivos Java, sin resolución de clases. No equivale a compilación de adaptador.

`evidence/environment.txt`: Java/Javac 21.0.12.1 disponibles. `gradle --version` devuelve código 127. DNS de `maven.neoforged.net` y `services.gradle.org` falla (`curl` 6). `javac` de todos los archivos, sin dependencias, falla por paquetes Minecraft/NeoForge ausentes; código 1. No es diagnóstico de compatibilidad de tipos porque falta el classpath. Por eso no se generó JAR NeoForge, no se arrancó servidor ni cliente, no se midieron TPS/MSPT. No hubo test multijugador real.

### Decisiones provisionales y limitaciones

1. Recinto fijo sobre Y=100 para evitar destruir un mundo; 3 paredes de altura y límite perimetral. Planta baja únicamente. `setup` exige espacio vacío; `reset` es destructivo solo para los NPC del laboratorio. No se prueba navegación por escaleras, puertas, interiores ni zonas privadas.
2. La rutina civil es rondar marcadores, no extraer chatarra; bandas recorren su mitad. Fases de día y agenda completas se difieren. `arm` habilita el experimento después de observar paz; no es condición de juego definitiva. Las zonas verdes son refugios simplificados.
3. Daño externo, incluso jugadores, bloqueado en este laboratorio; `wound`, `ammo` y `down` permiten forzar estados reproducibles. No hay PvP, reputación ni permisos sociales completos. El civil no tiene reacción a daño real porque se protege de todas las fuentes; responde a vista/ruido. Los temporizadores de recuperación son ticks activos, no segundos de reloj si TPS cae.
4. Identidad lógica por rol durante la ejecución y rol en NBT. Incapacitación sustituye el UUID físico por uno nuevo al reaparecer; la identidad lógica C/A/B se conserva en memoria. La autoridad no persiste reloj, munición, estado de incidente ni bajas a disco. Tras reinicio es obligatorio `reset`, fase 1 debe resolver persistencia y deduplicación transaccional. En descarga se intenta reatar el UUID y se pausa ante ausencia, no se spawnea copia automática; esto no fue comprobado. En una fuga de recinto, el comando no garantiza limpiar entidades fuera del volumen; usar mundo exclusivo, no producción.
5. No virtualización, no 17 NPC, no benchmark de 30 min. La percepción en juego se restringe a los tres roles registrados y jugadores solo como bloqueadores. Dos jugadores no deberían alterar estado lógico por tener un solo controlador; eso es una hipótesis verificable, no una prueba. `runtimeP95us` es tiempo del controlador sobre las últimas 1200 muestras, excluye navegación interna y todo el resto del tick. El benchmark completo requiere medición de servidor.
6. La alerta virtual usa receptor configurado a distancia 8 con misma facción y disponibilidad verdaderas. El núcleo verifica rechazo en casos negativos; no hay red social física ni capacidad de elegir un aliado real. Un cuarto NPC aislado opcional no se implementó.
7. Riesgos de implementación no resueltos: firmas/API específicas del NeoForge elegido, asignación de atributos y render, creación real de rutas, giros de navegación, contacto por colisión, discontinuidad de cobertura al cambiar marcador, ritmo de combate, protección ante bloques dinámicos y duración del ensayo. La revisión documental no los elimina.
8. La licencia del código experimental se dejó como derechos reservados provisionalmente; no se adoptó por cuenta del usuario una licencia libre para el MMO. No se copiaron archivos de terceros ni se redistribuyen recursos de Minecraft. Elegir licencia de distribución más adelante con autorización expresa.

## 6. Próxima puerta de decisión
Ejecutar la matriz de `PROTOCOLO_MINECRAFT.md`. Si falla compilación, resolver errores de API antes de evaluar diseño. Si las rutas de planta baja fallan de forma sistemática, no avanzar a fase 1. Si navegación funciona y combate no produce alternancia observable, ajustar ventanas de exposición/velocidad, posiciones y reservas; no compensar con teletransporte ni conocimiento a través de paredes. Registrar cada corrección y repetir los controles Java y Minecraft. Solo después de evidencia en servidor dedicado con dos clientes es razonable decidir avanzar al censo de 17 NPC; el objetivo GDD de 19 TPS/p95 ≤50 ms con 17 NPC pertenece a pruebas posteriores.
