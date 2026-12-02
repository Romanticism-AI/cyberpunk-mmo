# NEON DISTRICT — prueba privada de integración

Este paquete reúne el JAR propio, TaCZ oficial fijado en la versión compatible y la arquitectura de Distrito 01. No es una versión de producción, no contiene un servidor persistente ni fusiona ramas de agentes. Usa un mundo plano NUEVO de Java 1.21.1 (NeoForge 21.1.267), con permisos administrativos. No usar una partida existente. No se incorporan los modelos de armamento rechazados como gunpack jugable.

## Instalar y verificar
1. Importa cyberspace-tacz-evaluation.mrpack en un launcher compatible. Java 21. El índice obtiene TaCZ del origen, no de una copia incluida.
2. Crea un mundo plano nuevo, modo supervivencia, con comandos habilitados para el administrador. Cierra el mundo antes de instalar el datapack.
3. Copia district-01-tacz-evaluation.zip a saves/<mundo>/datapacks sin extraer. Abre el mundo y ejecuta /reload, /tp @s 48 80 96, espera a que carguen los chunks, /function cyberspace_map:build. Nunca ejecutar la función interna geometry ni ambos instaladores. El preflight rechaza un volumen ocupado.
4. Ejecuta /tp @s 48 65 96 y /district bind_map. Después /district factions enable. Si cualquiera devuelve error, detén la instalación; no fuerces un mapa parcialmente vinculado. /district status, /district factions status y /districtcombat readiness son comprobaciones administrativas. readiness debe enumerar cinco índices externos disponibles; el resto está bloqueado.
5. Regresa a supervivencia y explora con District Link (J), la interfaz RPG (P), los servicios civiles y Taro. El juego es voluntario, no obliga a unirse a una organización.

## Recorrido de aceptación
- Hablar con Mara y revisar su mesa de encargos (no acepta automáticamente al abrir); seleccionar explícitamente suministros, transporte, limpieza o intervención; comprobar disponibilidad y cancelaciones. Después, completar trabajos legítimos y obtener componentes. No usar comandos de entrega de objetos como prueba de economía.
- Solicitar un equipo T1 al taller: verificar presupuesto, materiales, espera, recibo negativo y objeto entregado vacío. Intentar cancelar otro servicio; no debe cobrar.
- En Taro, abrir Suministros, fabricar un lote de cargas con los componentes propios y comprobar el saldo de inventario. La fabricación no concede XP, créditos ni consume stock público; rechaza banco ocupado o inventario insuficiente.
- Equipar el objeto y ejecutar /districtcombat inspect: debe mostrar nombre RPG, tecnología, tier, requisito de nivel, estado de módulo y recursos del distrito, no estadísticas del modelo externo.
- Intentar un servicio T2 sin nivel/trabajos suficientes: debe rechazarse. Comprobar bloqueo de ranura T1 y uso de modelo oficial en primera y tercera persona. La tecla H es entrada alternativa del juego, R recarga nativa.
- No confundir poses estáticas con animaciones completas. Registrar vídeo/capturas de jugadores y NPC, y errores de UI, y adjuntar logs/latest.log sin información de cuenta. Prueba de dos jugadores aún pendiente.
- Tech, Smart, melee y defensa no disponen todavía de una representación aprobada; los modelos de laboratorio no son sustitutos jugables. No evaluar el balance final ni afirmar que el arsenal está completo.

## Retorno
Conserva la carpeta de esta instancia aislada. Si modificas config/neon-district-arsenal.json, usa exactamente la misma selección en servidor y clientes. No quitar TaCZ de un mundo que conserva sus objetos: esta versión no tiene migración automática segura al retirar la dependencia. El mapa no reemplaza contenido de una partida existente.

## Servidor dedicado (preparación local, no certificación de conexión)
Usa el ZIP privado obtenido del CI de este mismo commit, importa primero el mrpack y espera a que el launcher termine de instalar las dos dependencias. Cierra Minecraft. Desde la raíz del repositorio, con Python 3.11 o superior:
```bash
python tools/stage_playtest_server.py neon-district-private-playtest.zip "C:/cliente/instancia" "C:/servidores/neon-district"
```
La ruta del cliente contiene mods/ y config/; la carpeta destino NO debe existir y su padre sí. El script comprueba las sumas del bundle, la plataforma, los dos JARs reales (cyberspace y tacz), el catálogo exacto y el datapack. Copia el TaCZ ya instalado desde origen oficial sin redistribuirlo ni modificarlo. Rechaza mods adicionales en esta evaluación. Prepara mods/, config/, world/datapacks/ y server.properties con autenticación online y whitelist habilitadas. No instala el loader ni acepta la EULA: instala el servidor oficial NeoForge 21.1.267/Java 21 en ese directorio, revisa su EULA y arranca según las instrucciones del instalador. No regeneres server.properties sin revisar nivel plano y whitelist. Autoriza por consola las dos cuentas legítimas. No abras puertos a Internet para esta prueba; usa LAN o conexión privada autorizada. Verifica que ambos clientes sean del mismo bundle.
```bash
python tools/stage_playtest_server.py neon-district-private-playtest.zip "C:/cliente/instancia" "C:/servidores/neon-district" --verify-only
```
El modo de verificación también comprueba el datapack del servidor y los cuatro ajustes obligatorios de autenticación, whitelist y nombre del mundo. El CI de TaCZ ejecuta la preparación contra los JARs reales resueltos y el paquete recién generado, no solamente contra los fixtures sintéticos; este paso no inicia un servidor dedicado ni prueba conexiones. Si el primer arranque no reconoce el datapack, detén el servidor y revisa la ruta world/datapacks antes de continuar. Tras cargar, instala el distrito una sola vez por consola/operador siguiendo el recorrido anterior; no ejecutar geometry directamente. La prueba real debe comprobar conexión simultánea, persistencia al reconectar, visibilidad de equipamiento, encargos independientes y que las acciones de un jugador no alteren el saldo/contrato del otro. No marcar esta aceptación como superada hasta registrar los dos clientes y los logs del servidor.
El preflight es offline y no sustituye comprobaciones de versiones del loader, recursos de paquetes adicionales, autenticidad del bundle (obtenerlo del CI privado), o prueba gráfica. No cambia main ni las ramas de agentes.

Local service loop: Mara reserves transport, Nela collects it, Taro completes it. Nela's menu also exposes market cleanup and explicit material purchases/sales; Taro exposes existing professional fabrication and opens the equipment workshop. Opening a bound district NPC menu alone makes no transaction. The legacy physical terminals and commands remain alternatives. Verify the native screen in the client; headless tests cover ledger transitions, not clicks.

For a new player, open District Link (J). The Distrito tab includes five public addresses and local service status; select Mara and follow the public station. Visiting does not reserve a job or reveal private contacts. Meet NPCs in person to unlock conversations.

Ivo and Vera also have explicit native menus: food purchases and sales with real stock, and one-time prepaid housing assignment only for physically ready, unoccupied units. A housed player sees only their own entrance. The emergency night food terminal is unchanged.

Distrito tab also lists the bound clinic and official recovery depot. A player with housing sees only their own unit route. HUD includes height difference; follow existing stairs and corridors rather than expecting teleportation or exact pathfinding. Node counts indicate unexhausted blocks, not guaranteed availability.

### Added progression and U01 (new disposable district)
1. Ivo: inspect B01, feed public culture with surplus substrate, return after 60 active seconds, collect four units, sell to Ivo. With a second player, verify the starter's 60-second service-time priority after maturity, restart persistence, and public harvest after expiry; closed hours do not consume the priority window. Compare the synthetic hot dog, pizza and fresh meal in the local menu. Verify protein sales grant 1 cooking XP per unit (2 with Selection talent), without XP on rejected or repeated sales; complete paid cooking work and unlock recipe talents in District Link.
2. Sable at Q01 in the morning: supply 1 electronics and 2 scrap in distinct maintenance requests. Verify two favors and the chemist tree. Accept one cell order, begin work beside Sable, leave early to verify interruption, return and finish. Test another player's inability to complete your reserved job.
3. C01: select basic right-arm implant and recovered optics in Body Link; choose Práctica C01 for each, or /district clinic_practice arm_r1 and /district clinic_practice eye_scrap. Bring 4 CH and 2 EL. Verify donated clinical stock, N2, and consent-based installation by a non-admin qualified player, with a second client. Revoke consent and test absence, wrong operator, wrong implant and insufficient funds.
4. U01: follow the Directory marker to the ladder at 90 65 121, descend to Y58, recover scrap and electronics. Verify depletion persists without factory output and that factory work creates new recoverable residue. Test breaking/piston/explosion protection and ascending again. U01 now contains a bounded native rat colony: cooked food produces organic residue; each new rat consumes two units and the cap is three. Enter the gallery, hunt using ordinary melee and deliver non-edible raw meat to Ivo. Verify no duplicate drop, no reproduction without organic input, and substrate consumption at Ivo's bench. Dedicated contracts and managed gun compatibility remain separate tasks. Native animal appearance and animations require visual acceptance.
Use a new map for B01/U01. Do not run the internal geometry functions over an existing world.
