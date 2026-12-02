# District Link v7 — avisos públicos
- Pestaña Distrito: muestra el estado real del sistema de incidentes de facciones. No necesita contacto ni reputación, porque es una red pública. No añade miembros ficticios a la agenda.
- El HUD avisa una vez por jugador al detectar un incidente abierto, y una vez al detectar su cierre si es reciente (1200 ticks activos). Persistencia por canal; el aviso público tiene prioridad visual sobre mensajes privados. No inventa incidentes ni cambia el comportamiento de facciones. Fuera de cobertura no se envían avisos. No publica ubicaciones tácticas.
- El cierre no afirma seguridad absoluta. Los avisos no se pueden aceptar como encargos ni se confunden con pagos. No hay historial público independiente todavía.
- GameTest districtLinkBulletin verifica estado inactivo, incidente real, deduplicación, persistencia, cierre, expiración y codec. CI y prueba visual/sonora pendientes.
