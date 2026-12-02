# Ecología y atlas de recursos — v3 experimental

Rama experiment/district-link-inbox. Reemplaza el origen orgánico T2 de ECONOMY_PROGRESSION_V2.md.

## Reglas
N = nivel global; R = rango de la profesión. T1: N1/R1; T2: N6/R2 (1210 XP global y 600 profesional); T3: N15/R3 (15043 global y 3000 profesional). La caza usa nivel global, no oficio; despiece usa Cocinero. Alianza permite entrada territorial, no extraer ni matar fauna de tier bloqueado. Comercio/transferencia de un objeto ya extraído no se prohíbe. La extracción usa clic derecho, distancia 4,5, línea de visión, reserva exclusiva, herramienta invariable y verificación en inicio y fin. Tiempo base antes de herramienta/talentos. No romper el bloque; sin botín vanilla.

| Recurso | Forma y ubicación | N / R recolector | Herramienta | Tiempo base / cantidad |
|---|---|---|---|---|
| Heces T1 | Pila baja U01 (87,58,113) | 1/1 | Mano vacía (o compatible) | 6 s / 1 |
| Guano T2 | Pilas U01 (79,58,113), (85,58,119) | 6/2 | Espátula T2 | 11 s / 1 |
| Sustrato condensado T3 | Bloque Q03 (75,50,113) | 15/3 + permiso | Desmontador industrial | 18 s / 1 |
| Chatarra T1 | Depósito superficie (74,65,114), (74,65,118) | 1/1 | Mano vacía o compatible | 7 s / 2 |
| Chatarra T2 | U01 (72,58,112) | 6/2 | Martillo T2 | 11 s / 2 |
| Chatarra T3 | S03 (114,65,93) | 15/3 + permiso | Desmontador T3 | 19 s / 3 |
| Componentes T1 | Aparato superficie (78,65,114) | 1/1 | Llave T1 | 9 s / 1 |
| Componentes T2 | Aparato U01 (88,58,112) | 6/2 | Martillo T2 | 13 s / 1 |
| Componentes T3 | Aparato S03 (121,65,105) | 15/3 + permiso | Desmontador T3 | 22 s / 2 |

Herramientas en Taro: llave 2 CH, 80 usos; martillo 3 CH + 1 componente, 140; espátula 2 CH + 1 componente, 100; desmontador 4 CH + 2 componentes, 220. Los nodos de guano requieren espátula, no martillo; bloque condensado requiere desmontador. Durabilidad sólo baja al terminar extracción. El tiempo efectivo se reduce con herramienta y talentos, con suelo de la mitad del base.

## Fauna y economía
U01: 10 ratas y hasta 6 murciélagos nativos. Dos reservas de guano independientes de 2 unidades cada una; producción una unidad por depósito servido cada 1800 ticks activos (90 s), sólo con murciélago vivo cuyo refugio es más cercano a ese depósito; sin generación por jugadores ni cuando no hay fauna. 6 puntos de vuelo. Tras baja, llegada de reemplazo a partir de 2400 ticks (120 s). Q03: hasta 8 mutantes; condensación 1 unidad cada 3600 ticks, requiere al menos 2 vivos y 5 residuos disponibles, consume 3; cap 3. Las reservas históricas se conservan. Ratas y murciélagos no entregan XP vanilla. Caza N1/N6/N15. T1 y T2 sueltan cuerpo; T3 carne mutante directamente. Cuerpo rata 4 cr, carne 6; cuerpo murciélago 16, carne 24; mutante 60. Calidad 50/100/120/140%. Despiece rata R1 cuchillo, murciélago N6/R2 cuchillo, conserva calidad. Brocheta T2 N6/R2, carne y vara, 16 XP profesional. Ivo compra cuerpos/carne T2 y los procesa con materia orgánica en stock independiente de 4; vende brocheta 42 cr. No mezcla T2 con carne T1. Fertilizantes: T1 1 unidad de sustrato al vender, T2 2, T3 3, calidad y rendimiento agrícola diferenciados. Pedido ordinario de caza T1 32 cr por 2 unidades; contratos previos mantienen 5 cr.

## Otros recursos no pertenecen a escalera T1–T3 de extracción
Agua estancada U02 (72,58,119), botella vacía, 32 por día activo. Purificadora (74,58,121), 4 cr. Cultivos públicos (86,58,116),(88,58,116) semillas y agua; protegidos (76,58,121),(78,58,121), acreditación de alquimista y Químico R2; fertilizantes opcionales. Molino (80,58,121), harina a partir del cultivo. B01 cuba pública cercana a (58,65,76) usa insumos del comedor y 60 s activos, 4 bioproteínas. Firmware se extrae mediante brecha de nodo electrónico superficial con talento y RAM; no en U01/S03. No se añadieron tiers artificiales a agua o cultivos.

## Instalación y comprobaciones
Mapas nuevos: bind_map vincula suelo de guano si aire en coordenadas; bind_frontier convierte bloque condensado. Mapas existentes: /district bind_fauna (administrador) valida puntos, coloca dos guanos, restaura antiguo reciclador y migra Q03 si está cargado. No reinstalar distrito. /district resources muestra atlas de nodos derivado del catálogo y Sima lo recomienda. Los modelos del suelo tienen geometría baja, agotado invisible; assets de objeto utilizan texturas vanilla provisionales. Murciélago usa modelo/animación vanilla. No se afirma arte definitivo.

Comprobado: ResourceAccessTest ejecutado con Java 21 local, 1003 aserciones, SHA de DistrictBalance, ResourceAccess y ProfessionalProgress idénticas al repositorio. Simulación estática del geometry.mcfunction: 6 refugios con aire, 2 puntos de guano sobre suelo y alcanzables desde la escalera; 188 celdas alcanzables. FaunaGameTests y geometría ampliados pero aún no ejecutados en NeoForge. CI anterior a esta revisión fallaba, logs BlobNotFound. Revisar además pruebas históricas con expectativas v1, no considerar esta rama compilada hasta CI verde. No merge main.
