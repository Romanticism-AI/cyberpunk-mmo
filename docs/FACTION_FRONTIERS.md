# S03 / Q03 — Territorios y afiliación (prototipo)
 
## Instalación
En una copia del mundo de desarrollo, con distrito, U02 y organizaciones vinculados y los chunks cargados, ejecutar como administrador:
1. `/function cyberspace_map:frontier_build` — la comprobación previa rechaza terreno ocupado; construye las dos áreas.
2. `/district bind_frontier` — valida marcadores, puntos transitables y escalera; activa stock y NPCs. No repetir.
3. `/district affinities` — consulta individual de afinidad y acceso. La afiliación voluntaria se gestiona con Mara.

## Progresión
Sustrato: heces de rata T1, reciclador T2, heces mutantes T3. Chatarra y Componentes conservan sus nombres de inventario; T3 identifica el nodo y no impone calidad al objeto. T3: profesión N3, desmontador T3, tiempos base 19/22/18 segundos (chatarra/componentes/sustrato). Lotes 3/2/1. Carne mutante es un material independiente, no alimento directo.
 
S03: nivel de personaje 6 O confianza de Mara 10 O aliado Militech/Chatarreros; alerta policial u hostilidad Militech bloquea. Dos recolectores ocupan nodos compartidos, trasladan cargas al almacén y atacan a visitantes no aliados dentro de su radio y visión. Un aliado sigue compitiendo por el stock; la reposición de metal y electrónica desvía parte de residuos reales del taller. No hay generación ilimitada por tiempo. La defensa contra recolectores hostiles es no letal, con retirada temporal de 600 ticks activos y sin recompensa de combate.
 
Q03: aliado Quimiobarones O nivel 10 y cinco encargos completados; hostilidad o contrato rival bloquea. El vigía permite comercio de carne mutante a aliados (9 cr, presupuesto y stock finitos). Agua venenosa, hasta tres ratas agresivas, reproducción y heces limitadas por materia orgánica. El acceso no elimina fauna ni contaminación. Los guardias son NPC físicos y la autorización se valida por jugador en el servidor, incluso si entra por una vía alternativa.
 
## Afinidad
- Rango -100 a 100 por organización; hostil <= -12, conocido >=12, aliado >=30; miembro por aceptación voluntaria >=60 y personaje N8. Una sola afiliación; dos días activos de espera tras renunciar. Las partidas anteriores parten de afinidad cero.
- Militech: limpieza de mercado +3, incidente +6, infracción protegida -4. Chatarreros: venta de chatarra +2/unidad. Quimiobarones: primer suministro de cada tipo +6, repetición +2, fabricación +6, carne mutante +2. Intervenciones autorizadas completadas +8 al patrocinador y -8 al rival. Límite de 12 puntos positivos diarios por organización.
- Afiliación exclusiva abre tres implantes de catálogo en clínica: Baluarte OS/M-20, Desguace OS/Raptor y Pulso V-9, según organización; requieren afiliación vigente, afinidad >=60, ausencia de contrato rival, requisitos profesionales previos si aplican, stock y pago normales. No se revocan implantes instalados por renunciar.
- Futuro: armas de facción usando catálogo compatible existente, especializaciones Seguridad/Desmantelador/Bioquímico, cargos y sucesión con responsabilidades y reputación; no implementados aún.
 
## Verificación pendiente
GameTests nuevos de afinidad, acceso, aislamiento, persistencia y recompensas; prueba de mapa anterior mantiene su regresión de patrullas. Requiere ejecución de CI, prueba de dos clientes, inspección de navegación y arte in-game. Geometría vanilla provisional; el agua usa lecho verde y efecto tóxico real, no un shader propio. La rata mutante reutiliza modelo/textura existentes con tamaño modificado; la carne reutiliza modelo, pendiente de asset dedicado autorizado. Los valores son balance inicial, no datos definitivos. No instalar sobre un mundo de producción sin copia.
