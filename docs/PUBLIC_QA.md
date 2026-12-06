# Preparación de QA público · NEON DISTRICT

El propietario autorizó la opción de hacer público temporalmente el repositorio para recuperar los runners estándar. Este commit prepara la configuración; no modifica la visibilidad, no supone autorización de redistribución de dependencias ni de una licencia general, y no constituye una publicación de versión jugable.

## Estado de revisión previa
- Base revisada: 190df49ba040c67848f08f5c748777c125846c32, 562 entradas del árbol principal (sin truncamiento), 38 imágenes versionadas; no se detectaron nombres de archivo típicos de credenciales, claves privadas ni archivos comprimidos en ese árbol. Es una inspección de nombres, no una auditoría de contenido ni de secretos.
- Existen 25 ramas, incluidas ramas históricas. No se ha escaneado todo su historial, todos los blobs, tags, comentarios, registros de Actions ni artefactos históricos. El endpoint de tags no fue accesible; releases visibles: ninguna. No hay licencia general detectada en metadatos. Existen avisos y licencias MIT, CC0 y LGPL/GPL de recursos de terceros; conservarlos. La procedencia y derechos de todos los recursos históricos no están certificados. TaCZ tiene restricciones específicas de recursos; no publicar paquetes.
- La conexión actual no ofrece cambio administrativo de visibilidad, administración de secretos ni acceso completo para una auditoría histórica. No borrar ramas ni reescribir historial como sustituto de esta revisión.

Antes de hacer público: verificar historial y ramas, datos personales, credenciales (rotar cualquier credencial encontrada), Issues/PR, artefactos/logs históricos y licencias de cada recurso; revisar colaboraciones y ajustes de Actions. Si no se puede comprobar el historial, considerar un repositorio público nuevo con snapshot auditado del árbol actual y preservar el repositorio original privado. No usar un repositorio público como proxy para compilar fuentes privadas.

## Activación y límites
1. Tras la revisión, propietario: Settings > General > Danger Zone > Change repository visibility > Make public. El histórico de Actions y logs quedará visible. Cualquier copia o fork puede permanecer público tras volver a privado. No aumentar presupuesto ni introducir datos bancarios.
2. Comprobar que GitHub muestra Public; verificar la conexión con el repositorio.
3. Ejecutar CI runner diagnostic (runner-smoke.yml), un trabajo mínimo sin checkout. Solo después de un éxito iniciar validación de baseline en main y resolver el primer error real.
4. Los commits de main con [nd-qa] solicitan baseline; [nd-qa-full] solicita integración headless. Sin marcas no se asigna runner. En público no se exige ND_AUTO_QA ni se aplica el contador de cuota privada. Si se vuelve a privado, el contador y el opt-in siguen vigentes. No hay ejecuciones por PR ni pull_request_target. El flujo de TaCZ permanece manual, serializado con la validación principal; el runner aislado queda restringido a repositorio privado.
5. Mantener ubuntu-latest estándar, permisos de lectura, credenciales de checkout no persistentes, presupuestos en cero y no usar runners de pago. No superar políticas y límites de GitHub.
6. En público, el workflow principal omite exportaciones y cargas de artefactos; TaCZ conserva la prueba de empaquetado local en el runner y los controles de cliente, pero no publica artefactos. Los logs públicos son inherentes al servicio. No insertar secretos, datos personales ni fuentes privadas en ellos. La entrega descargable requiere revisión de derechos independiente.
7. Recuperación: baseline, headless, prueba de cliente TaCZ, posteriormente multijugador. Mantener los 112 marcadores comunes y los extras; no declarar estable sin pruebas reales del SHA.

Fuentes:
https://docs.github.com/en/actions/concepts/billing-and-usage
https://docs.github.com/en/repositories/managing-your-repositorys-settings-and-features/managing-repository-settings/setting-repository-visibility
https://docs.github.com/en/authentication/keeping-your-account-and-data-secure/removing-sensitive-data-from-a-repository
https://docs.github.com/en/site-policy/github-terms/github-terms-for-additional-products-and-features
