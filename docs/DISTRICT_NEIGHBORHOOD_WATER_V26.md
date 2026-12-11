# V26 — Distribución vecinal y vida cotidiana

## Nuevos puestos físicos

- Bajo Puente: Asha, mostrador (-266,65,-110), estación (-265,65,-110), descanso (-263,65,-108). Marquesina de cobre envejecido, depósito visible decorativo, espacio de atención y acceso sur. Conecta con el refugio y la red sanitaria existente.
- Ventilación: Yun, mostrador (-75,65,-105), estación (-74,65,-105), descanso (-73,65,-107). Pequeña galería cubierta integrada en la planta baja del conjunto residencial, sin invadir el patio central.
- Dos nuevas identidades canónicas, 61 en el registro metropolitano. Horarios y desplazamiento usan el sistema existente. Generador principal y manifiesto incluyen ambos mostradores, estaciones y colas.
- Verificador geométrico: 410 bloques transitables desde Bombeo hasta Bajo Puente y 120 hasta Ventilación. No son distancias estimadas en línea recta ni tiempos de una prueba de cliente.

## Existencias, logística y caja

Cada puesto comienza vacío y admite cuatro botellas. Niko, en Planta de Bombeo, ofrece consignaciones selladas de dos botellas cuando hay espacio, financiación y excedente central real. Salario de 22 cr a Bajo Puente o 16 cr a Ventilación. Compra mayorista de 3 cr por botella a la caja alimentaria, con salario prepagado por la caja de alquileres. Coste total 28 o 22 cr, respectivamente. Se conservan seis botellas centrales como mínimo al adquirir el lote; si hay menos de ocho, no se puede preparar. La compra no crea agua ni modifica el límite de importación por desgaste de Bombeo.

La reserva civil equivale a 20 cr más 65 cr por cada tramo del Pasaje de Servicio pendiente: 150 cr antes de reparar, 85 tras el primer tramo, 20 al terminar. No se permite financiar el flete utilizando esa reserva. No se agrega capital inicial, subsidio diario ni caja industrial a esta red. Un lote entregado aporta exactamente dos botellas al mostrador de destino. Retornar a Niko o expirar (dos días activos) libera la custodia del mismo lote prepagado. Un repartidor no puede mantener otro encargo ordinario al mismo tiempo; el salario se liquida solo al entregar y consume un cupo ordinario.

Venta local a 8 cr; el cobro íntegro vuelve a caja de alquileres. Aun vendiendo ambas botellas, la red no recupera el coste completo del flete; está deliberadamente subvencionada con ingresos de alquileres y no pretende ser una empresa autosuficiente. No exige residencia para comprar y no ofrece agua gratuita a jugadores. Los dispensarios no sustituyen ni amplían las existencias centrales por arte de magia.

Menús nativos de Niko, Asha y Yun, con comprobación de alcance, turno, presencia canónica, especialidad y saldo por servidor. El clic normal de logística en Niko abre reparto vecinal; las interacciones agachadas previas de mantenimiento, kits y Galería se conservan. Comando alternativo /district metro waternet. District Link ofrece rutas privadas del manifiesto, oportunidades laborales financiadas, carteles dinámicos y avisos de falta observada o consignación disponible.

## Rutinas observadas

Eloísa visita Bajo Puente desde tick 7600, Nerea desde 10800; Mael visita Ventilación desde 8400. Cada ventana dura 1200 ticks activos. Solo se registra visita al llegar a la cola física y si el puesto está atendido. Una atención consume una botella real y no se repite ese día. Si no hay agua, registra una espera; una entrega durante la misma ventana puede resolverla. La ausencia, zona descargada o NPC que no consigue alcanzar la cola no equivale a una necesidad confirmada. Se guarda el estado actual y el del día anterior. Los tres residentes reaccionan en diálogo según atención/espera real, sin inventar necesidades individuales de habitantes no observados. No se aplica daño por sed a NPC ni se simula consumo mientras no están presentes.

## Comedores existentes

Se corrige el indicador de comidas perdidas: el día anterior solo cuenta visitas observadas sin comida entregada, no el complemento de todos los trabajadores programados. Los guardados previos sin máscara de observación conservan las comidas confirmadas del día actual pero descartan el indicador antiguo de ausencias ambiguas.

Una ración ordinaria ya fue prepagada por el reparto; no se paga otra vez cuando un trabajador la come. Si no queda ración, el trabajador puede consumir una especialidad local únicamente cuando la caja industrial reembolsa a la caja alimentaria el coste de adquisición (9 cr rata, 32 cr murciélago). Se conserva la reserva industrial de 160 cr y demás compromisos. No hay nuevo pago al cocinero ni creación de moneda. Si falta financiación, la especialidad queda disponible para venta legal. La visita observada puede seguir esperando dentro de su ventana.

## Verificación y límites

Se incluyen pruebas de consignación, traslado y devolución, tesorerías, reserva central y civil, interfaz, persistencia, llegada real, espera resuelta, diálogo y financiación de comidas. La geometría y compilación iniciales pasaron. El primer GameTest del censo todavía exigía 59 identidades y se actualizó a 61 con verificación explícita de estaciones. Las pruebas del último conjunto deben terminar antes de declararlo estable. Los salarios, reservas, frecuencia de visitas y precio son decisiones de balance provisionales; falta inspección visual en cliente, prueba con jugadores reales, ajuste de escasez bajo concurrencia y recuperación ante fallo entre guardados. No se modifica main. El nuevo mapa se genera en una instalación nueva; no se incluye migración de un mundo previamente construido.
