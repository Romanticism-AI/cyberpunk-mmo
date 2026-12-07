package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

/** Read-only installation checklist for the complete alpha district, not a gameplay certification. */
final class AlphaReadiness {
    record Check(String module,boolean ready,String detail){}
    private AlphaReadiness(){}
    private static boolean marker(ServerLevel level,DistrictMap.Marker marker){
        return level.hasChunkAt(marker.pos())&&level.getBlockState(marker.pos()).is(marker.replacement());
    }
    static List<Check> inspect(ServerLevel level,WorkshopLedger l,boolean factions){
        var checks=new ArrayList<Check>();
        boolean base=l.mapBound()&&DistrictMap.markers().stream().allMatch(m->marker(level,m))&&DistrictMap.stations().stream().allMatch(p->DistrictMap.walkable(level,p));
        checks.add(new Check("Distrito 01",base,"Vinculación, marcadores y circulación de estaciones"));
        var inhabitants=WorkerCycle.inhabitants(level,l);int workers=WorkerCycle.unique(inhabitants).size();
        checks.add(new Check("Habitantes",base&&inhabitants.size()==9&&workers==9,"Censo cargado: "+workers+"/9 roles únicos"));
        boolean sewer=l.sewerEnabled()&&SewerZone.present(level)&&SewerZone.markers().stream().allMatch(m->marker(level,m));
        for(int y=58;y<=65;y++){var p=new BlockPos(90,y,121);sewer&=level.hasChunkAt(p)&&level.getBlockState(p).is(Blocks.LADDER);}
        checks.add(new Check("U01",sewer,"Escalera y nodos recuperables"));
        boolean bio=l.bioFood()&&BioFoodService.present(level);
        checks.add(new Check("B01",bio,"Cubas industriales del comedor"));
        boolean farm=l.agriculture.enabled()&&sewer&&bio&&AgricultureService.present(level)&&AgricultureService.machineMarkers().stream().allMatch(m->marker(level,m));
        checks.add(new Check("U02",farm,"Agua, purificación, molino, laboratorio y cultivos"));
        var clinic=l.clinicStation();
        checks.add(new Check("C01",clinic!=null&&level.hasChunkAt(clinic)&&level.getBlockState(clinic).is(Blocks.SMITHING_TABLE)&&DistrictMap.walkable(level,DistrictMap.CLINIC_OPERATOR),"Estación de clínica y acceso"));
        boolean homes=true;for(int i=HousingService.FIRST;i<=8;i++)homes&=HousingService.ready(level,HousingService.unit(i));
        checks.add(new Check("H01",homes,"Cuatro unidades de jugadores físicamente listas"));
        String expansion=HousingExpansion.validateInfrastructure(level,false);
        checks.add(new Check("H02/H03",l.housingExpansion()&&expansion==null,expansion==null?"Doce unidades adicionales y cuatro residentes":"Infraestructura pendiente: "+expansion));
        checks.add(new Check("Inventario",l.inventoryLimited(),"Nueve espacios y mochila separada"));
        String organizationError=DistrictFactions.validateInfrastructure(level);
        checks.add(new Check("Organizaciones",factions&&organizationError==null,organizationError==null?"Militech, Chatarreros y Quimiobarones · estaciones verificadas":organizationError));
        String frontierError=DangerZones.validateInfrastructure(level,true);
        checks.add(new Check("S03/Q03",l.danger.installed()&&frontierError==null,frontierError==null?"Frontera T3, nodos, puestos y acceso profundo":frontierError));
        return List.copyOf(checks);
    }
    /** Console-only diagnostic of the closed, newly installed alpha; never exposes player data. */
    static int verifyClosed(CommandSourceStack source){
        var level=source.getLevel();var ledger=WorkshopLedger.get(level);var factions=DistrictFactions.State.get(level);
        if(source.getEntity()!=null||level!=source.getServer().overworld()||!ledger.alphaInstalled()||ledger.alphaOpened()||ledger.alphaProvisioning()||ledger.metroProvisioning()
            ||ledger.activeTicks()!=0||ledger.story.stage()!=DistrictStory.Stage.SURVEY||ledger.story.evidenceCount()!=0||!source.getServer().getPlayerList().getPlayers().isEmpty()){
            source.sendFailure(Component.literal("ND_CLOSED_ALPHA_FAIL: state installed="+ledger.alphaInstalled()+" opened="+ledger.alphaOpened()+" provisioning="+ledger.alphaProvisioning()+" ticks="+ledger.activeTicks()+" players="+source.getServer().getPlayerList().getPlayers().size()));return 0;
        }
        for(int x=0;x<128;x+=16)for(int z=32;z<128;z+=16)if(!level.hasChunkAt(new BlockPos(x,65,z))){
            source.sendFailure(Component.literal("ND_CLOSED_ALPHA_PENDING: installation chunks not loaded"));return 0;
        }
        var checks=inspect(level,ledger,factions.enabled);
        var pending=checks.stream().filter(c->!c.ready()).toList();
        if(!pending.isEmpty()){
            // Fully loaded blocks do not imply that asynchronous entity storage has finished loading.
            boolean onlyPopulation=pending.stream().allMatch(c->c.module().equals("Habitantes"));
            source.sendFailure(Component.literal((onlyPopulation?"ND_CLOSED_ALPHA_PENDING: ":"ND_CLOSED_ALPHA_FAIL: ")+pending.stream().map(c->c.module()+" ("+c.detail()+")").collect(java.util.stream.Collectors.joining("; "))));return 0;
        }
        if(!ledger.urbanEnabled()){source.sendFailure(Component.literal("ND_CLOSED_ALPHA_FAIL: urban module missing"));return 0;}
        for(int x=UrbanDistrict.MIN_X;x<=UrbanDistrict.MAX_X;x+=16)for(int z=UrbanDistrict.MIN_Z;z<=UrbanDistrict.MAX_Z;z+=16)if(!level.hasChunkAt(new BlockPos(x,65,z))){source.sendFailure(Component.literal("ND_CLOSED_ALPHA_PENDING: urban chunks not loaded"));return 0;}
        String urbanError=UrbanDistrict.validate(level,true,ledger.metroEnabled());if(urbanError!=null){source.sendFailure(Component.literal("ND_CLOSED_ALPHA_FAIL: urban "+urbanError));return 0;}
        if(ledger.metroEnabled()&&!MetroDistrict.completionMarker(level)){source.sendFailure(Component.literal("ND_CLOSED_ALPHA_FAIL: V7 completion marker missing"));return 0;}
        if(!AlphaWorldRules.configured(level,ledger)){
            source.sendFailure(Component.literal("ND_CLOSED_ALPHA_FAIL: inconsistent spawn or environmental rules"));return 0;
        }
        var workers=WorkerCycle.inhabitants(level,ledger);
        var members=level.getEntitiesOfClass(dev.cyberspace.game.StreetNpc.class,WorkerCycle.DISTRICT_AREA,n->DistrictFactions.Person.of(n.districtIdentity())!=null&&n.isAlive());
        if(workers.size()!=9||members.size()!=8||factions.identities.size()!=8
            ||members.stream().map(n->n.districtIdentity()).distinct().count()!=8
            ||members.stream().anyMatch(n->!n.getUUID().equals(factions.identities.get(DistrictFactions.Person.of(n.districtIdentity()))))){
            source.sendFailure(Component.literal("ND_CLOSED_ALPHA_PENDING: physical population workers="+workers.size()+" members="+members.size()+" saved="+factions.identities.size()));return 0;
        }
        var ids=new ArrayList<String>();
        for(var w:workers)ids.add(w.role().name()+":"+w.getUUID());
        for(var n:members)ids.add(n.districtIdentity()+":"+n.getUUID());
        java.util.Collections.sort(ids);
        String fingerprint=java.util.UUID.nameUUIDFromBytes(String.join("|",ids).getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
        int[] opening={ledger.rations(),ledger.protein(),ledger.ingredients(),ledger.foodBudget(),ledger.merchantBudget(),ledger.workshopFunds(),
            ledger.scrap(),ledger.electronics(),ledger.budget(),ledger.agriculture.drinkingStock(),ledger.sewerWaste(false),ledger.sewerWaste(true),
            ledger.danger.stock(DangerZones.Deposit.SCRAP),ledger.danger.stock(DangerZones.Deposit.COMPONENTS),ledger.danger.stock(DangerZones.Deposit.SUBSTRATE),
            ledger.tradeStock(WorkshopContent.SCRAP.get()),ledger.tradeStock(WorkshopContent.ELECTRONICS.get()),ledger.tradeStock(WorkshopContent.REPAIR_KIT.get()),
            ledger.salvageRaw(),ledger.salvageElectronics(),ledger.chemicalRaw(),ledger.chemicalStock(),ledger.housingFunds(),ledger.sewerEcology.organic()};
        String stocks=java.util.Arrays.stream(opening).mapToObj(Integer::toString).collect(java.util.stream.Collectors.joining(","));
        source.sendSuccess(()->Component.literal("ND_CLOSED_ALPHA_PASS modules=11 workers=9 factions=8 ticks=0 stocks="+stocks+" census="+fingerprint),false);
        return 1;
    }
    /** Authoritative nonlocalized console marker after installation-only force-load removal. */
    static int verifyTickets(CommandSourceStack source){
        var level=source.getLevel();var ledger=WorkshopLedger.get(level);
        if(source.getEntity()!=null||level!=source.getServer().overworld()||!ledger.alphaInstalled()||ledger.alphaOpened()
            ||!source.getServer().getPlayerList().getPlayers().isEmpty()){
            source.sendFailure(Component.literal("ND_ALPHA_TICKETS_FAIL: invalid closed world"));return 0;
        }
        int count=level.getForcedChunks().size();
        if(count!=0){source.sendFailure(Component.literal("ND_ALPHA_TICKETS_FAIL: forcedChunks="+count));return 0;}
        source.sendSuccess(()->Component.literal("ND_ALPHA_TICKETS_PASS forcedChunks=0"),false);return 1;
    }
    static int show(CommandSourceStack source){
        var level=source.getLevel();if(level!=source.getServer().overworld()){source.sendFailure(Component.literal("Consulta la instalación desde Overworld."));return 0;}
        var checks=inspect(level,WorkshopLedger.get(level),DistrictFactions.enabled(level));
        for(var c:checks)source.sendSuccess(()->Component.literal((c.ready()?"[OK] ":"[PENDIENTE] ")+c.module()+" · "+c.detail()),false);
        long ok=checks.stream().filter(Check::ready).count();
        if(WorkshopLedger.get(level).urbanEnabled())source.sendSuccess(()->Component.literal(WorkshopLedger.get(level).metroEnabled()?"Extensión V7 activa · 1024×768 · geometría distante requiere auditoría por sector.":"Extensión urbana instalada · 256×224 · controles físicos. Los sectores descargados no pueden auditarse sin cargar."),false);
        source.sendSuccess(()->Component.literal("Instalación "+ok+"/"+checks.size()+" · Los chunks no cargados cuentan como pendientes. No certifica multijugador ni balance."),false);
        var ledger=WorkshopLedger.get(level);
        if(ledger.metroProvisioning())source.sendSuccess(()->Component.literal("V7 · instalación incompleta; supervivencia bloqueada."),false);
        if(ledger.alphaProvisioning())source.sendSuccess(()->Component.literal("ALFA · instalación incompleta, economía detenida. No admitas jugadores."),false);
        if(ledger.alphaInstalled())source.sendSuccess(()->Component.literal(ledger.alphaOpened()?"ALFA · economía iniciada":"ALFA · reservas iniciales protegidas hasta el primer ingreso en supervivencia"),false);
        return ok==checks.size()?1:0;
    }
}
