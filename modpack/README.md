# NEON DISTRICT · modpack reproducible
**Única rama oficial: main.** Los perfiles de compatibilidad son matrices de dependencias del mismo código. El identificador histórico `experimental` corresponde únicamente a FramedBlocks, no a otra versión de desarrollo. TaCZ conserva su perfil técnico aislado hasta validar dependencias y cliente.
Un repositorio: código propio (Gradle/NeoForge), adaptadores, perfiles de dependencias, configuraciones, recursos y escenarios originales. No descargar ni versionar jars de terceros en Git. No publicar el pack ni redistribuir assets sin autorización.

## Perfiles
- `baseline`: nuestro mod, sin externos. Protege el trabajo existente.
- `experimental`: primer candidato FramedBlocks 10.6.3 (Minecraft 1.21.1, NeoForge, cliente/servidor). No está aprobado todavía; su carga y regresiones deben comprobarse en CI. Fuente inspeccionada: https://github.com/XFactHD/FramedBlocks/tree/fc168aa25a428f798c8f07ee3da32357f2dd7573 ; licencia LGPL-3.0-only, versión publicada https://modrinth.com/mod/framedblocks/version/5g0Yxvfb. La rama inspeccionada declara NeoForge 21.1.205+; no se acredita equivalencia binaria fuente/JAR.
Los perfiles JSON fijan IDs de versión (no latest), función y licencia. El resolver obtiene metadatos del API oficial, verifica plataforma, dependencias obligatorias, SHA-1/SHA-512, tamaño y metadatos de mod. El hash obtenido se registra en resolved.json; todavía no se ha comprobado independientemente el checksum de la primera descarga. Agrega sha512 al manifiesto después de verificarlo; no cambies hashes para ocultar fallos.

## Ejecutar (Java 21, Gradle 9.2.1, Python 3.11+)
Desde raíz:
```bash
python tools/prepare_modpack.py experimental
gradle --no-daemon build
gradle --no-daemon -PpackProfile=experimental runGameTestServer
gradle --no-daemon -PpackProfile=experimental runClient
python tools/prepare_modpack.py experimental --export-jar build/libs/cyberspace-0.1.0-spike.jar
```
En Windows usar python o py -3, y gradle-local.ps1 si no hay Gradle. El perfil experimental usa runs/pack-experimental. Nunca abrir un mundo importante con un perfil experimental. Para baseline, gradle runGameTestServer y gradle runClient (sin propiedad). Prepara baseline antes de exportarlo. Los .mrpack privados se generan bajo build/modpack/<perfil> y se pueden importar en un launcher compatible; los mods externos se descargan de origen mediante su índice, no se empaquetan. El JAR propio se incluye como override.

Las configuraciones y recursos curados pueden colocarse en modpack/overrides/<perfil> para exportación. Aún no se copian automáticamente al run de desarrollo: si un experimento depende de ellos, implementar una preparación controlada del run antes de afirmar que se probaron. Los mundos son desechables; no guardar datos de cuentas o credenciales. No se acepta EULA en nombre del usuario ni se cambia autenticación del servidor.

## Investigación / integración
Explorar libremente armas, NPC, economía, cyberware, RPG, entorno, recursos. Evaluar primero vanilla/configuración, luego mod existente, adaptación por API o código propio según necesidad. Candidatos no equivalen a dependencias aprobadas. Crear nuevos perfiles y módulos cuando aporten valor. Mantener una matriz de versiones, licencia, lado, pruebas y conflictos. Resolver versiones incompatibles antes de incorporar otro mod. Validar presencia en NeoForge con runtime_pack_loaded y agregar GameTests que prueben cada interacción funcional real. Una prueba de carga no certifica un mod ni el pack completo.

## CI y límites
El workflow existente añade resolución, GameTests en perfil experimental y exportación privada. Los logs y resolved.json aportan evidencia; no declarar éxito hasta comprobar el run. No es aún un servidor MMO persistente ni una prueba visual o de dos jugadores. No se ejecuta Minecraft de forma continua: los cambios relevantes en main o PRs hacia main disparan ensayos acotados. Las tareas antiguas de agentes se mantienen retiradas. Vigilar minutos de GitHub Actions; no autorizar cargos nuevos.

## Prueba privada TaCZ
`python tools/prepare_modpack.py tacz-evaluation` fija la dependencia oficial. El CI aislado exporta un .mrpack con configuración explícita, junto al mapa independiente generado en ese mismo perfil y la guía PLAYTEST.md dentro de `neon-district-private-playtest.zip`, sólo tras regresiones y cliente gráfico. Importar en instancia limpia. El perfil no incluye arte rechazado como gunpack, ni recursos adicionales sin revisar. Para una prueba local, copia `modpack/overrides/tacz-evaluation/config/neon-district-arsenal.json` a config de la instancia; los parámetros de Gradle son sólo para desarrollo. `/districtcombat readiness` comprueba índices disponibles; `/districtcombat inspect` informa de estado RPG real del equipo. El archivo de evaluación no es todavía un release de producción.
