package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Read-only local service menus. Settlement always goes through existing ledger/services. */
final class LocalServiceRows {
    private LocalServiceRows(){}
    static Item item(String id){return switch(id){
        case "scrap"->WorkshopContent.SCRAP.get();
        case "electronics"->WorkshopContent.ELECTRONICS.get();
        case "repair_kit"->WorkshopContent.REPAIR_KIT.get();
        default->null;
    };}
    static List<FixerNet.Row> rows(WorkshopLedger l,UUID id,WorkerNpc.Role role,Container inv,int slots,boolean marketSite,boolean busy){
        return rows(l,id,role,inv,slots,marketSite,busy,unit->false);
    }
    static List<FixerNet.Row> rows(WorkshopLedger l,UUID id,WorkerNpc.Role role,Container inv,int slots,boolean marketSite,boolean busy,java.util.function.IntPredicate readyUnit){
        if(!l.mapBound()||!l.workHours())return List.of();
        var rows=new ArrayList<FixerNet.Row>();rows.add(FixerDesk.quotaRow(l,id));rows.add(FixerDesk.profile(role));rows.addAll(DistrictStory.rows(l,id,role,inv,slots));
        var lot=l.activeDelivery(id);
        if(role==WorkerNpc.Role.NELA){
            rows.addAll(MarketProcurement.rows(l,id,inv,slots));
            if(lot!=null){
                String key=lot.id()+":"+lot.state();
                if(lot.state()==DeliveryLot.State.RESERVED)rows.add(FixerDesk.row("transport_pickup",key,"Recoger carga · "+lot.quantity()+" CH","La carga queda en custodia lógica por dos días activos. Entrega a Taro o devuelve aquí antes del vencimiento.","Recoger",l.deliveryRemaining(lot.id())>0));
                else rows.add(FixerDesk.row("transport_return",key,"Devolver carga · "+lot.quantity()+" CH","Devuelve la carga completa al origen. Sin pago por entrega.","Devolver",true));
            }
            var job=l.cleanup(CleanupJob.Kind.MARKET);
            if(job!=null&&id.equals(job.owner())){
                String key=job.source()+":"+job.deadline()+":"+job.remaining();
                rows.add(FixerDesk.row("market_finish",key,"Limpieza comercial","Quedan "+job.remaining()+" residuos. Regresa al terminar; pago automático al vencer si terminaste.","Finalizar",marketSite&&job.remaining()==0));
                rows.add(FixerDesk.row("market_cancel",key,"Limpieza · cancelar","Liquida el trabajo ya realizado.","Cancelar",marketSite));
            }else rows.add(FixerDesk.row("market_accept",job==null?"none":Long.toString(job.source()),"Limpieza comercial",
                FixerDesk.cleanupDetail(l,id,CleanupJob.Kind.MARKET,"Retira los residuos del mercado."),"Aceptar",marketSite&&l.cleanupOffer(CleanupJob.Kind.MARKET,id)==WorkshopLedger.CleanupResult.OK));
            for(boolean condensed:new boolean[]{false,true}){var check=l.fertilizerCheck(id,inv,slots,condensed);rows.add(FixerDesk.row(condensed?"fertilizer_sell_3":"fertilizer_sell_2","fertilizer:"+l.fertilizerPay(inv,slots,condensed),condensed?"Vender sustrato condensado":"Vender guano",l.fertilizerPay(inv,slots,condensed)+" cr · Existencias limitadas. "+(condensed?l.agriculture.filterStatus()+" · U02 compra sustrato cuando requiere mantenimiento.":l.fertilizerDemand())+" "+check,"Vender",check==WorkshopLedger.Trade.SOLD));}
            rows.addAll(TradeBatch.rows(l,id,inv,slots,false));
            for(int k=0;k<MaterialLots.SIZE&&rows.size()<64;k++)if(l.lotStock(k)>0)rows.add(FixerDesk.row("lotbuy_"+k,"material:"+k,MaterialLots.label(k),MaterialLots.price(k)+" cr · stock "+l.lotStock(k)+". Conserva tier y calidad.","Comprar 1",l.lotCheck(id,inv,slots,k)==WorkshopLedger.Trade.BOUGHT));
        }else if(role==WorkerNpc.Role.TARO){
            rows.addAll(FixerDesk.supplyRows(l,id,false,inv,slots));rows.addAll(FixerDesk.transportRows(l,id));
            if(lot!=null&&lot.state()==DeliveryLot.State.PICKED_UP)rows.add(FixerDesk.row("transport_deliver",lot.id()+":"+lot.state(),"Entregar carga · "+lot.quantity()+" CH","Completa el transporte y liquida "+l.deliveryWage(lot)+" cr. Plazo: "+l.deliveryRemaining(lot.id())/20+" s activos.","Entregar",true));
            var job=l.mechanicJob();
            if(job!=null&&id.equals(job.owner())){
                rows.add(FixerDesk.row("mechanic_work",job.id().toString(),"Fabricar · "+job.quantity()+" kits","Pedido profesional. Permanece junto al banco durante la fabricación. Pago: "+job.pay()+" cr.","Trabajar",!busy));
                rows.add(FixerDesk.row("mechanic_cancel",job.id().toString(),"Cancelar fabricación","Libera el pedido sin liquidar una fabricación incompleta.","Cancelar",true));
            }else{
                int offer=l.mechanicOffer(id);
                if(offer==0)rows.add(FixerDesk.row("mechanic_1","none","Pedido profesional",!l.trialJob(id,WorkshopLedger.Profession.MECHANIC)?"Requiere especialización de mecánico.":l.canAcceptJob(id,false)?"Sin demanda disponible.":l.jobBlockReason(id,false),"Aceptar",false));
                for(int n=1;n<=offer;n++)rows.add(FixerDesk.row("mechanic_"+n,"mechanic:"+n,"Fabricación · "+n+" kits","Pedido del taller con materiales del taller. Pago: "+(n*MechanicJob.PAY)+" cr.","Aceptar",true));
            }
            if(l.metroEnabled())rows.add(FixerDesk.row("mechanic_private_kit","private-kit:"+WorkshopLedger.PRIVATE_KIT_FEE,"Kit propio · fabricación privada","Consume 2 CH y 1 EL limpios no sustraídos, más "+WorkshopLedger.PRIVATE_KIT_FEE+" cr por usar el banco. Montaje de 10 s base junto a Taro; se liquida al terminar. Sin salario, XP ni cupo. Uso propio o venta en la Lonja.","Fabricar",!busy&&l.privateKitPlan(id,inv,slots)!=null));
            for(var t:RecoveryTiers.Tool.values())rows.add(FixerDesk.row("tool_"+t.name().toLowerCase(java.util.Locale.ROOT),"tool:"+t.name(),t.label+" · T"+t.power,"Personaje N"+ResourceAccess.level(t.rank)+" · Recolector R"+t.rank+" · "+RecoveryTiers.recipeText(t)+" · "+t.durability+" usos.","Fabricar",!busy&&RecoveryTiers.canMake(l,id,inv,slots,t)));
            for(var t:RecoveryTiers.Tool.values())if(RecoveryTiers.repairSlot(inv,slots,t)>=0)rows.add(FixerDesk.row("repair_tool_"+t.name().toLowerCase(java.util.Locale.ROOT),"repair:"+t.name(),"Reparar · "+t.label,"Recupera hasta "+t.durability/2+" usos. Coste: "+RecoveryTiers.repairScrap(t)+" chatarra"+(RecoveryTiers.repairElectronics(t)>0?" y "+RecoveryTiers.repairElectronics(t)+" componentes.":".")+(t.power==3?" Incluye 1 CH T2+ y 1 EL T2+, limpios.":"")+" Primera herramienta desgastada de este tipo.","Reparar",!busy&&RecoveryTiers.canRepair(l,id,inv,slots,t)));
            rows.add(FixerDesk.row("open_equipment","equipment","Equipamiento y suministros","Fabricación personal, servicios de mejora y suministros. Usa tus propios materiales.","Abrir taller",true));
        }else if(role==WorkerNpc.Role.IVO){
            rows.add(FixerDesk.row("food_info","kitchen","Estado del comedor","Raciones: "+l.rations()+"/30 · reserva vecinal: "+Math.min(l.rations(),l.residentRationReserve())+". Sustrato: "+l.ingredients()+"/24. "+(l.bioFood()?"Proteína: "+l.protein()+"/24. ":"")+"Huerto: "+l.civicGarden.stock()+". Pedidos externos: "+l.mealServed()+"/8; pendientes: "+l.mealDemand()+". Residentes: "+l.residentMealsServed()+"/"+l.residentMealTarget()+". Producción con Ivo presente.","Consultar",false));
            rows.addAll(TradeBatch.rows(l,id,inv,slots,true));
            if(l.bioFood())for(int n:new int[]{1,4}){if(InventoryOps.count(inv,slots,WorkshopContent.BIOPROTEIN.get())<n)continue;
                var result=l.proteinCheck(id,inv,slots,n);
                rows.add(FixerDesk.row("protein_sell_"+n,"protein:"+n+":"+l.proteinPay(id,n),"Entregar bioproteína ×"+n,"Existencia anterior a la reforma B01. Pago "+l.proteinPay(id,n)+" cr. Venta no concede XP de cocina. Reserva de cocina: "+l.protein()+"/24. "+result,"Entregar",result==WorkshopLedger.Trade.SOLD));
            }
            if(l.sewerEnabled()&&l.bioFood()){
                var hunt=l.huntOrder();
                if(hunt!=null&&id.equals(hunt.owner())){
                    var check=l.huntDeliveryCheck(hunt.id(),id,inv,slots);
                    rows.add(FixerDesk.row("hunt_deliver",hunt.id().toString(),"Abastecimiento U01 · entregar","Entrega 2 cuerpos de rata o carnes; "+hunt.pay()+" cr reservados. Plazo: "+Math.max(0,(hunt.deadline()-l.activeTicks())/20)+" s activos. "+check,"Entregar",check==WorkshopLedger.HuntResult.OK));
                    rows.add(FixerDesk.row("hunt_cancel",hunt.id().toString(),"Abastecimiento U01 · cancelar","Libera presupuesto y espacio reservado. Sin pago.","Cancelar",true));
                }else{
                    boolean ready=l.huntOffer(id,inv,slots);
                    rows.add(FixerDesk.row("hunt_accept","hunt:"+l.activeTicks()/WorkshopLedger.DAY,"Encargo · abastecimiento U01",!l.trialJob(id,WorkshopLedger.Profession.COOK)?"Requiere especialización de cocinero.":l.profession(id,WorkshopLedger.Profession.COOK).level()<HuntOrder.RANK?"Requiere rango inicial.":ready?"Faltan proteínas. Reúne 2 cuerpos de rata o carnes de U01 y entrégalas a Ivo por 32 cr y 60 XP de personaje.":!l.canAcceptJob(id,false)?l.jobBlockReason(id,false):"Sin demanda, presupuesto, animales o espacio; o pedido reservado.","Aceptar",ready));
                }
                var body=l.sewerSupplyCheck(id,inv,slots,true);
                rows.add(FixerDesk.row("rat_carcass_sell","u01:body:"+l.sewerSupplyPay(id,inv,slots,true,1),"Vender cuerpo de rata",l.sewerSupplyPay(id,inv,slots,true,1)+" cr · sin XP de cocina. Ivo debe despiezarlo. "+body,"Entregar",body==WorkshopLedger.Trade.SOLD));
                if(l.professionalTalents.traderBulk(id))for(boolean carcass:new boolean[]{true,false}){
                    var lotCheck=l.sewerSupplyCheck(id,inv,slots,carcass,3);
                    rows.add(FixerDesk.row(carcass?"rat_carcass_sell_3":"sewer_meat_sell_3","u01:lot:"+l.sewerSupplyPay(id,inv,slots,carcass,3),carcass?"Lote · 3 cuerpos":"Lote · 3 carnes",l.sewerSupplyPay(id,inv,slots,carcass,3)+" cr · suministro comercial. "+lotCheck,"Vender lote",lotCheck==WorkshopLedger.Trade.SOLD));
                }
                var result=l.sewerMeatCheck(id,inv,slots);
                rows.add(FixerDesk.row("sewer_meat_sell","u01:meat:"+l.sewerSupplyPay(id,inv,slots,false,1),"Entregar carne de U01",l.sewerSupplyPay(id,inv,slots,false,1)+" cr · sin XP de cocina. Carne sin procesar: "+l.sewerEcology.raw()+"/"+SewerEcology.RAW_CAP+". Ivo la procesa con coste de higiene y energía antes de usarla en recetas. "+result,"Entregar",result==WorkshopLedger.Trade.SOLD));
            }
            if(l.bioFood())for(var food:new MenuFood[]{MenuFood.PIZZA,MenuFood.FRESH}){
                String key=food==MenuFood.PIZZA?"pizza":"fresh";var check=l.menuCheck(id,inv,slots,food);
                rows.add(FixerDesk.row("buy_"+key,"menu:"+food.price,food.label,food.price+" cr · stock "+l.menuStock(food)+"/"+food.cap+" · "+check,"Comprar",check==WorkshopLedger.Trade.BOUGHT));
            }
            if(l.agriculture.enabled()){
                var freshProduce=l.freshProduceCheck(id,inv,slots);int freshPay=l.freshProducePay(inv,slots);
                rows.add(FixerDesk.row("fresh_produce_sell","farm:produce:"+freshPay,"Vender remolachas frescas ×3",(freshPay>0?freshPay+" cr":"12–18 cr según calidad")+" · Despensa de platos frescos "+(l.freshIngredients()+l.menuStock(MenuFood.FRESH))+"/2. Solo cosecha limpia y comedor estable. "+freshProduce,"Entregar",freshProduce==WorkshopLedger.Trade.SOLD));
                if(l.metroEnabled()&&l.alchemistTrained(id)&&l.civicGarden.needsNutrient(l)&&l.civicFertilizerKey()<0)
                    rows.add(FixerDesk.row("civic_serum","civic:serum:"+l.activeTicks()/WorkshopLedger.DAY+":"+l.civicSerumSlot(id,inv,slots),"Huerto vecinal · suero T2","Ivo necesita una dosis T2 original de preparación U02 para el próximo cultivo de Ada. "+WorkshopLedger.CIVIC_SERUM_PAY+" cr de caja alimentaria, sin cupo ni XP; no se compran dosis T3 para este huerto.","Entregar",l.civicSerumSlot(id,inv,slots)>=0));
                var substrate=l.substrateCheck(id,inv,slots);rows.add(FixerDesk.row("substrate_sell","substrate:"+l.substratePay(inv,slots),"Vender heces de rata · T1",l.substratePay(inv,slots)+" cr · Insumo del biocultivo de emergencia. Nela compra fertilizantes T2/T3.","Entregar",substrate==WorkshopLedger.Trade.SOLD));
                boolean interested=l.community.interested(id);
                rows.add(FixerDesk.row(interested?"community_unsubscribe":"community_subscribe","food:interest:"+interested,"Avisos de abastecimiento",interested?"Recibes solicitudes de Ivo cuando faltan insumos. Puedes dejar de recibirlas.":"Activa avisos voluntarios de Ivo para ayudar al comedor cuando falten insumos.",interested?"Desactivar":"Activar",true));
                var order=l.community.order();
                if(order!=null&&id.equals(order.owner())){
                    var check=l.communityDeliveryCheck(id,inv,slots);
                    rows.add(FixerDesk.row("community_deliver",order.id().toString(),"Abastecimiento comunitario","4 unidades proteicas (biomasa, carne o cuerpos de rata) · "+order.pay()+" cr. Plazo: "+Math.max(0,(order.deadline()-l.activeTicks())/20)+" s activos. "+check,"Entregar",check==WorkshopLedger.CommunityResult.OK));
                    rows.add(FixerDesk.row("community_cancel",order.id().toString(),"Cancelar abastecimiento","Devuelve reserva al comedor. Sin pago.","Cancelar",true));
                }else if(l.community.offer(l)&&!l.community.emergency(l))rows.add(FixerDesk.row("community_accept","food:local:"+l.community.shortage(),"Ivo solicita provisiones","Entrega 4 unidades proteicas (biomasa, carne o cuerpos de rata); "+l.community.quote(l)+" cr. Abierto a principiantes. "+l.jobBlockReason(id,false),"Aceptar",l.canAcceptJob(id,false)));
                var drink=l.drinkingCheck(id,inv,slots,false);var relief=l.drinkingCheck(id,inv,slots,true);
                rows.add(FixerDesk.row("water_buy","water:buy","Agua potable","7 cr · agua sellada +8 hidratación. Reserva del comedor: "+l.agriculture.drinkingStock()+"/12.","Comprar",drink==WorkshopLedger.Trade.BOUGHT));
                rows.add(FixerDesk.row("water_relief","water:relief","Asistencia comunitaria","1 botella y 1 ración · saldo inferior a 12 cr, personaje N1–4, una vez por día y con existencias.","Recoger",relief==WorkshopLedger.Trade.BOUGHT));
                var buy=l.agricultureCheck(id,inv,slots,true);var sell=l.agricultureCheck(id,inv,slots,false);
                rows.add(FixerDesk.row("farm_kit","farm:kit","Kit de cultivo U02","2 cr · semillas de trigo y remolacha, botella y 2 varas. Kits: "+l.agriculture.supplies()+"/6. "+buy,"Comprar",buy==WorkshopLedger.Trade.BOUGHT));
                var refill=l.agricultureCheck(id,inv,slots,true,true);
                rows.add(FixerDesk.row("farm_refill","farm:refill","Recarga de cultivo","1 cr · semillas de trigo y remolacha; reutiliza tu botella. "+refill,"Comprar",refill==WorkshopLedger.Trade.BOUGHT));
                rows.add(FixerDesk.row("flour_sell","farm:flour:"+l.flourPay(id,inv,slots,1),"Vender harina",l.flourPay(id,inv,slots,1)+" cr · incluye calidad · sin XP de cocina · stock de harina "+l.agriculture.flour()+"/12. "+sell,"Vender",sell==WorkshopLedger.Trade.SOLD));
                if(l.professionalTalents.traderBulk(id)){
                    var batch=l.flourCheck(id,inv,slots,3);rows.add(FixerDesk.row("flour_sell_3","farm:lot:"+l.flourPay(id,inv,slots,3),"Lote · 3 harinas",l.flourPay(id,inv,slots,3)+" cr · abastecimiento comercial. "+batch,"Vender lote",batch==WorkshopLedger.Trade.SOLD));
                }
            }
            if(l.bioFood()){

                rows.add(FixerDesk.row("knife_make","food:knife","Montar cuchillo de cocina","1 chatarra + 1 vara. Reutilizable.","Montar",l.canPersonalFood(id,inv,slots,WorkshopLedger.PersonalFood.KNIFE)));
                rows.add(FixerDesk.row("rat_butcher","food:butcher","Despiece · cuerpo de rata","Cocinero R1, cuchillo y cuerpo. Obtienes carne sin procesar; el cuchillo no se consume.","Procesar",l.canPersonalFood(id,inv,slots,WorkshopLedger.PersonalFood.RAT_BUTCHER)));
                if(l.bioFood()&&l.sewerEnabled()){
                    for(boolean carcass:new boolean[]{true,false})rows.add(FixerDesk.row(carcass?"bat_carcass_sell":"bat_meat_sell","bat:sell:"+l.batSupplyPay(inv,slots,carcass),carcass?"Vender cuerpo de murciélago":"Vender carne T2",l.batSupplyPay(inv,slots,carcass)+" cr · almacén "+l.batRawStock()+"/4.","Vender",l.batSupplyCheck(id,inv,slots,carcass)==WorkshopLedger.Trade.SOLD));
                    rows.add(FixerDesk.row("bat_butcher","bat:butcher","Despiece de murciélago","N6 + Cocinero R2 + cuchillo. 12 XP de cocina; conserva calidad.","Procesar",l.canButcherBat(id,inv,slots)));
                    rows.add(FixerDesk.row("bat_cook","bat:cook","Brocheta de murciélago","N6 + Cocinero R2 · carne T2 no contaminada y vara. 16 XP de cocina.","Cocinar",l.canCookBat(id,inv,slots)));
                    rows.add(FixerDesk.row("bat_meal_buy","bat:meal","Comprar brocheta T2",WorkshopLedger.BAT_MEAL_PRICE+" cr · stock "+l.batMealStock()+"/4. Elaborada por Ivo.","Comprar",l.batMealCheck(id,inv,slots)==WorkshopLedger.Trade.BOUGHT));
                }
                rows.add(FixerDesk.row("rat_skewer","food:skewer","Cocinar brocheta de rata","Cocinero R1 · 1 carne no contaminada + 1 vara. Alimento comestible.","Cocinar",l.canPersonalFood(id,inv,slots,WorkshopLedger.PersonalFood.RAT_SKEWER)));
            }
            var j=l.kitchenJob();
            if(j!=null&&j.owner().equals(id)){
                rows.add(FixerDesk.row("cook_work",j.id().toString(),"Preparar "+j.label(),"Ingredientes del comedor. Pago "+j.pay()+" cr · plazo "+(j.deadline()-l.activeTicks())/20+" s activos. Permanece junto a Ivo.","Preparar",!busy));
                rows.add(FixerDesk.row("cook_cancel",j.id().toString(),"Cancelar pedido","Libera ingredientes y devuelve la reserva a la caja. Sin pago.","Cancelar",true));
            }else{
                if(l.bioFood())for(var food:new MenuFood[]{MenuFood.PIZZA,MenuFood.FRESH}){
                    String key=food==MenuFood.PIZZA?"pizza":"fresh";boolean ready=l.specialOffer(id,food);
                    rows.add(FixerDesk.row("cook_"+key,"cook:"+l.activeTicks()/WorkshopLedger.PHASE+":"+key,"Pedido · "+food.label,food==MenuFood.PIZZA?(l.agriculture.enabled()?"2 proteína + 1 harina (stock "+l.agriculture.flour()+") · ":"2 proteína · ")+"requiere Selección de proteína · "+food.wage+" cr.":"1 porción de verduras frescas (local o importada) · stock crudo "+l.freshIngredients()+" · requiere Cocina de turno · "+food.wage+" cr.","Aceptar",ready));
                }
                int offer=l.kitchenOffer(id);
                for(int n:new int[]{2,4})rows.add(FixerDesk.row("cook_"+n,"cook:"+l.activeTicks()/WorkshopLedger.PHASE+":"+n,"Cocina · "+n+" raciones",!l.trialJob(id,WorkshopLedger.Profession.COOK)?"Requiere especialización de cocinero.":offer>=n?"Pedido disponible. Pago "+n*KitchenJob.PAY+" cr; "+n*KitchenJob.XP+" XP potencial.":j!=null?"Pedido reservado.":n==4&&l.profession(id,WorkshopLedger.Profession.COOK).level()<3?"Requiere rango Especialista.":!l.canAcceptJob(id,false)?l.jobBlockReason(id,false):"Sin demanda, ingredientes o capacidad disponibles.","Aceptar",offer>=n));
            }
        }else if(role==WorkerNpc.Role.VERA){
            if(l.inventoryLimited()){
                var quote=l.backpackCheck(id,inv,slots);
                String why=switch(quote){case NO_STOCK->"Material libre insuficiente.";case NO_FUNDS->"Saldo o caja insuficiente.";case FULL->"Necesitas espacio en el inventario.";case INVALID->l.alphaInstalled()&&l.welcome.stage(id)!=WelcomeContract.Stage.CLAIMED?"Consigue tu primera mochila con Mara: Una mano en el distrito.":"No disponible o ya tienes una mochila.";default->"Disponible.";};
                rows.add(FixerDesk.row("backpack_buy","backpack",(l.alphaInstalled()?"Mochila de reposición · ":"Mochila · ")+WorkshopLedger.BACKPACK_PRICE+" cr","Nueve espacios propios. Consume 2 CH libres del mercado. "+why,"Comprar",quote==WorkshopLedger.Trade.BOUGHT));
            }
            int home=l.home(id);
            if(home>0){
                var unit=HousingService.unit(home);
                rows.add(FixerDesk.row("home_info","home:"+home,"Tu vivienda · "+HousingService.label(home),
                    "Entrada: "+unit.entrance().toShortString()+" · "+HousingService.leaseText(l,id)+". Cama y stash privados.","Asignada",false));
                rows.add(FixerDesk.row("rent_renew","rent:"+home,"Renovar renta",HousingService.leaseText(l,id),"Pagar",l.canRenew(id)));
            }else for(int n=HousingService.FIRST;n<=HousingService.LAST;n++){
                if(!HousingService.available(l,n))continue;
                var unit=HousingService.unit(n);boolean occupied=l.occupant(n)!=null,ready=readyUnit.test(n);
                var quote=l.rentCheck(id,n,true);
                boolean subsidized=l.starterEligible(id);int fee=subsidized?0:l.entryPrice(id);
                String terms=subsidized?"Subsidio inicial gratuito.":"Entrada "+fee+" cr; renta "+WorkshopLedger.RENEWAL+" cr/15 días reales.";
                rows.add(FixerDesk.row("rent_"+n,"unit:"+n+":"+fee,"Vivienda · "+HousingService.label(n),
                    occupied?"Ocupada.":!ready?"Unidad no habilitada o almacenamiento pendiente de reconciliación.":terms+" Planta "+unit.entrance().getY()+"."+(quote==WorkshopLedger.Housing.NO_FUNDS?" Saldo o caja insuficiente.":""),
                    "Asignar",ready&&quote==WorkshopLedger.Housing.RENTED));
            }
        }
        return List.copyOf(rows.subList(0,Math.min(rows.size(),64)));
    }
}
