# Distrito 01 · V14 — Circuito industrial hidráulico

Base: V13, sin ampliar límites ni añadir profesiones artificiales.

## Cadena implementada
- Fundición Este: Rhea recibe materiales y Bram transforma 2 CH + 1 EL en un kit, con salario de 18 créditos por kit; capacidad local 16 CH, 8 EL, 6 kits. Venta existente a 55 créditos.
- Planta de Bombeo: el desgaste se produce al importar agua. A partir de 6 puntos, Niko demanda un repuesto si no hay otro almacenado o en tránsito.
- El transportista especializado recoge en Bram (352,65,300), únicamente con turno, caja industrial suficiente, cupo y al menos dos kits en Fundición; conserva uno para venta. Se retira un kit del almacén y se financian 38 créditos de salario desde la caja existente, conservando una reserva industrial de 160 y comprobando disponibilidad inicial para 22 de mano de obra. La mano de obra no queda comprometida en escrow.
- Entrega en Niko (32,65,-92), a través del distrito. El generador exige una ruta peatonal de al menos 700 bloques entre los accesos. No se teletransporta al jugador.
- Custodia persistente vinculada a cuenta; 2 días de actividad. La devolución y caducidad dejan el mismo lote preparado en origen. No hay nuevo descuento ni pago por recoger otra vez. Se liquida el salario una sola vez al entregar.
- Al llegar al límite de desgaste 12, un mecánico R2 puede consumir el kit local y cobrar 22 créditos si hay caja suficiente. Sigue disponible la reparación con kit propio por 65 créditos si no existe repuesto local. La reparación restaura capacidad de importación y produce los residuos definidos en V13.
- Comandos /district metro kits status|pickup|deliver|return, oferta en StarterGuide, objetivo activo en District Link, información de NPC y directorio, recibo individual, integración con estado de carga y cupos.

## Qué cambia para el mundo
Los suministros no son un objeto que aparece porque existe una misión. El taller, transporte, caja, reserva de repuestos y planta forman una sola cadena de estados. La escasez crea trabajo y limita capacidad, sin bloquear toda supervivencia. Los kits son inventario de servidor y la carga es custodia lógica, no vehículo físico ni item duplicable.

## Validación
metroPumpKitChain prueba tres cuentas, oferta, reserva, exclusividad de custodia, persistencia, devolución, entrega, reparación y ausencia de doble liquidación. La comprobación topológica está incorporada al generador. La compilación y GameTests deben completarse en CI antes de promover la rama. Falta prueba en mundo instalado con varios clientes, navegación real y equilibrio económico con población variable.

## Dirección posterior (diseño, no implementado en V14)
1. Calderas: locales de venta de alimentos abastecidos por lotes regionales; robos con impacto en stock de ese mercado.
2. Sumidero: separar depósito de clasificación, patio de desmontaje y salida de mercancía, con contrato de inspección sobre bastidores ya existentes.
3. Puerto Seco: preparar custodia aduanera y distribución de componentes por demanda comprobable.
4. Patio de Ventilación: vincular mantenimiento de vivienda a insumos reales, sin cobrar reparaciones arbitrarias.
5. Folio 17: conectar hitos colectivos a capacidad de infraestructura, capítulos desbloqueables y expansión; no repetir una campaña privada.

No se incorporan estos cinco puntos como hechos jugables hasta que exista implementación verificable. El atlas y plan V13 conservan los papeles del resto de zonas.
