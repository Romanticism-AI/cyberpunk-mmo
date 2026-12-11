package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;

/** Private navigation from actual contract demand. Never reserves, pays or unlocks anything. */
final class StarterGuide {
    static final String ID="starter:guide";
    private StarterGuide(){}
    record Opportunity(WelcomeContract.Path path,WorkshopLedger.Profession skill,String title,String action,BlockPos target){}
    static List<Opportunity> ordinary(WorkshopLedger l,UUID id,Container inv,int slots){
        var g=WorkerCycle.Layout.district();
        var result=new ArrayList<Opportunity>();
        var order=MetroPlayerOrders.bestSupply(l,id,inv,slots);
        if(order!=null){
            var supplier=MetroPlayerOrders.supplierSkill(l,id,order);
            var path=switch(supplier){case RECOVERY->WelcomeContract.Path.RECOVERY;case CHEMIST,MECHANIC->WelcomeContract.Path.TECHNICAL;case COOK->WelcomeContract.Path.FOOD;default->WelcomeContract.Path.LOGISTICS;};
            result.add(new Opportunity(path,supplier,(MetroPlayerOrders.wholesale(l,order)?"Pedido mayorista #":"Pedido de jugador #")+order.id(),"Alma: entrega "+order.label()+" por "+order.proceeds()+" cr netos. Selecciona el material en la mano. No consume cupo de trabajo.",MetroPlayerMarket.DESK));
        }
        if(order==null){
            var craft=MetroPlayerOrders.bestCraft(l,id,inv,slots);
            if(craft!=null){
                boolean kit=craft.family()==5,serum=craft.family()>=8&&craft.family()<=10;
                result.add(new Opportunity(kit||serum?WelcomeContract.Path.TECHNICAL:WelcomeContract.Path.FOOD,MetroPlayerMarket.profession(craft.family()),"Fabricar para pedido #"+craft.id(),
                    (kit?"Taro: kit propio con 2 CH, 1 EL limpios y 8 cr de banco. ":serum?"Laboratorio U02: prepara "+craft.label()+" con tus insumos (selecciona el nutriente para lotes avanzados). ":"Ivo: prepara una brocheta con tus insumos. ")+
                    "Después consulta a Alma. El pedido ofrece "+craft.proceeds()+" cr netos si sigue activo; no reservado.",kit?g.mechanic():serum?AgricultureService.LAB:g.food()));
            }
        }
        if(l.metroEnabled()&&l.specialist(id,WorkshopLedger.Profession.COOK)&&inv!=null&&slots>0&&slots<=inv.getContainerSize()){
            for(var route:MetroMeals.Route.values())for(int slot=0;slot<DistrictInventory.usable(inv,slots);slot++){
                int pay=l.regionalSpecialtyOffer(id,inv,slots,slot,route);
                if(pay<=0)continue;
                result.add(new Opportunity(WelcomeContract.Path.FOOD,WorkshopLedger.Profession.COOK,"Abastecimiento · "+route.label,
                    MetroMeals.attendant(route)+": selecciona una "+MetroMeals.specialty(route).label+" limpia. Compra local "+pay+" cr mientras haya espacio y fondos. Sin cupo.",route.terminal));break;
            }
        }
        if(l.metroEnabled()&&l.specialist(id,WorkshopLedger.Profession.TRADER)&&inv!=null&&slots>0&&slots<=inv.getContainerSize()){
            for(var input:MetroFoundry.Input.values())for(int slot=0;slot<DistrictInventory.usable(inv,slots);slot++){
                int pay=l.localFoundryOffer(id,inv,slots,slot,input);if(pay<=0)continue;
                result.add(new Opportunity(WelcomeContract.Path.LOGISTICS,WorkshopLedger.Profession.TRADER,"Contingencia · Fundición · "+input.label,
                    "Bram: selecciona 1 "+input.label+" original estándar. Compra local "+pay+" cr, sin cupo. No reservado.",MetroFoundryService.BENCH));break;
            }
        }
        if(l.chemicalOrganicPlan(id,inv,slots)!=null){
            var supplier=l.alchemistTrained(id)?WorkshopLedger.Profession.CHEMIST:WorkshopLedger.Profession.TRADER;
            result.add(new Opportunity(supplier==WorkshopLedger.Profession.CHEMIST?WelcomeContract.Path.TECHNICAL:WelcomeContract.Path.LOGISTICS,supplier,"Abastecimiento orgánico Q01","Selene Voss: entrega 3 unidades T1 originales estándar por "+WorkshopLedger.Q01_ORGANIC_PAY+" cr si persiste escasez. Sin cupo.",ChemicalService.OPERATOR));
        }
        if(l.civicSerumSlot(id,inv,slots)>=0)
            result.add(new Opportunity(WelcomeContract.Path.TECHNICAL,WorkshopLedger.Profession.CHEMIST,"Huerto vecinal · suero T2","Ivo: entrega una dosis T2 para la próxima siembra de Ada, "+WorkshopLedger.CIVIC_SERUM_PAY+" cr. Compra puntual, sin cupo ni reserva.",g.food()));
        for(var site:MetroCrime.Site.values())if(l.custodyMaterialSlot(id,inv,slots,site)>=0){
            var loss=l.metroIncidents.get(site);
            result.add(new Opportunity(WelcomeContract.Path.LOGISTICS,l.welcome.focus(id),"Custodia · "+MetroIncidents.label(site),"Militech: entrega 1 CH T1 original al guardia correspondiente para proteger el depósito resuelto; sin salario ni cupo.",MetroCustody.guardPost(site,loss.bonded())));
        }
        for(var zone:DangerZones.Zone.values())if(l.licenseOffer(id,zone))
            result.add(new Opportunity(WelcomeContract.Path.RECOVERY,WorkshopLedger.Profession.RECOVERY,"Permiso · "+(zone==DangerZones.Zone.YARD?"S03":"Q03"),"Permiso de un día activo por "+MetroLicenses.PRICE+" cr. Consulta condiciones antes de entrar; no concede recursos.",zone==DangerZones.Zone.YARD?SalvageService.OPERATOR:ChemicalService.OPERATOR));
        if(l.nightFreightOffer(id))result.add(new Opportunity(WelcomeContract.Path.LOGISTICS,WorkshopLedger.Profession.LOGISTICS,"Consignación nocturna","Risco: recoge tres unidades para S02, 12 cr. Entrega en turno de tarde.",MetroNightExchange.DESK));
        if(l.nightExchangeOffer(id,inv,slots))result.add(new Opportunity(WelcomeContract.Path.LOGISTICS,WorkshopLedger.Profession.TRADER,"Lote nocturno","Risco: tres unidades sustraídas; pago desde S02.",MetroNightExchange.DESK));
        for(var route:MetroNeighborhoodWater.Route.values())if(l.neighborhoodWaterOffer(id,route))result.add(new Opportunity(WelcomeContract.Path.LOGISTICS,WorkshopLedger.Profession.LOGISTICS,"Agua vecinal · "+route.label,"Niko: recoge dos botellas selladas y entrega con "+route.attendant+". "+route.wage+" cr de caja vecinal.",MetroNeighborhoodWater.ORIGIN));
        if(l.traumaFreightOffer(id))result.add(new Opportunity(WelcomeContract.Path.LOGISTICS,WorkshopLedger.Profession.LOGISTICS,"Suministros de Trauma Team","Ciro: retira cuatro paquetes; báscula este y entrega a Nadia en Cordón Corporativo. 32 cr.",MetroTrauma.ORIGIN));
        for(var recipe:ClinicRecipe.ALL)if(l.clinicalProductionCheck(id,recipe.part(),inv,slots)==WorkshopLedger.Clinic.OK){result.add(new Opportunity(WelcomeContract.Path.TECHNICAL,WorkshopLedger.Profession.RIPPERDOC,"Fabricación clínica C01","Iris: fabrica "+dev.cyberspace.cyberware.Cyberware.find(recipe.part()).orElseThrow().label()+" con "+recipe.materials()+". "+recipe.pay()+" cr de caja clínica.",MetroLife.CLINIC_DESK));break;}
        if(l.traumaPrepOffer(id))result.add(new Opportunity(WelcomeContract.Path.TECHNICAL,WorkshopLedger.Profession.RIPPERDOC,"Preparación corporativa","Keira: prepara dos paquetes durante diez segundos. 12 cr, un cupo ordinario.",MetroTrauma.BENCH));
        if(!l.canAcceptJob(id,false)||!l.workHours())return List.copyOf(result);
        if(l.metroEnabled()&&l.welcome.stage(id)==WelcomeContract.Stage.CLAIMED){
            var focus=l.welcome.focus(id);
            if(focus==WorkshopLedger.Profession.LOGISTICS){
                if(l.foundryExportOffer(id))result.add(new Opportunity(WelcomeContract.Path.LOGISTICS,focus,"Exportación industrial","Bram: retira dos kits excedentes, pasa por báscula este y entrega a Ciro por "+MetroExport.WAGE+" cr.",MetroExport.ORIGIN));
                for(var r:MetroRecovery.Route.values()){
                    int n=l.regionalSupplyOffer(id,r);
                    if(n>0)result.add(new Opportunity(WelcomeContract.Path.LOGISTICS,focus,"Importación · "+r.label,"Retira "+n+" unidades T2 por "+r.wage(n)+" cr. Confirma puesto de origen.",MetroCustoms.origin(l,r)));
                }
                if(l.triageFreightOffer(id))result.add(new Opportunity(WelcomeContract.Path.LOGISTICS,focus,"Suministros de Triaje","Ciro: recoge cuatro suministros para Bajo Puente, 40 cr y báscula oeste. /district metro triage pickup",MetroTriage.ORIGIN));
                if(l.substationFreightOffer(id))result.add(new Opportunity(WelcomeContract.Path.LOGISTICS,focus,"Componentes certificados","Iria: recoge 3 EL para Fundición, 40 cr y báscula este.",MetroSubstation.BENCH));
                if(l.galleryWaterOffer(id))result.add(new Opportunity(WelcomeContract.Path.LOGISTICS,focus,"Reserva hidráulica","Niko: recoge dos aguas para Elena por "+MetroMicrozones.WAGE+" cr. /district metro gallery pickup",MetroUtility.PUMP));
                if(l.pumpKitOffer(id))result.add(new Opportunity(WelcomeContract.Path.LOGISTICS,focus,"Repuesto de bombeo","Bram: retira un kit sellado para Niko por "+MetroKitFreight.WAGE+" cr. /district metro kits pickup",MetroFoundryService.BENCH));
                for(var r:MetroMeals.Route.values())if(l.mealShipmentOffer(id,r))
                    result.add(new Opportunity(WelcomeContract.Path.FOOD,focus,"Comidas · "+r.label,"Ivo: recoge cuatro raciones para "+r.label+" por "+r.wage+" cr. Confirma atención.",g.food()));
                for(var r:MetroFreight.Route.values()){
                    int n=l.metroDeliveryOffer(id,r);
                    if(n>0)result.add(new Opportunity(WelcomeContract.Path.LOGISTICS,focus,"Flete · "+r.label,"Reserva hasta "+n+" CH en "+r.label+" y entrega en Fundición. Confirma en el patio de carga.",r.pickup));
                }
            }
            // Advertise only immediately settleable local losses, using the same quote as the terminal.
            // The inventory scan is read-only; the player must select the matching stack on arrival.
            if((focus==WorkshopLedger.Profession.TRADER||focus==WorkshopLedger.Profession.COOK)&&inv!=null&&slots>0&&slots<=inv.getContainerSize()){
                for(var site:MetroCrime.Site.values()){
                    var loss=l.metroIncidents.get(site);
                    if(loss==null||!loss.active(l.activeTicks()))continue;
                    for(int slot=0;slot<DistrictInventory.usable(inv,slots);slot++){
                        int pay=l.replacementOffer(id,inv,slots,slot,site);
                        if(pay<=0)continue;
                        String material=site==MetroCrime.Site.CALDERAS?"raciones legítimas":(site==MetroCrime.Site.SUMIDERO?"CH":"EL")+" T"+(loss.bonded()?2:1)+" estándar originales";
                        result.add(new Opportunity(site==MetroCrime.Site.CALDERAS?WelcomeContract.Path.FOOD:WelcomeContract.Path.LOGISTICS,focus,
                            "Reposición · "+MetroIncidents.label(site,loss),"Control local: selecciona "+loss.remaining()+" "+material+" en la mano. Pago "+pay+" cr si el expediente sigue abierto; no reservado.",MetroIncidents.control(site,loss)));
                        break;
                    }
                }
            }
            if(focus==WorkshopLedger.Profession.TRADER&&l.customsAuditOffer(id))result.add(new Opportunity(WelcomeContract.Path.LOGISTICS,focus,"Revisión de aduana","Belen: registra la consignación T2 retenida por 14 cr.",MetroCustoms.STORE));
            if(focus==WorkshopLedger.Profession.TRADER&&l.substationLotOffer(id,inv,slots))result.add(new Opportunity(WelcomeContract.Path.LOGISTICS,focus,"Certificación de componentes","Iria: entrega 3 EL T1 originales estándar, 60 cr.",MetroSubstation.BENCH));
            if(focus==WorkshopLedger.Profession.RECOVERY&&l.metroSorting.open()){
                for(var mode:MetroSorting.Mode.values())if(l.sortingProcessable(id,inv,slots,mode))
                    result.add(new Opportunity(WelcomeContract.Path.RECOVERY,focus,mode.label(),"Nadir: tratamiento de lote original T2 por 4 cr, martillo T2. /district metro sorting "+mode.name().toLowerCase(java.util.Locale.ROOT),MetroSorting.BENCH));
            }
            if(focus==WorkshopLedger.Profession.MECHANIC){
                if(l.walkwayRepairable(id,inv,slots,l.metroWalkway.completed()))result.add(new Opportunity(WelcomeContract.Path.TECHNICAL,focus,"Pasaje de Servicio","Tania: un kit y reparación de cierre por 65 cr de alquileres.",MetroWalkway.station(l.metroWalkway.completed())));
                if(l.substationMaintenanceOffer(id,inv,slots))result.add(new Opportunity(WelcomeContract.Path.TECHNICAL,focus,"Calibración de Subestación","Iria: un kit y 20 s de trabajo, 65 cr.",MetroSubstation.BENCH));
                int n=l.foundryOffer(id);
                if(n>0)result.add(new Opportunity(WelcomeContract.Path.TECHNICAL,focus,"Fundición","Bram: fabrica hasta "+n+" kits a 18 cr/unidad con insumos del almacén local. Confirma atención.",MetroFoundryService.BENCH));
            }
        }
        int delivery=l.deliveryOffer(id);
        if(delivery>0)result.add(new Opportunity(WelcomeContract.Path.LOGISTICS,WorkshopLedger.Profession.LOGISTICS,"Transporte","Taro: reserva hasta "+delivery+" CH, recoge con Nela y entrega en taller. Sin adelantar créditos.",g.mechanic()));
        if(l.cleanupOffer(CleanupJob.Kind.MARKET,id)==WorkshopLedger.CleanupResult.OK)result.add(new Opportunity(WelcomeContract.Path.RECOVERY,WorkshopLedger.Profession.RECOVERY,"Limpieza comercial","Nela: retira "+l.cleanup(CleanupJob.Kind.MARKET).remaining()+" residuos. No requiere comprar insumos.",g.merchant()));
        int cook=l.kitchenOffer(id);
        if(cook>=2)result.add(new Opportunity(WelcomeContract.Path.FOOD,WorkshopLedger.Profession.COOK,"Cocina","Ivo: prepara hasta "+cook+" raciones con existencias del comedor.",g.food()));
        int mechanic=l.mechanicOffer(id);
        if(mechanic>0)result.add(new Opportunity(WelcomeContract.Path.TECHNICAL,WorkshopLedger.Profession.MECHANIC,"Fabricación","Taro: fabrica hasta "+mechanic+" kits con materiales del taller.",g.mechanic()));
        if(!l.supplyPriority()&&l.supplyAcceptCheck(id)==WorkshopLedger.Result.ACCEPTED)result.add(new Opportunity(WelcomeContract.Path.LOGISTICS,WorkshopLedger.Profession.LOGISTICS,"Suministros","Taro: entrega 3 CH y 1 componente propios. Requiere materiales.",g.mechanic()));
        if(l.huntOffer(id,inv,slots))result.add(new Opportunity(WelcomeContract.Path.FOOD,null,"Abastecimiento U01","Ivo: entrega dos cuerpos de rata o carnes. Consulta condiciones antes de entrar en U01.",g.food()));
        if(l.community.offer(l)&&!l.community.emergency(l))result.add(new Opportunity(WelcomeContract.Path.FOOD,WorkshopLedger.Profession.LOGISTICS,"Provisiones","Ivo: reúne cuatro unidades proteicas.",g.food()));
        if(l.specialOffer(id,MenuFood.PIZZA)||l.specialOffer(id,MenuFood.FRESH))result.add(new Opportunity(WelcomeContract.Path.FOOD,WorkshopLedger.Profession.COOK,"Cocina especializada","Ivo: consulta recetas de tu rango.",g.food()));
        for(var kind:MarketProcurement.Kind.values()){var offer=l.procurement.offer(l,id,kind);if(offer!=null)result.add(new Opportunity(WelcomeContract.Path.LOGISTICS,WorkshopLedger.Profession.TRADER,"Abastecimiento de "+kind.label, "Nela: entrega "+offer.quantity()+" "+kind.label+" T1 estándar de recuperación original por "+offer.pay()+" cr. Oferta al contado, no reservada.",g.merchant()));}
        if(l.chemicalOffer(id)>0)result.add(new Opportunity(WelcomeContract.Path.TECHNICAL,WorkshopLedger.Profession.CHEMIST,"Preparación Q01","Selene Voss: pedido de celdas de esfuerzo; confirma acceso y calibración.",ChemicalService.OPERATOR));
        return List.copyOf(result);
    }
    static String board(WorkshopLedger l,UUID id,Container inv,int slots){
        var offers=ordinary(l,id,inv,slots);
        String text=offers.isEmpty()?(l.workHours()?(!l.canAcceptJob(id,false)?l.jobBlockReason(id,false):"No hay pedidos ordinarios confirmados por el registro."):"Comercios fuera de horario."):
            offers.stream().limit(10).map(o->o.title()+" · "+o.path().label).collect(java.util.stream.Collectors.joining("; "))+(offers.size()>10?"; "+(offers.size()-10)+" más disponibles.":".")+" Consulta al emisor.";
        if(l.welcomeEnabled(id)&&l.welcome.stage(id)!=WelcomeContract.Stage.NEW)text+=" Experiencia de barrio: "+l.welcome.variety(id)+"/4 familias. Las rutas nuevas son opcionales; no otorgan pagos adicionales.";
        return text;
    }
    private static LinkMissionGuide.Objective goal(String title,String action,BlockPos target){return new LinkMissionGuide.Objective(ID,title,action,target,-1,"");}
    static LinkMissionGuide.Objective resolve(WorkshopLedger l,UUID id,Container inv,int slots){
        if(!l.welcomeEnabled(id)||inv==null||slots<1||slots>inv.getContainerSize())return null;
        var g=WorkerCycle.Layout.district();var stage=l.welcome.stage(id);
        var jobs=LinkMissionGuide.objectives(l,id,inv,slots).stream().filter(o->!o.id().equals("player_order")&&!o.id().startsWith("loss_return:")&&!o.id().startsWith(MetroTriageWaiting.PREFIX)&&!o.id().startsWith(MetroLicenses.PREFIX)&&!o.id().startsWith(MetroSocialRun.PREFIX)&&!DistrictStory.OBJECTIVE.equals(o.id())&&!MetroCollective.ID.equals(o.id())&&!MetroMicrozones.ID.equals(o.id())&&!MetroSorting.ID.equals(o.id())&&!MetroSubstation.ID.equals(o.id())&&!MetroTriage.ID.equals(o.id())&&!MetroCustoms.ID.equals(o.id())&&!MetroWalkway.ID.equals(o.id())).toList();
        if(!jobs.isEmpty()){
            var job=jobs.stream().min(java.util.Comparator.comparingLong(o->o.seconds()<0?Long.MAX_VALUE:o.seconds())).orElseThrow();
            return new LinkMissionGuide.Objective(ID,"Siguiente objetivo · encargo activo",job.action(),job.target(),job.seconds(),job.timing());
        }
        if(stage==WelcomeContract.Stage.READY){
            var check=l.welcomeRewardCheck(id,inv,slots);
            String detail=!l.workHours()?"Mara volverá a atender en el próximo turno.":check==WorkshopLedger.Trade.FULL?"Libera una ranura de tu inventario antes de reclamarla.":"Reclama tu mochila en persona; conserva tu salario.";
            return goal("Una mano en el distrito · recompensa",detail,g.fixer());
        }
        if(l.drinkingCheck(id,inv,slots,true)==WorkshopLedger.Trade.BOUGHT)
            return goal("Primeros pasos · asistencia",l.metroEnabled()?"Comedor de Los Bloques: /district metro aid. Existencias y cupo diario compartidos.":"Solicita una botella y una ración en el comedor. Depende de existencias y cupo diario.",l.metroEnabled()?MetroLife.FOOD:g.food());
        if(stage==WelcomeContract.Stage.NEW&&l.workHours())
            return goal("Una mano en el distrito · Mara","Acepta el encargo de confianza antes de realizar tu primer trabajo. Elige entre varias rutas.",g.fixer());
        if(stage==WelcomeContract.Stage.CLAIMED&&l.workHours()&&l.welcome.focus(id)==null)
            return goal("Tu oficio · elección definitiva","Escoge una sola especialización con Mara. Las actividades básicas, ventas y recados civiles no quedan bloqueados.",g.fixer());
        if(stage==WelcomeContract.Stage.CLAIMED&&l.workHours()&&l.canRenew(id))
            return goal("Siguiente objetivo · renta","Renueva en administración por "+WorkshopLedger.RENEWAL+" cr y conserva tu vivienda.",l.home(id)>HousingService.LAST?MetroLife.reception(l.home(id)):g.reception());
        if(stage==WelcomeContract.Stage.ACTIVE&&l.welcomeContributionCheck(id,inv,slots)==WorkshopLedger.Trade.SOLD)
            return goal("Una mano en el distrito · favor de recuperación","Tienes 2 CH T1 limpias recuperadas. Entrégalas a Mara si prefieres la mochila sin salario; también puedes elegir un pedido remunerado.",g.fixer());
        // World objectives are separately visible in Encargos; do not hijack the personal survival/career guide.
        var offers=ordinary(l,id,inv,slots);
        var focus=l.welcome.focus(id);
        if(stage==WelcomeContract.Stage.CLAIMED&&focus!=null){
            var preferred=offers.stream().filter(o->o.skill()==focus).findFirst().orElse(null);
            if(preferred!=null)return goal("Carrera · "+preferred.title(),preferred.action(),preferred.target());
            // Keep rent and live paid opportunities available when the player needs income.
            boolean rentPressure=l.home(id)>0&&l.rentDue(id)>0&&l.rentDue(id)<=System.currentTimeMillis()+WorkshopLedger.GRACE&&l.credits(id)<WorkshopLedger.RENEWAL;
            if(!rentPressure||offers.isEmpty()){
                var training=CareerFocus.practice(l,id,inv,slots,focus);
                if(training!=null)return training;
            }
        }
        if(!offers.isEmpty()){
            var chosen=offers.stream().filter(o->!l.welcome.practiced(id,o.path())).findFirst().orElse(offers.getFirst());
            String note=stage==WelcomeContract.Stage.ACTIVE?" Cuenta para tu mochila.":" Recado civil disponible.";
            return goal((stage==WelcomeContract.Stage.ACTIVE?"Una mano en el distrito · ":"Siguiente objetivo · ")+chosen.title(),chosen.action()+note,chosen.target());
        }
        if(stage==WelcomeContract.Stage.CLAIMED&&l.canAcceptJob(id,true)&&l.workHours()){
            if(l.supplyPriority()&&l.supplyAcceptCheck(id)==WorkshopLedger.Result.ACCEPTED)
                return goal("Siguiente objetivo · emergencia industrial","Mara necesita 3 CH y 1 componente. Usa el cupo extraordinario.",g.fixer());
            if(l.community.offer(l)&&l.community.emergency(l))
                return goal("Siguiente objetivo · emergencia alimentaria","Mara solicita cuatro unidades proteicas para Ivo. Usa el cupo extraordinario.",g.fixer());
            if(l.cleanupOffer(CleanupJob.Kind.INCIDENT,id)==WorkshopLedger.CleanupResult.OK)
                return goal("Siguiente objetivo · limpieza de incidente","Mara requiere un recolector acreditado. Consulta residuos y pago.",g.fixer());
        }
        if(stage==WelcomeContract.Stage.ACTIVE&&l.canAcceptJob(id,false)){
            var check=l.welcomeContributionCheck(id,inv,slots);
            if(!l.workHours()||check==WorkshopLedger.Trade.NO_STOCK)
                return goal("Una mano en el distrito · favor de recuperación","Recupera 2 CH T1 limpias con mano vacía; entrega a Mara durante su horario. Alternativa si no hay pedidos pagados. No sirven materiales comprados.",LinkMissionGuide.starterScrap(g));
        }
        int scrap=InventoryOps.count(inv,slots,WorkshopContent.SCRAP.get());
        if(l.workHours()&&scrap>=2&&RecoveryTiers.canMake(l,id,inv,slots,RecoveryTiers.Tool.WRENCH)
            &&InventoryOps.count(inv,slots,RecoveryTiers.Tool.WRENCH.item())==0&&DistrictTalents.level(l,id)<6)
            return goal("Siguiente objetivo · herramienta","Fabrica una llave T1 con Taro (2 CH) para recuperar componentes.",g.mechanic());
        if(l.workHours()&&scrap>0&&l.tradeCheck(id,inv,slots,WorkshopContent.SCRAP.get(),false,1)==WorkshopLedger.Trade.SOLD)
            return goal("Siguiente objetivo · vender material","Vende chatarra a Nela o conserva material para tu equipo. Ahorra "+WorkshopLedger.RENEWAL+" cr para la renta.",g.merchant());
        String reason=!l.workHours()?"Los puestos están cerrados. ":!l.canAcceptJob(id,false)?l.jobBlockReason(id,false)+" ":"No hay oferta ordinaria confirmada. ";
        return goal("Siguiente objetivo · recuperación",reason+"Recupera chatarra T1 con mano vacía; los dos depósitos son compartidos. Practica tu profesión, prepara equipo o consulta otros recursos mientras esperas.",LinkMissionGuide.starterScrap(g));
    }
    static LinkPhoneView.Row row(LinkMissionGuide.Objective o,double x,double y,double z,String tracking){
        return new LinkPhoneView.Row(o.id(),"guide",o.title(),"Orientación opcional · "+LinkTracking.detail3d(o,x,y,z),
            o.action()+" La guía no reserva servicios ni concede recompensas. Puedes elegir otra actividad.",false,false,o.id().equals(tracking)?"TRACKED":"");
    }
}
