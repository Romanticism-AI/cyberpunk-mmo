package dev.cyberspace.workshop;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** B01 closed cultures. Feed uses paid substrate; growth uses the active district clock. */
public final class BioFoodService {
    private static final BlockPos[] TANKS={new BlockPos(55,65,75),new BlockPos(58,65,75)};
    static final BlockPos APPROACH=new BlockPos(58,65,76);
    private BioFoodService(){}
    static boolean tank(ServerLevel l,int n){
        var p=TANKS[n];return l.hasChunkAt(p)&&l.getBlockState(p).is(Blocks.SLIME_BLOCK)&&l.getBlockState(p.above()).is(Blocks.LIME_STAINED_GLASS);
    }
    static boolean evidence(ServerLevel l){return java.util.Arrays.stream(TANKS).anyMatch(p->l.getBlockState(p).is(Blocks.SLIME_BLOCK)||l.getBlockState(p.above()).is(Blocks.LIME_STAINED_GLASS));}
    static boolean present(ServerLevel l){return tank(l,0)&&tank(l,1);}
    static void npcStep(ServerLevel level,WorkshopLedger l,WorkerNpc ivo){
        if(!l.bioFood()||!tank(level,0)||!WorkerCycle.at(ivo,WorkerCycle.Layout.district().food())||ivo.panicked(l.activeTicks()))return;
        if(l.activeTicks()%100!=0)return;
        if(l.cultureRemaining(0)==0&&l.protein()<=WorkshopLedger.PROTEIN_CAP-WorkshopLedger.CULTURE_YIELD)l.harvestCulture(0,null,null,0);
        if(l.canStartIndustrialCulture())l.feedCulture(0,null);
    }
    public static void interact(PlayerInteractEvent.RightClickBlock event){
        if(!(event.getLevel() instanceof ServerLevel level)||!(event.getEntity() instanceof ServerPlayer p)||event.getHand()!=InteractionHand.MAIN_HAND)return;
        int n=-1;for(int i=0;i<2;i++)if(TANKS[i].equals(event.getPos()))n=i;
        if(n<0||!DistrictTalentRuntime.eligible(p)||!tank(level,n)||!RecoveryWork.visible(p,event.getPos(),4.5))return;
        var l=WorkshopLedger.get(level);if(!l.bioFood())return;
        event.setCanceled(true);event.setCancellationResult(InteractionResult.CONSUME);
        if(n==0){p.sendSystemMessage(Component.literal("Reserva industrial de Ivo: solo opera si escasea carne y raciones. No es un recurso extraíble por jugadores."));return;}
        long left=l.cultureRemaining(n);String msg;
        var owner=p.getUUID();
        if(left<0)msg="Cuba de reserva. No inicia lotes públicos; entrega carne a Ivo o cultiva alimentos en U02.";
        else if(left>0)msg="Cultivo en crecimiento · "+((left+19)/20)+" s activos."+(l.cultureReservedFor(owner)?" · Tu reserva.":"");
        else if(l.cultureReservedForOther(owner))msg="Cosecha reservada temporalmente al cultivador. Volverá a ser pública si no la recoge.";
        else msg=l.harvestCulture(n,owner,p.getInventory(),36)?"Cosecha: 4 bioproteínas. Entrégalas a Ivo.":"Sin espacio o fuera de horario.";
        p.sendSystemMessage(Component.literal(msg));
    }
}
