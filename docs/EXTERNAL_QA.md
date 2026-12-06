# Validación externa privada · NEON DISTRICT

Estado: configuración preparada, pendiente de autorización de la cuenta y primera ejecución real. No hay un resultado CircleCI todavía. Se conserva main como única rama oficial. No se habilita acceso a un PC personal.

## Activación única del propietario
1. Abrir https://app.circleci.com/ y crear/seleccionar una organización Free, no Performance ni trial de pago. Comprobar 30.000 créditos incluidos y no introducir medios de pago.
2. Crear un proyecto con integración **GitHub App** (no OAuth clásico, que no expone pipeline.git.commit.subject). Autorizar solo Romanticism-AI/cyberpunk-mmo. No conceder acceso a otros repositorios. Seleccionar el archivo existente .circleci/config.yml en main; no generar otra rama ni sobrescribir configuración.
3. Configurar trigger de push a main. No activar schedules, PRs ni auto-reruns. El YAML filtra los commits normales antes de asignar una máquina.
4. Para el primer ensayo, Trigger Pipeline en main: validate=true, scope=baseline. Alternativamente se ejecuta con un commit cuyo asunto contiene [qa]. La integración GitHub App es requisito explícito de los filtros.
5. Habilitar estados de commits o CircleCI Checks, si está disponible. Confirmar que el enlace de detalles aparece en GitHub. No compartir tokens personales. Los logs son privados; si no están accesibles mediante la conexión existente, el propietario puede compartir solo el log de fallo o summary.json, nunca toda la cuenta.
6. Revisar Plan > Usage y confirmar Free. No habilitar recarga, planes de pago ni créditos adicionales. Si se agota la cuota, se detiene la ejecución hasta su renovación.

## Estrategia de consumo
Máquina Ubuntu 24.04 medium (2 CPU / 7,5 GB, 10 créditos/min según lista de precios del 2026-10-08). Los 30.000 créditos equivalen teóricamente a 3.000 minutos de esta máquina antes de transferencia, storage y overhead. No se promete un número de compilaciones: medir la primera ejecución. No hay caché persistente de CircleCI en esta primera configuración para controlar almacenamiento. Los artefactos son únicamente evidencias, no paquetes redistribuibles.
- Commit ordinario: no asigna máquina.
- [qa]: core + assets + build + GameTests baseline con 112 marcadores. Límite del proceso 40 minutos.
- [qa-full]: todo lo anterior + FramedBlocks y TaCZ headless. Límite del proceso 75 minutos.
- validate=true con scope=core/baseline/headless permite prueba manual. No disparar ambos proveedores para el mismo SHA.
- GitHub Actions phase0 y TaCZ pasan a workflow_dispatch únicamente; mantienen sus pruebas completas. El smoke de runner conserva su disparador específico.
- No ejecutar más de una validación a la vez. Al primer fallo, corregirlo antes de solicitar otra corrida. Usar presupuesto GitHub cero.

## Criterio de entrega
Una compilación baseline aprobada no certifica TaCZ, cliente ni multijugador. Antes de entregar un paquete jugable, obtener GameTests completos para el SHA, validación del cliente y empaquetado privado mediante el workflow TaCZ existente u otra ejecución equivalente. Automatizar pruebas de rutas, censo, comercio y rutina, además de auditoría de inmovilidad y rutas bloqueadas. Las futuras pruebas de auditoría aún no se han implementado; no presentar como funcionalidad probada.
El director creativo evalúa sensaciones, narrativa, estética y juego; no debe perseguir NPCs ni comprobar contabilidad manual.

Fuentes oficiales:
https://circleci.com/pricing/
https://circleci.com/pricing/price-list/
https://circleci.com/docs/guides/orchestrate/pipeline-variables/
https://circleci.com/docs/guides/integration/github-apps-integration/
https://circleci.com/docs/guides/integration/status-updates/

## Private result channel (issue #26)
The GitHub connector returned HTTP 403 for combined commit status reads on 2026-12-06. A private QA issue now exists at https://github.com/Romanticism-AI/cyberpunk-mmo/issues/26. CircleCI calls tools/publish_qa.py after the validation step, even on ordinary step failure. The report is bound to the checked-out SHA and scope; incomplete or absent evidence is never a pass. If no token is configured, it only prints a report in CircleCI. The bridge cannot report machine allocation failure, cancellation or failures before checkout, and has not yet been exercised against the live CircleCI/GitHub API.

Only after the Free pilot runs, and with explicit owner authorization, use a short-lived fine-grained GitHub personal access token restricted to this repository, Issues: read/write (plus mandatory Metadata read). Do not grant Contents, Actions, Administration or other write permissions. This permission does allow modifying other issues in this repository; not just #26. Save it directly in CircleCI Project Settings > Environment Variables as ND_QA_REPORT_TOKEN. Never share in chat, commit it, put it in a command line, or send screenshots of the token. Revoke if the integration is no longer needed. The QA command excludes the token from the validation subprocess; project configuration is still trusted code with access to CI secrets, so use only trusted main and do not enable fork secrets or PR jobs. Logs stay private; only bounded diagnostic excerpts are copied, with best-effort redaction, not a security guarantee. Avoid other credentials in the environment. No live token has been created, read or configured here.

Local fixture tests of the exact reporter source: six tests pass (three scopes, partial/wrong SHA/nonzero exit/no evidence rejected, bounded redaction). No live POST test yet. Test command: python3 -m unittest discover -s tools -p 'test_publish_qa.py' -v.
