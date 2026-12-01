# District Link — bandeja personal v1

Incremento independiente sobre el namespace cyberspace. En Distrito 01, los jugadores reciben un aviso privado al existir una novedad verificable en el ledger: encargos publicados por Mara, demanda de transporte, etapa de carga de Nela/Taro, pedido de fabricación, limpieza de Nela o residuos posteriores a incidentes de Mara. Las ofertas de limpieza respetan rango, propiedad y existencia; el presupuesto y la atención se revalidan al aceptar.

- `/districtlink inbox`: lista solo mensajes vigentes, marca como leídos, incluye ubicación y próximo paso cuando corresponde. No es un comando de ejecución remota de servicios.
- El aviso agregado aparece una sola vez por clave y canal, por jugador; las ofertas generales se anuncian como máximo una vez por día activo y canal. El contenido se reconstruye desde el estado actual, no se conserva información obsoleta como oferta vigente.
- Las fases de entrega y limpieza generan una nueva notificación; el progreso numérico o el plazo restante no generan spam.
- Cursor persistente en SavedData propio de Overworld, máximo diez canales por UUID, sin copiar inventarios ni presupuestos. No se fuerza carga de chunks. Solo jugadores vivos, no creativos ni espectadores, dentro del distrito activo reciben avisos.
- No es un chat jugador-jugador, ni una UI gráfica de teléfono. No modifica roles, economía, mapas o automatizaciones de desarrollo.

Pruebas: GameTest districtLinkInbox comprueba deduplicación, privacidad, round-trip NBT, avance de etapa, rango, visibilidad de encargos y lectura sin mutación económica. La prueba en cliente y dos jugadores reales sigue siendo necesaria.
