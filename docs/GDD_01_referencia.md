# UNA CALLE VIVA
## GDD 01 · Especificación funcional del prototipo urbano

**Versión:** 0.1 · 28 de noviembre de 2026  
**Estado:** propuesta de diseño para validar; no implementada.  
**Plataforma objetivo:** Minecraft Java 1.21.1 / NeoForge / servidor dedicado.  
**Alcance:** 1 calle, 17 NPC persistentes, 1–2 jugadores de prueba.

> Propósito: demostrar que una sociedad urbana pequeña puede producir actividad, recursos, oportunidades y conflictos sin esperar a que un jugador los active; y que sus funciones podrán ser asumidas por jugadores con el tiempo.

## 01 · Principios y límites

- **Mundo primero:** los NPC tienen necesidades, horarios, lugares y relaciones. No se generan simplemente frente al jugador para iniciar combates o entregar misiones.
- **Cargos, no clases:** nadie comienza siendo fixer, mercenario profesional, propietario de un complejo ni líder de banda. Los cargos se adquieren por experiencia verificable, relaciones y activos. Las acciones básicas están disponibles desde el principio.
- **Poder transferible:** los NPC institucionales ocupan funciones que podrán asumir jugadores. Los civiles y servicios de contingencia permanecen como población de fondo; no se elimina indiscriminadamente a los NPC.
- **Interdependencia:** recuperar, transformar, transportar y comercializar materiales alimenta contratos y relaciones. No hay premios ilimitados por eliminar enemigos.
- **Persistencia y equidad:** el servidor es autoridad sobre dinero, recursos, reputación, propiedades y NPC. No se exige permanecer conectado para conservar una vivienda comprada.
- **Alcance controlado:** no se desarrollan todavía conducción, ciberware, creación avanzada de armas, hambre obligatoria, grandes guerras, control territorial definitivo, ciudades generadas ni diálogos mediante IA generativa. El combate inicial usa un arma ficticia genérica de prueba, con adaptador para un mod de armas si resulta viable.

### Qué significa éxito

Un jugador puede observar una calle operativa, recuperar materiales, negociar, aceptar un trabajo real, cobrarlo, comprar comida y alquilar o adquirir una vivienda. Puede reconocer a los mismos habitantes tras desconectarse. Dos bandas actúan sin depender de que él esté presente, pero no bloquean permanentemente el progreso. Una parte de la actividad del fixer puede delegarse posteriormente a jugadores sin reescribir el sistema.

## 02 · Escenario espacial: Distrito 01

Se propone un recinto plano de **96 × 64 bloques**, mayor que el boceto de 48 × 48 para poder probar navegación, interiores y cobertura. No es un plano arquitectónico final. Coordenadas locales X/Z; suelo Y=64, niveles residenciales Y=65, 70, 75, 80. Las fachadas miran hacia la calle.

| ID | Ubicación (X / Z, inclusive) | Instalación y función |
|---|---|---|
| H01 | 4–29 / 2–23 | Edificio de viviendas; cuatro plantas, dos unidades por planta, escalera y vestíbulo |
| M01 | 35–60 / 2–23 | Mercado: alimentos, ferretería tecnológica y oficina del fixer al fondo |
| GA | 66–91 / 2–23 | Refugio de Chatarreros, cuatro camas y patio restringido |
| GB | 4–29 / 40–61 | Refugio de Quimiobarones, cuatro camas y patio restringido |
| W01 | 35–60 / 40–61 | Taller: almacén, banco de trabajo y punto de entrega |
| S01 | 66–91 / 40–61 | Desguace público: 12 nodos de recuperación y zona de carga |
| C01 | 0–95 / 27–36 | Calle neutral, acceso por X=0 y X=95 |
| C02 | 0–95 / 24–26 y 37–39 | Aceras, puntos de espera y conexiones peatonales |

**Reglas constructivas:** calles de 10 bloques de ancho; aceras de 3; puertas y rutas principales de al menos 2 de ancho y 3 de alto; escaleras accesibles sin saltos obligatorios. Las franjas libres entre parcelas sirven como callejones. Al menos 8 puntos de cobertura etiquetados, cuatro por mitad de calle, sin bloquear la circulación. Dos salidas por zona conflictiva. Los NPC no cruzan paredes, no abren puertas privadas y no rompen bloques para navegar. Las cubiertas no necesitan ser transitables en esta versión.

**Zonas y seguridad:** H01, M01, W01 y S01 son zonas neutrales protegidas (sin daño entre entidades, excepto pruebas administrativas aisladas). Los dos refugios son restringidos; la calle y los callejones permiten conflictos NPC localizados. Un jugador neutral puede cruzar la calle sin ser atacado por mera proximidad. Punto de aparición: (48,65,32), mirando al mercado. Si la ruta está en conflicto, usa el punto seguro del vestíbulo H01. Marcadores iniciales de patrulla: oeste (15,65,32), este (80,65,32), cruce central (48,65,32), accesos GA (78,65,24) y GB (17,65,39). Los exploradores alternan acceso propio y cruce; los patrulleros mantienen su mitad. Los marcadores deberán comprobarse tras construir el recinto.

## 03 · Población exacta y reparto de viviendas

**17 identidades persistentes; ninguna aparición aleatoria de NPC adicionales en v0.1.** Nueve civiles/servicios neutrales y ocho miembros de bandas. La cantidad de entidades visibles puede bajar por descanso, incapacitación o virtualización; el censo no cambia. Cada identidad tiene ID, nombre, domicilio, afiliación, agenda y estado propios. Los nombres y facciones son provisionales y originales.

| ID / nombre | Ocupación y afiliación | Lugar de trabajo / domicilio |
|---|---|---|
| N01 Mara | Fixer NPC independiente | M01 oficina / H01-01 |
| N02 Ivo | Vendedor de comida | M01 puesto A / H01-02 |
| N03 Nela | Comerciante de materiales | M01 puesto B / H01-03 |
| N04 Taro | Mecánico y responsable del taller | W01 banco / H01-01 |
| N05 Vera | Administradora de viviendas | H01 vestíbulo / H01-02 |
| N06 Lio | Recuperador de chatarra | S01 / H01-03 |
| N07 Sima | Recuperadora de electrónica | S01 / H01-03 |
| N08 Rook | Transportista a pie | M01 ↔ W01 ↔ S01 / H01-04 |
| N09 Ada | Auxiliar del taller | W01 / H01-04 |
| A01 Bronce | Jefe de Chatarreros | GA / GA cama 1 |
| A02 Vigía del desguace | Guardia de acceso | GA / GA cama 2 |
| A03 Cobre | Patrullero de Chatarreros | Calle este / GA cama 3 |
| A04 Tiza | Explorador de Chatarreros | Calle este / GA cama 4 |
| B01 Sable | Jefa de Quimiobarones | GB / GB cama 1 |
| B02 Hilo | Guardia de acceso | GB / GB cama 2 |
| B03 Aguja | Patrullera de Quimiobarones | Calle oeste / GB cama 3 |
| B04 Velo | Explorador de Quimiobarones | Calle oeste / GB cama 4 |

**H01:** unidades 01–04 reservadas a los nueve habitantes neutrales (2, 2, 3 y 2 personas respectivamente); 05–08 disponibles para jugadores, una o dos unidades por planta según numeración consecutiva. Cuatro viviendas de jugador, cada una con puerta, cama, contenedor personal y espacio decorable. Las ocho camas de banda están en los refugios, no en el edificio común. No existen NPC sin domicilio ni trabajadores ficticios ocultos. Los suministros externos se declaran explícitamente como una abstracción económica.

## 04 · Reloj, rutinas y obligaciones

Un día lógico dura 20 minutos reales de simulación activa. Se divide en cuatro fases de cinco minutos: 00:00–06:00 (descanso), 06:00–12:00 (mañana), 12:00–18:00 (tarde), 18:00–24:00 (noche). El reloj se pausa cuando no hay jugadores conectados al distrito; no se obliga a mantener chunks cargados. Los horarios son objetivos, no teletransportes: caminar hasta el destino tiene prioridad y, si una ruta falla, se aplica el protocolo de recuperación. Los NPC pueden interrumpir una rutina por peligro.

| NPC | Mañana | Tarde | Noche | Descanso |
|---|---|---|---|---|
| N01 | Revisa demanda, abre oficina | Contratos y pagos | Cierra; vuelve a casa | H01 |
| N02 | Abre puesto, revisa existencias | Vende; visita taller si necesita reparación | Cierra y regresa | H01 |
| N03 | Compra materiales y abre | Vende / prepara exportación | Cierra y regresa | H01 |
| N04 | Revisa insumos; fabrica | Entrega productos y presta servicio | Cierra taller | H01 |
| N05 | Abre recepción, tramita vivienda | Revisa zonas comunes | Cierra, vuelve a casa | H01 |
| N06 | Recupera chatarra y entrega | Segunda ronda | Regresa a casa | H01 |
| N07 | Recupera electrónica y entrega | Segunda ronda | Regresa a casa | H01 |
| N08 | Ruta S01 → W01 | Ruta M01 ↔ W01 | Entrega final si hay carga | H01 |
| N09 | Ayuda a producir y ordenar | Entrega y espera solicitudes | Cierra con N04 | H01 |
| A01/B01 | Revisa estado de su grupo | Permanece en base; recibe informes | Revisa recursos | Refugio |
| A02/B02 | Guardia en acceso | Guardia en acceso | Guardia en acceso | Descanso; A03/B03 releva |
| A03/B03 | Patrulla asignada | Descansa y patrulla corta | Patrulla de regreso | Guardia de acceso |
| A04/B04 | Reconocimiento de calle | Patrulla exterior | Regresa a base | Refugio |

Los civiles no necesitan micromanejar hambre, dinero individual o necesidades biológicas en el MVP. Su rutina es suficiente para observar desplazamientos y relaciones laborales. Los puestos cierran físicamente; una taquilla neutral del mercado permite entregar contratos ya aceptados, sin ofrecer nuevas misiones, y comprar únicamente comida básica durante la noche. La gestión de vivienda se puede completar en un terminal de H01 aunque N05 esté fuera. Se evita así que la agenda vuelva injugable el prototipo.

## 05 · Comportamiento e interacción por identidad

| NPC | Acciones verificables | Interacción con jugador |
|---|---|---|
| N01 | Detecta déficit W01, reserva presupuesto, publica y valida encargos | Hablar, ver trabajo, aceptar, entregar, consultar reputación; rechaza contratos imposibles |
| N02 | Mantiene inventario de comida, abre/cierra, recibe reposición | Comprar y vender solo raciones según stock y presupuesto |
| N03 | Compra recursos, vende materiales y kits, exporta excedentes | Comercio, precios visibles, notificación de falta de stock o fondos |
| N04 | Solicita insumos, produce kits, registra pedidos | Fabricar en banco público, consultar demanda; no instala ciberware aún |
| N05 | Tramita compra, alquiler y acceso a unidades; revisa vestíbulo | Ver unidades, adquirir, renovar, recuperar bienes tras vencimiento |
| N06 | Extrae chatarra de nodos reales, reserva carga | Saludo; informa de nodos disponibles; no entrega recursos gratis |
| N07 | Extrae electrónica de nodos reales, reserva carga | Saludo; informa de disponibilidad; no genera contratos propios |
| N08 | Transporta lotes reales, devuelve reserva si no entrega | Consultar destino/carga general; no puede ser saqueado para duplicar objetos |
| N09 | Mueve insumos dentro de W01, apoya producción y entregas | Explica receta y estado de taller; remite al responsable |
| A01/B01 | Mantiene miembros, asigna patrulla y emite alertas | Advertencia territorial; información de facción; sin reclutamiento aún |
| A02/B02 | Vigila puerta; informa intrusión | Advertencia; permite retirada; bloquea acceso privado |
| A03/B03 | Patrulla ruta, reconoce aliados y rivales | Ignora neutrales; advierte en zona restringida; responde a agresión |
| A04/B04 | Reconoce alrededores e informa incidentes | Ignora neutrales, se retira si hay riesgo; no vende ni da misiones |

**Diálogo:** clic secundario abre interacción contextual, con máximo cuatro acciones relevantes. Un civil en pánico no abre comercio: muestra mensaje de indisponibilidad y huye; al regresar a su puesto reanuda el servicio. El jugador puede observar, hablar, comerciar o ignorar. No se premia molestar a un NPC. No se requieren conversaciones libres ni voces; mensajes cortos y animaciones son suficientes.

## 06 · Motor de conducta y respuesta a incidentes

Primero se implementa una máquina de estados finita, con prioridades y temporizadores, no un modelo generativo ni un árbol complejo por cada persona. Cada NPC comparte una base de percepción, navegación y memoria, con parámetros de rol.

| Prioridad | Estado | Entrada / salida |
|---|---|---|
| 1 | INCAPACITADO | Salud llega a cero; retira entidad de combate y vuelve tras 120 s activos en su hogar |
| 2 | HUIR / RETIRARSE | Civil detecta daño o alerta; combatiente sin munición, salud ≤30% o sin ruta de combate; sale al llegar a punto seguro |
| 3 | ALERTA / COBERTURA / COMBATE | Rival visible o agresión válida; civil no combate; banda intenta cobertura o respuesta; sale al perder contacto o retirarse |
| 4 | INTERACCIÓN | Conversación o transacción válida; interrumpible por peligro; timeout 20 s sin actividad |
| 5 | TRABAJO / PATRULLA / TRANSPORTE | Agenda y objetivo disponible; sale al terminar, cambiar fase o aparecer peligro |
| 6 | DESCANSO / ESPERA | Sin tarea disponible, descanso programado o espera temporal de ruta |

**Percepción de prueba:** búsqueda de entidades en radio de 16 bloques para vista, 12 para eventos sonoros simulados (evento del servidor, no micrófono). Vista requiere línea de visión; el ruido solo orienta hacia su origen, no identifica automáticamente al autor. La evaluación ordinaria ocurre cada 10 ticks; se escalona entre NPC. Al perder contacto visual, recordar la última posición hasta 8 s. No seguimiento a través de paredes. Civil se aleja hacia un punto seguro y espera 20 s desde la última alerta antes de retomar la rutina.

**Combate de prueba:** solo bandas y jugadores que participen voluntariamente o entren en zona restringida tras aviso. El arma genérica tiene cargador de 6, reserva de 12, recarga de 2 s, intervalo mínimo de 1 s, daño objetivo 2 corazones antes de mitigación. Estos parámetros son de simulación y balance, no equivalencias con armas reales. El disparo se valida en servidor, con línea de visión, distancia de 4–14 bloques y sin aliado o neutral en trayectoria. Sin disparos a través de paredes ni daño a civiles. Si la implementación de armas externas impide validar estas reglas, se utiliza el proyectil ficticio propio.

**Cobertura y apoyo:** los puntos de cobertura son marcadores del mapa, no análisis geométrico de toda la ciudad. El NPC elige el punto libre y alcanzable más cercano, comprueba que oculta su posición respecto a su amenaza actual, y alterna estado cubierto y exposición breve para disparar. Si ninguno sirve, retrocede o se retira. Recarga preferentemente a cubierto. Una alerta avisa solo a miembros existentes de su banda a ≤24 bloques, una vez por incidente con enfriamiento de 45 s; responde como máximo un aliado disponible, si no deja la base sin guardia. No aparecen refuerzos de la nada.

**Persecución:** hasta 12 s desde última visión o 24 bloques de la zona del incidente; termina antes si el objetivo entra a zona protegida. El NPC nunca persigue a un jugador al interior de su vivienda. Si salud ≤30% o munición total =0, se retira y pide ayuda si puede. Al recuperar seguridad permanece fuera de combate 30 s. Los miembros regresan a sus rutas tras terminar el incidente. En el refugio recuperan salud y dotación estándar tras 60 s sin amenaza; es una reposición abstracta, no un inventario comerciable. La incapacitación no genera botín, y al regresar tras 120 s recuperan su dotación estándar.

**Navegación bloqueada:** tras 5 s sin progreso, recalcular ruta una vez; si pasan otros 5 s sin avanzar, elegir otro punto seguro o esperar 10 s y reintentar. Sin teletransporte visible; solo recuperación administrativa cuando la zona no es observable, registrada en log. La incapacidad de encontrar ruta no debe duplicar NPC ni perder carga.

**Incidentes entre bandas:** GA y GB son rivales; neutralidad frente a civiles. Máximo un incidente simultáneo; si dos patrullas rivales se encuentran en calle/callejón y el reloj permite un incidente (enfriamiento global 120 s), se inicia fase de advertencia de 5 s. Si una patrulla se retira, termina; si ambas permanecen, se habilita combate. Máximo dos combatientes por banda en un incidente. Nunca se atacan bases ni servicios neutrales en v0.1. El estado inicial de patrulla permite que los exploradores se crucen en el centro en la tarde, mientras los demás mantienen rutas locales. El jugador puede pasar, esperar o apoyar una facción atacando a su rival fuera de zonas seguras. No hay pérdida permanente de cargos en v0.1.

## 07 · Relaciones, agresión y memoria

| Relación | Regla inicial |
|---|---|
| Civil ↔ civil | Cooperación; sin ataques |
| Civil ↔ banda | Neutral; se aparta de disturbios |
| Chatarreros ↔ Quimiobarones | Rivalidad; conflictos limitados según reglas anteriores |
| Jugador nuevo ↔ todos | Neutral (0); no agresión automática por fama baja |
| Jugador ↔ propiedad privada | Acceso solo por permiso; aviso de 5 s en refugios; en viviendas se deniega directamente |

Cada jugador tiene confianza comercial local (0 a 100), relación separada con cada banda (-100 a 100), y registro de contratos cumplidos. Arranca en 0. Entrega correcta: +5 confianza; cancelar un contrato sin haber recibido anticipo: 0; incumplir plazo: -2 (mínimo 0). Participar y causar la incapacitación de un rival de banda: -15 con la banda afectada, +5 con la opuesta, una sola vez por incidente y máximo +10/-30 de cambio por día. No hay premio en dinero ni experiencia por repetir bajas. Ataque a neutral, cuando la protección lo bloquea, muestra advertencia y no daña ni otorga reputación; no se puede provocar artificialmente confianza. Una banda con relación ≤-30 advierte en su mitad de calle y solo puede iniciar hostilidad si el jugador permanece 5 s en su área de patrulla; nunca en zonas seguras. Relaciones ≥20 muestran saludo favorable (sin descuentos todavía). La confianza no convierte automáticamente a nadie en fixer. Guardar incidentes con ID, autor, objetivo, lugar, hora y resultado; las memorias de combate expiran, el historial social persiste. Jugadores desconectados no pueden ser atacados ni perder reputación por acciones ajenas.

## 08 · Economía y generación de recursos

Moneda: créditos enteros, saldo virtual no transferible por soltar objetos. Jugador nuevo: 0 créditos, herramienta de recuperación básica intransferible y 2 raciones gratuitas no vendibles. No existen aldeanos vanilla, minería libre, drops de mobs, hornos con recetas vanilla ni explotación del entorno dentro del recinto. Solo nodos registrados y recetas autorizadas producen recursos comerciables. La herramienta permite interacción mantenida 2 s; puede competir con NPC por un mismo nodo mediante reserva atómica.

| Recurso | Fuente | Cantidad / tiempo | Uso |
|---|---|---|---|
| Chatarra (CH) | 8 nodos S01 | 2 por nodo; repone a los 90 s tras extracción | Venta, contratos, kits |
| Electrónica (EL) | 4 nodos S01 | 1 por nodo; repone a los 180 s | Venta, contratos, kits |
| Ración (RA) | N02 / importación abstracta | Stock inicial 20; +10/día hasta 30 | Consumible opcional: restaura 2 puntos de hambre si hay déficit |
| Kit de reparación (KI) | W01 / fabricación de jugador | 2 CH + 1 EL → 1 KI; 5 s | Venta, reparación ficticia de herramienta de prueba cuando pierda durabilidad |

La herramienta pierde 1 de 30 puntos de durabilidad por nodo extraído. Un kit restaura 15 puntos, sin superar 30. Si se agota, N04 realiza una recuperación básica gratuita hasta 5 puntos, una vez por día activo; nunca se bloquea completamente el ingreso de un jugador. Los NPC recolectores tienen su propia herramienta no comerciable; cada uno extrae como máximo 2 nodos por fase diurna (N06 4 CH, N07 2 EL), y no reserva más de un nodo a la vez. El jugador puede recoger mientras haya disponibilidad. Las existencias iniciales de W01 son 4 CH, 2 EL y 0 KI. El mecánico fabrica hasta 2 KI por fase diurna si dispone de insumos, y el auxiliar los coloca en el inventario del taller. Los kits se trasladan al comerciante por N08, no aparecen en dos almacenes.

| Artículo | N03 compra a jugador | N03 vende a jugador |
|---|---:|---:|
| CH | 6 | 10 |
| EL | 18 | 28 |
| KI | 32 | 55 |
| RA (N02) | 2 | 5 |

El banco público de W01 permite fabricar KI con materiales propios, sin acceso a almacenes del NPC. Para las pruebas de participación voluntaria, N04 ofrece un arma ficticia genérica por 90 créditos (2 unidades iniciales, no reventa) y lotes de 12 proyectiles ficticios por 12 créditos (6 lotes iniciales, reposición externa de hasta 2 lotes/día hasta 6, sin valor de reventa). Es un instrumento temporal de prueba, no un sistema de armería definitivo. Los ingresos se acreditan al taller. El jugador conserva su equipo al quedar incapacitado y reaparece en el vestíbulo seguro sin recompensa por el incidente. N03 comienza con 400 créditos y stock 6 CH, 3 EL, 2 KI; N02 con 100 créditos y 20 RA; fixer con 600 créditos. N03 no acepta más de 30 CH, 15 EL y 10 KI; N02 máximo 30 RA. El jugador ve existencias y fondos antes de vender. Precios fijos en v0.1 para medir economía; no se diseñan fluctuaciones complejas aún. Las compras trasladan créditos al comerciante; las ventas debitan su saldo. No se compra un artículo más barato de lo que el mismo comerciante paga.

**Economía NPC:** N06/N07 depositan materiales en el contenedor de carga S01; N08 transporta un lote máximo de 4 CH y 2 EL por recorrido al taller si hay capacidad (W01: 12 CH, 6 EL y 6 KI). El transportista también lleva hasta 2 KI a N03, quien paga al taller 32 créditos por kit si tiene fondos y espacio. El taller tiene saldo inicial 0; esos ingresos no son cobrables por el jugador. Los recursos NPC se registran en un único inventario lógico por ubicación (o por lote en tránsito). No se duplican al materializarse. Los trabajadores no cobran salario individual todavía: sus salarios y gastos se abstraen fuera del recinto.

**Límite económico y comercio exterior:** al comienzo de cada nuevo día activo, N03 puede exportar hasta 8 CH, 4 EL y 4 KI sobrantes (prioridad KI, EL, CH), a sus precios de compra, con tope de 120 créditos externos/día; no exporta por debajo de 4 CH, 2 EL o 1 KI. El fixer recibe hasta 120 créditos/día de presupuesto externo si su saldo baja de 600 (sin exceder 600; incluye fondos reservados); N02 importa hasta 10 RA pagando 3 por unidad desde su saldo, con una asignación externa de hasta 30 créditos/día si su saldo baja de 100. N02 nunca supera 100 por asignación, aunque ventas pueden aumentarlo. Estos son los únicos ingresos externos periódicos en créditos; compras de vivienda y alquileres salen al tesoro del sistema, no se reciclan automáticamente. Cada importación, exportación, pago y sumidero queda registrado. Los precios, cantidades y límites son valores de balance propuestos, no resultados de pruebas.

## 09 · Contratos: de necesidades a trabajos jugables

El fixer no crea trabajos solo por reloj. Cada 30 s activos consulta el inventario W01 y su demanda pendiente. Si la suma de stock + entregas ya reservadas cae por debajo de 6 CH o 3 EL, puede publicar un contrato de suministro de hasta 3 CH y 1 EL (lote completo, si cabe en el almacén considerando reservas). Lote: 70 créditos, financiados por presupuesto del fixer, no por dinero inventado al entregar. Máximo dos contratos abiertos/aceptados en conjunto y uno activo por jugador. Si no hay déficit, no se publica; recuperar y comerciar sigue siendo posible. En el futuro, el solicitante podrá ser un propietario o un jugador; hoy el patrocinador externo del fixer financia el encargo de W01.

Estados: BORRADOR → PUBLICADO (70 reservados) → ACEPTADO (un jugador, 10 min activos en línea de plazo) → ENTREGADO → LIQUIDADO. Alternativas: CANCELADO o VENCIDO (libera reserva, no quita objetos al jugador). Oferta no aceptada caduca tras 5 min activos. Una entrega válida consume exactamente 3 CH y 1 EL del inventario del jugador, los acredita a W01, paga 70 y otorga confianza +5, todo en una operación recuperable e idempotente. El plazo se pausa mientras el contratista está desconectado; tras 24 h reales desconectado se cancela y libera reserva. Los NPC no llenan el espacio reservado a contratos; si W01 queda inaccesible se cancela sin penalización. No se exige matar enemigos. El terminal nocturno permite liquidar, no crear contratos.

**Primer ciclo:** el jugador recupera dos nodos CH (4 CH) y uno EL (1 EL), entrega 3 CH + 1 EL por 70, vende la CH sobrante por 6 si N03 tiene fondos, queda con 76; puede pagar una renta de 50 y conservar 26. No se garantiza que siempre exista una oferta: si el taller está abastecido, vender o fabricar son rutas válidas. Esto no es una misión escrita, sino una necesidad cuantificable.

## 10 · Vivienda, comercio y derechos

| Operación | Condición y efecto |
|---|---|
| Alquilar unidad 05–08 | 50 créditos por 60 min acumulados de juego del arrendatario; pago anticipado; acceso exclusivo mientras vigente |
| Comprar unidad 05–08 | 600 créditos, pago único; título persistente; sin mantenimiento en v0.1 |
| Renovar alquiler | Otros 60 min por 50; manual, no endeudamiento automático |
| Convertir alquiler en compra | 600 créditos sin descuento por rentas anteriores; solo el inquilino vigente puede comprar esa unidad |
| Vencimiento | 10 min de gracia de juego; sin nuevo depósito ni decoración; después bienes pasan a depósito de recuperación, unidad libre |
| Recuperar bienes | Gratuito desde N05/terminal, solo titular; nunca se destruyen ni pasan al siguiente ocupante |
| Renunciar a una unidad | Alquiler: sin reembolso; propiedad: devolución al sistema por 300, bienes al depósito; requiere confirmación explícita |

Máximo una vivienda por jugador en v0.1; dos jugadores de prueba, cuatro unidades disponibles para comprobar concurrencia. Si el servidor está vacío o el jugador no está conectado, su tiempo de alquiler no avanza. No hay deuda ni desalojo por ausencia. Las zonas comunes son públicas; propietario/arrendatario controla entrada y almacenamiento. Invitaciones explícitas permiten entrar, no acceder al contenedor privado. Puertas y contenedores se protegen desde servidor; no basta confiar en bloques o carteles. Solo se colocan muebles decorativos autorizados dentro de la unidad, sin tocar estructura, redstone, explosivos, fluidos o rutas. Los bloques decorativos se recuperan junto a los bienes al salir. Las unidades NPC no están a la venta. El edificio pertenece al sistema, no a un jugador todavía.

**Comercio entre jugadores (v0.1):** intercambio directo opcional en mercado mediante ventana de oferta mutua con confirmación de ambos; modificar una oferta invalida confirmaciones. Si falla, no se transfiere nada. Sin subastas, puestos propios, rentas cobradas por jugadores ni préstamos hasta fase posterior. El prototipo puede validarse inicialmente sin intercambio directo, pero es un requisito del cierre funcional.

## 11 · Transición futura del poder: compatibilidad de diseño

No se implementará una conquista completa en la primera calle. Sí se evita codificar que los cargos pertenecen para siempre a una entidad concreta. Cada cargo tiene ID, organización, titular, permisos, instalaciones, presupuesto, obligaciones y delegado de contingencia. Un actor puede ser NPC o jugador. El servicio se asigna al cargo, nunca al nombre de su titular.

| Etapa | Qué permite | Requisito futuro propuesto |
|---|---|---|
| Habitante | Trabajos ocasionales y comercio | Inicio sin título profesional |
| Operador | Contratos especializados | Historial verificable de entregas, confianza y competencia |
| Intermediario | Publicar encargos con fondos propios | Cumplir contratos, capital en garantía y clientes reales |
| Fixer emergente | Oficina, cartera de encargos y red | Desempeño continuado y contrapartes distintas; no multicuentas |
| Titular de cargo | Gestionar recursos, contactos y delegación | Apoyo local, solvencia y proceso de sucesión auditado |

En una fase futura, el fixer jugador podrá recibir una solicitud de W01, depositar una garantía y contratar a otro jugador. El pago del cliente queda retenido; el intermediario fija la oferta, el trabajador cobra al validar, y la diferencia pactada es comisión. La misión de sucesión podrá ser negociación, competencia comercial o evento narrativo con intervención administrativa. No basta superar la fama del NPC: se requiere demostrar que el servicio seguirá funcionando. El territorio se descompone en propiedades legales, influencia comercial y control de facción; ninguna de ellas concede acceso arbitrario a bienes privados. Un titular ausente puede delegar; el NPC de respaldo mantiene servicios mínimos sin confiscar activos. Los administradores pueden interpretar personajes en eventos puntuales, sin repartir dinero o reputación fuera del registro normal. Estas reglas son previsiones de arquitectura, no condiciones numéricas definitivas ni funcionalidades prometidas para el primer prototipo.

## 12 · Persistencia, seguridad y rendimiento

Base de datos propuesta: SQLite en servidor dedicado, migraciones versionadas; alternativa PostgreSQL solo si la escala lo justifica. El identificador persistente del jugador es su UUID. Los NPC, cargos, propiedades, lotes, contratos e incidentes usan IDs propios estables. Los datos incluyen: saldo y movimientos; propiedad, permisos y tiempo activo; estado de nodo y reposición; inventarios de NPC; identidad, posición segura, rol, salud y agenda; memorias y relaciones; reservas y estados de contratos; reloj lógico y versión de datos. El cliente solo solicita acciones, no decide resultados.

Las transacciones económicas requieren atomicidad para los datos propios y recuperación explícita si se cruzan con el inventario vanilla (registro de operación, bloqueo y reconciliación; una transacción SQL por sí sola no garantiza atomicidad entre NBT e inventarios). Las acciones con objetos se confirman solo tras validar cantidades, titularidad, distancia, estado y fondos. Un ID de operación impide liquidaciones duplicadas. Guardar estado en cambios críticos y puntos periódicos; copia antes de cada prueba. Tras reinicio no reaparecen nodos recién agotados, no se reinician alquileres y los NPC no duplican identidades. Se prohíben explotación de inventarios, comandos de usuario, colocación/rotura libre y acceso directo a contenedores técnicos. PvP entre jugadores desactivado en v0.1.

**Simulación activa:** NPC dentro de 48 bloques de un jugador se representan físicamente cuando su zona está cargada; fuera de ese radio se conserva el registro y se actualizan rutinas/traslados abstractos cada 10 s activos, sin crear chunks artificialmente. Un NPC en combate no se virtualiza hasta finalizar o agotar contacto. Al materializarlo, usa último punto seguro y conserva inventario, salud y ruta; no reaparece frente a un jugador si puede evitarse (puntos de entrada fuera de visión). Máximo 17 NPC físicos en el escenario, 4 combatientes concurrentes, sin forzar aparición de extras. Percepción cada 10 ticks, búsquedas por área, máximo dos recálculos de ruta por tick a nivel de distrito (cola). Son metas iniciales a medir, no garantías de rendimiento.

**Instrumentación mínima:** comando administrativo de estado del NPC, zona, tarea, motivo del último cambio, objetivo, ruta fallida, inventario y relaciones; registro de transición con hora; auditoría de contratos, recursos y moneda; contador de entidades, fallos de navegación, frecuencia de decisiones y tiempo de tick. No hace falta interfaz artística para el prototipo técnico.

## 13 · Criterios de aceptación del escenario completo

| ID | Prueba | Resultado exigido |
|---|---|---|
| T01 | Censo, reinicio y carga/descarga de zona | 17 IDs persistentes, sin duplicados; 9 neutrales y 8 bandas |
| T02 | Rutinas durante 2 días activos | Cada civil llega a su destino o registra fallo recuperable; puestos abren/cierran y entregas no aparecen de la nada |
| T03 | Civil presencia incidente | Huye o busca seguridad; comercio se pausa y regresa tras enfriamiento |
| T04 | Enemigo tras muro / aliado en trayectoria | No dispara a través del muro ni contra aliado/neutral; no detecta visualmente sin línea de visión |
| T05 | Patrulla rival y alerta | Advertencia, enfrentamiento o retirada coherente; máximo 4 combatientes y sin refuerzos generados |
| T06 | Combatiente herido / sin munición | Se retira; recarga si procede; respeta zona segura y no persigue indefinidamente |
| T07 | Dos recolectores y un jugador compiten por nodo | Solo una extracción por reserva, cantidad y reposición correctas tras reinicio |
| T08 | Taller en déficit | Contrato aparece si hay fondos; al resolverlo disminuye déficit y se consume reserva una única vez |
| T09 | Venta, compra y fabricación | Saldo e inventario coherentes; sin arbitraje directo ni duplicación por reintento |
| T10 | Dos jugadores intentan adquirir misma unidad | Un titular único; segundo no pierde fondos; acceso y contenedor aislados |
| T11 | Renta expira / desconexión | No corre estando desconectado; gracia y depósito recuperable, sin pérdida de bienes |
| T12 | Incidente y reputación | Cambio acotado, persistente y atribuible al actor correcto |
| T13 | Intercambio entre jugadores | Ambos confirman; cancelación o desconexión devuelve ofertas; sin duplicados |
| T14 | Rendimiento 1–2 jugadores, 17 NPC, 30 min | Objetivo ≥19 TPS sostenidos y p95 de tick ≤50 ms en equipo de prueba documentado, sin errores repetidos; medir, no asumir |
| T15 | Fallo durante entrega o compra | Tras reinicio se reconcilia operación pendiente; no hay doble cobro, recompensa o pérdida de objetos |

## 14 · Orden de desarrollo y siguiente chat

La decisión clave es no implementar todos los sistemas de este documento de inmediato. El riesgo de NPC es prioritario. Cada fase termina con prueba independiente; si una falla se corrige o se simplifica antes de ampliar.

| Fase | Entregable | Puerta de salida |
|---|---|---|
| 0 | Spike técnico: NPC y navegación | Una entidad civil y dos combatientes en una calle de pruebas de 32 × 24; movimiento, percepción, cobertura marcada, retirada, alerta y log |
| 1 | Núcleo de sociedad | 17 identidades, agenda, afiliación, zonas, persistencia y carga/descarga |
| 2 | Recursos y trabajo | 12 nodos, almacenes y transporte, fabricación y primer contrato |
| 3 | Economía y propiedades | Comercio, moneda, 4 apartamentos, alquiler, compra, permisos, depósito |
| 4 | Integración multijugador | Pruebas T01–T15, documentación de fallos, perfil de rendimiento y revisión de balance |
| Posterior | Sucesión y escalado | Fixers jugadores, cargos transferibles, bandas reales y ciberware solo tras validar v0.1 |

### Próximo paso concreto: Spike técnico de IA (no el MMO)

En el siguiente chat, adjuntar este GDD y solicitar la comprobación técnica de Minecraft Java 1.21.1 / NeoForge. Revisar documentación y repositorios reales de bibliotecas de IA y mods de NPC/armas, sus versiones, licencias, API de extensión, dependencias y soporte de servidor. Comparar una entidad propia con una solución existente; elegir la opción mínima que permita controlar estados y persistencia. No asumir que un mod de terceros permite integrar contratos o facciones si no expone API.

Crear un proyecto mínimo reproducible con 3 NPC: civil C, combatiente A y combatiente B (representan N06, A03 y B03 en pruebas, no se agregan al censo). Recinto de bloques básicos 32 × 24, una pared, dos puntos de cobertura y un punto seguro. Primero probar desplazamiento hacia marcadores y huida; luego detección con obstáculos, combate con proyectil ficticio, cobertura y retirada. El aviso de ayuda se valida como evento recibido por un aliado simulado o, en una prueba adicional aislada, un cuarto NPC temporal que no forma parte de la población definitiva. Registrar compilación y pruebas reales en servidor/cliente local; entregar fuentes y pasos de reproducción, no afirmar que funciona en Minecraft si solo se compiló. Si cobertura dinámica resulta inviable, usar posiciones marcadas; si navegación 3D falla, limitar temporalmente a planta baja. Si aun así no se supera el spike, replantear la IA antes de invertir en mapa, economía o ciberware.

**Mensaje de traspaso para el siguiente chat:**

> Utiliza el GDD 01 «Una calle viva» adjunto como especificación de referencia. No desarrolles el MMO completo. Ejecuta la fase 0: investiga y verifica las alternativas técnicas reales de NPC y navegación en NeoForge 1.21.1, elige una arquitectura extensible, y construye el prototipo mínimo reproducible de tres NPC en una calle de prueba. Prioriza comportamiento verificable, registros, código mantenible y pruebas. Documenta dependencias, licencias, versiones, criterios superados y fallos. No inventes compatibilidad ni afirmes haber probado el juego si no se ejecutó. Mantén los 17 NPC y las demás reglas del GDD como objetivo de las fases posteriores.

## 15 · Decisiones pendientes y riesgos

- **Riesgo alto:** navegación en interiores, cobertura y compatibilidad con armas externas. La IA de Minecraft no equivale automáticamente a la de Cyberpunk; el spike comprobará si podemos lograr una aproximación útil.
- **Riesgo alto:** duplicación por fallos entre inventarios y base de datos. Requiere pruebas de interrupción, no solo de uso normal.
- **Riesgo medio:** balance entre producción NPC y demanda de contratos; el taller puede saturarse y dejar de ofrecer encargos. Se medirá frecuencia de ofertas y se ajustará consumo, cuotas y presupuestos antes de agregar contenido.
- **Riesgo medio:** rutas de patrullas, descanso, número de NPC y frecuencia de conflictos. Ajustar con observación de sesiones reales, sin introducir apariciones arbitrarias.
- **Decisiones asumidas:** nombres, dimensiones, zonas, precios, cantidades, cuatro viviendas jugables, protección de civiles, ciclo de 20 minutos y progresión por etapas. Son valores concretos para poder construir y probar, sujetos a revisión del usuario.
- **Fuera del alcance:** comunidad pública, monetización, seguridad a escala MMO, arte final, voz, mapas grandes, guerras de jugadores y NPC sustituidos permanentemente. Este documento no es un mod ni un mapa construido; ninguna prueba de juego se ha realizado aún.
