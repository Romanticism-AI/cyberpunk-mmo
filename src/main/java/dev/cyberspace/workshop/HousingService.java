package dev.cyberspace.workshop;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Experimental prepaid housing allocation; no expiry/eviction until safe storage reconciliation exists. */
public final class HousingService {
    private HousingService(){}
    record Unit(int id,BlockPos bed,BlockPos storage,BlockPos entrance){}
    static Unit unit(int id){
        if(id<5||id>8)return null;
        int y=id<=6?75:80,x=id%2==1?7:19;
        return new Unit(id,new BlockPos(x,y,69),new BlockPos(x+2,y,68),new BlockPos(x==7?10:20,y,77));
    }
    static boolean ready(ServerLevel l,Unit u){
        return u!=null&&l.hasChunkAt(u.bed())&&l.hasChunkAt(u.storage())&&l.hasChunkAt(u.entrance())
            &&l.getBlockState(u.bed()).is(Blocks.CYAN_BED)&&l.getBlockState(u.bed().north()).is(Blocks.CYAN_BED)
            &&l.getBlockEntity(u.storage()) instanceof BarrelBlockEntity&&l.getBlockState(u.entrance()).isAir()&&l.getBlockState(u.entrance().above()).isAir();
    }
    static int status(ServerPlayer p){
        var ledger=WorkshopLedger.get(p.serverLevel());
        if(!ledger.mapBound()){p.sendSystemMessage(Component.literal("Viviendas solo en Distrito 01."));return 0;}
        p.sendSystemMessage(Component.literal("Vera · H01-05 a H01-08 · asignación piloto "+WorkshopLedger.RENT+" créditos, sin renovación automática."));
        int home=ledger.home(p.getUUID());
        if(home!=0)p.sendSystemMessage(Component.literal("Tu unidad: H01-0"+home+" · "+unit(home).entrance().toShortString()));
        for(int i=5;i<=8;i++){
            Unit u=unit(i);String state=ledger.occupant(i)!=null?"ocupada":ready(p.serverLevel(),u)?"libre":"no habilitada";
            p.sendSystemMessage(Component.literal("H01-0"+i+" · "+state));
        }
        return 1;
    }
    static int rent(ServerPlayer p,int id){
        var l=p.serverLevel();var ledger=WorkshopLedger.get(l);var u=unit(id);
        if(p.isCreative()||p.isSpectator()||!ledger.mapBound()||!ready(l,u)||!WorkerCycle.serviceOpen(l,ledger,WorkerNpc.Role.VERA)
                ||p.position().distanceToSqr(Vec3.atBottomCenterOf(WorkerCycle.Layout.district().reception()))>16){
            p.sendSystemMessage(Component.literal("Acércate a Vera durante su horario; unidad construida requerida."));return 0;
        }
        var result=ledger.rent(p.getUUID(),id);
        p.sendSystemMessage(Component.literal("Vivienda · "+result+(result==WorkshopLedger.Housing.RENTED?" · entrada "+u.entrance().toShortString():"")));
        return result==WorkshopLedger.Housing.RENTED?1:0;
    }
    static int protectedUnit(BlockPos pos){
        for(int id=5;id<=8;id++){var u=unit(id);if(pos.equals(u.storage())||pos.equals(u.bed())||pos.equals(u.bed().north()))return id;}
        return 0;
    }
    static boolean canUse(WorkshopLedger l,java.util.UUID player,BlockPos pos,boolean admin){
        int unit=protectedUnit(pos);return admin||!l.mapBound()||unit==0||player.equals(l.occupant(unit));
    }
    private static boolean admin(ServerPlayer p){return p.isCreative()&&p.hasPermissions(2);}
    public static void interact(PlayerInteractEvent.RightClickBlock e){
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        var l=WorkshopLedger.get(p.serverLevel());
        if(!canUse(l,p.getUUID(),e.getPos(),admin(p))){e.setCanceled(true);p.displayClientMessage(Component.literal("Unidad privada o aún sin asignar."),true);}
    }
    public static void breaking(BlockEvent.BreakEvent e){
        if(e.getLevel() instanceof ServerLevel l&&e.getPlayer() instanceof ServerPlayer p&&WorkshopLedger.get(l).mapBound()&&protectedUnit(e.getPos())!=0&&!admin(p))e.setCanceled(true);
    }
    public static void placing(BlockEvent.EntityPlaceEvent e){
        if(e.getLevel() instanceof ServerLevel l&&e.getEntity() instanceof ServerPlayer p&&WorkshopLedger.get(l).mapBound()&&!admin(p))
            for(int id=5;id<=8;id++)if(e.getPos().distManhattan(unit(id).storage())<=1){e.setCanceled(true);break;}
    }
}
