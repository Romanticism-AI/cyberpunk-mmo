# V26 — Lonja productiva y fabricación privada
Incremento sobre V26 territorial, en la misma rama. Sin nuevas profesiones, NPC, superficie ni moneda.

## Catálogo local
La Lonja de Calderas conserva Alma (depósito, pedidos y devoluciones) y Eren (compra y recogida). El comprador puede pertenecer a cualquier especialización elegible; cada proveedor queda limitado a su oficio definitivo. CH/EL originales: comerciante; perritos sintéticos, pizza, plato fresco y brochetas de rata y murciélago: cocinero; kits de reparación: mecánico. Los ocho lotes y ocho pedidos activos siguen siendo límites compartidos, un lote y un pedido propios por jugador; la mercancía se almacena exactamente como ItemStack. No se admiten raciones de asistencia, agua regulada, armas, herramientas ni mercancía sustraída. Los productos terminados no acreditan autoría: también pueden proceder de compras lícitas. Las categorías 0/1 de pedidos preexistentes conservan tier y calidad, las familias 2–7 solo admiten la combinación canónica 1/1.

| Producto | Precio de referencia por unidad (cr) | Procedencia |
|---|---:|---|
| Perrito sintético | 5 | Comedor |
| Pizza recuperada | 15 | Comedor |
| Plato fresco | 27 | Comedor |
| Kit de reparación | 55 | Taller, Fundición o fabricación privada |
| Brocheta de rata | 12 | Cocina personal |
| Brocheta de murciélago | 42 | Cocina personal o comedor |

Precio de referencia de los perritos, pizza y plato fresco tomado de MenuFood; brocheta de murciélago y kit de precios existentes. La brocheta de rata a 12 cr es una decisión provisional de balance, no una tasación basada en telemetría. Ventas por depósito mantienen banda de 50–200% de referencia (mínimo 2 cr), sugerencias de 75/100/125%, comisión del 5% redondeada arriba, mínimo 1 cr. Pedidos nativos a referencia, de una o tres unidades; no se cambia el cupo de empleos ni se otorga XP por comerciar. La UI sigue limitada a 64 filas; el máximo teórico de depósito es 54 (1 información + 9 ventas + 8 entregas + 36 pedidos).

## Fabricación propia
Mecánico acreditado, en Taro y banco físico libre durante horario comercial: 2 CH y 1 EL de calidad estándar o mejor, legales, y 8 cr de servicio, producen un kit en inventario. El plan opera sobre copia y solo se aplica si todos los insumos y el producto caben; material sustraído no se selecciona. La tasa entra en caja industrial; no se altera stock público ni se remunera o concede XP por esta operación. Es fabricación instantánea como las recetas personales existentes, no un nuevo trabajo cronometrado. Los encargos públicos de fabricación conservan duración, salarios e insumos públicos.

Las brochetas utilizan recetas privadas existentes de Ivo, con sus requisitos originales (carne y palo, nivel/rango para murciélago); la venta exige especialización de cocinero. No se concede una segunda profesión por vender.

## Demanda y navegación
La guía de Mara ofrece pedidos financiados según oficio e inventario real, incluso sin cupo ordinario. Si no hay un pedido que pueda entregarse ya, puede señalar una receta privada de una unidad (kit o brocheta) si el personaje posee los insumos y puede usarla. No reserva pedido ni garantiza ingresos; si otro jugador completa o cancela la solicitud, desaparece la sugerencia. El pedido del propio comprador permanece en Encargos y no desplaza automáticamente la guía laboral.

## Validación y límites
Dos nuevos GameTests: liquidación de alimentos y kits, selección profesional, comisiones, recarga, inventario lleno, exclusiones, producción real y guía de demanda/cancelación. Se preservan las pruebas anteriores. Los resultados de GitHub Actions deben comprobarse por SHA final. No se afirma prueba gráfica, prueba con dos clientes o balance validado con población real. No se amplía todavía a herramientas: durabilidad, fabricación y precios por desgaste requieren tratamiento específico. No se certifica consistencia tras caída entre guardado del jugador y SavedData.
