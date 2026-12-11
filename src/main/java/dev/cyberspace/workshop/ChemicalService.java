package dev.cyberspace.workshop;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Q01 fictional consumable exchange; physical site and canonical operator required. */
final class ChemicalService {
    private record Work(UUID job,UUID owner,long tick,int elapsed){}
    private static final java.util.Map<ServerLevel,Work> working=new java.util.IdentityHashMap<>();
    static void pause(ServerLevel level){working.remove(level);}
    static void clear(){working.clear();}
    static final BlockPos OPERATOR=new BlockPos(24,65,117);
    private static final BlockPos BENCH=OPERATOR.north(),STORAGE=OPERATOR.east(),VESSEL=new BlockPos(25,65,116);
    static boolean physical(ServerLevel level){
        return DistrictMap.walkable(level,OPERATOR)&&level.hasChunkAt(BENCH)&&level.hasChunkAt(STORAGE)&&level.hasChunkAt(VESSEL)&&level.getBlockState(BENCH).is(Blocks.BREWING_STAND)&&level.getBlockState(STORAGE).is(Blocks.BARREL)&&level.getBlockState(VESSEL).is(Blocks.CAULDRON);
    }
    static boolean accessible(ServerPlayer p){
        if(!DistrictTalentRuntime.eligible(p))return false;
        var l=WorkshopLedger.get(p.serverLevel());var worker=DistrictFactions.chemicalOperator(p.serverLevel());
        return l.chemicalHours()&&l.chemicalEligible(p.getUUID())&&physical(p.serverLevel())&&worker!=null&&p.distanceToSqr(worker)<=16&&p.position().distanceToSqr(Vec3.atBottomCenterOf(OPERATOR))<=16&&p.hasLineOfSight(worker);
    }
    static void tick(ServerLevel level,WorkshopLedger l){
        var w=working.get(level);
        if(w==null){step(level,l,DistrictFactions.chemicalOperator(level));return;}
        var j=l.chemicalJob();var p=level.getServer().getPlayerList().getPlayer(w.owner());long now=level.getGameTime();
        if(p==null||p.serverLevel()!=level||j==null||!j.id().equals(w.job())||now-w.tick()>1||!accessible(p)){
            pause(level);if(p!=null)tell(p,"Trabajo interrumpido; reserva hasta su vencimiento.");return;
        }
        if(now<=w.tick())return;
        int elapsed=w.elapsed()+1,required=l.professionalTalents.chemistTicks(w.owner(),j.workTicks());
        if(elapsed>=required){pause(level);tell(p,"Fabricación Q01 · "+l.completeChemical(j.id(),w.owner()));}
        else{working.put(level,new Work(w.job(),w.owner(),now,elapsed));if(elapsed%10==0)p.displayClientMessage(net.minecraft.network.chat.Component.literal("Preparación Q01 · "+elapsed*100/required+"%"),true);}
    }
    static boolean step(ServerLevel level,WorkshopLedger l,dev.cyberspace.game.StreetNpc worker){
        return l.activeTicks()%200==0&&l.chemicalHours()&&physical(level)&&worker!=null&&worker.isAlive()&&worker.level()==level&&worker.position().distanceToSqr(Vec3.atBottomCenterOf(OPERATOR))<=1.0&&(!l.chemicalApprentices()||l.chemicalPrepared()<1)&&l.prepareChemical();
    }
    static List<FixerNet.Row> rows(WorkshopLedger l,UUID id,Container inv,int slots){
        var rows=new ArrayList<FixerNet.Row>();
        rows.add(FixerDesk.row("mutant_sell","q01:mutant:"+l.mutantPay(inv,slots),"Vender muestra mutante · T3",l.mutantPay(inv,slots)+" cr según calidad. Demanda limitada del laboratorio.","Entregar",l.canSellMutant(id,inv,slots)));
        rows.add(FixerDesk.row("chemical_info","q01","Preparación Q01","Insumos "+l.chemicalRaw()+"/12 · celdas "+l.chemicalStock()+"/6 · calibración "+l.chemicalCalibration()+"/12 · placas "+l.chemicalBoards()+"/4 · carcasas "+l.chemicalCasings()+"/4 · caja "+l.chemicalFunds()+" cr. Consumible ficticio: recupera 30 puntos de esfuerzo con déficit suficiente y recarga de 60 segundos activos.","Consultar",false));
        for(int n:new int[]{1,2}){
            var result=l.chemicalCheck(id,inv,slots,n);
            String reason=switch(result){case BOUGHT->"Disponible.";case NO_STOCK->"Existencias insuficientes.";case NO_FUNDS->"Fondos insuficientes.";case FULL->"Sin espacio para el lote.";default->"Acceso comercial denegado.";};
            rows.add(FixerDesk.row("chemical_buy_"+n,"q01:"+(12*n),"Comprar celda de esfuerzo ×"+n,(12*n)+" cr en total. "+reason,"Comprar",result==WorkshopLedger.Trade.BOUGHT));
        }
        for(boolean board:new boolean[]{true,false}){
            var check=l.chemicalSupplyCheck(id,inv,slots,board);
            rows.add(FixerDesk.row(board?"chemical_supply_board":"chemical_supply_casing","q01:supply:"+board,board?"Entregar 1 componente":"Entregar 2 chatarra","Mantenimiento de Q01 · "+(board?18:14)+" cr · favores distintos "+l.chemicalFavors(id)+"/2. "+check,"Entregar",check==WorkshopLedger.Trade.SOLD));
        }
        if(l.metroEnabled()&&l.specialist(id,WorkshopLedger.Profession.RECOVERY))rows.add(FixerDesk.row("license_deep","license:"+l.metroLicenses.until(id,DangerZones.Zone.DEEP),"Permiso de extracción Q03 · 40 cr",l.metroLicenses.status(id,DangerZones.Zone.DEEP,l.activeTicks())+". Requiere pacto colectivo, N15, Recolector R3, afinidad 12–29, sin alerta, contrato o afiliación rival. Un día activo; no protege de fauna mutante.","Adquirir",l.licenseOffer(id,DangerZones.Zone.DEEP)));
        if(l.metroEnabled()&&(l.specialist(id,WorkshopLedger.Profession.TRADER)||l.alchemistTrained(id)))
            rows.add(FixerDesk.row("chemical_organic","q01:organic:"+l.activeTicks()/WorkshopLedger.DAY+":"+l.chemicalRaw(),"Abastecimiento orgánico T1","Q01 compra 3 unidades originales estándar de sustrato de rata por "+WorkshopLedger.Q01_ORGANIC_PAY+" cr si faltan insumos. Un lote por día activo; caja protegida. Sin cupo ni XP.","Entregar",l.chemicalOrganicPlan(id,inv,slots)!=null));
        var j=l.chemicalJob();
        if(j!=null&&j.owner().equals(id)){
            rows.add(FixerDesk.row("chemical_work","q01:"+j.id(),"Preparar "+j.quantity()+" celdas","Permanece junto a Dra. Selene Voss durante el trabajo. Pago "+j.pay()+" cr; "+Math.max(0,(j.deadline()-l.activeTicks())/20)+" s activos de plazo.","Trabajar",true));
            rows.add(FixerDesk.row("chemical_cancel","q01:cancel:"+j.id(),"Cancelar encargo","Libera insumos y devuelve la reserva a Q01. No otorga sueldo ni experiencia.","Cancelar",true));
        }else for(int n:new int[]{1,2})rows.add(FixerDesk.row("chemical_job_"+n,"q01:job:"+n,"Encargo de químico ×"+n,(!l.chemicalTrained(id)?"Aprendizaje: entrega ambos suministros a Dra. Selene Voss. ":"")+("Pago "+n*ChemicalJob.PAY+" cr. El lote doble requiere talento. Disponibilidad: "+l.chemicalOffer(id)),"Aceptar",l.chemicalOffer(id)>=n));
        return List.copyOf(rows);
    }
    static void execute(ServerPlayer p,String action){
        if(!accessible(p))return;
        var level=p.serverLevel();var l=WorkshopLedger.get(level);var id=p.getUUID();
        switch(action){
            case "mutant_sell"->tell(p,l.sellMutantMeat(id,p.getInventory(),36)?"Muestra adquirida por el laboratorio.":"No hay demanda, presupuesto o muestra válida.");
            case "chemical_buy_1","chemical_buy_2"->tell(p,"Compra · "+l.buyChemical(id,p.getInventory(),36,Integer.parseInt(action.substring(action.length()-1))));
            case "license_deep"->tell(p,l.buyLicense(id,DangerZones.Zone.DEEP)?"Permiso Q03 registrado.":"Requisitos o saldo cambiaron.");
            case "chemical_organic"->tell(p,l.supplyChemicalOrganic(id,p.getInventory(),36)?"Lote orgánico recibido.":"Demanda, caja, turno o mercancía cambiaron.");
            case "chemical_supply_board","chemical_supply_casing"->tell(p,"Suministro · "+l.chemicalSupply(id,p.getInventory(),36,action.endsWith("board")));
            case "chemical_job_1","chemical_job_2"->tell(p,"Encargo · "+l.acceptChemical(id,Integer.parseInt(action.substring(action.length()-1))));
            case "chemical_work"->{var j=l.chemicalJob();if(j==null||!j.owner().equals(id)||working.containsKey(level))return;working.put(level,new Work(j.id(),id,level.getGameTime(),0));tell(p,"Preparando · permanece junto al puesto.");}
            case "chemical_cancel"->{var result=l.cancelChemical(id);if(result==WorkshopLedger.ChemicalResult.OK)pause(level);tell(p,"Encargo · "+result);}
            default->{}
        }
    }
    private static void tell(ServerPlayer p,String text){p.sendSystemMessage(net.minecraft.network.chat.Component.literal("Q01 · "+text));}
}
