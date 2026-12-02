package dev.cyberspace.workshop;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Production only when an opt-in workshop exists and someone is in the loaded district. */
public final class WorkshopClock {
    private WorkshopClock(){}
    private static final BlockPos TERMINAL=new BlockPos(52,101,5);
    private static final AABB ACTIVE=new AABB(39,96,-1,57,110,13);
    public static void tick(ServerTickEvent.Post event){
        ServerLevel level=event.getServer().overworld();
        // No chunk loading or simulation for a world without an activated terminal.
        boolean mapped=level.hasChunkAt(DistrictMap.TERMINAL)&&level.getBlockState(DistrictMap.TERMINAL).is(WorkshopContent.TERMINAL.get());
        boolean legacy=level.hasChunkAt(TERMINAL)&&level.getBlockState(TERMINAL).is(WorkshopContent.TERMINAL.get());
        if(!mapped&&!legacy)return;
        WorkshopLedger ledger=WorkshopLedger.get(level);
        if(ledger.mapBound()&&!mapped||!ledger.mapBound()&&!legacy)return;
        AABB area=ledger.mapBound()?WorkerCycle.DISTRICT_AREA:ACTIVE;
        boolean active=level.players().stream().anyMatch(p->p.isAlive()&&!p.isSpectator()&&!p.isCreative()&&(ledger.mapBound()?SewerZone.playerArea(ledger,p.position()):area.contains(p.position())));
        // An installed U02 district can keep working when its actual worker chunks are loaded.
        // Never force-load chunks or invent offline delivery: unloaded/paused worlds do not progress.
        if(!active&&ledger.mapBound()&&ledger.agriculture.enabled()){
            var workers=WorkerCycle.inhabitants(level,ledger);
            var roles=workers.stream().map(WorkerNpc::role).distinct().count();
            active=roles==WorkerNpc.Role.values().length&&workers.size()==roles&&workers.stream().allMatch(w->level.isPositionEntityTicking(w.blockPosition()));
        }
        if(!active){
            MechanicService.pause(level);EquipmentCommission.pause(level);KitchenService.pause(level);ChemicalService.pause(level);ClinicService.pause(level);
            for(WorkerNpc w:WorkerCycle.inhabitants(level))w.getNavigation().stop();
            if(ledger.mapBound()){DistrictFactions.pause(level);ledger.security.pause(level);}
            return;
        }
        var owner=ledger.owner();
        var holder=owner==null?null:event.getServer().getPlayerList().getPlayer(owner);
        boolean online=holder!=null&&holder.serverLevel()==level&&holder.isAlive()&&!holder.isCreative()&&!holder.isSpectator()&&(ledger.mapBound()?SewerZone.playerArea(ledger,holder.position()):area.contains(holder.position()));
        ledger.advance(true,online);HousingService.tick(level,ledger);if(ledger.inventoryLimited())for(var p:level.players())DistrictInventory.reconcile(p);SewerZone.step(level,ledger);ledger.danger.step(level,ledger);if(ledger.mapBound())ledger.security.step(level,ledger);
        if(ledger.mapBound()){DistrictFactions.tick(level,ledger.activeTicks(),WorkerCycle.inhabitants(level,ledger));SalvageService.tick(level,ledger);ChemicalService.tick(level,ledger); }
        if(ledger.mapBound()){CleanupService.tick(level,ledger);MechanicService.tick(level,ledger);EquipmentCommission.tick(level,ledger);KitchenService.tick(level,ledger);ClinicService.tick(level,ledger);}
        if(ledger.activeTicks()%20==0)WorkerCycle.step(level,ledger,WorkerCycle.layout(ledger),WorkerCycle.inhabitants(level,ledger),true);
    }
}
