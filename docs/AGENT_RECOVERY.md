# Recuperación de ejecución autónoma — 30/11/2026

Este archivo es infraestructura de recuperación, no progreso funcional. Prevalece sobre el orden de preflight de la carta, no sobre sus requisitos de diseño, seguridad ni pruebas.

1. Resolver HEAD con fetch_commit(repo_full_name, commit_sha=nombre exacto de rama). Alternativa GET https://api.github.com/repos/Romanticism-AI/cyberpunk-mmo/git/ref/heads/<rama sin codificar la barra>. Para árbol padre usar GET /git/commits/<SHA> y leer tree.sha. No GET /branches/work%2F..., no combined_status.
2. Leer solo los archivos necesarios por SHA. Elegir un incremento ejecutable pequeño de la cola; no intentar toda la misión de una vez. Descubrir herramientas y LLAMARLAS en la misma ejecución, no finalizar tras consultar su esquema. No usar informes ni commits vacíos como sustituto.
3. Construir tree sobre tree.sha del HEAD con archivos completos (path, mode=100644, type=blob, content); create_commit con parent_sha=HEAD; update_ref(branch_name exacto, expected_sha=HEAD, force=false); releer HEAD y confirmar SHA. No escribir en main, rama común u otra línea. Ante conflicto releer y reconciliar sin force; ante autorización denegada no buscar atajos.
4. Consultar GET /actions/runs?head_sha=<SHA> después de publicar. No bloquear primera publicación por ausencia de CI o 403 de combined_status. Sin [skip ci] en cambios de código. Si CI pendiente, no hacer otro push hasta resultado para no cancelarla; si falla, corregir antes de ampliar. No inventar validaciones. Mantener baseline y experimental.
5. En ciclos posteriores, leer HEAD y CI del último cambio de código. Un incremento coherente por ciclo. Si la plataforma impide escribir, informar última operación efectivamente llamada y resultado literal, sin afirmar una causa no observada. NO_PRODUCTIVO si no se llamó a escritura sin bloqueo comprobado. No pausar, borrar ni cambiar su propia automatización.
6. No modificar namespace, permisos, costes, workflows ni dependencias por iniciativa propia, salvo marcadores de tests del alcance. No compartir datos privados.

## Cola B
B1: inspeccionar DistrictMap.java, DistrictRoutes.java, DistrictMapGameTests.java y DistrictFactions.java; implementar SOLO instalación mínima Chatarreros con acceso conectado, estación, almacén, marcador y prueba de instalación/conectividad/no colisión, preservando servicios existentes. Si un corte menor de geometría real y prueba es más viable, usarlo.
B2: completar operador/ruta/servicio real de Chatarreros si falta; validar idempotencia y regresiones.
B3: instalación Quimiobarones industrial distinta; después Militech, Trauma Team e incidentes causales según carta B. No editar ledger ni profesiones.
