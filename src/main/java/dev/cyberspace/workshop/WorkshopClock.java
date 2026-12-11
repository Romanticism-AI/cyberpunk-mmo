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
        boolean legacy=level.hasChunkAt(TERMINAL)&&level.getBlockState(TERMINAL).is(WorkshopContent.TERMINAL.get());
        WorkshopLedger ledger=WorkshopLedger.get(level);
        if(ledger.mapBound()&&!UrbanDistrict.signal(level,ledger)||!ledger.mapBound()&&!legacy)return;
        if(ledger.alphaProvisioning()||ledger.metroProvisioning())return;
        if(ledger.alphaInstalled()){
            for(var p:level.players()){
                if(!p.isAlive()||p.isCreative()||p.isSpectator()||!SewerZone.playerArea(ledger,p.position()))continue;
                if(ledger.alphaArrival(p.getUUID())){
                    p.sendSystemMessage(net.minecraft.network.chat.Component.literal("NEON DISTRICT // Bienvenido al Distrito 01. Pulsa J para abrir District Link y P para consultar atributos y talentos."));
                    p.sendSystemMessage(net.minecraft.network.chat.Component.literal(ledger.metroEnabled()?"Los Bloques · recepción, vivienda y comedor en el atrio. Solicita asistencia con /district metro aid. District Link te indica los puestos de Mara y el resto del distrito.":"Visita a Mara, Nela o Ivo para comenzar. Los encargos son voluntarios; no recibes créditos gratuitos. Vera gestiona tu vivienda inicial y el almacén privado."));
                    p.sendSystemMessage(net.minecraft.network.chat.Component.literal("Inventario: nueve espacios. Agua y comida tienen existencias reales; consulta el comedor. La frontera requiere reputación o progreso."));
                }
            }
            // Keep the initial finite stocks intact before the very first genuine arrival.
            if(!ledger.alphaOpened()){AlphaWorldRules.sync(level,ledger);return;}
        }
        HousingService.tick(level,ledger);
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
            MetroLife.pause(level,ledger);MetroSocialService.pause(level,ledger);MetroPulseService.pause(level,ledger);MechanicService.pause(level);MetroFoundryService.pause(level);MetroSortingService.pause(level);MetroSubstationService.pause(level);MetroTriageService.pause(level);MetroTraumaService.pause(level);MetroCustomsService.pause(level);MetroWalkwayService.pause(level);EquipmentCommission.pause(level);KitchenService.pause(level);ChemicalService.pause(level);ClinicService.pause(level);
            for(WorkerNpc w:WorkerCycle.inhabitants(level))w.getNavigation().stop();
            if(ledger.mapBound()){DistrictFactions.pause(level);ledger.security.pause(level);}
            return;
        }
        var owner=ledger.owner();
        var holder=owner==null?null:event.getServer().getPlayerList().getPlayer(owner);
        boolean online=holder!=null&&holder.serverLevel()==level&&holder.isAlive()&&!holder.isCreative()&&!holder.isSpectator()&&(ledger.mapBound()?SewerZone.playerArea(ledger,holder.position()):area.contains(holder.position()));
        ledger.advance(true,online);MetroSocialService.tick(level,ledger);MetroPulseService.tick(level,ledger);AlphaWorldRules.sync(level,ledger);SewerZone.step(level,ledger);ledger.danger.step(level,ledger);if(ledger.mapBound())ledger.security.step(level,ledger);MetroLife.step(level,ledger);MetroPassage.step(level,ledger);MetroWorksService.tick(level,ledger);MetroSalvageWork.tick(level,ledger);if(ledger.metroEnabled()&&ledger.activeTicks()%20==0){MetroCapital.reconcile(level,ledger.metroCollective);ledger.metroRecovery.step(level,ledger.activeTicks());ledger.metroResidues.step(level,ledger.activeTicks());MetroMicrozones.reconcile(level,ledger.metroMicrozones.open());MetroSorting.reconcile(level,ledger.metroSorting.open());MetroSubstation.reconcile(level,ledger.metroSubstation.open(),ledger.metroSubstation.operational());MetroTriage.reconcile(level,ledger.metroTriage.open());MetroCustoms.reconcile(level,ledger.metroCustoms.open());MetroWalkway.reconcile(level,ledger.metroWalkway.completed());MetroWayfinding.update(level,ledger);}
        if(ledger.mapBound()){DistrictFactions.tick(level,ledger.activeTicks(),WorkerCycle.inhabitants(level,ledger));SalvageService.tick(level,ledger);ChemicalService.tick(level,ledger); }
        if(ledger.mapBound()){CleanupService.tick(level,ledger);MechanicService.tick(level,ledger);MetroFoundryService.tick(level,ledger);MetroSortingService.tick(level,ledger);MetroSubstationService.tick(level,ledger);MetroTriageService.tick(level,ledger);MetroTraumaService.tick(level,ledger);MetroCustomsService.tick(level,ledger);MetroWalkwayService.tick(level,ledger);EquipmentCommission.tick(level,ledger);KitchenService.tick(level,ledger);ClinicService.tick(level,ledger);}
        if(ledger.activeTicks()%20==0)WorkerCycle.step(level,ledger,WorkerCycle.layout(ledger),WorkerCycle.inhabitants(level,ledger),true);
    }
}
