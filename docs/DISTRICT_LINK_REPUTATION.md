# District Link v3: contactos ganados

El jugador nuevo no recibe publicidad de desconocidos. Una interacción presencial válida abre un contacto; un encargo ya aceptado permite que sus NPC participantes se presenten aunque no se hayan conocido. Al completar tres contratos reales del distrito, Mara puede iniciar contacto si hay demanda. Nela y Taro también pueden hacerlo si, además, el jugador alcanzó nivel 2 en Recolección o Mecánica respectivamente. Umbrales piloto ajustables; no representan facción obligatoria. Aceptaciones, cancelaciones, XP de recolección y compras no suman renombre. Un pedido de varias unidades cuenta como un contrato.

El contador vive en WorkshopLedger, junto al estado de liquidación. Se migra confianza previa de Mara (+5 por encargo) y entregas históricas completadas; no se pueden reconstruir limpiezas y fabricaciones anteriores que no dejaron registros. Contactos v2 conocidos solo por publicidad no habilitan nuevos mensajes hasta encuentro o presentación legítima; se conserva el historial. No se concede reputación por recibir mensajes ni se habilita ejecución remota.

GameTest: distrito sin contactos iniciales, encuentro, cancelación, tres entregas, no duplicación, introducción de Fixer, aislamiento, persistencia.
