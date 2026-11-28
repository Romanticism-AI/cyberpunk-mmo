# Validación continua: incremento 0.1-CI

La fuente original permanece sin cambios en la otra entrega. Este paquete añade un workflow, una configuración `gameTestServer` y 3 GameTests iniciales. No contiene un JAR compilado, ni una ejecución de Minecraft demostrada. La lógica StreetRuntime permanece intacta. El código de prueba y plantilla están en main para simplificar el spike; antes de publicar separar a un mod/source set de pruebas.

## Puesta en marcha una sola vez
1. Crear un repositorio privado en GitHub, habilitar Actions, fijar límites de gasto y subir el contenido completo de esta carpeta incluyendo `.github/` (no la carpeta padre). No subir `build/`, `.gradle/`, `runs/`, ni credenciales. Alternativamente, usar runner propio con las dependencias necesarias.
2. Abrir Actions > Phase 0 - NeoForge validation. El push dispara el flujo. También se puede iniciar con Run workflow.
3. Compartir/conectar el repositorio a ChatGPT con permisos mínimos suficientes para código y resultados de Actions. Los permisos de escritura de archivos/workflows dependen de la conexión. No se presupone que estén concedidos. Si falta escritura, usar un flujo de commit/PR autorizado por el usuario.
4. Consultar logs y el artefacto `phase0-evidence-<run_id>` para cada ejecución. Solo si compilación, GameTest y el control de tres marcadores pasan se acepta este primer nivel. Incluso entonces no se acepta todavía la fase 0.

## Qué se comprueba
- registered_entities: aparecen tres entidades propias, atributos, roles e identidades distintas, sobreviven 20 ticks.
- wall_visibility: visión bidireccional en espacio abierto, bloqueada por pared real.
- actual_navigation: ruta nativa válida y desplazamiento físico hasta destino al otro lado de pared intacta.
- El workflow ejecuta pruebas Java, build y servidor GameTest; conserva logs y artefactos aun ante fallo. Controla los tres marcadores para evitar falso positivo por no descubrir pruebas. Límite de 30 minutos, artefactos 7 días, concurrencia por referencia. Se requiere revisar el consumo de Actions y las acciones de terceros antes de usar en producción. No hay credenciales ni exposición de servidor público.

## Qué NO se comprueba todavía
El controlador StreetRuntime depende de jugadores reales próximos y de coordenadas fijas. Las tres pruebas usan entidades aisladas, no la calle completa ni el controlador. Para la siguiente ampliación: parametrizar origen y reloj/presencia inyectable únicamente en tests, ejecutar el controlador real en escenarios GameTest y comprobar secuencias mediante trazas, después probar dos clientes en servidor dedicado. Los jugadores simulados no prueban transporte de red ni renderizado. El perfilado MSPT/TPS y las grabaciones de un cliente son una tercera capa, no sustitutos de GameTest. Revisar la licencia de cada artefacto de terceros antes de incorporarlo. 

## Reproducción fuera de GitHub
`bash test-core.sh` y `bash gradle-local.sh build runGameTestServer --stacktrace`. En Windows usar `gradle-local.ps1` con los mismos argumentos. Si el runtime exige una aceptación de EULA, debe realizarla el operador tras leer los términos; no se automatiza su aceptación en nombre del usuario.

## Evidencia de esta entrega
No se ha ejecutado el workflow remoto. Las pruebas puras y sintaxis pueden verificarse localmente; cualquier ejecución de servidor debe acreditarse con logs del runner. La versión de NeoForge y Gradle se conserva del spike original. El artefacto generado por la CI no equivale a un mod validado para producción.

Referencias: https://docs.neoforged.net/docs/1.21.1/misc/gametest/ ; https://github.com/NeoForgeMDKs/MDK-1.21.1-ModDevGradle ; https://docs.github.com/en/actions/tutorials/build-and-test-code/java-with-gradle
