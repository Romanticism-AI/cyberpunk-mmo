# NEON DISTRICT — Arquitectura urbana y ciclo MMO V6

## Mundo y escala

El Distrito 01 se inspira en la densidad de Watson y las desigualdades e infraestructura industrial de Zaun. No reproduce sus mapas ni supone una copia de sus historias. El principio de diseño es que cada sector tenga un motivo para visitarlo, no simplemente más metros cuadrados.

Núcleo funcional existente: 96×64. Nuevo perímetro: X -64..191, Z 0..223; 256×224 = 57.344 bloques de superficie delimitada, 9,33 veces el rectángulo original. No es una afirmación de superficie totalmente utilizable. Modelo estático de las funciones de geometría, considerando suelo/aire a Y64–66: 46.108 celdas conectadas. El validador de servidor exige al menos 30.000 celdas realmente transitables y destinos conectados. No se ha certificado todavía el recorrido humano.

| Sector | Función | Distancia estática desde 48,96 |
|---|---|---:|
| Núcleo | Mara, Taro, Nela, Ivo, servicios, clínica, residencia | existente |
| La Fosa | Pasajes, mercado, suministro nocturno, recuperación | 80 bloques |
| Las Agujas | Avenida residencial, viaducto, abastecimiento de agua | 110 |
| Drenaje Sur | Infraestructura, patios industriales, repuestos | 114 |
| Aduana Este | Logística, enlace oriental, futuro acceso exterior | 156 |

La expansión aporta arquitectura y calles, no sustituye aún las viviendas certificadas ni traslada los NPC de sus puestos originales. Los pisos superiores decorativos no se ofrecen en alquiler. Aún faltan densidad social, interiores jugables y rutas de trabajadores nuevas.

## Fronteras

Muros, canal occidental, puertas de reja y puestos Militech señalizados. Los cuatro cruces quedan cerrados por el bloqueo logístico del distrito, no por una barrera invisible. Si se burla físicamente el perímetro, la autoridad devuelve al jugador a un control y registra infracción (-4 de afinidad, limitada en frecuencia; reiteración activa vigilancia temporal). Caer al vacío o entrar en otra dimensión activa retorno de seguridad, no delito. Esta salvaguarda de servidor es necesaria frente a movimientos no previstos; no constituye una nueva ruta de viaje rápido. Apertura exterior posterior por pacto, obra y validación de nueva geometría, no por cruzar ilegalmente.

## Relojes y actividad

- Tiempo mundial: día simulado de 24.000 ticks activos. El reloj avanza con actividad real según WorkshopClock. No fuerza chunks.
- Tiempo personal: los tres encargos ordinarios y uno extraordinario usan el día real del sistema (UTC); alquiler y gracia siguen su reloj real. No se reinician cada día simulado.
- Los eventos son ventanas de demanda, no apariciones automáticas de materiales o dinero. Cada tipo tiene una liquidación global por día simulado, incluso después de reiniciar. Consultar no reserva; el servidor valida entrega.
- Los avisos públicos tienen cursor por jugador y por tipo de evento. El teléfono presenta también el destino; no requiere tener cargado el terminal central una vez instalada la extensión.

| Turno | Horas simuladas | Entrega | Pago y origen |
|---|---|---|---|
| Agua, Las Agujas | 06–10 | 2 botellas potables | 10 cr caja de comida |
| Repuestos, Drenaje | 12–17 | 2 chatarra + 1 componente T1 original estándar | 36 cr caja del taller |
| Abastecimiento, La Fosa | 18–23 | 2 cuerpos originales de rata estándar | 12 cr caja de comida |

Alerta espontánea: agua con stock <=2 fuera de su turno, si existe caja y capacidad. Industria exige falta de insumos y espacio tras descontar reservas; comida exige poca ración o poca carne y capacidad real. Los turnos comparten el cupo ordinario, no duplican ingresos. Los seis nuevos depósitos de recuperación se distribuyen por el anillo; aplican las reglas de nodo existentes. Los incidentes de organizaciones siguen su simulación causal anterior.

## Progresión personal

N1–5: llegada, asistencia, mochila única, vivienda inicial, elección irreversible de un oficio, T1. N6: T2, renta y recuperación avanzada si R2. N8: afiliación voluntaria con afinidad 60. N12: acceso potencial a T3 de armas según plano/material/servicio. N15 y R3: extracción T3; además pacto mundial y mérito/alianza para territorios. N20: meta alfa y T4 potencial, no disponibilidad garantizada. T5 N27 reservado al desarrollo posterior. Capacidades de cyberware actuales: 10; instalación real en clínica, no premio automático. Piezas profesionales y de organizaciones tienen requisitos propios; especialistas clínicos requieren acreditación y consentimiento.

Rangos de oficio: 0/600/3000/9000/18000 XP. Para el nuevo distrito se ajustan ganancias por acción válida (recuperación x2; logística x5; mecánica/matasanos/química x4; cocina/comercio x3) hasta 120 XP base por acción, antes de penalización de tier y rendimiento diario. Sin multiplicar dinero, sin experiencia en otra profesión. Es una hipótesis de balance, no una duración probada. Fabricación, calibración y módulos personales requieren mecánico; los servicios remunerados comunes de Taro permanecen accesibles a otros. Solo se habilitan armas con recursos externos aprobados; no se crean modelos sustitutos.

La campaña colectiva V5 permanece: pruebas, red de servicios, calibración con materiales, pacto y apertura de frontera S03/Q03. Las contribuciones requieren tres profesiones y cuentas distintas, sin simultaneidad. El desarrollo individual no bloquea por esperar a otros.

## Trabajo siguiente, no implementado

1. Extender habitantes con rutinas persistentes de compras, transporte de mercancía y descanso en los cuatro sectores; no duplicar NPC al cargar chunks.
2. Habilitar interiores, comercio de proximidad y recorridos verticales reales, distinguiendo fachadas de zonas habitables. Trasladar puestos de forma coherente después de validar rutas y capacidad.
3. Ampliar las ventanas de eventos a encargos de varios pasos, protección civil, problemas técnicos e incidentes con consecuencias medibles. No fabricar crisis para mantener cuotas llenas.
4. Crear interdependencia mediante órdenes entre jugadores, producción y contratos con custodia; medir primero oferta por población y duración de sesión.
5. Extender frontera exterior solo con nuevo sector diseñado, conectores físicos, economía, acceso narrativo y pruebas de persistencia.

## Criterios de aceptación

La nueva geometría debe construirse mediante urban_build con preflight en una instancia vacía, validar recorridos nativos, convertir marcadores, conservar censo y reservas al reiniciar, liberar tickets. GameTests deben comprobar entrega válida, rechazo de material de origen inválido, límite temporal y por cuenta/día, persistencia y navegación. Medir en una prueba real: tiempo andando, ocupación de sectores, trabajos accesibles por oficio, minutos sin actividad interesante, liquidez, tiempo a cada rango, precios, repetición y tres jugadores cooperando. No presentar la alfa como lista hasta disponer de evidencia del cliente y servidor dedicado del mismo commit.
