# Canon de armamento — calidad externa, tiers y progresión
Decisión del usuario 2026-12-01: no producir modelos ni animaciones originales de armas. Reutilizar recursos existentes de TaCZ o paquetes externos compatibles y con licencia revisada, sin redistribuir modificaciones. Identidad del ítem de juego, tier, tecnología, familia y representación son independientes. No utilizar los modelos rechazados en juego; los archivos existentes se preservan exclusivamente como fixtures de regresión y no se instalan en cliente/servidor de evaluación. En el perfil jugable si no existe representación externa, no se fabrica ni utiliza el equipo; NPC sin recurso no participan en combate. El baseline sin TaCZ queda sin armamento jugable; el GameTest usa flag de laboratorio explícito, no producción. No se han creado nuevos modelos. No se ha confirmado calidad gráfica de los recursos externos todavía. 
## Progresión del personaje
Inspiración Cyberpunk 2.0 https://www.cyberpunk.net/en/news/49060/update-2-0 y tiers/slots https://cyberpunk.fandom.com/wiki/Cyberpunk_2077_Weapons. MMO propio con nivel máximo 30: T1 nivel 1/mecánica 1, T2 6/2, T3 12/3, T4 20/4, T5 27/5. El nivel del usuario y el grado del objeto se verifican al ejecutar acción, recargar, fabricar, instalar y mejorar; compartir equipo no evade el nivel. Mecánica sólo condiciona servicio/fabricación, no el uso. Coste de fabricación: materiales base del catálogo multiplicados por tier; objetos recién fabricados vacíos. Dos planos de organización requieren reputación y familiaridad; T2 Chatarreros >=2 y 1 familiaridad; T4 Quimiobarones >=8 y 3 familiaridad. Reglas de misión sólo permiten intervención contra oponentes del tier accesible; los dos scouts/patrullas iniciales llevan equipo lateral de T1 para evitar un bloqueo de progreso en una organización. Los NPC no entregan armas automáticamente al retirarse. No se habilita loot ni economía de comerciantes nueva. Los contratos siguen siendo voluntarios y sin afiliación obligatoria.
## Catálogo lógico (no son nuevos modelos)
| ID | Tecnología/familia | Tier base y techo | nivel/rango inicial | fabricación CH/EL | requisito adicional | recurso |
|---|---|---|---|---|---|---|
| sidearm | Power/lateral | 1→2 | 1/1 | 5/2 | general | TaCZ stock glock_17 |
| compact | Power/repetidor compacto | 2→3 | 6/2 | 12/6 | general | TaCZ stock ump45 |
| repeater | Power/repetidor | 3 fijo | 12/3 | 24/9 | general | TaCZ stock m4a1 |
| scatter | Power/dispersión | 3 fijo | 12/3 | 27/6 | general | TaCZ stock m870 |
| precision | Power/precisión | 4 fijo | 20/4 | 36/16 | general | TaCZ stock m700 |
| tech_lance | Tech/pulso | 3→4 | 12/3 | 24/12 | talento según uso, celdas | bloqueado, sin recurso aprobado |
| ion_driver | Tech/pulso avanzado | 4→5 | 20/4 | 36/20 | plano Quimiobarones | bloqueado |
| smart_link | Smart/enlace | 3→4 | 12/3 | 21/12 | implante manos + cyberdeck + talento y RAM para uso | bloqueado |
| baton | melee/contundente | 1 fijo | 1/1 | 3/0 | general | bloqueado |
| cutter | melee/filo | 1 fijo | 1/1 | 4/1 | general | bloqueado |
| industrial_ram | melee/contundente | 2 fijo | 6/2 | 16/4 | plano Chatarreros | bloqueado |
| mono_cutter | melee/filo | 2 fijo | 6/2 | 12/6 | general | bloqueado |
| shock_maul | melee/contundente | 3 fijo | 12/3 | 30/9 | general | bloqueado |
| field_guard | defensa activa | T2 objetivo | 6/2 | por revisar | consume celdas | bloqueado fuera de laboratorio |
IDs son internos por persistencia, presentación stock original sin copiar assets. Los cinco IDs stock se verificaron en el código oficial rama 1.21.1; no son una selección artística definitiva. El perfil permite bindings explícitos de otros IDs externos, no namespace de prototipos. Selección posterior prioriza Cyber Armorer, EMX-Arms, otros paquetes verificados. Cyber Armorer requiere FCE y está publicado 1.20.1; no se afirma compatibilidad. No se usa representación Power genérica para Smart/Tech. T5 no tiene nuevo modelo: únicamente calibración de chasis Tech pendiente. 
## Mejora
No cualquier arma se mejora. Las cinco familias lógicas serviceable de la tabla tienen una sola calibración, nunca saltan grados; el resto se reemplaza por equipo de mayor tier o se conserva para uso de nicho. /districtcombat upgrade verifica banco Taro, nivel/rango del siguiente tier, familiaridad de familia >= tier siguiente y plano. Coste CH=2*baseCH+3*tier destino; EL=2*baseEL+2*tier destino. Preserva arma, cargador y módulo, una sola transacción; +5% daño de juego como efecto provisional. Ej.: sidearm T2 exige nivel6/rango2/2 intervenciones familia, 16CH/8EL. No permite convertir un lateral T1 en pesado T5. 
## Ranuras
T1 ninguna. sidearm T2 y compact T3 sólo tras calibración; Tech/Smart especializados desde T3; precision T4 una ranura fija. Repeater/scatter sin módulos incluso a T3; melee sin firmware de fuego. Máximo un módulo permanente, alternativas no acumulables. No hay segunda ranura hasta diseñar objetos excepcionales de T5. Compatibilidad mínima de tier y tecnología, rango y materiales, no instalar en objeto ajeno/detached; persistencia en objeto, no duplica beneficios por conversión. La fabricación/instalación actual es servicio personal con componentes físicos; plan futuro: módulos comercializables fabricados por técnicos, no inventar comercio funcional.
| Módulo | Tier mínimo | CH/EL | rango | efecto RPG / contrapartida |
|---|---:|---:|---:|---|
| Recuperador cinético |2|3/3|2| menos gasto aguante, recuperación de acción más larga |
| Regulador de ciclo |3|6/5|3| acción más corta, más aguante |
| Condensador de pulso |3|4/4|3| preparación más corta, más aguante |
| Acumulador aislado |4|8/6|4| menos aguante, preparación más lenta |
| Coprocesador neural |3|3/5|3| acción más corta, doble RAM |
| Interfaz bajo consumo |4|7/7|4| menos aguante, acción más lenta, RAM normal |
Son valores de balance de juego, no especificaciones físicas. No se introducen bonificaciones de sigilo inexistentes. Accesorios TaCZ (ópticas y otros) siguen separados y bloqueados hasta transacción de inventario y autorización; no contar dos veces stats externos.
## Verificación
CI anterior 46699723424 normal aprobado; TaCZ 46699723326 pruebas server aprobadas, cliente detenido en AccessibilityOnboardingScreen. Se fija onboardAccessibility en mundo descartable; smoke cambia a cinco modelos stock con capturas de primera y tercera persona estáticas (no certifica animación completa). Tests nuevos para tier, plano, rango, mejoras, sockets, persistencia y coste. CI nuevo pendiente, no prueba gráfica ni balance multijugador aún. NPC y jugador no usan modelos rechazados fuera de GameTest; melee/defensa y Tech/Smart requieren recursos externos. Agentes intactos.

Migración: /districtcombat presentation tacz permite sustituir un recurso gestionado anterior por el recurso seleccionado, conservando calidad, módulo y cargador. No permite volver a la presentación nativa rechazada fuera del laboratorio. Los registros y archivos antiguos se conservan para compatibilidad; no se reescribe el historial. Un objeto antiguo sin representación autorizada permanece inerte hasta migrarlo. No se garantiza que equipamiento externo de otros mods no gestionados quede bloqueado fuera del distrito.
