# Distrito 01 — Ciclo de supervivencia y progresión (prototipo, no release)
 
**Documento histórico.** Para las reglas vigentes de mochila, guía, niveles y misiones iniciales, consultar [ciclo V3](DISTRICT_PLAY_LOOP_V3.md) y el balance V2. Las cifras de este prototipo no prevalecen.

## Objetivo
Un distrito compacto al estilo de Watson debe proporcionar una campaña local, incidentes y contratos de demanda real, no una sucesión de barras de experiencia. Las afiliaciones son Militech, Chatarreros y Quimiobarones; patrocinador y rival son roles de un contrato, no organizaciones.
 
## Implementación de esta jornada
- Mara muestra una guía personalizada «Tu próximo objetivo» basada en nivel, confianza, encargos completados, estado del mapa y afiliación. Es orientación, no una cadena narrativa nueva ni una fuente de premios artificiales.
- S03 y Q03: acceso por aliado de la organización local o nivel 10 y 12 encargos específicos de Mara. El contador es independiente de confianza histórica y trabajos generales.
- Seis enemigos Chatarreros (recolección compartida, agresivos según afinidad, sin diálogo, letales) y un jefe no farmeable. Respawn individual 120 segundos activos; reconciliación de carga y reserva. Ratas U01 máximo diez y Q03 máximo ocho; cooldown por colonia 60/90 segundos activos y llegadas espaciadas 10 s. Las llegadas no necesitan generar materia orgánica; las heces sí la consumen.
- Viviendas físicas H01-05 a H01-08 y anexos H02/H03 (12 unidades adicionales): asignación automática gratuita a jugadores elegibles N1–5 en zona activa, una sola ayuda por UUID y sujeta a disponibilidad. En N6 empieza gracia de 72 horas reales. Renovación 420 cr/15 días reales, en Vera, sin débito automático. Entrada posterior a N5: 45 cr + 420 cr. Desalojo por vencimiento, reubicación de ocupante si está cerca, stash personal 27 espacios sellado hasta nueva asignación. Si el barril previo contiene materiales que no caben en el stash, no transferir la vivienda hasta reconciliar; no pérdida intencional de contenidos. No es crash-atomic entre archivos de mundo y SavedData. Capacidad total al vincular H02/H03: 16 jugadores y cuatro civiles adicionales; vivienda sujeta a disponibilidad.
- Inventario experimental: activar como OP `/district inventory_enable` solo en copia desechable. Nueve espacios generales de barra rápida; mochila 85 cr en Vera (consume dos chatarra del stock comercial), equipamiento de espalda independiente, contenedor separado de nueve slots, sin apilar capacidad. Equipamiento y mano secundaria conservados. Mixins de colocación y selección de espacios, capacidad autoritativa de servidor y sincronización cliente; transacciones InventoryOps respetan capacidad; excedentes por retirada de bolsa o escrituras externas se recolocan o se dejan como objetos, no se eliminan intencionalmente. Modelo provisional bundle vanilla, interfaz de candados y representación 3D vestible pendientes. Tecla K para abrir; clic derecho para equipar; /district backpack unequip para retirar.
 
## Referencias y límites de auditoría
- Restricted Inventory, MIT: https://github.com/CoolerProYT/Restricted-Inventory — README explica restricciones por slot, sincronización y hooks Slot#mayPlace / Inventory#addResource. No se obtuvo contenido de los archivos fuente internos durante esta sesión (rutas web/GitHub API inaccesibles); no se copió código.
- Tight Pockets, MIT: https://www.curseforge.com/minecraft/mc-mods/tight-pockets — NeoForge 1.21.1, hotbar de inicio, mochilas por filas, recolocación al quitar la bolsa. Enlace al repositorio no resoluble; no incorporar su JAR sin auditoría.
- Mappings 1.21.1: https://mappings.dev/1.21.1/net/minecraft/world/entity/player/Inventory.html — getFreeSlot, getSlotWithRemainingSpace, add. Implementación propia, no redistribución de código externo.
 
## Campaña propuesta, misiones concretas
| Tramo | Encargo | Contratante | Objetivo verificable | Motivación |
|---|---|---|---|---|
| N1–3 | Un techo prestado | Vera | asignación, primer abastecimiento de comida y agua, conocer stash | hogar y supervivencia |
| N1–4 | Taller sin repuestos | Mara/Taro | completar suministros y transporte físico existente | créditos, confianza, herramienta |
| N3–5 | Hambre bajo la calle | Ivo | entregar carne del alcantarillado / proteína, cocinar según demanda | acceso a alimentación y caza |
| N4–6 | Primer encargo armado | Taro | comisión de arma compatible y munición con materiales reales | equipo, no premio genérico |
| N6–9 | La cuenta de Vera | Vera | pagar renta, mochila opcional, recuperar materiales | presión económica y logística |
| N6–9 | Después del tiroteo | Militech/Mara | retirar residuos de incidente real / futura escolta | legitimidad, reputación |
| N10+ | Tierra de nadie | jefe S03 | expedición y entrega de material extraído realmente allí | T3 y afinidad |
| N10+ | Bajo el agua verde | vigía Q03 | cazar mutantes, extraer sustrato, entregar material | comercio biotecnológico |
| N10+ | Una decisión propia | Mara | alianza voluntaria y encargos de organización | especialización y cyberware |
 
Las misiones de tabla son diseño: varios objetivos usan servicios existentes, pero no existe aún la cadena guionizada con estados y recompensas. Añadir una nueva campaña con identificadores, precondiciones, persistencia, reserva por UUID, no duplicación y recompensas procedentes de presupuestos. Los incidentes deberán surgir de encuentros de bandas y solicitudes de Militech y variar por demanda, sin forzar una afiliación. El arsenal debe seguir usando TaCZ aprobado y comisiones de Taro, no modelos de armas propios. La renta y mochila son valores provisionales; medir ingresos netos, tiempos de expedición y uso del inventario antes de fijarlos.
 
## Aceptación pendiente
- GameTests district_territory_lifecycle y district_starter_lease; affinity existente actualizado. Validar mapas y puertas, ocupación, muerte/respawn en dos clientes, bloqueo de interfaz y bypass por shift-click, pickup, equipo, recetas, comercio, desconexión y muerte; migración y reembolso; carga/descarga del mundo; validación gráfica y TaCZ. No afirmar compilación aprobada: ejecuciones NeoForge/TaCZ fallidas y descarga de logs 404. No usar en producción.
