# Balance v2 — implementación experimental (2026-12-02)

Sustituye la propuesta v1. Rama experiment/district-link-inbox; no es un release validado.

## Principios
- Personaje y profesión: registros separados. Subir un oficio no convierte su XP en XP global. Una acción productiva puede otorgar explícitamente ambos tipos, según su propósito. Vender carne no enseña cocina.
- XP global: coste siguiente nivel = 80 + 45n + 12n², n = nivel actual - 1. N6: 1210; N10: 4788; N15: 15043; N20: 34523. Máximo técnico N30; T3 es el último tier de recursos de alfa. Actividades inferiores: 40%/10%. XP práctica global diaria 120/180/260. No afecta ganancias de encargos.
- Oficios R1/R2/R3/R4/R5: 0/600/3000/9000/18000 XP acumulada. Rendimiento completo por profesión y día real: 240/360/480 según rango; después 25% (redondeo entero). En la alfa, sólo una especialización por UUID gana XP profesional; la elección es definitiva después de la mochila. Las acciones civiles y básicas no constituyen una segunda carrera. Recolector: heces 3, nodos T1 5–6, T2 8–10, T3 12–16 antes de bonificaciones. Cocina: preparación 5/8, cosecha propia 8/16. Química, logística, mecánica y medicina: sus actos válidos. No se pretende que cada profesión tenga aún idéntico volumen de contenido.
- Cupo por UUID y fecha UTC: 3 ordinarios + 1 emergencia independiente, una reserva activa por categoría, se puede repetir oficio. El cupo se liquida al pagar/completar. Las cuotas se guardan, el retroceso del reloj no reinicia el día. Pedidos históricos pueden liquidarse por sus condiciones anteriores.
- T3: en alfa primero se exige el pacto colectivo del distrito. Después, acceso por mérito N15 + 12 emergencias de Mara. Aliado conserva entrada territorial; no elimina N15 para extracción ni R3 y herramienta T3. Carne mutante: botín N15. T1 del sustrato = heces de rata, T2 reciclador U02, T3 profundidad Q03.

## Precios de compra NPC por unidad estándar
| Material | T1 | T2 | T3 |
|---|---:|---:|---:|
| Chatarra | 6 | 22 | 44 |
| Componentes | 18 | 36 | 76 |
| Sustrato | 3 | 20 | 40 |
| Carne | 4 | 24 (reserva futura) | 60 |

Contaminado 50%, estándar 100%, seleccionado 120%, superior 140%, redondeo inferior. T3 de carne supera T1 componentes incluso superior. Las existencias de Nela conservan los lotes de chatarra/componentes no estándar; límite 24 unidades, 8 por variante; reventa a 155% redondeado superior (mínimo compra+1). Reventa no acredita origen de cosecha. Los materiales estándar T1 conservan sus precios base. S02/Q01/consumos industriales no son aún un mercado completo de lotes. Ingresos limitados por fondos, capacidad y demanda del NPC. Precios no verificados con telemetría real. Mochila 140 (en alfa, únicamente reposición tras ganar la primera con Mara; ver [ciclo V3](DISTRICT_PLAY_LOOP_V3.md)); renta 420; reingreso 600; con deuda de 420 = 1020.

## Contratos y emergencias
Taro: suministro ordinario 103 (3 CH + componente), transporte 20 + 5 por unidad. Mara: suministro crítico 138, sólo tras petición ordinaria y persistencia de escasez durante 6000 ticks activos. Ivo: abastecimiento cuatro proteínas 54; Mara: 92 por emergencia de alimentos, cuando la demanda ordinaria ha existido y tras 6000 ticks de carencia. Pago guardado en orden; respetar reservas antiguas (10 en alimentos, 70 en suministro). Intervención requiere incidente real activo. Queda pendiente pagar intervención mediante reserva presupuestaria, ampliar remuneraciones y rediseñar otros contratos legados.

## Identidad
Mara Veyra, Ivo Calderón, Nela Varga, Taro Kessler, Vera Ainsworth, Lio Sarmiento, Sima Kuroda, Roan «Rook» Mercer, Ada Serrat; perfiles en menús. Chatarreros: Baltasar «Bronce» Kade, Mikael Drazic, Yara «Cobre» Sokol, Tessa «Tiza» Volkov, Garrick «Fundidor» Rourke. Quimiobarones: Dra. Selene Voss, Silas Morrow, Nadia «Aguja» Krail, Elias «Velo» Korr y Darian Krell. Se mantienen identificadores internos.

## Simulación de referencia, no telemetría
Modelo hipotético: 1/2/3 encargos diarios, 65 XP media T1, 110 T2; práctica 40/120/180; emergencia 150 cada 4/2/1 días de actividad. N15 + 12 emergencias: 83/38/24 días activos respectivamente, 83/114/120 horas a 1/3/5 h por sesión. Supone oferta y éxito constantes, no asegura rango profesional, herramienta ni acceso territorial. El rango R3 es un requisito independiente y puede ser el cuello de botella real.

## Pruebas y riesgos
Prueba aritmética reproducida con Java 21: 150 aserciones, compilando DistrictBalance, ProfessionalProgress y DistrictBalanceTest. No certifica compilación NeoForge ni ejecución de GameTests. Las pruebas anteriores dependientes de números v1 necesitan revisión, no se deben desactivar. Migración conserva nivel/rango previo y saldos; los contadores históricos de Mara no distinguen retroactivamente urgencias y trabajos antiguos. Mantener separación entre tiempo UTC de cuota y ticks activos de simulación. Verificar concurrencia, guardado/carga, límites del menú, economía finita multijugador, escasez, exposición de lotes y flujos de fabricación antes del merge. No afirmar validación hasta disponer de CI verde y una sesión real.
