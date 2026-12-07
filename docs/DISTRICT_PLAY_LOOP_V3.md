# Distrito 01 — Ciclo jugable V3
Estado: implementación en main pendiente de validación del HEAD. Este documento prevalece sobre el prototipo DISTRICT_PLAY_LOOP.md para el inicio y la mochila; no reemplaza el balance general ni inventa sistemas aún inexistentes.

## Primer contacto y recompensa
1. Aparición en supervivencia con nueve espacios, cero créditos y cero objetos. Consultar asistencia de Ivo y vivienda inicial de Vera, sujetas a existencias/cupos. No hay afiliación obligatoria.
2. Aceptar en persona con Mara «Una mano en el distrito». NEW → ACTIVE. No reserva una oferta pública ni consume un cupo por aceptar la introducción.
3. Elegir un encargo ordinario que pueda liquidarse realmente. Logística (transporte/suministros), recuperación (limpieza), alimentación (cocina/abastecimiento), taller y química (pedidos válidos). El pago y XP normales pertenecen al trabajo; cancelaciones, entregas parciales y emergencias no acreditan la introducción.
4. Si no hay trabajo accesible: favor de recuperación. Entregar dos CH T1 limpias de extracción original, no reventa ni material contaminado; conserva calidad, ingresa al mercado, requiere capacidad de stock y cupo ordinario. No paga créditos; 55 XP global nominal, sujeto al balance habitual. No consume T2/T3. Es una alternativa única, no una fuente repetible.
5. ACTIVE → READY al liquidar. Mensaje privado y objetivo de regresar a Mara. READY → CLAIMED al reclamar físicamente, con espacio libre. La recompensa no agrega dinero ni XP. Persistencia por UUID; ni volver a entrar, ni repetir trabajos, ni un clic duplicado conceden otra recompensa.
6. Equipar con clic derecho y abrir con K. Capacidad: nueve espacios principales y nueve separados. Vera vende reposiciones por 140 cr y dos CH de stock comercial solamente después del desbloqueo. No garantiza que no existan bolsas almacenadas; no es una auditoría global de objetos transferidos.

Reserva inicial: 16 mochilas importadas, contabilizadas una vez al instalar (capacidad de vivienda de alfa). Agotadas, cada primera recompensa requiere dos CH no reservadas del comercio, pagadas por presupuesto libre de taller al precio comercial vigente (20 cr actualmente). No crea otro fondo ni roba reservas de transporte. Si faltan recursos o espacio, permanece READY. No reiniciar existencias mediante reentrada. Estas cifras son decisiones provisionales de diseño, a calibrar con jugadores.

## Mantener opciones sin inflación
El tablón de Mara muestra oportunidades que existen en el servidor; District Link orienta según turno, cupos, oficio, permisos, inventario y demandas. No promete reservas. El trabajo se acepta ante el responsable real. Si hay un encargo activo, guía a su resolución y prioriza vencimientos; si no, sugiere otro trabajo o práctica. Las cuatro familias de trabajo se registran como variedad, sin bonus monetario ni requisito obligatorio. Tras CLAIMED, se puede seleccionar o borrar una preferencia profesional en Mara; las siete profesiones siguen disponibles.

| Preferencia | Ciclo habitual |
|---|---|
| Recolector | Extraer, clasificar, vender o fabricar herramientas; limpieza cuando hay necesidad. |
| Repartidor | Reservar, recoger, transportar y entregar suministros según stock. |
| Comerciante | Vender material original y atender la demanda de los puestos; evitar reventa artificial. |
| Cocinero | Conseguir ingredientes, preparar alimentos y completar pedidos; atender escasez. |
| Mecánico | Fabricar, abastecer taller y ejecutar órdenes reales; practicar con componentes. |
| Alquimista | Preparar insumos, cultivar y atender pedidos químicos; progresar por recetas permitidas. |
| Matasanos | Practicar en clínica y consultar servicios y colaboraciones disponibles. |

## Metas visibles (District Link → Carreras)
- N1–5: introducción, mochila, hogar, herramientas, comida, agua y reserva económica.
- N6: renta de 420 cr por 15 días reales; gracia de 72 h. R2 (600 XP profesional) es independiente del nivel global y permite talentos de oficio. T2 exige requisitos de nivel, rango y herramienta correspondientes.
- N8: afiliación voluntaria con afinidad 60. Permanecer independiente es viable; las intervenciones se habilitan por incidentes reales.
- R3: 3000 XP profesional. Preparar herramienta específica y reserva de equipo para T3.
- N15 + 12 encargos extraordinarios de Mara, o alianza local: entrada territorial S03/Q03. La alianza no sustituye N15/R3 y herramienta T3 de extracción. No se fuerza combate ni pertenencia a una organización.

Los cupos vigentes (3 ordinarios y 1 emergencia por fecha real) no se amplían. Agotados, práctica, recuperación, ventas, preparación de alimentos, clínica, fabricación, agricultura y planificación siguen sujetos a stock, turnos y límites propios. La guía no elimina espera real ni garantiza trabajo rentable cada minuto.

## Próximas misiones, diseño pendiente (no implementadas en esta revisión)
| Variante | Condición causal | Objetivo y resolución |
|---|---|---|
| Ruta comercial encadenada | Dos destinos necesitan insumos | Reservar lote y capacidad por parada; liquidar sólo cada entrega física aceptada. |
| Mantenimiento industrial | Desgaste/escasez comprobable del puesto | Recuperar pieza, fabricar repuesto, instalarlo; restablecer capacidad sólo tras finalizar. |
| Suministro de cocina | Déficit real de ingrediente | Entregar lotes alternativos permitidos por receta; demanda desaparece al reponer. |
| Residuos tras incidente | Incidente registrado y residuos restantes | Limpiar sectores con identidad, reserva y liquidación parcial explícita. |
| Apoyo clínico | Solicitud válida de tratamiento | Encadenar suministros y asistencia de profesionales, con consentimiento y privacidad. |
| Recuperación territorial | Depósito y permiso reales | Llegar, extraer con herramienta y regresar; recompensa sin generar material adicional. |

Antes de añadir una variante: especificar autoridad, origen y destino, presupuesto/escrow, expiración, competencia, cancelación, persistencia, identidad de oferta y prueba de dos titulares. No añadir recados de interacción vacía ni pagos por repetir diálogos.

## Validación
GameTest district_welcome_campaign comprueba rutas alternativas, cancelación, cupo, privacidad, inventario, reposición, persistencia y preferencias. El cliente de primera llegada debe mostrar cinco hitos y la misión por aceptar sin objetos ni saldo inicial. Aún no hay datos de jugadores reales. En una prueba posterior medir tiempo hasta mochila (mediana y p90), proporción de rutas, tiempo sin actividad viable, fondos de NPC, entregas canceladas, agotamiento de recursos y capacidad de pagar la primera renta. No confundir resultados de fixtures con retención real; falta validar concurrencia con dos cuentas, navegación y balance de sesiones completas.
