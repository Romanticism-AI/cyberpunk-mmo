package dev.cyberspace.workshop;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

/** Fresh alpha activation. Validate all authored modules before creating any inhabitants. */
final class AlphaInstall {
    private AlphaInstall(){}
    static String preflight(CommandSourceStack source,WorkshopLedger ledger,DistrictFactions.State factions){
        ServerLevel l=source.getLevel();
        if(l!=source.getServer().overworld()||!DistrictFactions.inside(source.getPosition()))return "Ejecuta desde el Distrito 01 en Overworld.";
        if(ledger.mapBound()||ledger.activeTicks()!=0||factions.enabled)return "La instalación de alfa exige un mundo nuevo sin vincular.";
        if(!WorkerCycle.inhabitants(l,ledger).isEmpty()||!l.getEntitiesOfClass(WorkerNpc.class,WorkerCycle.DISTRICT_AREA).isEmpty())return "Ya existen habitantes.";
        String error=DistrictMap.validate(l);if(error!=null)return error;
        error=DistrictMap.validateModules(l);if(error!=null)return error;
        if(!SewerZone.present(l)||!BioFoodService.present(l)||!AgricultureService.present(l)||!AgricultureService.machineMarkersPresent(l)||!AgricultureService.civicPresent(l))return "La alfa requiere U01, U02, B01 y el huerto cívico completos.";
        if(!l.getBlockState(DistrictMap.CLINIC).is(Blocks.SMITHING_TABLE)||!DistrictMap.walkable(l,DistrictMap.CLINIC_OPERATOR))return "Falta la clínica C01.";
        for(int i=HousingService.FIRST;i<=8;i++)if(!HousingService.allocatable(l,HousingService.unit(i)))return "Unidad inicial no disponible: "+HousingService.label(i);
        error=HousingExpansion.validateInfrastructure(l,true);if(error!=null)return error;
        error=DistrictFactions.validateUnbound(l,factions);if(error!=null)return error;
        error=DangerZones.validateInfrastructure(l,false);if(error!=null)return error;
        return null;
    }
    static int bind(CommandSourceStack source){
        var level=source.getLevel();
        if(source.getServer().getPlayerList().getPlayers().stream().anyMatch(p->!AlphaAdmission.maintenanceOperator(p)))
            return fail(source,"Instala la alfa sin jugadores conectados, salvo operadores en creativo o espectador.");
        var ledger=WorkshopLedger.get(level);var factions=DistrictFactions.State.get(level);
        String baseError=preflight(source,ledger,factions);if(baseError!=null)return fail(source,baseError);
        String urbanError=UrbanDistrict.validate(level,false);if(urbanError!=null)return fail(source,"Distrito urbano: "+urbanError);
        int result=bind(source,ledger,factions);
        if(result==1){UrbanDistrict.bind(level);ledger.enableUrban();AlphaWorldRules.configure(level);}
        return result;
    }
    static int bind(CommandSourceStack source,WorkshopLedger ledger,DistrictFactions.State factions){
        String error=preflight(source,ledger,factions);
        if(error!=null)return fail(source,error);
        // All validation happens before the first mutation. Runtime spawn failure stops the sequence.
        ledger.beginAlphaProvisioning();
        if(DistrictMap.bind(source,ledger)!=1)return 0;
        if(HousingExpansion.bind(source,ledger)!=1)return 0;
        if(DistrictFactions.enable(source,ledger,factions)!=1)return 0;
        if(DangerZones.bind(source,ledger,factions.enabled)!=1)return 0;
        ledger.enableInventory();
        var checks=AlphaReadiness.inspect(source.getLevel(),ledger,factions.enabled);
        if(checks.stream().anyMatch(c->!c.ready()))return fail(source,"Vinculación parcial: revisa /district alpha_status. No admitas jugadores.");
        if(!ledger.activateAlpha())return fail(source,"No se pudo activar el inicio de la alfa.");
        source.sendSuccess(()->Component.literal("ALFA · 11/11 módulos vinculados. Inventario limitado activo. La economía espera al primer jugador en supervivencia."),true);
        return 1;
    }
    private static int fail(CommandSourceStack source,String message){source.sendFailure(Component.literal(message));return 0;}
}
