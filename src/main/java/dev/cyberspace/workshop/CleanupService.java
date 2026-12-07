package dev.cyberspace.workshop;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Physical collection sites and NPC-issued jobs. Only the server selects the waste/loot. */
public final class CleanupService {
    private CleanupService(){}
    static final BlockPos MARKET_BIN=new BlockPos(36,65,80),INCIDENT_BIN=new BlockPos(33,65,102);
    static BlockPos bin(CleanupJob.Kind kind){return kind==CleanupJob.Kind.MARKET?MARKET_BIN:INCIDENT_BIN;}
    static WorkerNpc.Role issuer(CleanupJob.Kind kind){return kind==CleanupJob.Kind.MARKET?WorkerNpc.Role.NELA:WorkerNpc.Role.MARA;}
    static boolean physical(ServerLevel level,CleanupJob.Kind kind){return level.hasChunkAt(bin(kind))&&level.getBlockState(bin(kind)).is(Blocks.COMPOSTER);}
    static void tick(ServerLevel level,WorkshopLedger l){
        if(!l.mapBound()||l.activeTicks()%20!=0)return;
        if(physical(level,CleanupJob.Kind.MARKET)&&WorkerCycle.serviceOpen(level,l,WorkerNpc.Role.NELA))l.publishCleanup(CleanupJob.Kind.MARKET,l.activeTicks()/WorkshopLedger.DAY);
        if(physical(level,CleanupJob.Kind.INCIDENT)){
            var state=DistrictFactions.State.get(level);
            for(var report:state.history)if(report.shots()>0&&!report.result().startsWith("reinicio"))
                l.publishCleanup(CleanupJob.Kind.INCIDENT,report.id());
        }
        for(var kind:CleanupJob.Kind.values())if(physical(level,kind)){
            var job=l.cleanup(kind);var pos=bin(kind);var state=level.getBlockState(pos);
            int fill=job==null?0:job.remaining();
            if(state.getValue(ComposterBlock.LEVEL)!=fill)level.setBlockAndUpdate(pos,state.setValue(ComposterBlock.LEVEL,fill));
        }
    }
    static int status(ServerPlayer p){
        var l=WorkshopLedger.get(p.serverLevel());
        if(!l.mapBound())return msg(p,"Encargos profesionales: solo en el distrito.",false);
        for(var kind:CleanupJob.Kind.values()){
            var job=l.cleanup(kind);if(job==null)continue;
            String state=job.owner()==null?"Disponible":p.getUUID().equals(job.owner())?"Asignado a ti":"Ocupado";
            msg(p,kind.name()+" · "+kind.label+" · "+issuer(kind)+" · Recolector "+ProfessionCatalog.rank(kind.rank)+" · "+state+" · residuos "+job.remaining()+" · "+bin(kind).toShortString()+" · "+(job.owner()==null?job.remaining()*kind.price:job.escrow())+" cr",true);
        }
        return msg(p,"/district missions accept|finish|cancel market|incident. Recoge residuos con mano vacía en el contenedor indicado.",true);
    }
    static int execute(ServerPlayer p,String action,String name){
        var level=p.serverLevel();if(level!=level.getServer().overworld()||!p.isAlive()||p.isCreative()||p.isSpectator())return 0;
        CleanupJob.Kind kind;try{kind=CleanupJob.Kind.valueOf(name.toUpperCase(java.util.Locale.ROOT));}catch(IllegalArgumentException e){return msg(p,"Encargo desconocido",false);}
        var l=WorkshopLedger.get(level);var role=issuer(kind);var npc=WorkerCycle.unique(WorkerCycle.inhabitants(level,l)).get(role);
        if(!physical(level,kind)||!WorkerCycle.serviceOpen(level,l,role)||npc==null||p.distanceToSqr(npc)>16||!p.hasLineOfSight(npc))return msg(p,"Visita a "+role+" durante atención.",false);
        var result=switch(action){case "accept"->l.acceptCleanup(kind,p.getUUID());case "finish"->l.settleCleanup(kind,p.getUUID(),false);case "cancel"->l.settleCleanup(kind,p.getUUID(),true);default->WorkshopLedger.CleanupResult.NO_JOB;};
        return msg(p,"Encargo: "+result,result==WorkshopLedger.CleanupResult.OK);
    }
    public static void interact(PlayerInteractEvent.RightClickBlock e){
        if(!(e.getEntity() instanceof ServerPlayer p)||e.getHand()!=InteractionHand.MAIN_HAND||p.serverLevel()!=p.serverLevel().getServer().overworld())return;
        var l=WorkshopLedger.get(p.serverLevel());if(!l.mapBound())return;
        for(var kind:CleanupJob.Kind.values())if(e.getPos().equals(bin(kind))&&physical(p.serverLevel(),kind)){
            if(p.isCreative()&&p.hasPermissions(2))return;
            e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
            if(!p.isAlive()||p.isCreative()||p.isSpectator()||!p.getMainHandItem().isEmpty()||p.position().distanceToSqr(Vec3.atCenterOf(bin(kind)))>16||!RecoveryWork.visible(p,bin(kind),4.5))return;
            var result=l.collectWaste(kind,p.getUUID(),p.getInventory(),36);
            msg(p,"Recogida de residuos: "+result,result==WorkshopLedger.CleanupResult.OK);return;
        }
    }
    private static int msg(ServerPlayer p,String message,boolean ok){p.sendSystemMessage(Component.literal(message));return ok?1:0;}
}
