# RPG 03 — árbol ramificado e integrado
Estado: código implementado, CI y prueba gráfica pendientes. No confundir con árbol definitivo del MMORPG.

## Investigación y decisiones
- Cyberpunk 2077 2.0, planificador oficial: https://www.cyberpunk.net/en/build-planner y https://www.cyberpunk.net/en/news/48958/build-planner-craft-your-cyberpunk-2077-and-phantom-liberty-builds. Cinco atributos, cuatro umbrales 4/9/15/20, ventajas que desbloquean acciones y modificadores. Se adopta la separación de atributos/ventajas/práctica, no sus assets ni su contenido.
- Wynncraft: https://wynncraft.com/updates/2.0 y https://wynncraft.wiki.gg/wiki/Ability_Tree. Arquetipos, habilidades que transforman otras habilidades, prerrequisitos y ultimates; de aquí la organización por dos especializaciones por atributo y los nodos finales con dependencia cruzada.
- Pufferfish's Skills: https://puffish.net/skillsmod/docs/creators/configuration/definition y https://puffish.net/skillsmod/docs/creators/configuration/files/connections. Separación catálogo/grafo/recompensas; se adopta un catálogo nativo con IDs estables, rama, rango, padre, dependencia secundaria y runtime independiente.
- Skill Tree RPG Series 1.21.1: https://github.com/ZsoltMolnarrr/SkillTree/blob/1.21.1/CHANGELOG.md. Condicionar efectos al sistema que los ejecuta (por ejemplo, no aplicar ventajas de armas a fuentes incorrectas). PlayerEx https://github.com/CleverNucleus/PlayerEx: progresión y GUI de personaje. Passive Skill Tree https://github.com/Daripher/Passive-Skill-Tree: grafos extensibles y selección de build. SkillLib https://github.com/Yvliux/SkiLLlib: contraste conceptual con activas de recarga. No se copia código ni se añade dependencia. Se consultaron documentación/repositorios públicos y changelogs, no se afirma auditoría completa del código de terceros.

## Progresión
Nivel 1–30, XP = 25 × encargos liquidados + XP profesional acumulada; un nivel cada 50 XP. Cinco atributos 3–20, siete puntos iniciales + uno por nivel; un punto de ventaja inicial + uno por nivel. Cada ventaja cuesta 1. Cada atributo tiene dos rutas de cuatro nodos (4/9/15/20); los finales requieren una ventaja intermedia de la otra ruta. 40 ventajas para 30 puntos máximos, y los atributos limitan aún más las builds. Se pueden devolver hojas sin romper dependencias; devolver no resetea recargas. Los atributos aún no se reinician. No hay sigilo, agachado, armas inexistentes, ni netrunning ficticio. Temple es negociación y contactos; Inteligencia usa redes reales del distrito y escaneo. Su identidad de combate se ampliará cuando exista infraestructura pertinente. Umbrales, precios y balance provisionales.

## Catálogo operativo
| Atributo | Ruta | 4 | 9 | 15 | 20 |
|---|---|---|---|---|---|
| Constitución | Choque | Fuerza bruta | Umbral de dolor | Adrenalina | Bastión (activa, exige primeros auxilios) |
| Constitución | Supervivencia | Ración de emergencia (activa) | Primeros auxilios | Protocolo de crisis | Superviviente (exige umbral de dolor) |
| Reflejos | Movilidad | Respuesta rápida | Impulso (activa) | Aterrizaje controlado | Impulso aéreo (exige corredor urbano) |
| Reflejos | Mensajería | Mensajero | Corredor urbano | Carga estabilizada | Entrega exprés (exige impulso) |
| Técnica | Fabricación | Desmontaje preciso | Microsoldadura | Banco calibrado | Producción industrial (exige técnico de campo) |
| Técnica | Cromo | Kit de campo (activa) | Técnico de campo | Ajuste de cromo | Sobremarcha (exige microsoldadura) |
| Inteligencia | Escaneo | Lector de señales (activa) | Cartografía de red | Optimización ICE | Barrido profundo (exige canal de encargos) |
| Inteligencia | Red urbana | Canal comercial (activa) | Canal de encargos | Monitor de servicios | Analista del distrito (exige cartografía) |
| Temple | Comercio | Negociador | Cliente habitual | Intermediario | Mayorista (exige buenas referencias) |
| Temple | Relaciones | Don de gentes | Buenas referencias | Negociar plazo | Red del Fixer (exige cliente habitual) |

Cada descripción exacta se mantiene en DistrictTalents.java y se envía al cliente desde el servidor. Activas: ración consume un objeto real y cura, Bastión consume agotamiento y requiere comida, impulso usa física vanilla horizontal, kit consume objeto real y repara armadura, lector escanea nodos, informe consulta stocks, encargos accesibles, atención y boletín según nodos adquiridos. Recargas en ticks activos persisten por UUID; no se reinician con devolución. No se otorgan créditos por lanzar habilidades. Fabricación modifica duración, no materiales ni pagos. Comercio transfiere el precio real entre presupuestos, descuento limitado sin arbitraje inmediato; plazo extendido sólo en nuevas reservas, no aumenta recompensa. Referencias conservan gates de práctica.
## Interfaz
P abre árbol nativo: cinco pestañas, 2 rutas, 4 rangos, estado por nodo, dependencias y detalle, aprender/devolver, tres ranuras de habilidades seleccionables. V/B/N ejecutan la capacidad asignada y el HUD muestra su recarga. Build, ranuras y recargas persisten; no se permite equipar una habilidad no aprendida. /district_rpg conserva inspección y acciones, /district_rpg cast <ration|bastion|dash|patch|scan|report> y /district_rpg refund <id>. Fuera del distrito no se puede comprar, activar o visualizar el build. Escala GUI reducida requiere prueba manual; no se afirma fidelidad visual exacta a Cyberpunk.
## Migración / seguridad
Schema 3 conserva atributos y los nodos previos compatibles con nuevas dependencias. Elimina ventajas de sigilo inoperantes y devuelve automáticamente sus puntos, al igual que dependencias cambiadas. No se toca XP profesional, créditos ni cyberware. CI v2 aprobado (46658619661); v3 no validado todavía. GameTest district_talents amplía grafo, presupuesto, refund, persistencia, recargas, codec, asignación persistente, economía real y fórmulas. Pruebas manuales necesarias: seis acciones, multijugador, balance, HUD y pantalla. No se ha probado combate real con armas especializadas. Próximos: prueba de jugabilidad/feedback, mejorar variedad dentro de cada ruta, ampliar eventos de combate y netrunning sólo cuando tengan gameplay real.
