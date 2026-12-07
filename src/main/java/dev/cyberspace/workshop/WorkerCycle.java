package dev.cyberspace.workshop;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import dev.cyberspace.workshop.WorkerNpc.Role;

/** One shared production controller for the opt-in workshop and GameTest fixtures. */
final class WorkerCycle {
    record Layout(BlockPos origin,BlockPos node,BlockPos collect,BlockPos depot,BlockPos mechanic,BlockPos workshop,BlockPos merchant,BlockPos market,BlockPos food,Map<Role,BlockPos> homes,List<BlockPos> scrapNodes){
        Layout(BlockPos origin,BlockPos node,BlockPos collect,BlockPos depot,BlockPos mechanic,BlockPos workshop,BlockPos merchant,BlockPos market,BlockPos food,Map<Role,BlockPos> homes){
            this(origin,node,collect,depot,mechanic,workshop,merchant,market,food,homes,List.of());
        }
        static Layout district(){
            Map<Role,BlockPos> homes=new EnumMap<>(Role.class);
            // Stable role mapping: adding a role must not shift an existing resident's home.
            homes.put(Role.SIMA,DistrictMap.at(7,9));
            homes.put(Role.ROOK,DistrictMap.at(11,9));
            homes.put(Role.TARO,DistrictMap.at(15,9));
            homes.put(Role.NELA,DistrictMap.at(19,9));
            homes.put(Role.IVO,DistrictMap.at(23,9));
            homes.put(Role.LIO,DistrictMap.at(7,7));
            homes.put(Role.MARA,DistrictMap.at(11,7));
            homes.put(Role.VERA,DistrictMap.at(19,7));
            homes.put(Role.ADA,DistrictMap.at(23,7));
            if(homes.size()!=Role.values().length||new java.util.HashSet<>(homes.values()).size()!=homes.size())throw new IllegalStateException("District roster must have one distinct home per role");
            return new Layout(DistrictMap.at(0,0),DistrictMap.at(78,50),DistrictMap.at(78,49),DistrictMap.at(70,47),DistrictMap.at(43,47),DistrictMap.at(48,45),DistrictMap.at(42,12),DistrictMap.at(43,13),DistrictMap.at(54,12),homes,List.of(DistrictMap.at(74,50),DistrictMap.at(74,54)));
        }
        BlockPos reception(){return origin.offset(15,0,17);}
        BlockPos inspection(){return origin.offset(23,0,17);}
        BlockPos assistant(){return mechanic.east(2);}
        BlockPos dispatch(){return workshop.east(2);}
        BlockPos fixer(){return origin.offset(48,0,6);}
        static Layout real(){
            BlockPos o=new BlockPos(40,101,0);
            Map<Role,BlockPos> homes=new EnumMap<>(Role.class);
            for(Role r:Role.values())if(r!=Role.LIO&&r!=Role.MARA&&r!=Role.VERA&&r!=Role.ADA)homes.put(r,o.offset(2+r.ordinal()*2,0,10));
            return new Layout(o,o.offset(5,0,5),o.offset(5,0,4),o.offset(7,0,5),o.offset(10,0,3),o.offset(10,0,5),o.offset(12,0,7),o.offset(11,0,8),o.offset(13,0,7),homes);
        }
    }
    private WorkerCycle(){}
    static final AABB AREA=new AABB(40,100,0,56,108,12);
    static final AABB DISTRICT_AREA=new AABB(0,64,64,96,88,128);
    static Layout layout(WorkshopLedger l){return l.mapBound()?Layout.district():Layout.real();}
    static List<WorkerNpc> inhabitants(ServerLevel level,WorkshopLedger l){return level.getEntitiesOfClass(WorkerNpc.class,l.mapBound()?DISTRICT_AREA:AREA,w->w.isAlive());}
    static List<WorkerNpc> inhabitants(ServerLevel level){return inhabitants(level,WorkshopLedger.get(level));}
    static Map<Role,WorkerNpc> unique(List<WorkerNpc> list){
        Map<Role,WorkerNpc> map=new EnumMap<>(Role.class);
        java.util.EnumSet<Role> duplicates=java.util.EnumSet.noneOf(Role.class);
        for(WorkerNpc w:list){if(map.putIfAbsent(w.role(),w)!=null)duplicates.add(w.role());}
        for(WorkerNpc w:list)if(duplicates.contains(w.role())){map.remove(w.role());w.getNavigation().stop();w.activity("Identidad duplicada");}
        return map;
    }
    static boolean at(WorkerNpc w,BlockPos p){return w!=null&&w.isAlive()&&w.position().distanceToSqr(Vec3.atBottomCenterOf(p))<1.0;}
    /** Actual installed station, not just an attendant standing at the right coordinates. */
    static boolean stationPresent(ServerLevel level,Layout g,Role role){
        BlockPos marker=switch(role){
            case IVO->g.food().north();case NELA->g.merchant().north();case MARA->g.fixer().north();case TARO->g.mechanic().south();
            default->null;
        };
        if(marker==null)return true;
        if(!level.hasChunkAt(marker))return false;
        var state=level.getBlockState(marker);
        return switch(role){
            case IVO->state.is(WorkshopContent.FOOD_STALL.get());
            case NELA->state.is(WorkshopContent.MARKET.get());
            case MARA->state.is(WorkshopContent.TERMINAL.get());
            case TARO->state.is(net.minecraft.world.level.block.Blocks.SMITHING_TABLE);
            default->false;
        };
    }
    static boolean serviceOpen(ServerLevel level,WorkshopLedger l,Role role){
        if(!l.workHours())return false;
        Layout g=layout(l);
        WorkerNpc worker=unique(inhabitants(level,l)).get(role);
        if(worker==null||worker.panicked(l.activeTicks())||l.mapBound()&&!stationPresent(level,g,role))return false;
        return at(worker,switch(role){
            case NELA->g.merchant();case IVO->g.food();case MARA->g.fixer();case TARO->g.mechanic();case VERA->g.reception();case ADA->l.phase()==1?g.assistant():g.dispatch();default->g.origin();
        });
    }
    private static boolean go(WorkshopLedger l,WorkerNpc w,BlockPos target,String activity){
        if(w==null)return false;
        w.activity(activity);
        if(at(w,target)){w.getNavigation().stop();return true;}
        // Native path recalculation is bounded by the controller's 20-tick cadence.
        if(target.equals(w.navigationTarget)&&!w.getNavigation().isDone())return false;
        w.navigationTarget=target;
        var path=DistrictRoutes.nextPath(w,target);
        if(path!=null&&path.canReach()){w.getNavigation().moveTo(path,l.agriculture.enabled()&&l.residentHungry(w.role())?.8:1.0);}
        else {w.getNavigation().stop();w.activity("Ruta bloqueada");}
        return false;
    }
    private static boolean staffedFoodStation(ServerLevel level,Layout g,WorkerNpc ivo){
        return at(ivo,g.food())&&stationPresent(level,g,Role.IVO);
    }
    private static boolean staffedMarket(ServerLevel level,Layout g,WorkerNpc nela){
        return at(nela,g.merchant())&&stationPresent(level,g,Role.NELA);
    }
    private static boolean mealBreak(ServerLevel level,WorkshopLedger l,Layout g,WorkerNpc resident,WorkerNpc ivo){
        if(resident==null)return false;
        if(!l.residentMealDue(resident.role())){if(resident.role()==Role.VERA||resident.role()==Role.ADA)resident.readyAtBench(false);return false;}
        var approach=g.food().south();
        boolean arrived=go(l,resident,approach,"Descanso · acudir al comedor");
        boolean open=staffedFoodStation(level,g,ivo);
        if(arrived)resident.activity(open&&(l.rations()>0||l.civicGarden.stock()>0)?"Comer · descanso":"Esperar servicio de comedor");
        if(resident.readyAtBench(arrived&&open&&(l.rations()>0||l.civicGarden.stock()>0))&&l.serveResident(resident.role()))LogUtils.getLogger().info("CV_WORK {} bought a resident meal at Ivo",resident.role());
        return true;
    }
    private static boolean civicGarden(ServerLevel level,WorkshopLedger l,Layout g,WorkerNpc ada,WorkerNpc ivo,WorkerNpc nela){
        if(ada==null||!l.agriculture.enabled())return false;
        // A harvested load survives loss of its source plot; unloading requires the actual kitchen.
        if(l.civicGarden.cargo()>0){
            ada.readyAtBench(false);
            if(go(l,ada,g.food().south(),"Entregar remolachas vecinales")&&staffedFoodStation(level,g,ivo)&&l.civicGarden.deliver(l))LogUtils.getLogger().info("CV_WORK Ada delivered civic garden vegetables");
            return true;
        }
        if(!AgricultureService.civicPresent(level))return false;
        if(l.civicGarden.wantsHarvest(l,ada.getUUID())){
            if(go(l,ada,AgricultureService.CIVIC_APPROACH,"Cosechar huerto comunitario")&&l.civicGarden.harvest(l,ada.getUUID()))LogUtils.getLogger().info("CV_WORK Ada harvested civic garden");
            return true;
        }
        if(l.civicGarden.wantsFertilizer(l)&&staffedMarket(level,g,nela)){
            if(go(l,ada,g.market(),"Comprar nutriente para huerto")&&l.purchaseCivicFertilizer())LogUtils.getLogger().info("CV_WORK Ada bought emergency garden fertilizer from Nela");
            return true;
        }
        if(l.civicGarden.wantsPlant(l)){
            if(go(l,ada,AgricultureService.CIVIC_APPROACH,"Sembrar huerto comunitario")&&l.civicGarden.plant(l,ada.getUUID()))LogUtils.getLogger().info("CV_WORK Ada planted civic garden");
            return true;
        }
        return false;
    }
    private static void home(WorkshopLedger l,WorkerNpc w,Layout g){if(w!=null&&g.homes().containsKey(w.role())&&go(l,w,g.homes().get(w.role()),"Regreso a casa"))w.activity("Descanso");}
    static void step(ServerLevel level,WorkshopLedger l,Layout g,List<WorkerNpc> workers,boolean active){
        if(!active){for(WorkerNpc w:workers){w.getNavigation().stop();w.readyAtRecovery(null,false);w.readyAtBench(false);}return;}
        if(l.activeTicks()%20!=0)return;
        Map<Role,WorkerNpc> byRole=unique(workers);
        if(l.mapBound()){
            for(var entry:new java.util.ArrayList<>(byRole.entrySet())){
                WorkerNpc w=entry.getValue();
                if(w.panicked(l.activeTicks())){
                    w.readyAtRecovery(null,false);w.readyAtBench(false);
                    BlockPos refuge=DistrictFactions.civilRefuge(w);
                    if(go(l,w,refuge,"Buscar refugio"))w.activity("Esperar seguridad");
                    byRole.remove(entry.getKey());
                }
            }
        }
        if(l.agriculture.enabled()&&l.workHours()){
            var cook=byRole.get(Role.IVO);
            for(var role:List.of(Role.SIMA,Role.LIO,Role.NELA,Role.TARO,Role.ROOK,Role.MARA)){
                if(role==Role.SIMA&&l.collectorCargo()>0||role==Role.LIO&&l.collectorScrap()>0||role==Role.ROOK&&(l.hasSupplyCargo()||l.carrierKits()>0||l.community.cargo()>0)||role==Role.TARO&&(MechanicService.busy(level)||EquipmentCommission.busy(level)))continue;
                if(mealBreak(level,l,g,byRole.get(role),cook)){var worker=byRole.remove(role);if(worker!=null)worker.readyAtRecovery(null,false);}
            }
        }
        WorkerNpc sima=byRole.get(Role.SIMA),rook=byRole.get(Role.ROOK),taro=byRole.get(Role.TARO),nela=byRole.get(Role.NELA),ivo=byRole.get(Role.IVO);
        if(l.workHours()){
            go(l,nela,g.merchant(),"Comercio");
            boolean cook=l.mapBound()&&(l.canPrepareFood()||l.canPreparePizza()||l.canProcessSewerMeat()||l.canProcessBatFood()||l.canPrepareFresh());
            boolean atFood=go(l,ivo,g.food(),l.kitchenJob()!=null?"Supervisar cocina":cook?"Preparar raciones":"Puesto de alimentos");
            if(l.mapBound()&&atFood&&staffedFoodStation(level,g,ivo)){
                BioFoodService.npcStep(level,l,ivo);
                if(l.agriculture.enabled()&&l.residentMealDue(Role.IVO))l.serveResident(Role.IVO);
                if(l.activeTicks()%100==0&&l.serveNeighborhood())LogUtils.getLogger().info("CV_WORK N02 fulfilled neighborhood meal demand");
                if(ivo.readyAtBench(l.canPrepareFood()||l.canPreparePizza()||l.canProcessSewerMeat()||l.canProcessBatFood()||l.canPrepareFresh())){if(l.processSewerMeat())LogUtils.getLogger().info("CV_WORK N02 processed U01 protein");else if(l.prepareFood())LogUtils.getLogger().info("CV_WORK N02 prepared ration batch");else if(l.preparePizza())LogUtils.getLogger().info("CV_WORK N02 prepared cultured pizza");else if(l.processBatFood())LogUtils.getLogger().info("CV_WORK N02 processed T2 bat food");else if(l.prepareFresh())LogUtils.getLogger().info("CV_WORK N02 prepared fresh produce");}
            }else if(ivo!=null)ivo.readyAtBench(false);
        }else{home(l,nela,g);home(l,ivo,g);if(ivo!=null)ivo.readyAtBench(false);}
        WorkerNpc mara=byRole.get(Role.MARA);
        if(l.mapBound()){
            if(l.workHours()){
                boolean arrived=go(l,mara,g.fixer(),"Oficina de encargos");
                if(arrived&&stationPresent(level,g,Role.MARA)&&l.activeTicks()%600==0&&l.prioritySupplyReady()&&l.publishOffer())LogUtils.getLogger().info("CV_WORK N01 escalated industrial shortage");
            }else {l.closeOffer();home(l,mara,g);}
        }
        if(l.mapBound()){
            WorkerNpc vera=byRole.get(Role.VERA),ada=byRole.get(Role.ADA);
            if(l.workHours()){
                if(!mealBreak(level,l,g,vera,ivo)){
                    if(l.phase()==1)go(l,vera,g.reception(),"Recepción de viviendas");
                    else go(l,vera,g.inspection(),"Inspección de zonas comunes");
                }
                // Unload edible cargo before taking a meal break, otherwise Ada can wait
                // for food she is already carrying while the entire kitchen is empty.
                boolean delivering=l.civicGarden.cargo()>0&&civicGarden(level,l,g,ada,ivo,nela);
                if(!delivering&&!mealBreak(level,l,g,ada,ivo)){
                    if(!civicGarden(level,l,g,ada,ivo,nela)){
                        if(l.phase()==1)go(l,ada,g.assistant(),"Revisar insumos del taller");
                        else go(l,ada,g.dispatch(),"Preparar entregas");
                    }
                }
            }else{home(l,vera,g);home(l,ada,g);}
        }
        WorkerNpc lio=byRole.get(Role.LIO);
        if(lio!=null&&!g.scrapNodes().isEmpty()){
            BlockPos target=null;
            if(l.canCollectScrap())for(BlockPos node:g.scrapNodes()){
                if(!level.hasChunkAt(node))continue;
                var s=level.getBlockState(node);
                if(s.is(WorkshopContent.SCRAP_NODE.get())&&!s.getValue(RecoveryNodeBlock.DEPLETED)){target=node;break;}
            }
            if(l.collectorScrap()>0){
                lio.readyAtRecovery(null,false);
                if(go(l,lio,g.depot().offset(0,0,1),"Depositar chatarra")&&l.depositScrap())LogUtils.getLogger().info("CV_WORK N06 deposited scrap");
            }else if(target!=null){
                if(lio.readyAtRecovery(target,go(l,lio,target.north(),"Recuperar chatarra"))){
                    var cargo=new SimpleContainer(1);
                    if(WorkshopContent.SCRAP_NODE.get().extract(level,target,cargo,1)==RecoveryNodeBlock.Result.EXTRACTED){l.recordScrap();LogUtils.getLogger().info("CV_WORK N06 extracted scrap");}
                }
            }else {lio.readyAtRecovery(null,false);if(l.workHours())go(l,lio,g.scrapNodes().get(0).north(),"Esperar chatarra");else home(l,lio,g);}
        }
        if(l.collectorCargo()>0){
            if(sima!=null)sima.readyAtRecovery(null,false);
            if(go(l,sima,g.depot().west(),"Depositar electrónica")&&l.depositCollection())LogUtils.getLogger().info("CV_WORK N07 deposited electronics");
        }else if(l.canCollect()&&level.hasChunkAt(g.node())&&level.getBlockState(g.node()).is(WorkshopContent.ELECTRONICS_NODE.get())&&!level.getBlockState(g.node()).getValue(RecoveryNodeBlock.DEPLETED)){
            if(sima!=null&&sima.readyAtRecovery(g.node(),go(l,sima,g.collect(),"Recuperar componentes"))){
                var cargo=new SimpleContainer(1);
                if(WorkshopContent.ELECTRONICS_NODE.get().extract(level,g.node(),cargo,1)==RecoveryNodeBlock.Result.EXTRACTED){
                    l.recordCollection();LogUtils.getLogger().info("CV_WORK N07 extracted electronics");
                }
            }
        }else {if(sima!=null)sima.readyAtRecovery(null,false);if(l.workHours())go(l,sima,g.collect(),"Esperar recursos");else home(l,sima,g);}
        if(l.workHours()){
            boolean serving=l.mapBound()&&(MechanicService.busy(level)||EquipmentCommission.busy(level));
            boolean ready=go(l,taro,g.mechanic(),serving?"Atender banco de jugador":l.canProduce()?"Fabricar kits":"Esperar insumos")&&(!l.mapBound()||stationPresent(level,g,Role.TARO));
            if(ready&&l.mapBound()&&l.activeTicks()%600==0&&!l.prioritySupplyReady())l.publishOffer();
            if(taro!=null&&taro.readyAtBench(ready&&!serving&&l.canProduce())&&l.produceOne())LogUtils.getLogger().info("CV_WORK N04 fabricated kit");
        }else {if(taro!=null)taro.readyAtBench(false);home(l,taro,g);}
        // Carrying goods takes precedence over the schedule. Cargo is persisted in the ledger.
        if(l.hasSupplyCargo()){
            int ch=l.carrierScrap(),el=l.carrierElectronics();
            if(go(l,rook,g.workshop(),"Entregar insumos")&&l.deliverSupplies())LogUtils.getLogger().info("CV_WORK N08 delivered inputs CH={} EL={}",ch,el);
        }else if(l.carrierKits()>0){
            if(!l.workHours()||l.merchantKits()+l.carrierKits()>10||l.merchantBudget()<32*l.carrierKits()){
                if(go(l,rook,g.workshop(),"Devolver carga")&&l.returnKits())LogUtils.getLogger().info("CV_WORK N08 returned kits");
            }else if(go(l,rook,g.market(),"Entregar kits")&&(l.mapBound()?staffedMarket(level,g,nela):at(nela,g.merchant()))&&l.deliverKits())LogUtils.getLogger().info("CV_WORK N08 delivered kits to N03");
        }else if(l.community.cargo()>0){
            // Cargo remains in custody overnight; an unavailable destination does not mint or destroy it.
            if(!l.workHours())home(l,rook,g);
            else if(!stationPresent(level,g,Role.IVO)||l.ingredients()>=WorkshopLedger.INGREDIENT_CAP){
                if(go(l,rook,g.market(),"Devolver sustrato al almacén")&&staffedMarket(level,g,nela)&&l.returnCommunityCargo())LogUtils.getLogger().info("CV_WORK N08 returned undeliverable community imports");
            }else if(go(l,rook,g.food().south(),"Entregar sustrato al comedor")&&staffedFoodStation(level,g,ivo)&&l.deliverCommunityCargo())LogUtils.getLogger().info("CV_WORK N08 delivered paid community raw imports");
        }else if(l.community.wantsCargo(l)&&stationPresent(level,g,Role.IVO)){
            if(go(l,rook,g.market(),"Recoger sustrato del almacén")&&staffedMarket(level,g,nela)&&l.loadCommunityCargo())LogUtils.getLogger().info("CV_WORK N08 collected paid community raw imports");
        }else if(l.canLoadElectronics()||l.canLoadScrap()){
            if(go(l,rook,g.depot(),"Recoger insumos")&&l.loadSupplies())LogUtils.getLogger().info("CV_WORK N08 loaded inputs CH={} EL={}",l.carrierScrap(),l.carrierElectronics());
        }else if(l.canLoadKits()){
            if(go(l,rook,g.workshop(),"Recoger kits")&&l.loadKits())LogUtils.getLogger().info("CV_WORK N08 loaded kits");
        }else if(l.workHours())go(l,rook,g.workshop(),"Esperar carga");else home(l,rook,g);
    }
}
