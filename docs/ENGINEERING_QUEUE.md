# Cola de ingeniería — Distrito 01 (30/11)
GDD y #8 prevalecen. A y B cada hora sin COUNT. Nueva estrategia: bloques de 3–5 mejoras coherentes, no microtareas aisladas. Cada ejecución verifica HEAD/CI, implementa, prueba casos adversos, revisa diff, publica SHA y checkpoint. Si CI pendiente, prepara borrador propio; no cancelar validación. Si bloqueo reparable, corregir; si parte bloqueada, avanzar independientes. Sin gastos, main, Codex o promoción.

## A — Sociedad / experiment/workshop-loop
a9971c9 CI 46431899877 verde, transporte físico central; última ejecución A sin código. Bloque logística profesional: expiración persistente de reserva no recogida; demanda real, presupuesto/capacidad reservados; devoluciones y terminales acotados; status y diálogo; pruebas de dos jugadores, reload, plazo y liquidación. Después proveedores multiemisor y Ada/Mara. No mapa/cyberware. 

## B — Mundo / experiment/district-integration
e4b4663 CI 46428438242 verde: 3 escaleras. Bloque infraestructura: clínica y recepción Trauma Team, después taller Chatarreros/laboratorio Quimiobarones; mobiliario original, estación smithing_table, depósito, acceso, señales; coordenadas y contrato semántico layout.json, pruebas y export. Coordinar en #8; no desplazar estaciones ni programar economía/implantes.

## Central
71cc32e CI 46431290621 verde: 37/37 GameTests por perfil, 17 NPC, 3 incidentes, comercio 64, pánico civil, tres escaleras. PR #16 conserva base estable. PR #17 507e3ca falló por GameTestInfo iterador fastutil tras jornada civil; prueba lease específica pasó. PR #18 407a83b integra a9971c9 transporte y reserva compartida 507e3ca, reemplaza registro anidado de callbacks por fases Runnable en un único onEachTick; CI 46438039194 pendiente. PR #19 ea17bb6 protección ambiental (explosión, pistón, multicolocación, cambios por herramienta, fluidos parciales, pisoteo y mob); CI pendiente. No fusionar hasta validar exacto. Clínica autónoma requiere contrato espacial B, abastecimiento A. Pendiente cliente y multijugador, seguridad de inventarios y H0 revisión formal.

## Actualización 30/11 12:44 CLT
A: b513cd7, CI 46453358679. Reparar si falla; después pedidos multiemisor, custodia y rutas, compatibilidad/migración, interacciones, pruebas. B: f1180f8 CI 46453613114; reparar si falla; después Chatarreros, Quimiobarones y Militech, estaciones y conectividad. Central: 9331723 CI 46453128673; base 407a83b verde 39/39 en ambos perfiles. #8 registra coordenadas C01/T01. Mantener tareas largas, publicar pronto un incremento compilable y continuar trabajo independiente si CI pendiente. No repetir bloques ya publicados ni informes sin código. Integrar solo después de CI exacta. No main.
