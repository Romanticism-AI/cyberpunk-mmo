# Cola de ingeniería — Distrito 01
Referencia: GDD 02 v0.5 y #8. Estado al cierre de esta sesión: una tarea pequeña verificable por activación, no informes aislados. Ramas de agente exclusivas; no cancelar CI. Registrar SHA y resultado exacto. No gastos, main ni promoción de release.

## A · Sociedad
HEAD 3fef621, CI 46340106920 verde 24/24 en ambos perfiles. Próximo microincremento: DeliveryLot.java dominio Java puro, OFFERED/RESERVED/PICKED_UP/DELIVERED/CANCELLED, UUID, reserva, devolución y rechazo de repetición/actor ajeno; DeliveryLotTest.java y test-core.sh. Luego integrar stock y liquidación en WorkshopLedger, NPC Ada y estaciones reales. Vivienda H01 requiere integración y seguridad.

## B · Mundo
HEAD d2c4aca, CI 46343153441 pendiente. Preflight aislado pasó; 8f890a1 falló por secuencia de callbacks. Nueva prueba usa un único onEachTick. Si verde, recorrido vertical físico solo primera escalera hasta Y70 y vuelta, limpieza y marcador obligatorio; después Y75/Y80. Si falla, reparar causa exacta desde logs, no repetir diagnóstico. Locales de organizaciones y clínica definitiva después.

## Central
HEAD 92c5cd8 PR #14, CI 46342712617 verde. Clínica piloto con autoridad de dinero, stock y perfil unificada; 4 piezas. Próximo: verificar clínica, integrar ramas A y B con sus marcadores y censo 17, conectar NPC matasano, suministros y pantalla. No declarar H0 completo. Rama 942b23b validada 28/28 por perfil, censo 15. Cliente y multijugador reales todavía no verificados.

## Control de agentes
A/B programados cada hora según horarios existentes. Últimas ejecuciones no produjeron commits propios; intervención central excepcional documentada en #8. Criterio de recuperación: nuevo SHA escrito por agente, diffs coherentes y validación posterior. Instrucciones verificadas con peek; herramienta get de configuración devuelve 404, no se puede comprobar/cambiar modelo o esfuerzo por esa vía. No confundir ejecución de tarea completada con trabajo realizado.
