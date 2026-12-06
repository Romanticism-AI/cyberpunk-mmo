# NEON DISTRICT — política de desarrollo oficial

- Rama oficial única: `main`; no utilizar antiguas ramas `experiment/*`, `phase0/*` ni `work/*` para desarrollo nuevo. Conservar sus refs para auditoría y recuperación de diferencias concretas. No reactivar automatizaciones retiradas. Una PR corta dirigida a main puede revisarse si hace falta; no mantener versiones paralelas del juego.
- Base técnica: Minecraft 1.21.1, NeoForge 21.1.267, Java 21, Gradle 9.2.1. Namespace cyberspace, una economía persistente, mismo código en perfiles de compatibilidad. No publicar ni autorizar cargos, dependencias o redistribuciones sin aprobación.
- Prioridad actual: diagnóstico de runner, CI ejecutable, compilación, GameTests, cliente y multijugador; después nuevas funcionalidades. No confundir error de infraestructura con error de compilación. Nunca eliminar un test, alterar un marcador o bajar requisitos reales para obtener un verde falso.
- Antes de editar: leer HEAD de main y resultados CI del SHA exacto. Cambios atómicos con lease `expected_sha` y sin force push. Registrar cambios, pruebas realmente ejecutadas, errores y bloqueos. No contar una revisión como avance de código.
- Las diez suites Java independientes son declaradas en `tools/core-test-manifest.json`; todo nuevo test debe incorporarse. Los marcadores obligatorios de GameTests están en `tools/gametest-markers.json`. No duplicar listas entre perfiles ni omitir pruebas de regresión.
- Reglas actuales: docs/ECONOMY_PROGRESSION_V2.md, docs/RESOURCE_ECOLOGY_V4.md y demás documentos del sistema. El GDD 02 de 30 de noviembre es una referencia histórica de diseño; las decisiones implementadas después prevalecen en balance y arquitectura.
- Mantener el trabajo de Militech, Trauma Team, Chatarreros, Quimiobarones, economía y profesiones dentro del mismo distrito; distinguir simulación, evidencia ejecutada y propuestas. Los nombres de franquicias son de trabajo, no una autorización de distribución.

## Criterios de evidencia
`ND_CORE_PASS` certifica solamente ejecución de las suites Java independientes. `ND_GAMETEST_PASS` exige el conjunto de marcadores del perfil y un proceso Gradle exitoso. Capturas, navegación, cliente y multiplayer necesitan sus propios controles. Nunca afirmar compilación ni funcionamiento de un mundo solo por comprobar hashes, inspeccionar código o ejecutar reglas puras.

## Cuota y ejecución externa
No activar compilaciones por cada commit. Mantener GitHub Actions de compilación y TaCZ manuales, presupuesto adicional cero y herramientas de validación independientes de proveedor. No usar CircleCI. No contratar servicios ni instalar agentes en el PC del propietario. El propietario autorizó considerar la visibilidad pública temporal para desarrollo; la transición requiere auditoría y cambio administrativo por el propietario. No publicar paquetes ni conceder licencias nuevas sin autorización. Antes de adoptar otro proveedor comprobar disponibilidad real, coste, seguridad y ejecución de NeoForge. No declarar pruebas aprobadas sin evidencia real del SHA.


## Recuperación 2026-12-06
Aplicar docs/QA_RECOVERY.md. Oracle descartado. No ejecutar workflows por cada commit. La automatización por hitos requiere ND_AUTO_QA=enabled y marca explícita, y queda desactivada por defecto. No utilizar marcas mientras Actions esté bloqueado. Mantener cero presupuesto. No reducir cobertura ni declarar estable sin ejecución del SHA.


## Transición de visibilidad
Ver docs/PUBLIC_QA.md. La política de cuota privada permanece intacta si el repositorio vuelve a privado. Para repositorio público, se admiten únicamente validaciones deliberadas de main, sin PR externas, sin runner propio, sin exportación canónica pública y sin publicación de artefactos descargables hasta revisar derechos. No afirmar que la transición se ha realizado hasta verificar visibilidad y runner.