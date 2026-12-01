# Preflight multijugador: paridad de mods

Utilidad independiente, Python 3.11+, sin descargas, sin dependencias externas y sin ejecutar archivos JAR. Compara el directorio mods real de cada instalación por modId de META-INF/neoforge.mods.toml y SHA-256 del JAR completo. Nombres de archivo diferentes no son un conflicto si los bytes son iguales.

Desde la raíz:

    python tools/check_mod_parity.py "C:/cliente/mods" "C:/servidor/mods" --require calleviva

Para un perfil que realmente incluya TaCZ, añadir --require tacz una vez verificado el ID del mod en el JAR instalado. Las opciones --client-only MOD_ID y --server-only MOD_ID solo deben usarse con mods de lado exclusivo verificados independientemente. No pueden ocultar divergencias de un mod compartido, ni exceptuar parcialmente un JAR con varios IDs. Una excepción no utilizada falla. Repetir opciones para varios IDs.

Salida JSON con inventario compartido, excepciones y errores. Código de salida 0 únicamente cuando existe al menos un mod compartido idéntico, se verifican todos los IDs requeridos y no hay errores. No modifica ninguna instalación.

Pruebas sintéticas:

    python -m unittest discover -s tools -p test_check_mod_parity.py -v

No garantiza compatibilidad de API, dependencias transitivas, JARs embebidos, configuraciones, gunpacks externos, licencia, integridad de todos los recursos ZIP, ni funcionamiento del juego. Los JARs sin metadatos NeoForge esperados se rechazan deliberadamente: revisar antes de adaptar el inspector a otros loaders. Complementa, no sustituye, prepare_modpack.py, GameTests, verificación de configuración y prueba real de conexión de dos jugadores.

Base recuperada 23d4582 (30 noviembre). Rama aislada para facilitar incorporación posterior sin tocar main ni las dos ramas de agentes; la fase reciente del arsenal no estaba disponible en la vista del repositorio al crear este incremento.
