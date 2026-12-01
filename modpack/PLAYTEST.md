# NEON DISTRICT — prueba privada de integración

Este paquete reúne el JAR propio, TaCZ oficial fijado en la versión compatible y la arquitectura de Distrito 01. No es una versión de producción, no contiene un servidor persistente ni fusiona ramas de agentes. Usa un mundo plano NUEVO de Java 1.21.1 (NeoForge 21.1.267), con permisos administrativos. No usar una partida existente. No se incorporan los modelos de armamento rechazados como gunpack jugable.

## Instalar y verificar
1. Importa cyberspace-tacz-evaluation.mrpack en un launcher compatible. Java 21. El índice obtiene TaCZ del origen, no de una copia incluida.
2. Crea un mundo plano nuevo, modo supervivencia, con comandos habilitados para el administrador. Cierra el mundo antes de instalar el datapack.
3. Copia district-01-tacz-evaluation.zip a saves/<mundo>/datapacks sin extraer. Abre el mundo y ejecuta /reload, /tp @s 48 80 96, espera a que carguen los chunks, /function cyberspace_map:build. Nunca ejecutar la función interna geometry ni ambos instaladores. El preflight rechaza un volumen ocupado.
4. Ejecuta /tp @s 48 65 96 y /district bind_map. Después /district factions enable. Si cualquiera devuelve error, detén la instalación; no fuerces un mapa parcialmente vinculado. /district status, /district factions status y /districtcombat readiness son comprobaciones administrativas. readiness debe enumerar cinco índices externos disponibles; el resto está bloqueado.
5. Regresa a supervivencia y explora con District Link (J), la interfaz RPG (P), los servicios civiles y Taro. El juego es voluntario, no obliga a unirse a una organización.

## Recorrido de aceptación
- Hablar con Mara y revisar encargos del distrito; completar trabajos legítimos y obtener componentes. No usar comandos de entrega de objetos como prueba de economía.
- Solicitar un equipo T1 al taller: verificar presupuesto, materiales, espera, recibo negativo y objeto entregado vacío. Intentar cancelar otro servicio; no debe cobrar.
- Equipar el objeto y ejecutar /districtcombat inspect: debe mostrar nombre RPG, tecnología, tier, requisito de nivel, estado de módulo y recursos del distrito, no estadísticas del modelo externo.
- Intentar un servicio T2 sin nivel/trabajos suficientes: debe rechazarse. Comprobar bloqueo de ranura T1 y uso de modelo oficial en primera y tercera persona. La tecla H es entrada alternativa del juego, R recarga nativa.
- No confundir poses estáticas con animaciones completas. Registrar vídeo/capturas de jugadores y NPC, y errores de UI, y adjuntar logs/latest.log sin información de cuenta. Prueba de dos jugadores aún pendiente.
- Tech, Smart, melee y defensa no disponen todavía de una representación aprobada; los modelos de laboratorio no son sustitutos jugables. No evaluar el balance final ni afirmar que el arsenal está completo.

## Retorno
Conserva la carpeta de esta instancia aislada. Si modificas config/neon-district-arsenal.json, usa exactamente la misma selección en servidor y clientes. No quitar TaCZ de un mundo que conserva sus objetos: esta versión no tiene migración automática segura al retirar la dependencia. El mapa no reemplaza contenido de una partida existente.
