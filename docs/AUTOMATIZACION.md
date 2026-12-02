# Validación técnica del modpack

Minecraft Java 1.21.1, NeoForge 21.1.267 y Java 21. Las pruebas de servidor verifican reglas, entidades, navegación y persistencia; no equivalen a una sesión multijugador ni a una inspección visual. Consultar la CI del commit exacto y sus artefactos. Conservar la suite de regresión y distinguir pruebas independientes, compilación, GameTests y pruebas de cliente. Ejecutar localmente `bash test-core.sh` y `bash gradle-local.sh build runGameTestServer --stacktrace` (en Windows, los scripts PowerShell equivalentes). Mantener versiones y licencias verificadas, mundos desechables y credenciales fuera del repositorio. No introducir gastos ni publicar una versión sin aprobación. El GDD conserva las decisiones de diseño.


## Consolidación 2026-12-02
Desarrollo únicamente en main. Las validaciones automáticas se limitan a cambios relevantes en main y PRs hacia main. Los perfiles baseline, experimental (identificador histórico de FramedBlocks) y tacz-evaluation verifican el mismo código, no son versiones del juego. Las pruebas independientes requieren JDK 21 y Python 3.11+. Ejecutar `python tools/run_core_tests.py` en cualquier plataforma o los wrappers test-core. Ver [CI_RECOVERY.md](CI_RECOVERY.md). No introducir gastos ni eliminar refs históricos por defecto.
