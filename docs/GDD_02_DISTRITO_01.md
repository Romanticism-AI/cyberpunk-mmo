# CYBERPUNK MMO | Distrito 01

**GDD 02 · Primera versión jugable · v0.1 · 29 de noviembre de 2026**

Documento rector vivo para el prototipo privado. Consolida las decisiones de dirección creativa, sustituye las propuestas contradictorias del GDD 01 para el distrito experimental y conserva las reglas técnicas de seguridad de #4. No equivale a la aceptación de la fase ni a una promesa de lanzamiento. La versión de referencia para agentes debe mantenerse en GitHub; cada revisión registra fecha, decisión, impacto y prueba de aceptación. Los nombres de franquicias son de trabajo y deben revisarse antes de una distribución pública; arte, código y recursos propios o debidamente licenciados.

## 01 / Visión y alcance

**Fantasía central.** Habitar una ciudad cyberpunk pequeña que continúa operando con o sin intervención del jugador: trabajo, suministros, disputas, oportunidades, desigualdad y tecnología corporal. Minecraft es la plataforma del juego, no un mero decorado. La vida cotidiana es una alternativa completa a la lucha entre organizaciones.

**Libertad.** Empezar neutral, sin afiliación, clase ni implante obligatorio. Ganar créditos mediante recuperación, fabricación, compraventa, transporte o encargos; comprar alimentos, alquilar vivienda y progresar por decisiones propias. El jugador puede ayudar a una organización sin incorporarse a ella. No se otorgan recompensas por hostigar civiles o repetir bajas.

**Vertical slice.** Un distrito compacto, con mercado, taller, depósito, viviendas, fixer, puestos de facciones, base médica y clínica de matasanos. La referencia técnica actual es un mapa 96 × 64 bloques, editable en Minecraft, y una base de 17 identidades experimentales (9 civiles y 8 miembros de bandas). No es un límite definitivo ni una afirmación de integración completa. Ajustar el censo y los espacios con evidencia de recorrido y carga, sin sumar NPC decorativos innecesarios.

**Fuera del alcance inicial.** Ciudad completa, guerra territorial masiva, creación de facciones de jugadores, vehículos avanzados, mercado global, misiones narrativas lineales y árbol extenso de talentos. No excluir futuras extensiones mediante la arquitectura. Primero demostrar un distrito que se pueda instalar, jugar y reiniciar.

## 02 / Organizaciones y vida cotidiana

- **Militech.** Fuerza corporativa que ejerce de milicia local: patrulla, inspecciona, protege instalaciones y bienes contratados, mantiene custodia de mercancías y solicita apoyo. Actúa por jurisdicción e interés; no es policía altruista. No agrede por mera proximidad o mala reputación. Aviso, acción justificada, respuesta acotada y retirada.
- **Chatarreros.** Recuperan, clasifican, desmontan y comercializan componentes. Pueden competir por recursos con independientes, vender a comerciantes o suministrar lotes a talleres, matasanos y Quimiobarones. No son enemigos automáticos de Militech o del jugador.
- **Quimiobarones.** Poder industrial clandestino, asociado a compuestos ficticios, tecnología restringida, contratos de exclusividad y presión sobre proveedores. Identidad industrial/química propia inspirada en Zaun; su influencia económica importa tanto como sus enfrentamientos con Militech. El nombre El Crisol queda descartado.
- **Trauma Team.** Servicio médico corporativo armado; cobertura vigente o solvencia suficiente condiciona la respuesta premium. Equipos existentes se desplazan, aseguran la extracción, estabilizan y evacúan. Responden a amenazas activas contra su misión, no atacan neutrales por pobreza o afiliación. Consume insumos y factura. No instala cyberware. Mantener alternativas básicas de atención, botiquines o autocuidado.
- **Matasanos.** Especialistas en instalar, retirar, sustituir y mantener modificaciones corporales. Requieren clínica, inventario, piezas, instrumental y pago; no sustituyen al servicio de urgencias.
- **Fixer.** Intermedia peticiones reales de habitantes y organizaciones. No es el único emisor: comerciantes, Militech, Chatarreros, Quimiobarones, Trauma Team y matasanos pueden contratar directamente. No crea recursos, fondos o demanda por arte de magia.

Civiles: comerciante, vendedor de comida, mecánico, transportista, recolectores, recepcionista de viviendas, auxiliar y fixer. Horarios de descanso, trabajo, compras, entrega y regreso; interrupción por peligro y reapertura física del servicio. Los roles actuales N01–N09 y A/B son identidades de prueba; migrarlos explícitamente sin perder UUID ni duplicar NPC. El censo futuro de las organizaciones se decide tras medir el distrito, no renombrando a ciegas las bandas existentes.

## 03 / Economía material y acontecimientos

La economía es una red de lotes, reservas, inventarios por ubicación, presupuesto y capacidad productiva. Cada unidad tiene un único propietario lógico: origen, transporte, comprador o custodia. El traslado cambia su estado, no la copia. Los NPC producen, compran, consumen y venden según horarios y demanda. Las importaciones y exportaciones externas son abstracciones limitadas y declaradas, con coste, cantidad y punto físico de entrega.

**Competencia.** Un nodo agotado por Chatarreros deja de estar disponible para independientes hasta reposición. El comerciante puede comprar a los Chatarreros, negociar otra entrega, esperar o solicitar suministro. Una compra grande de Quimiobarones reduce el stock disponible; los matasanos pueden retrasar instalaciones o pedir componentes. No inventar desabastecimiento mientras existen bienes libres ni reajustar precios sin una regla acotada.

**Eventos causales (primer catálogo).**
- Compra mayorista: Quimiobarones adquieren un lote reservado; baja stock libre, comerciante no cubre pedido, fixer ofrece recuperación o entrega. Al completarse, el stock sube y la oferta se cierra.
- Entrega externa: proveedor fuera del distrito confirma un lote limitado en un punto de recepción A; un transportista NPC o jugador lo recoge y entrega en destino B. Se registra custodia, destino, plazo y pago. No se simula una nueva calle o ruta sin necesidad física.
- Inspección: Militech retiene un lote restringido identificado; la mercancía permanece en custodia. Surgen solicitudes de reposición, documentación o recuperación autorizada. El dueño no recibe duplicados; la resolución puede liberar, devolver o consumir el lote mediante una transición registrada.
- Emergencia: un cliente elegible resulta herido; Trauma Team asigna equipo y material, lo trata y regresa; la clínica compra insumos al quedar bajo el umbral. Si el equipo está ocupado o no hay material, queda una necesidad pendiente, no un rescate instantáneo.
- Demanda de implantes: una instalación confirmada consume la pieza y paga al matasano; se genera pedido de fabricación o suministro solo si stock más reservas no cubren demanda.

No utilizar “nuevas rutas” como solución genérica. Preferir compras, sustitución de proveedor, reposición, entregas A→B, recuperación de bienes, fabricación, espera, devolución o cancelación. Replanificar el recorrido únicamente si un obstáculo real, una puerta cerrada o una zona temporalmente insegura lo exige. Mantener paso neutral y alternativas económicas. Los acontecimientos deben caducar o resolverse también por NPC.

## 04 / Encargos, interacción y reputación

Cada solicitud conserva ID estable, emisor, necesidad y causa verificable, lote/material, origen y destino, presupuesto reservado, cantidad, requisitos, plazo, estado, aceptante UUID, evidencia y resultado. Un intermediario vincula la misma solicitud, no crea otra recompensa. Ciclo: detectada → reservada/publicada → aceptada → recogida (si procede) → entregada → liquidada; alternativas cancelada, vencida, resuelta por NPC. Operaciones idempotentes: validar actor, distancia, estado, stock, presupuesto y cantidad antes de confirmar. Al cancelar, liberar reserva; si el lote estaba en tránsito, reconciliar su custodia. No perder dinero o duplicar objetos por desconexión, reinicio o dos jugadores simultáneos.

Tipos iniciales: recuperación de recursos, entrega de lote entre puntos, fabricación/suministro y asistencia no letal. Encargos de vigilancia o participación armada son opcionales y se añaden cuando reputación, permisos y seguridad estén validados. Las solicitudes compiten por recursos reales; si no hay necesidad o capacidad, no se publica. Un NPC puede aceptar y resolver un encargo para que el mundo no espere al jugador.

Reputación independiente por organización y confianza comercial separada; inicio neutral. Cambios por acciones verificadas, limitados por incidente y día, sin degradación automática por desconexión. Relaciones favorables permiten información y oportunidades, no control sobre otros jugadores. Conflictos deben ser localizados, finitos y registrados; guardias no abandonan infraestructura sin sustitución, civiles se refugian y regresan, servicios cierran y reabren de acuerdo con su estado real. Mantener protección de zonas neutrales y PvP desactivado en el prototipo salvo prueba autorizada y futura revisión.

Interfaz: información contextual corta al hablar con NPC, inventario/precio/stock visibles, motivo de indisponibilidad y terminal de encargos con emisor, causa y objetivo; no exigir comandos administrativos para la versión jugable. Mostrar consecuencia de las decisiones sin revelar información privada de otros jugadores.

## 05 / Cyberware propio y RPG

Prioridad paralela a facciones. Implementación original sobre NeoForge; estudiar Cyberware original, Cyberware Reforged y Cybernetics para aprender de organización corporal, cirugía, sincronización y animaciones. Revisar licencia por revisión/archivo antes de reutilizar; no copiar recursos ajenos ni convertir un mod externo en autoridad del sistema. Catálogo estable y data-driven con región, lado, ranura, capacidad, calidad, precio, requisitos, modificadores, habilidades opcionales, cooldown, modelo y reglas de ocultación por ropa/armadura.

**Regiones:** brazos y piernas (izquierdo/derecho), ojos, nervioso, circulatorio, esqueleto, piel y sistema operativo. El perfil vacío es válido. Tres familias piloto: brazo de recuperación (técnica/trabajo), pierna de asistencia (movilidad) y óptica (percepción/habilidad activa); placas subdérmicas como variante defensiva. Precios, efectos y capacidad se ajustan en pruebas. No se introduce tiempo global, teletransporte gratuito ni generación de recursos.

**Instalación:** matasano autorizado, servicio disponible, stock y saldo suficientes, slot compatible, capacidad y requisitos. Compra/instalación/retirada validadas por servidor; confirmar una sola vez, registrar operación, no duplicar piezas ni cobrar dos veces. Un único saldo y stock del distrito. Retirada y sustitución permiten cambiar la configuración; pérdida de implantes por muerte no prevista en prototipo. Un jugador sin implantes conserva una ruta de progreso completa.

**Presentación:** modelos y texturas originales por pieza, anclados a huesos de personaje; brazos/ojos/piernas visibles en tercera persona, Steve y Alex, animaciones vanilla, reglas de armadura y primera persona donde corresponda. El observador recibe solo apariencia pública, no saldo o inventario. GUI de silueta corporal, ranuras, capacidad, estadísticas, comparación y confirmación; habilidades activas con coste/recarga indicados. Atributos transitorios de ID estable para evitar acumulación; restaurar tras reconexión y muerte, sincronizar seguimiento/cambio de dimensión.

**RPG posterior:** progreso por técnica, recuperación, logística, comercio, medicina y combate opcional. Habilidades del implante primero; puntos de atributos y árbol de talentos después de demostrar un ciclo jugable, con sinergias y límites para no duplicar bonificaciones. No instalar árboles externos ahora. No premiar acciones repetidas sin coste ni resultados.

## 06 / Arquitectura, mods y datos

Plataforma: Minecraft Java 1.21.1, NeoForge 21.1.267, Java 21. Conservar CalleViva como núcleo modular por dominio; separar JAR solo cuando aporte valor. Servidor autoridad sobre dinero, lotes, contratos, reputación, cyberware, permisos y NPC. Persistencia versionada por UUID/ID estable, SavedData o attachments según dominio; transacciones económicas necesitan un único registro canónico y reconciliación si cruzan inventario vanilla. No asumir atomicidad de NBT frente a interrupciones. Guardado y restauración con copias de prueba, migraciones explícitas, registro de incidentes y auditoría.

Navegación nativa y segmentos sobre geometría real. Reloj de distrito de 24.000 ticks activos (20 min), cuatro fases, pausa sin jugadores en zona; evitar chunks forzados. Limitar percepción, búsquedas de rutas, entidades y respuesta de refuerzos; medir MSPT/TPS con población real. No teleportar cargamento para ocultar fallos de navegación. Protección servidor de vivienda, contenedores, NPC neutrales y áreas seguras; no depender exclusivamente de carteles, scoreboard o comandos del cliente.

Vanilla/datapacks: mapa editable, estructuras NBT, señalética, mobiliario, recetas, tags, tablas de botín y configuración de servidor. Instalación solo en volumen compatible y vacío tras comprobación previa; no sobrescribir construcciones. Mods externos: FramedBlocks 10.6.3 ya probado en perfil experimental; otros candidatos solo si resuelven necesidades concretas con licencia, versión exacta, dependencias, SHA512 y pruebas aisladas. Cyberware y talentos son propios o referencia, no dependencia obligatoria. Mantener perfiles base y experimental; no publicar binarios ajenos ni introducir gastos.

## 07 / Hitos, aceptación y trabajo autónomo

**H0 — Consolidación.** Integrar mapa amueblado, nueve civiles y ocho miembros de bandas de prueba, jornada simultánea 24.000 ticks, censo y fondos/cargas consistentes; ambos perfiles CI verdes; instalación no destructiva. Comunicación: entregar versión instalable y evaluar el recorrido. No aceptar 17 NPC por sumar ramas sin probarlas juntas.

**H1 — Sociedad viva.** Militech, Chatarreros, Quimiobarones, Trauma Team, matasanos y fixer identificables; tres cadenas causales verificadas como mínimo, pedidos multiemisor y al menos una entrega física A→B; ruta neutral completa (recuperar, vender, comer, aceptar/entregar, alquilar); Trauma Team discrimina cobertura y protege extracción sin agredir neutrales. Comunicación: demo, balance económico e identidad de las organizaciones.

**H2 — Cyberware propio.** Tres piezas piloto visibles, atributos funcionales, habilidad activable, compra e instalación/retirada real, stock, capacidad, GUI, sincronización, prueba de muerte y reconexión. Desarrollar en paralelo con H1 cuando no bloquee integración. Comunicación: prueba jugable del cuerpo modificado y balance. H2b (posterior): talentos, atributos RPG y sinergias con implantes.

**H3 — Primera versión jugable.** Modpack privado reproducible, mapa y guía de instalación; prueba dedicada con dos clientes durante 30 min, reinicio y concurrencia, protección de inventario/vivienda, medición de TPS (objetivo ≥19 sostenidos), evaluación visual y funcional; verificar que el distrito opera sin que el jugador active acontecimientos. Comunicación: entregar y decidir expansión; no lanzar públicamente sin aprobación explícita.

Agente A: economía, contratos, entrega, vivienda y servicios, cobertura/factura de Trauma Team y abastecimiento de matasanos. Agente B: mundo editable, instalaciones, recorridos, arte original, perfiles y empaquetado; no diseñar segundo núcleo cyberware. Dirección central: facciones, reputación, respuesta armada de Trauma Team, cyberware/RPG, seguridad, integración y resolución de regresiones. Ramas: A experiment/workshop-loop, B experiment/district-integration, central experiment/faction-life. Cada activación debe entregar código/recursos y pruebas, no solo diagnóstico; si falla CI, reparar causa y preservar pruebas antes de avanzar. HEAD esperado, un commit que dispare CI por agente, comprobación exacta y checkpoint #8. No tocar ramas ajenas excepto intervención central expresamente autorizada y registrada. No fusionar main, no costes, ni eludir cuotas. Si un bloqueo real persiste tras alternativas razonables, comunicar evidencia y solicitar decisión; las puertas de hito son revisión, no prohibición de trabajo experimental independiente. El chat central no trabaja en segundo plano por sí solo.

## 08 / Evidencia, decisiones y mantenimiento

Estado al corte de esta edición: base 17 identidades distribuida en ramas, no validada conjuntamente; B interiores validó 22/22 GameTests en ambos perfiles (3e1adfd, CI 46323792924); A 9b1350d falló por ocho domicilios para nueve roles, corrección central bfed34e publicada, CI pendiente. Cyberware 9bf344a implementa catálogo piloto, ranuras, capacidad, atributos, óptica y SavedData de prueba; comandos administrativos, no clínica, GUI, render ni compra aún. CI exacta del nuevo commit central pendiente de recuperar. Las pruebas de código no prueban recorrido de cliente ni reinicio real.

Decisiones aprobadas: cyberware propio, nombres de trabajo Militech/Chatarreros/Quimiobarones/Trauma Team/Matasanos/Fixer, separación médica/quirúrgica, libertad neutral, acontecimiento causal, no “nuevas rutas” genéricas. Provisionales: censo final, precios y capacidad, grado de expansión vertical, distribución de locales, cobertura y tarifas, balance de facciones, catálogo de piezas. Cambiar el diseño mediante revisión documentada, sin reescribir evidencia histórica. En cada revisión: versión/fecha, decisión nueva, razón, sistemas afectados, responsables, migración y test de aceptación.

**Referencias operativas:** GitHub Romanticism-AI/cyberpunk-mmo, issues #4 (reglas técnicas), #8 (coordinación), #10 (mandato y enmiendas). GDD 01 y pruebas existentes siguen como base técnica. Referencias de investigación: github.com/Flaxbeard/Cyberware; github.com/w1shadel/Cyberware-Reforged; github.com/Perigrine33/Cybernetics; docs.neoforged.net/docs/1.21.1/. No se declara inspección exhaustiva de fuentes ni reutilización de código. El presente documento es la guía de diseño v0.1; el repositorio y sus pruebas son la evidencia de implementación.
