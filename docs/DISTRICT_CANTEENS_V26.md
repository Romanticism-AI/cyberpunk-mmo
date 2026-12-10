# V26 — Comedores territoriales

Los comedores existentes de Fundición (Eda), Calderas (Luma) y Puerto Seco (Milo) compran especialidades a cocineros y venden a residentes. No se añaden edificios, NPC ni profesiones. Los dos primeros compran brochetas de rata a 9 cr y venden a 12; Puerto Seco compra brochetas de murciélago a 32 y vende a 42. Precios provisionales. Cada despensa admite dos unidades, independientes de las seis plazas de raciones ordinarias. No se crea alimento automáticamente ni se altera la carga reservada para repartidores.

La compra al cocinero retira una unidad canónica limpia del slot seleccionado y paga desde la caja alimentaria, conservando una reserva de 60 cr para esta operación. No concede XP, reputación ni consume cupo. La venta a residentes ingresa el precio en esa caja. Los trabajadores consumen primero una ración y, solo si falta, una especialidad al llegar al comedor en su descanso. No se simula consumo si no están presentes.

Clic normal en mostrador o encargado abre menú nativo con cotizaciones verificadas por el servidor. Clic agachado conserva entrega o compra rápida ordinaria. La guía profesional anuncia demanda financiada según inventario. Los residentes sin oficio pueden comprar; solo cocineros acreditados venden. Se rechazan mercancías sustraídas y componentes personalizados. Las partidas sin SpecialtyStock reciben cero unidades.

Se añade GameTest de transacciones, despensas separadas, persistencia, reserva, elegibilidad, inventario lleno, cotización, consumo y compatibilidad con reparto. Pendiente CI del incremento, inspección visual real, pruebas con varios clientes, equilibrio económico y consistencia ante caída entre guardados. No se modifica main.
