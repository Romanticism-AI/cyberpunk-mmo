package dev.cyberspace.workshop;

import dev.cyberspace.core.Rules;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

/** Read-only offers from the existing ledger; no second economy or remote reservations. */
final class FixerDesk {
    private FixerDesk(){}
    static boolean action(String id){
        if(id==null)return false;
        return switch(id){
            case "supply_accept","supply_deliver","supply_cancel","transport_cancel",
                 "incident_accept","incident_finish","incident_cancel","intervention_a","intervention_b","intervention_cancel",
                 "transport_pickup","transport_deliver","transport_return","market_accept","market_finish","market_cancel",
                 "buy_scrap","buy_electronics","buy_repair_kit","sell_scrap","sell_electronics","sell_repair_kit",
                 "mechanic_1","mechanic_2","mechanic_work","mechanic_cancel","mechanic_private_kit","mechanic_private_cancel","open_equipment",
                 "license_yard","license_deep","buy_ration","sell_ration","chemical_info","chemical_organic","mutant_sell","chemical_buy_1","chemical_buy_2","chemical_supply_board","chemical_supply_casing","chemical_job_1","chemical_job_2","chemical_work","chemical_cancel","salvage_info","night_contact","salvage_sell_1","salvage_sell_3","salvage_buy_1","salvage_buy_2","food_info","civic_serum","substrate_sell","fertilizer_sell_2","fertilizer_sell_3","community_accept","community_emergency","community_deliver","community_cancel","community_subscribe","community_unsubscribe","water_buy","water_relief","farm_kit","farm_refill","flour_sell","flour_sell_3","fresh_produce_sell","rat_carcass_sell_3","sewer_meat_sell_3","knife_make","rat_butcher","rat_skewer","bat_butcher","bat_cook","bat_carcass_sell","bat_meat_sell","bat_meal_buy","hunt_accept","hunt_deliver","hunt_cancel","rat_carcass_sell","sewer_meat_sell","protein_sell_1","protein_sell_4","cook_pizza","cook_fresh","buy_pizza","buy_fresh","cook_2","cook_4","cook_work","cook_cancel","npc_profile","progression_info","next_objective","opportunity_board","welcome_accept","welcome_claim","welcome_salvage","backpack_buy","home_info","rent_renew","rent_5","rent_6","rent_7","rent_8","uniform_RECOVERY","uniform_LOGISTICS","uniform_MECHANIC","uniform_TRADER"->true;
            default->MetroPulseService.action(id)||MetroSocialService.action(id)||MetroNeighborhoodRows.action(id)||ClinicProductionRows.action(id)||MetroTraumaService.action(id)||MetroNightRows.action(id)||MetroCustodyRows.action(id)||MetroTriageService.action(id)||MetroFoundryRows.action(id)||MetroCanteenRows.action(id)||MetroIncidentRows.action(id)||MetroMarketRows.action(id)||MarketProcurement.Kind.parse(id)!=null||id.equals("story_info")||DistrictStory.action(id)!=null||CareerFocus.action(id)||id.matches("rent_(?:[5-9]|1[0-9]|20)")||id.matches("faction_(militech|chatarreros|quimiobarones|leave)")||id.matches("transport_[1-8]")||id.matches("lotbuy_(?:[0-9]|[12][0-9]|3[0-5])")||TradeBatch.parse(id)!=null||id.startsWith("tool_")&&RecoveryTiers.Tool.parse(id.substring(5))!=null||id.startsWith("repair_tool_")&&RecoveryTiers.Tool.parse(id.substring(12))!=null;
        };
    }
    static FixerNet.Row profile(WorkerNpc.Role role){return row("npc_profile",role.name(),role.label,role.biography(),"Perfil",false);}
    static FixerNet.Row row(String id,String key,String title,String detail,String button,boolean enabled){
        return new FixerNet.Row(id,key,title,detail,button,enabled);
    }
    static String cleanupDetail(WorkshopLedger l,UUID id,CleanupJob.Kind kind,String location){
        var quote=l.cleanupOffer(kind,id);
        return switch(quote){
            case OK->location+" Residuos: "+l.cleanup(kind).remaining()+". Pago: "+l.cleanup(kind).remaining()*kind.price+" cr.";
            case CLOSED->"Servicio cerrado.";
            case NO_JOB->"Sin encargo de limpieza pendiente.";
            case LOCKED->!l.canAcceptJob(id,kind==CleanupJob.Kind.INCIDENT)?l.jobBlockReason(id,kind==CleanupJob.Kind.INCIDENT):"Requiere Recolector R"+kind.rank+".";
            case BUSY->"Encargo reservado o limpieza activa.";
            case NO_FUNDS->"El emisor no dispone del presupuesto necesario.";
            default->"Encargo no disponible.";
        };
    }
    static List<FixerNet.Row> rows(WorkshopLedger l,UUID id,boolean combatEnabled,boolean cleanupSite){
        return rows(l,id,combatEnabled,cleanupSite,null,0);
    }
    static List<FixerNet.Row> rows(WorkshopLedger l,UUID id,boolean combatEnabled,boolean cleanupSite,net.minecraft.world.Container inv,int slots){
        if(!l.mapBound()||!l.workHours())return List.of();
        var rows=new ArrayList<FixerNet.Row>();long now=l.activeTicks();
        rows.add(quotaRow(l,id));rows.add(profile(WorkerNpc.Role.MARA));
        rows.addAll(DistrictStory.rows(l,id,WorkerNpc.Role.MARA,inv,slots));
        if(l.welcomeEnabled(id)){
            rows.add(welcomeRow(l,id,inv,slots));
            if(l.welcome.stage(id)==WelcomeContract.Stage.ACTIVE){
                var quote=l.welcomeContributionCheck(id,inv,slots);
                String detail=switch(quote){case NO_STOCK->"Faltan 2 CH T1 limpias de extracción original.";case FULL->"El mercado no dispone de espacio para este material.";case INVALID->l.jobBlockReason(id,false);default->"Material verificado." ;};
                rows.add(row("welcome_salvage","welcome:salvage","Favor de recuperación","Alternativa al trabajo remunerado: entrega 2 chatarra T1 limpia extraída por un jugador (no comprada). Entra al stock de Nela. Cuenta un encargo ordinario y habilita la misma mochila; no tiene salario. "+detail,"Entregar",quote==WorkshopLedger.Trade.SOLD));
            }
        }
        rows.add(row("next_objective","next","Tu próximo objetivo",l.progression(id),"Consultar",false));
        rows.add(row("opportunity_board","board","Trabajo disponible ahora",StarterGuide.board(l,id,inv,slots),"Consultar",false));
        if(l.welcomeEnabled(id)&&l.welcome.stage(id)==WelcomeContract.Stage.CLAIMED)rows.addAll(CareerFocus.rows(l,id));
        rows.addAll(supplyRows(l,id,true,inv,slots));
        if(l.agriculture.enabled()&&l.community.offer(l)&&l.community.emergency(l))rows.add(row("community_emergency","food:urgent:"+l.community.shortage(),"Emergencia alimentaria","Provisión crítica: 4 unidades proteicas para Ivo. Pago "+l.community.quote(l)+" cr. Cupo extraordinario independiente. "+l.jobBlockReason(id,true),"Aceptar",l.canAcceptJob(id,true)));
        var incident=l.cleanup(CleanupJob.Kind.INCIDENT);
        if(incident!=null&&id.equals(incident.owner())){
            String key=incident.source()+":"+incident.deadline()+":"+incident.remaining();
            rows.add(row("incident_finish",key,"Limpieza de incidente","Residuos pendientes: "+incident.remaining()+". Regresa tras completar la recogida; pago automático al vencer si terminaste.","Finalizar",cleanupSite&&incident.remaining()==0));
            rows.add(row("incident_cancel",key,"Limpieza · cancelar","Liquida sólo el trabajo realmente realizado según el contrato existente.","Cancelar",cleanupSite));
        }else rows.add(row("incident_accept",incident==null?"none":Long.toString(incident.source()),"Limpieza de incidente",
            cleanupDetail(l,id,CleanupJob.Kind.INCIDENT,"Consulta el contenedor señalado en District Link."),"Aceptar",cleanupSite&&l.cleanupOffer(CleanupJob.Kind.INCIDENT,id)==WorkshopLedger.CleanupResult.OK));
        var contract=l.combat.contract(id,now);
        if(contract!=null)rows.add(row("intervention_cancel",Long.toString(contract.expires()),"Intervención · "+DistrictCombat.label(contract.sponsor()),"Contrato voluntario activo. Consulta su estado en District Link.","Cancelar",combatEnabled));
        else {
            boolean ready=combatEnabled&&l.canAcceptJob(id,true)&&l.combat.restRemaining(id,now)==0;
            String detail=!combatEnabled?"Intervenciones no disponibles en este distrito.":!l.canAcceptJob(id,true)?l.jobBlockReason(id,true):l.combat.restRemaining(id,now)>0?"Descanso restante: "+((l.combat.restRemaining(id,now)+19)/20)+" s activos.":"Encargo voluntario; requiere equipo disponible. No implica afiliación permanente.";
            rows.add(row("intervention_a","intervention_a","Apoyar a Chatarreros",detail,"Aceptar",ready));
            rows.add(row("intervention_b","intervention_b","Apoyar a Quimiobarones",detail,"Aceptar",ready));
        }
        for(var faction:FactionAffinity.Faction.values()){
            String key="faction_"+faction.name().toLowerCase(java.util.Locale.ROOT);
            rows.add(row(key,key,faction.label+" · "+l.affinity.standing(id,faction),
                "Afinidad "+l.affinity.score(id,faction)+"/100 · adhesión voluntaria desde 60 y nivel 8, sin contrato activo.","Afiliarse",l.canJoinFaction(id,faction)));
        }
        if(l.affinity.member(id)!=null)rows.add(row("faction_leave","faction_leave","Dejar organización","Conserva afinidad; no puedes afiliarte durante dos días activos.","Renunciar",l.combat.contract(id,now)==null));
        for(var skill:WorkshopLedger.Profession.values()){
            var p=l.profession(id,skill);
            if(skill!=WorkshopLedger.Profession.RIPPERDOC&&skill!=WorkshopLedger.Profession.COOK&&skill!=WorkshopLedger.Profession.CHEMIST&&p.level()>=2&&!l.uniformClaimed(id,skill)){
                var job=ProfessionCatalog.Job.valueOf(skill.name());
                rows.add(row("uniform_"+skill.name(),"uniform:"+skill.name(),"Uniforme · "+job.label,"Reconocimiento profesional N2. Una sola entrega, sin coste. Requiere espacio en inventario.","Reclamar",true));
            }
        }
        return List.copyOf(rows);
    }
    static FixerNet.Row welcomeRow(WorkshopLedger l,UUID id,net.minecraft.world.Container inv,int slots){
        String title="Una mano en el distrito";
        return switch(l.welcome.stage(id)){
            case NEW->row("welcome_accept","welcome:new",title,"Mara: demuestra que puedes cumplir. Completa un encargo ordinario real de logística, limpieza, alimentación o taller. Conserva su salario; te entregaré una mochila de 9 espacios al volver.","Aceptar",true);
            case ACTIVE->row("welcome_claim","welcome:active",title,"Trabajo pendiente · 0/1. Consulta a Taro, Nela o Ivo. Solo cuenta la liquidación completa del encargo, no compras, cancelaciones ni repetir diálogos.","En curso",false);
            case READY->{var quote=l.welcomeRewardCheck(id,inv,slots);String detail=switch(quote){case FULL->"Libera una ranura accesible.";case INVALID->"Ya llevas una mochila o el servicio está cerrado.";default->"Recompensa preparada.";};yield row("welcome_claim","welcome:ready",title,"Trabajo acreditado · 1/1. Mochila de nueve espacios sin coste ni XP adicional. "+detail,"Reclamar",quote==WorkshopLedger.Trade.BOUGHT);}
            case CLAIMED->row("welcome_claim","welcome:claimed",title,"Completado. Mochila entregada una sola vez. Experiencia de barrio: "+l.welcome.variety(id)+"/4 familias de trabajos ordinarios. Elige un único oficio con Mara. Los trabajos civiles no requieren cambiar de especialización.","Completado",false);
        };
    }
    static List<FixerNet.Row> supplyRows(WorkshopLedger l,UUID id,boolean urgent,net.minecraft.world.Container inv,int slots){
        if(l.supplyPriority()!=urgent)return List.of();var rows=new ArrayList<FixerNet.Row>();
        String issuer=urgent?"Mara":"Taro";
        if(id.equals(l.owner())){String key="supply:"+l.supplyContractId();
            var check=l.supplyDeliveryCheck(id,inv,slots);
            rows.add(row("supply_deliver",key,"Suministros · entregar","Entrega 3 CH y 1 componente a "+issuer+". Pago "+l.supplyPay()+" cr. Plazo "+l.supplyRemaining()/20+" s. "+(check==WorkshopLedger.Result.INSUFFICIENT?"Faltan materiales accesibles.":check==WorkshopLedger.Result.DELIVERED?"Entrega lista.":"Entrega no disponible."),"Entregar",check==WorkshopLedger.Result.DELIVERED));
            rows.add(row("supply_cancel",key,"Suministros · cancelar","Libera reserva sin cobrar.","Cancelar",true));
        }else if(l.published())rows.add(row("supply_accept","supply_offer:"+l.supplyOfferKey(),urgent?"Emergencia industrial":"Abastecimiento del taller","Entrega 3 CH y 1 componente. Pago "+l.supplyPay()+" cr. "+l.jobBlockReason(id,urgent),"Aceptar",l.supplyAcceptCheck(id)==WorkshopLedger.Result.ACCEPTED));
        return rows;
    }
    static List<FixerNet.Row> transportRows(WorkshopLedger l,UUID id){
        var rows=new ArrayList<FixerNet.Row>();var lot=l.activeDelivery(id);
        if(lot!=null){if(MetroFreight.route(lot)!=null)rows.add(row("transport_info","metro_freight","Carga metropolitana","Consulta District Link o /district metro freight.","Consultar",false));else if(lot.state()==DeliveryLot.State.RESERVED)rows.add(row("transport_cancel",lot.id()+":"+lot.state(),"Cancelar transporte","Libera la reserva sin cobro.","Cancelar",true));}
        else for(int n=1;n<=Math.min(8,l.deliveryOffer(id));n++)rows.add(row("transport_"+n,"transport_offer:"+n,"Transporte · "+n+" CH","Recoge con Nela, entrega a Taro. Salario "+l.deliveryWage(n)+" cr.","Reservar",l.canAcceptJob(id,false)));
        return rows;
    }
    static FixerNet.Row quotaRow(WorkshopLedger l,UUID id){
        var day=l.daily(id);return row("progression_info","quota","Cupo real diario","Ordinarios "+day.ordinary()+"/3 · Emergencias "+day.priority()+"/1. Una reserva activa por categoría; mismo oficio permitido.","Consultar",false);
    }
    static FixerNet.Row resolve(List<FixerNet.Row> rows,String id,String key){
        return rows.stream().filter(r->r.enabled()&&r.id().equals(id)&&r.key().equals(key)).findFirst().orElse(null);
    }
    static List<FixerNet.Row> rows(ServerPlayer p,WorkerNpc.Role role){
        var l=WorkshopLedger.get(p.serverLevel());
        if(role==WorkerNpc.Role.MARA)return rows(l,p.getUUID(),DistrictCombat.eligible(p)&&DistrictFactions.emergency(p.serverLevel()),CleanupService.physical(p.serverLevel(),CleanupJob.Kind.INCIDENT),p.getInventory(),36);
        var rows=LocalServiceRows.rows(l,p.getUUID(),role,p.getInventory(),36,
            CleanupService.physical(p.serverLevel(),CleanupJob.Kind.MARKET),
            role==WorkerNpc.Role.IVO?KitchenService.busy(p.serverLevel()):MechanicService.busy(p.serverLevel())||EquipmentCommission.busy(p.serverLevel()),
            unit->HousingService.allocatable(p.serverLevel(),HousingService.unit(unit)));
        var active=MechanicService.privateWork(p.serverLevel());
        if(role==WorkerNpc.Role.TARO&&active!=null&&active.player().equals(p.getUUID())){
            var withCancel=new ArrayList<>(rows);
            withCancel.add(row("mechanic_private_cancel","private:"+active.started(),"Cancelar montaje privado","Sin coste ni consumo de materiales. El montaje se interrumpe también al abandonar el banco.","Cancelar",true));
            return List.copyOf(withCancel);
        }
        return rows;
    }
    static void execute(ServerPlayer p,String id){
        var l=WorkshopLedger.get(p.serverLevel());var player=p.getUUID();
        var procurement=MarketProcurement.Kind.parse(id);
        if(procurement!=null){boolean ok=l.completeProcurement(player,p.getInventory(),36,procurement);p.sendSystemMessage(net.minecraft.network.chat.Component.literal(ok?"Nela · Pedido comercial liquidado. Consulta el recibo de District Link.":"La demanda, materiales o caja cambiaron; consulta la oferta."));return;}
        if(DistrictStory.action(id)!=null){
            var step=DistrictStory.action(id);boolean ok=l.story.advance(l,player,step,p.getInventory(),36);
            if(ok){l.setDirty();p.sendSystemMessage(net.minecraft.network.chat.Component.literal(DistrictStory.result(l,player,step)));}
            else p.sendSystemMessage(net.minecraft.network.chat.Component.literal("El expediente no está en ese punto. Consulta District Link."));
            return;
        }
        if(CareerFocus.action(id)){
            boolean ok=l.chooseCareerFocus(player,CareerFocus.parse(id));
            p.sendSystemMessage(net.minecraft.network.chat.Component.literal(ok?"Mara · Especialización registrada. Es definitiva; District Link orientará tu carrera.":"No puedes cambiar una especialización registrada."));
            return;
        }
        if(id.startsWith("faction_")){
            boolean ok=false;
            if(id.equals("faction_leave"))ok=l.leaveFaction(player);
            else try{ok=l.joinFaction(player,FactionAffinity.Faction.valueOf(id.substring(8).toUpperCase(java.util.Locale.ROOT)));}catch(IllegalArgumentException ignored){}
            p.sendSystemMessage(net.minecraft.network.chat.Component.literal(ok?"Afiliación actualizada":"No cumples las condiciones de afiliación"));return;
        }
        if(id.startsWith("lotbuy_")){int key=Integer.parseInt(id.substring(7));var result=l.buyLot(player,p.getInventory(),36,key);p.sendSystemMessage(net.minecraft.network.chat.Component.literal("Compra de lote · "+result));return;}
        var batch=TradeBatch.parse(id);
        if(batch!=null){
            var result=l.trade(player,p.getInventory(),36,batch.product().item(),batch.buy(),batch.quantity());
            p.sendSystemMessage(net.minecraft.network.chat.Component.translatable("workshop.cyberspace.trade."+result.name().toLowerCase(java.util.Locale.ROOT)));
            return;
        }
        switch(id){
            case "supply_accept","supply_deliver","supply_cancel"->{
                var result=switch(id){case "supply_accept"->l.accept(player);case "supply_deliver"->l.deliver(player,p.getInventory(),36);default->l.cancel(player);};
                p.sendSystemMessage(net.minecraft.network.chat.Component.translatable("workshop.cyberspace.contract."+result.name().toLowerCase(java.util.Locale.ROOT)));
            }
            case "transport_cancel"->DeliveryService.execute(p,DeliveryService.Action.CANCEL,0);
            case "transport_pickup"->DeliveryService.execute(p,DeliveryService.Action.PICKUP,0);
            case "transport_deliver"->DeliveryService.execute(p,DeliveryService.Action.DELIVER,0);
            case "transport_return"->DeliveryService.execute(p,DeliveryService.Action.RETURN,0);
            case "market_accept"->CleanupService.execute(p,"accept","market");
            case "market_finish"->CleanupService.execute(p,"finish","market");
            case "market_cancel"->CleanupService.execute(p,"cancel","market");
            case "repair_tool_wrench","repair_tool_cutter","repair_tool_drill","repair_tool_scoop","repair_tool_circuit","repair_tool_corer","repair_tool_sampler"->{boolean ok=MechanicService.accessible(p,l)&&!MechanicService.busy(p.serverLevel())&&!EquipmentCommission.busy(p.serverLevel())&&RecoveryTiers.repair(l,player,p.getInventory(),36,RecoveryTiers.Tool.parse(id.substring(12)));p.sendSystemMessage(net.minecraft.network.chat.Component.literal(ok?"Herramienta reparada":"Mantenimiento no disponible"));}
            case "tool_wrench","tool_cutter","tool_drill","tool_scoop","tool_circuit","tool_corer","tool_sampler"->{boolean ok=MechanicService.accessible(p,l)&&!MechanicService.busy(p.serverLevel())&&!EquipmentCommission.busy(p.serverLevel())&&RecoveryTiers.make(l,player,p.getInventory(),36,RecoveryTiers.Tool.parse(id.substring(5)));p.sendSystemMessage(net.minecraft.network.chat.Component.literal(ok?"Herramienta fabricada":"No cumples los requisitos"));}
            case "fertilizer_sell_2","fertilizer_sell_3"->{var result=l.sellFertilizer(player,p.getInventory(),36,id.endsWith("3"));p.sendSystemMessage(net.minecraft.network.chat.Component.literal("Fertilizante · "+result));}
            case "civic_serum"->{boolean ok=l.supplyCivicSerum(player,p.getInventory(),36);p.sendSystemMessage(net.minecraft.network.chat.Component.literal(ok?"Ivo · Nutriente reservado para Ada.":"Ivo · La demanda, la caja o los insumos cambiaron."));}
            case "substrate_sell"->{var result=l.sellSubstrate(player,p.getInventory(),36);p.sendSystemMessage(net.minecraft.network.chat.Component.literal("Sustrato · "+result));}
            case "community_subscribe","community_unsubscribe"->{boolean yes=id.equals("community_subscribe");if(l.communityInterest(player,yes))p.sendSystemMessage(net.minecraft.network.chat.Component.literal(yes?"Ivo · Avisos de abastecimiento activados":"Ivo · Avisos de abastecimiento desactivados"));}
            case "community_accept","community_emergency","community_deliver","community_cancel"->{
                var result=switch(id){case "community_accept"->l.acceptCommunity(player,false);case "community_emergency"->l.acceptCommunity(player,true);case "community_deliver"->l.deliverCommunity(player,p.getInventory(),36);default->l.cancelCommunity(player);};p.sendSystemMessage(net.minecraft.network.chat.Component.literal("Abastecimiento comunitario · "+result));
            }
            case "hunt_accept","hunt_deliver","hunt_cancel"->{
                var h=l.huntOrder();
                var result=switch(id){
                    case "hunt_accept"->l.acceptHunt(player,p.getInventory(),36);
                    case "hunt_cancel"->l.cancelHunt(player);
                    default->h==null?WorkshopLedger.HuntResult.STALE:l.deliverHunt(h.id(),player,p.getInventory(),36);
                };
                p.sendSystemMessage(net.minecraft.network.chat.Component.literal("Abastecimiento U01 · "+result));
            }
            case "water_buy","water_relief"->{var r=l.drinkingTrade(player,p.getInventory(),36,id.equals("water_relief"));DistrictHydration.update(p);p.sendSystemMessage(net.minecraft.network.chat.Component.literal("Agua · "+r));}
            case "farm_kit","farm_refill","flour_sell"->{var result=l.agricultureTrade(player,p.getInventory(),36,!id.equals("flour_sell"),id.equals("farm_refill"));p.sendSystemMessage(net.minecraft.network.chat.Component.literal("Cultivo · "+result));}
            case "knife_make","rat_butcher","rat_skewer"->{
                boolean ok=switch(id){case "knife_make"->l.knifePlayer(player,p.getInventory(),36);case "rat_butcher"->l.butcherPlayer(player,p.getInventory(),36);default->l.skewerPlayer(player,p.getInventory(),36);};
                p.sendSystemMessage(net.minecraft.network.chat.Component.literal(ok?"Preparación completada":"Faltan materiales, rango o espacio"));
            }
            case "fresh_produce_sell"->{var result=l.sellFreshProduce(player,p.getInventory(),36);p.sendSystemMessage(net.minecraft.network.chat.Component.literal("Verduras frescas · "+result));}
            case "flour_sell_3"->{var result=l.sellFlour(player,p.getInventory(),36,3);p.sendSystemMessage(net.minecraft.network.chat.Component.literal("Lote de harina · "+result));}
            case "rat_carcass_sell_3","sewer_meat_sell_3"->{var result=l.sellSewerSupply(player,p.getInventory(),36,id.equals("rat_carcass_sell_3"),3);p.sendSystemMessage(net.minecraft.network.chat.Component.literal("Lote U01 · "+result));}
            case "bat_butcher","bat_cook"->{boolean ok=id.equals("bat_butcher")?l.butcherBat(player,p.getInventory(),36):l.cookBat(player,p.getInventory(),36);p.sendSystemMessage(net.minecraft.network.chat.Component.literal(ok?"Preparación T2 completada":"Requiere personaje N6, Cocinero R2 y materiales."));}
            case "bat_carcass_sell","bat_meat_sell"->{var result=l.sellBatSupply(player,p.getInventory(),36,id.equals("bat_carcass_sell"));p.sendSystemMessage(net.minecraft.network.chat.Component.literal("Comedor · "+result));}
            case "bat_meal_buy"->{var result=l.buyBatMeal(player,p.getInventory(),36);p.sendSystemMessage(net.minecraft.network.chat.Component.literal("Comedor · "+result));}
            case "rat_carcass_sell"->{var result=l.sellSewerSupply(player,p.getInventory(),36,true);p.sendSystemMessage(net.minecraft.network.chat.Component.literal("Cuerpo de rata · "+result));}
            case "sewer_meat_sell"->{var result=l.sellSewerMeat(player,p.getInventory(),36);p.sendSystemMessage(net.minecraft.network.chat.Component.literal("Carne U01 · "+result));}
            case "protein_sell_1","protein_sell_4"->{if(BioFoodService.present(p.serverLevel())){var result=l.sellProtein(player,p.getInventory(),36,Integer.parseInt(id.substring(13)));p.sendSystemMessage(net.minecraft.network.chat.Component.literal("Bioproteína · "+result));}}
            case "cook_pizza","cook_fresh"->KitchenService.execute(p,id.substring(5),1);
            case "buy_pizza","buy_fresh"->{var result=l.buyMenu(player,p.getInventory(),36,id.equals("buy_pizza")?MenuFood.PIZZA:MenuFood.FRESH);p.sendSystemMessage(net.minecraft.network.chat.Component.literal("Comedor · "+result));}
            case "cook_2","cook_4"->KitchenService.execute(p,"accept",Integer.parseInt(id.substring(5)));
            case "cook_work"->KitchenService.execute(p,"work",0);
            case "cook_cancel"->KitchenService.execute(p,"cancel",0);
            case "mechanic_1","mechanic_2"->MechanicService.execute(p,"accept",Integer.parseInt(id.substring(9)));
            case "mechanic_private_kit"->MechanicService.startPrivate(p);
            case "mechanic_private_cancel"->MechanicService.cancelPrivate(p);
            case "mechanic_work"->MechanicService.execute(p,"work",0);
            case "mechanic_cancel"->MechanicService.execute(p,"cancel",0);
            case "incident_accept"->CleanupService.execute(p,"accept","incident");
            case "incident_finish"->CleanupService.execute(p,"finish","incident");
            case "incident_cancel"->CleanupService.execute(p,"cancel","incident");
            case "uniform_RECOVERY","uniform_LOGISTICS","uniform_MECHANIC","uniform_TRADER"->{
                var skill=WorkshopLedger.Profession.valueOf(id.substring(8));
                var result=l.claimUniform(player,skill,p.getInventory(),36);
                p.sendSystemMessage(net.minecraft.network.chat.Component.literal("Uniforme profesional: "+result));
            }
            case "welcome_accept"->{boolean ok=l.acceptWelcome(player);p.sendSystemMessage(net.minecraft.network.chat.Component.literal(ok?"Mara · Una mano en el distrito: completa un encargo ordinario y vuelve. Consulta District Link.":"Encargo introductorio no disponible."));}
            case "welcome_salvage"->{boolean ok=l.deliverWelcomeContribution(player,p.getInventory(),36);p.sendSystemMessage(net.minecraft.network.chat.Component.literal(ok?"Mara · Material recuperado y registrado. Ya puedes reclamar tu mochila.":"Entrega no disponible; comprueba origen, espacio del mercado y cupo."));}
            case "welcome_claim"->{boolean ok=l.claimWelcome(player,p.getInventory(),36);p.sendSystemMessage(net.minecraft.network.chat.Component.literal(ok?"Mara · Te lo ganaste. Equipa la mochila con clic derecho; K abre sus nueve espacios.":"Recompensa no disponible; consulta requisitos."));}
            case "backpack_buy"->{boolean ok=l.buyBackpack(player,p.getInventory(),36);p.sendSystemMessage(net.minecraft.network.chat.Component.literal(ok?"Mochila comprada. Clic derecho para equipar; /district backpack para abrir sus 9 espacios.":"Mochila no disponible, sin materiales, saldo o espacio."));}
            case "rent_renew"->HousingService.renew(p);
            case "rent_5","rent_6","rent_7","rent_8"->HousingService.rent(p,Integer.parseInt(id.substring(5)));
            case "intervention_a"->DistrictCombat.contract(p,Rules.Role.A);
            case "intervention_b"->DistrictCombat.contract(p,Rules.Role.B);
            case "intervention_cancel"->DistrictCombat.cancel(p);
            default->{if(id.matches("rent_(?:[5-9]|1[0-9]|20)"))HousingService.rent(p,Integer.parseInt(id.substring(5)));else if(id.matches("transport_[1-8]"))DeliveryService.execute(p,DeliveryService.Action.ACCEPT,Integer.parseInt(id.substring(10)));}
        }
    }
}
