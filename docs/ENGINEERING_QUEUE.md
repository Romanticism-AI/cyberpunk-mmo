# Cola de ingeniería — Distrito 01
Registro de tareas acotadas; GDD 02 y #8 prevalecen. No son tareas nuevas de ChatGPT. Cada ejecución comprueba HEAD real, un commit atómico, pruebas obligatorias, SHA y error concreto si no puede escribir. No hacer informes de revisión sin código cuando la tarea es implementable.

## A · Sociedad / experiment/workshop-loop
Base 3fef621, CI 46340106920 verde. Próximo: lote externo A→B usando WorkshopLedger, reserva/aceptación UUID/recogida/entrega/cancelación, liquidación una vez y persistencia. Añadir GameTest y marcadores en ambos perfiles. No dinero nuevo, ni cyberware, ni construcción. Luego interfaz de Vera y mejoras de seguridad, coordinación con mapa B.

## B · Mundo / experiment/district-integration
Base b275d66, PR #15 y CI 46340488709 (en curso al corte). Si falla reparar antes de avanzar. Próximo: GameTest de recorrido vertical físico por tres descansillos y regreso, sin teletransportar tras spawn; liberar entidades/tickets y preservar geometría. Si CI del HEAD no aparece, revisar PR #15; no declarar fallo sin logs ni quedarse en auditoría. Luego locales e identidad visual de organizaciones.

## Central / experiment/district-playable-cyberware
Base 942b23b PR #14, CI 46340401309 en curso. Revisar pruebas, después integración semántica A/B, preservar 17 identidades, vivienda, mapa y todos los marcadores. Próximo de cyberware: reserva NPC durante trabajo, selección activa por tecla, cirugía/stock con ledger único, cliente real. No declarar H0/H1/H2 completados.
