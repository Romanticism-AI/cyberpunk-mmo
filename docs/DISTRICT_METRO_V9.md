# V9: infraestructura y fletes regionales

Base: V8 verificada (95 GameTests, 24 viviendas comprobadas mediante comandos nativos). Extensión de 1024 × 768 en mundo nuevo.

- Intercambiador del Acueducto: báscula y paso bajo infraestructura de agua. Patio de Agujas: vías, vagones estacionarios, báscula cubierta. Planta de Bombeo: tanques y tuberías, terminal de mantenimiento. Desgaste de 12 unidades importadas; avería limita importación a 1 botella/día, no bloquea las entregas públicas. Mecánico R2 repara con un kit real y cobra 65 cr del presupuesto existente, cupo ordinario; la operación es persistente y no repetible hasta otro desgaste.
- Paso inferior de mantenimiento entre Los Bloques y el lado oeste del acueducto: acceso por dos escaleras, corredor seco a Y58. La ruta de superficie conserva su desvío, mientras la exploración ofrece un paso estrecho sin teletransporte. No se anuncia en el directorio público.
- Dos itinerarios físicos: Calderas (-352,104) → Intercambiador (-160,160) → Fundición (352,292); Puerto Seco (480,40) → Patio de Agujas (416,224) → Fundición. Los terminales de recepción operan sobre la misma contabilidad de Nela/Taro. No se inventa mercancía nueva.
- Clic derecho en terminal consulta; agacharse y pulsar confirma la etapa. Los comandos siguen como alternativa. /district metro freight <cantidad> (1–6), pickup, inspect, deliver, return, cancel, status. El máximo de cada ruta es 4/6 y se aplica además el límite profesional original. El mapa y District Link apuntan a la siguiente etapa real.
- Salario base 20+5×cantidad más 14 (oeste) u 8 (este) créditos, pagados por presupuesto del taller. Reserva stock, presupuesto y capacidad de recepción igual que el transporte original. Cupo ordinario y XP de logística existentes. Inspección persistida y obligatoria, caducidad y devolución de carga conservadas. No se puede completar un flete usando las terminales antiguas.
- Pruebas estáticas del camino completo a través de los tres puestos. Distancias de camino a pie, no tiempos garantizados. Las vías representan infraestructura de carga, no un servicio de transporte de jugadores operativo.
- El tamaño exterior no cambia. La prioridad es consolidar viajes con propósito, no llenar kilómetros de edificios repetidos. No se añade oficio nuevo; la logística existente gana especialización territorial.

QA: mismo instalador por sectores de V7/V8, sin modificar partidas existentes. Pruebas de compilación, geometría estática y GameTests. Pendientes instalación integral y ensayo de clientes.
