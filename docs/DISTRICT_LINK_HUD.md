# District Link v6 — HUD
- Aviso privado de mensajes: tarjeta superior derecha durante 100 ticks, sonido vanilla de bajo volumen, remitente individual o cantidad agrupada, sin mostrar contenido privado fuera de la bandeja. Respeta silencio de contacto y deduplicación existente.
- Encargos: botón Seguir objetivo / Dejar de seguir. El servidor valida propiedad y resuelve destino cada 20 ticks. HUD muestra título, rumbo, distancia horizontal y acción siguiente. Se elimina al perder cobertura o finalizar el objetivo; selección temporal por sesión y tipo de encargo, no GPS ni teletransporte. El cliente caduca el HUD en 60 ticks si deja de recibir señal.
- Separación de límites de refresco y acciones para reducir clics descartados durante el refresco. Los paquetes privados no se difunden.
- GameTest districtLinkTracking cubre propiedad, destino dinámico, llegada, finalización y vista. La presentación HUD, compatibilidad visual con mods y sonido deben verificarse en cliente real.
