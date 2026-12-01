# RPG 02 — atributos y ventajas
Referencia conceptual: planificador oficial Cyberpunk 2077 2.0 (https://www.cyberpunk.net/es/build-planner). Adaptación propia, no copia de sus efectos ni de su contenido.

## Progresión
Nivel 1–30: XP = 25 × encargos liquidados + suma de XP de profesiones existentes; un nivel cada 50 XP, hasta 30. Atributos 3–20, siete puntos iniciales y uno por nivel adicional; ventajas: un punto inicial y uno por nivel adicional. Cada ventaja cuesta 1 y tiene requisito de atributo (4/9/15) y anterior de su rama. Cinco ramas, 15 ventajas. Independiente de facción y profesión. Umbrales/economía provisionales, no se pretende que nivel 30 sea el límite definitivo. Hitos no se otorgan por repetir diálogos ni cancelaciones.

| Atributo | Pasivo por punto sobre 3 | Ventaja 4 | Ventaja 9 | Ventaja 15 |
|---|---|---|---|---|
| Constitución | +0,5 salud máxima | Fuerza bruta: +1 daño melee | Umbral de dolor: +15% resistencia retroceso | Adrenalina: +2 armadura bajo 50% salud |
| Reflejos | +0,5% movimiento | Respuesta rápida: +8% ataque | Corredor urbano: +8% al esprintar | Aterrizaje: +3 caída segura |
| Habilidad técnica | +0,15 armadura | Desmontaje preciso: -3 ticks extracción (mínimo 20) | Técnico de campo: implante de reparación usa 1 kit y repara 30% | Ajuste de cromo: -10% recarga implantes no informáticos |
| Inteligencia | +0,25 alcance escaneos | Lector de señales: escaneo visible sin implante, 30 s | Cartografía: +4 alcance, máximo 32 | Optimización ICE: -15% recarga implantes de escaneo/diagnóstico |
| Temple | +1 punto porcentual velocidad agachado | Perfil bajo: +15 pp velocidad agachado | Pulso firme: +12% velocidad ataque agachado | Fantasma: +1,5 daño melee agachado |

## Runtime
/district_rpg muestra árbol y puntos, /district_rpg attribute <id> aumenta atributo, /district_rpg unlock <id> aprende ventaja, /district_rpg scan realiza escaneo desbloqueado. Cambios de atributos transitorios server-side y condicionados al distrito, recargas de implante calculadas al activarse; GUI de cyberware todavía muestra recarga base en catálogo. Cooldown de lector persiste por UUID. No modifica capacidad ni economía de cyberware. No hay netrunning, armas de fuego ni detección de sigilo nuevas en este incremento: Inteligencia y Temple tienen efectos disponibles reales y necesitan módulos siguientes para cumplir su identidad. Migración: reinicio de selecciones del árbol experimental v1, XP y fondos existentes intactos, puntos recalculados.
GameTest district_talents reemplaza aserciones v1 por progresión separada, presupuesto, persistencia, efectos y migración. Pendiente CI, interfaz gráfica, pruebas multijugador y equilibrio.
