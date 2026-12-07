# Distrito 01 — Dirección narrativa V4: una calle que vive

## Referencia y objetivo
Watson, en Cyberpunk 2077, combina barrios reconocibles, contrastes industriales/residenciales, comercios, encuentros callejeros y relatos locales. No trasladamos su mapa ni sus guiones. La actualización oficial 1.5 introdujo tandas de encargos que los fixers ofrecen conforme se completan los anteriores: https://www.cyberpunk.net/es/news/41492/parche-1-5-y-actualizacion-para-la-nueva-generacion-lista-de-cambios . Adaptación: un fixer local conoce a los habitantes, presenta casos gradualmente, y los problemas de la calle se conectan con las necesidades de la economía. El objetivo no es maximizar tiempo conectado sino ofrecer alternativas con propósito.

## Contrato de juego
- La mochila de Mara es una recompensa personal ilimitada en número de beneficiarios. Cada UUID sólo puede cobrar una. No hay límite de vivienda asociado, ni pago de presupuesto compartido; reposiciones posteriores son compras normales de Vera.
- Una sola especialización definitiva después de cobrar la mochila; elección confirmada y persistida. Sin XP profesional anterior ni rangos paralelos. Las actividades civiles básicas permiten subsistencia y relaciones entre especialistas. La profesión no es una facción; afiliarse es opcional.
- Tres capas: historia personal (no repetible); trabajo profesional (demanda y capacidad reales); incidentes compartidos (actores, tiempo y presupuesto reales). El jugador elige cuál seguir. No reiniciar una historia para obtener recursos.
- No forzar tareas arbitrarias cuando no hay disponibilidad. Un objetivo puede quedar pendiente sin impedir que el jugador cambie de actividad. Mostrar la causa del bloqueo y, cuando exista, una alternativa.

## Primer arco: La cuenta de los invisibles (implementación)
| Expediente | Desbloqueo | Acciones | Consecuencia personal |
|---|---|---|---|
| Una mano en el distrito | Primera llegada | Encargo real o favor de recuperación de 2 CH limpias | Mochila; elección de oficio |
| Folio 17: La factura invisible | Mochila y oficio | Mara, Nela, Taro, inspección física del filtro U02, Ivo, contribución profesional con XP o liquidación ordinaria | Informe redactado para Vera o copia confidencial de Nela |
| Los que no figuran | Folio 17 cerrado + N6 o R2 | Consultar testigo de la ruta anterior, liquidar nuevo encargo ordinario, cerrar con Mara | Expediente y ruta conservados |

Los testimonios se basan en un corte de agua anterior a la apertura. No se afirma que haya avería activa si la máquina funciona. La inspección registra la existencia y el estado real del equipo sin alterar su stock. La decisión modifica los contactos y diálogo propios; no desaloja a otros usuarios ni genera dinero. Las liquidaciones conservan su pago habitual. La narrativa no constituye un segundo libro de cuentas. Persistencia y rechazo de secuencias inválidas: district_story_cases.

## Recorrido espacial y composición de futuras historias
Usar los lugares que ya existen, no crear un NPC o edificio de relleno para cada objetivo. La división es conceptual, no una expansión de geometría ya construida.
| Área existente | Identidad narrativa | Oportunidades |
|---|---|---|
| Calle principal, oficina de Mara, mercado de Nela, comedor de Ivo | Núcleo de convivencia; comida, rumores, comercio | Conocer gente, encargos diarios, conflictos por suministro |
| Taller de Taro y zona industrial | Reparación, escasez de componentes, transporte | Servicios, fabricación, logística, inspección |
| Viviendas y recepción de Vera | Precariedad, deuda, redes vecinales | Testimonios, ayuda, elección de rutas |
| U01/U02 | Infraestructura olvidada; agua, residuos, ecología | Recuperación, purificación, investigación física |
| Clínica y Q01 | Salud y especialización técnica | Aprendizaje, prestación consentida y suministros |
| S02/S03/Q03 | Control territorial y trabajo arriesgado | Encargos de organizaciones cuando existen permisos y necesidad |

## Próximos expedientes (diseño, no implementados)
| Historia | Desbloqueo propuesto | Objetivos no intercambiables | Consecuencia prevista |
|---|---|---|---|
| Turno de noche | Folio 17 + actividad técnica real | Inspeccionar suministro; diagnosticar déficit; llevar pieza válida; intervención del especialista en el puesto | Acreditación personal del mantenimiento; mejora compartida sólo tras reparar avería existente |
| El último envío | N6 o R2, dos destinos con demanda | Elegir orden de ruta, recoger lote físico, entregar a cada responsable, devolver sobrantes | Pago por etapas, devolución y pérdida del derecho de cobro si vence |
| Deuda de sangre | Segundo expediente + acreditación clínica o colaboración | Verificar necesidad de material, obtener consentimiento, entregar suministros; prestación médica real sólo por matasanos | Cierre personal; no simular pacientes ni crear pagos ficticios |
| Bajo los cimientos | Permiso territorial y requisitos de nivel/rango | Verificar indicio en infraestructura, reconocer zona, recuperar evidencia autorizada, informar | Acceso a contacto, no saltarse restricciones T3 |
| La calle de nadie | Incidente real registrado | Identificar necesidad civil, elegir intervención o ayuda neutral, resolver tarea correspondiente | Reputación válida según el acto, no pertenencia forzada |

Las historias no requieren obligatoriamente combate. El encargo diario no es una campaña completa por sí solo. En cada caso definir estado, disparador, actores, permisos, revalidación de inventario, persistencia y resultado, antes de habilitarlo.

## Trabajo profesional entre capítulos
El comerciante dispone de dos tipos de pedido inmediato de Nela: chatarra y componentes T1 estándar de extracción original. Objetivos de existencias 8/4, lotes máximos 3/2, pago de valor base más 2 cr por pedido, un pago por material y día simulado; también consume cupo ordinario real. Estas cifras son provisionales. El stock vendido entra en la caja/registro existentes, la reventa no acredita procedencia. No confundir oferta visible con reserva. Los demás especialistas conservan sus sistemas propios: extracción escalonada, logística ampliada, producción, cocina, química y clínica. Si el almacén de prácticas clínicas está lleno, el aprendiz puede efectuar una única práctica de montaje/desmontaje con materiales propios y sin fabricar otra pieza.

## Validación de diseño (pendiente de jugadores)
Medir tiempo hasta mochila, primera elección, tiempo hasta la primera historia completada, porcentaje de jugadores bloqueados sin alternativas, distribución de oficios, encargos por sesión, uso de proveedores, saldo/stock de servicios y convivencia de dos cuentas. Comparar sesiones de 30, 60 y 120 minutos sin obligar a jugar esa duración. Medir transiciones y volver voluntariamente al barrio; no inventar retención. El mapa y el cliente actuales requieren validación de la alfa y revisión de identidad visual antes de hablar de una experiencia comparable a Watson.
