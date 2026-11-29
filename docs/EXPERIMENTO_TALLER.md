# Experimento P05: primer encargo de recuperación
Rama auxiliar, no economía definitiva. Usa inventarios vanilla, bloques registrados, scheduled ticks y SavedData. No dependencias nuevas. El recinto experimental no modifica los 32×24 del laboratorio NPC.

## Probar en mundo plano nuevo
Instala el JAR generado por CI o importa el .mrpack de esta rama. Como OP, creativo, cerca del recinto:
```mcfunction
/tp @s 48 105 6
/calleworkshop setup
/tp @s 54 101 5
/gamemode survival
```
Con mano vacía: clic derecho en terminal (52,101,5) para aceptar; recupera chatarra en (43,101,3) y (43,101,8), electrónica en (45,101,5); vuelve al terminal. Obtienes 4 CH + 1 EL, entregas 3 CH + 1 EL, cobras 70 créditos virtuales y conservas 1 CH. Usa /calleworkshop status. Shift + clic derecho cancela tu encargo, sin consumir objetos. Otro jugador no puede apropiarse de la reserva. El presupuesto del taller experimental baja de 600 a 530; el stock sube de 4/2 a 7/3, por lo que no genera otra oferta artificial. Nodos comparten agotamiento en el mundo y se reponen con ticks Minecraft (1800/3600). Bloques administrativos sin items de colocación ni drops. Materiales con identidad propia, no lingotes vanilla.

## Alcance y diferencias deliberadas con GDD 08–09
Primer corte para probar actividad jugable, no implementación completa: dos nodos CH y uno EL en recinto 16×12, extracción instantánea con mano vacía (faltan herramienta intransferible, 2 s mantenidos y durabilidad), una reserva global (no dos), terminal en lugar de NPC fixer, oferta comprobada al interactuar (no scheduler de 30 s), presupuesto único de prueba, sin confianza, caducidad, venta ni fabricación todavía. Stock/propietario/saldo se guardan en SavedData por dimensión; inventario vanilla se guarda por separado. No hay recuperación transaccional frente a caída entre ambos guardados; no usar en servidor público. Los ticks de nodos siguen el reloj Minecraft en chunks activos, no el reloj MMO. No hay protección completa de construcción o administración. Los modelos reutilizan texturas vanilla como marcadores provisionales, no arte final.

## Evidencia requerida
`workshop_loop` usa bloques y contenedores reales dentro de GameTest, prueba competencia, stock, inventario lleno, entrega parcial, cancelación, reintento, conservación exacta y round-trip NBT (no reinicio de servidor real). `workshop_restock` exige reposición por ticks programados. CI exige los dos marcadores tanto en baseline como experimental, además de los 9 GameTests anteriores. No equivale a validación de interacción cliente real, arte, multiplayer o recuperación tras crash.

## Incremento comercial
En un mundo nuevo, el mercado (52,101,8) compra una unidad del artículo sostenido: CH=6, EL=18, kit=32. Clic con mano vacía muestra precios/stock. El puesto de raciones (53,101,8) vende una ración comestible por 5 créditos. La mesa (51,101,3) permite fabricar un kit con receta shapeless nativa 2 CH + 1 EL. El comerciante tiene 400 créditos y capacidad limitada (30/15/10); el puesto de raciones inicia con 20 unidades y saldo 100. No importaciones automáticas, ni reposición de tiendas, ni compra de materiales ni función de reparación todavía; el kit es un objeto de fabricación/venta. La receta es instantánea y global, no restringida a W01 ni de 5 segundos: decisión experimental. Los fondos de las dos tiendas son independientes del presupuesto de contratos. Persisten en SavedData; misma limitación de recuperación tras crash. La prueba `workshop_market` verifica transferencias, stock, saldo y rechazos; `workshop_crafting` verifica receta real y venta, no simula GUI ni consumo de alimento. No hay nuevos NPC ni dependencia externa.
