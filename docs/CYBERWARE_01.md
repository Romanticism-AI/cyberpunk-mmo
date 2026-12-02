# Cyberware propio — prototipo 0.1
Estado: implementado como fixture administrativo; CI pendiente. No es aún servicio de matasanos ni sistema visual. Código original. Referencias: Cyberware original y Reforged (MIT), arquitectura de ranuras; documentación NeoForge 1.21.1, AttributeInstance y GameTestHelper. No se ha copiado código de terceros; revisión detallada de fuentes y licencias aún pendiente.
- /callecyberware catalog y status: consulta.
- /callecyberware test_install arm_r1 / leg_r1 / eye_l1 / dermal_1 / arm_l1: únicamente operador sobre sí mismo.
- /callecyberware test_remove ARM_RIGHT (u otra ranura): únicamente operador.
- /callecyberware activate: óptica instalada, 200 ticks visión nocturna y 600 ticks cooldown, no consume créditos ni genera bienes. No modifica tiempo global.
- Capacidad inicial 10, precios provisionales no cobrados, ranuras incompatibles y perfil vacío válido. Arm +20% velocidad de minería vanilla, NO aumenta recuperación propia de nodos todavía; pierna +12% movimiento, piel +2 armadura. Óptica activa. Atributos transitorios por ID, reconciliación cada segundo, UUID en SavedData de Overworld. No implica protección frente a daño cancelado.
- Apariencia exportable por ranuras; NO hay renderizado ni sincronización pública todavía. Siguiente bloque: datos de catálogo con esquema, integración con matasanos y ledger (una sola transacción), snapshot de apariencia a cliente, modelo/animación y GUI, prueba de dos clientes y muerte/reinicio real. No instalar mods externos de implantes.
- GameTest round-trip NBT, aislamiento y efecto real de movimiento/no acumulación/retirada; pruebas Java de capacidad, slots, activación y cooldown. El estado de prueba se separa de economía y no debe promoverse como sistema de compra.
