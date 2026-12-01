# District Link v2 — contactos, historial y guía

- /districtlink contacts: lista privada de contactos descubiertos. Una comunicación registra al remitente; interacción presencial legítima mejora el estado a conocido en persona. Los nueve residentes tienen identidad estable, sin números de teléfono inventados. Mara muestra la confianza real del ledger, no se inventa reputación para otros NPC.
- /districtlink history: 32 últimos mensajes, con fecha del reloj activo y estado vigente/archivado; /districtlink history <contact> filtra por remitente. No se interpreta desaparición de un encargo como éxito. El historial no cambia la lectura de la bandeja.
- /districtlink mute <contact> y /districtlink unmute <contact>: silencian únicamente alertas emergentes futuras. Mensajes siguen llegando a bandeja e historial.
- /districtlink route: objetivos privados de encargos ya aceptados, posición real, distancia horizontal directa y rumbo cardinal. /districtlink route <supply|transport|mechanic|market|incident> filtra un encargo. La guía cambia de estación según el progreso y nunca permite cobrar, entregar, aceptar o teleportarse. No es un algoritmo de navegación ni un marcador gráfico.
- Persistencia independiente, acotada a nueve contactos y 32 entradas por jugador. Migración: los mensajes actuales se incorporan al abrir bandeja; no se reconstruye historial anterior inexistente.
- GameTest districtLinkPersonal verifica privacidad, deduplicación, límite, persistencia, silencio y transición de destinos reales. Ambos perfiles de CI exigen el marcador.
