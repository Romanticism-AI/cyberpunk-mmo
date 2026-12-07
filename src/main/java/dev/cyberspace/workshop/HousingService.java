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

/** Finite apartments, subsidy through level five, and owner-bound storage. */
public final class HousingService {
    private HousingService(){}
    static final int FIRST=5,LAST=20,MAX=52;
    static String label(int id){if(id>LAST)return MetroLife.label(id);if(id<=8)return String.format(java.util.Locale.ROOT,"H01-%02d",id);return String.format(java.util.Locale.ROOT,"H%02d-%02d",id<=14?2:3,(id-9)%6+1);}
    static boolean available(WorkshopLedger l,int id){return id>=FIRST&&id<=MAX&&(id>LAST?l.metroEnabled():id<=8||l.housingExpansion());}
    record Unit(int id,BlockPos bed,BlockPos storage,BlockPos entrance){}
    static Unit unit(int id){
        if(id>LAST)return MetroLife.unit(id);
        if(id<FIRST)return null;
        if(id>8){int index=id-9,x=index<6?4:34,local=index%6,y=75+5*(local/2);boolean west=local%2==0;return new Unit(id,new BlockPos(x+(west?4:19),y,49),new BlockPos(x+(west?6:17),y,48),new BlockPos(x+(west?10:13),y,56));}
        int y=id<=6?75:80,x=id%2==1?7:19;
        return new Unit(id,new BlockPos(x,y,69),new BlockPos(x+2,y,68),new BlockPos(x==7?10:20,y,77));
    }
    static boolean ready(ServerLevel l,Unit u){
        return u!=null&&l.hasChunkAt(u.bed())&&l.hasChunkAt(u.storage())&&l.hasChunkAt(u.entrance())
            &&l.getBlockState(u.bed()).is(Blocks.CYAN_BED)&&l.getBlockState(u.bed().north()).is(Blocks.CYAN_BED)
            &&l.getBlockEntity(u.storage()) instanceof BarrelBlockEntity&&l.getBlockState(u.entrance()).isAir()&&l.getBlockState(u.entrance().above()).isAir();
    }
    /** Existing tenant custody does not depend on an intact bed or entrance. */
    static boolean storageReady(ServerLevel level,Unit unit){
        return unit!=null&&level.hasChunkAt(unit.storage())&&level.getBlockEntity(unit.storage()) instanceof BarrelBlockEntity;
    }
    /** Empty legacy barrel is required before allocating a new owner. */
    static boolean allocatable(ServerLevel level,Unit unit){
        return ready(level,unit)&&level.getBlockEntity(unit.storage()) instanceof BarrelBlockEntity barrel&&barrel.isEmpty();
    }
    static int status(ServerPlayer p){
        var ledger=WorkshopLedger.get(p.serverLevel());
        if(!ledger.mapBound()){p.sendSystemMessage(Component.literal("Viviendas solo en Distrito 01."));return 0;}
        p.sendSystemMessage(Component.literal("Vera · H01/H02/H03 · entrada "+ledger.entryPrice(p.getUUID())+" cr (incluye deuda, si existe); renta "+WorkshopLedger.RENEWAL+" cr cada 15 días reales; subsidio hasta N5."));
        int home=ledger.home(p.getUUID());
        if(home!=0)p.sendSystemMessage(Component.literal("Tu unidad: "+label(home)+" · "+unit(home).entrance().toShortString()+" · "+leaseText(ledger,p.getUUID())));else p.sendSystemMessage(Component.literal("Sin vivienda · stash anterior sellado hasta nueva asignación."));
        for(int i=FIRST;i<=MAX;i++){
            if(!available(ledger,i))continue;Unit u=unit(i);String state=ledger.occupant(i)!=null?"ocupada":allocatable(p.serverLevel(),u)?"libre":"no habilitada o pendiente de reconciliación";
            p.sendSystemMessage(Component.literal(label(i)+" · "+state));
        }
        return 1;
    }
    private static boolean atReception(ServerPlayer p,WorkshopLedger ledger){
        var level=p.serverLevel();
        if(level!=level.getServer().overworld()||!p.isAlive()||p.isCreative()||p.isSpectator()||!ledger.mapBound()
            ||!WorkerCycle.serviceOpen(level,ledger,WorkerNpc.Role.VERA))return false;
        var worker=WorkerCycle.unique(WorkerCycle.inhabitants(level,ledger)).get(WorkerNpc.Role.VERA);
        return worker!=null&&p.distanceToSqr(worker)<=16&&p.hasLineOfSight(worker)
            &&p.position().distanceToSqr(Vec3.atBottomCenterOf(WorkerCycle.Layout.district().reception()))<=16;
    }
    static int rent(ServerPlayer p,int id){
        var l=p.serverLevel();var ledger=WorkshopLedger.get(l);var u=unit(id);
        if(!(id>LAST?MetroLife.atHousing(p,id):atReception(p,ledger))||!available(ledger,id)||!ready(l,u)){
            p.sendSystemMessage(Component.literal(id>LAST?"Acércate a la administración del edificio durante su horario.":"Acércate a Vera durante su horario; unidad construida requerida."));return 0;
        }
        if(!allocatable(l,u)){p.sendSystemMessage(Component.literal("Unidad pendiente de reconciliación de almacenamiento."));return 0;}
        if(ledger.starterHome(p.getUUID(),id)){p.sendSystemMessage(Component.literal("Vivienda inicial gratuita · "+label(id)));return 1;}
        var result=ledger.rent(p.getUUID(),id);
        p.sendSystemMessage(Component.literal("Vivienda · "+result+(result==WorkshopLedger.Housing.RENTED?" · entrada "+u.entrance().toShortString():"")));
        return result==WorkshopLedger.Housing.RENTED?1:0;
    }
    static String leaseText(WorkshopLedger l,java.util.UUID id){
        long due=l.rentDue(id),now=System.currentTimeMillis();
        if(due==0)return "Subsidio hasta N5";
        if(l.overdue(id,now))return "Desalojo pendiente";
        long remaining=(due>now?due:due+WorkshopLedger.GRACE)-now;
        return "Renta "+WorkshopLedger.RENEWAL+" cr · "+(due>now?"vence en ":"en mora; desalojo en ")+Math.max(1,(remaining+WorkshopLedger.REAL_DAY-1)/WorkshopLedger.REAL_DAY)+" días reales";
    }
    static int renew(ServerPlayer p){
        var l=p.serverLevel();var w=WorkshopLedger.get(l);
        if(!(w.home(p.getUUID())>LAST?MetroLife.atHousing(p,w.home(p.getUUID())):atReception(p,w)))return 0;
        w.updateLease(p.getUUID());boolean ok=w.renew(p.getUUID());p.sendSystemMessage(Component.literal(ok?"Renta renovada por 15 días reales":"Renta no disponible o saldo insuficiente"));return ok?1:0;
    }
    static void tick(ServerLevel l,WorkshopLedger w){
        if(!w.mapBound()||l.getServer().getTickCount()%20!=0)return;
        HousingExpansion.step(l,w);
        for(int i=FIRST;i<=MAX;i++){
            if(!available(w,i))continue;var id=w.occupant(i);if(id==null)continue;
            w.updateLease(id);
            if(!w.overdue(id))continue;
            var u=unit(i);if(!storageReady(l,u)||!(l.getBlockEntity(u.storage()) instanceof BarrelBlockEntity b))continue;
            var p=l.getServer().getPlayerList().getPlayer(id);
            if(p!=null)p.closeContainer();
            if(!w.stash(id).migrate(b))continue; // never transfer another tenant's contents
            if(w.evict(id,i)&&p!=null){
                p.sendSystemMessage(Component.literal("Vera · Renta vencida. Has perdido "+label(i)+". Tu stash queda sellado."));
                if(p.serverLevel()==l&&p.position().distanceToSqr(Vec3.atBottomCenterOf(u.bed()))<64){var exit=i>LAST?MetroLife.reception(i).west():new BlockPos(48,65,96);p.teleportTo(exit.getX()+.5,65,exit.getZ()+.5);}
            }
        }
        for(var p:l.players())if(p.isAlive()&&!p.isCreative()&&!p.isSpectator()&&(WorkerCycle.DISTRICT_AREA.contains(p.position())||HousingExpansion.contains(w,p.position())||w.metroEnabled()&&MetroLife.nearResidence(p.position()))&&w.starterEligible(p.getUUID())){
            for(int i=FIRST;i<=MAX;i++){var u=unit(i);if((i>LAST?MetroLife.nearUnit(p.position(),i):!MetroLife.nearResidence(p.position()))&&available(w,i)&&w.occupant(i)==null&&allocatable(l,u)&&w.starterHome(p.getUUID(),i)){
                p.sendSystemMessage(Component.literal("Vera · Te asignamos "+label(i)+" gratis hasta N5. Stash privado en "+u.storage().toShortString()));break;
            }}
        }
    }
    static int protectedUnit(BlockPos pos){
        for(int id=FIRST;id<=MAX;id++){var u=unit(id);if(pos.equals(u.storage())||pos.equals(u.bed())||pos.equals(u.bed().north()))return id;}
        return 0;
    }
    static boolean canUse(WorkshopLedger l,java.util.UUID player,BlockPos pos,boolean admin){
        if(l.housingExpansion()&&HousingExpansion.residentFixture(pos)&&!admin)return false;
        int unit=protectedUnit(pos);return admin||!l.mapBound()||unit==0||!available(l,unit)||player.equals(l.occupant(unit))&&!l.overdue(player);
    }
    private static boolean admin(ServerPlayer p){return p.isCreative()&&p.hasPermissions(2);}
    public static void interact(PlayerInteractEvent.RightClickBlock e){
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        var l=WorkshopLedger.get(p.serverLevel());
        if(!canUse(l,p.getUUID(),e.getPos(),admin(p))){e.setCanceled(true);p.displayClientMessage(Component.literal("Unidad privada o aún sin asignar."),true);return;}
        int id=protectedUnit(e.getPos());if(id!=0&&available(l,id)&&!admin(p)&&l.mapBound()&&e.getPos().equals(unit(id).storage())){
            e.setCanceled(true);if(e.getHand()!=net.minecraft.world.InteractionHand.MAIN_HAND||l.overdue(p.getUUID())||!p.isAlive()||p.isSpectator()||p.isCreative()||p.distanceToSqr(Vec3.atCenterOf(e.getPos()))>64)return;
            if(!storageReady(p.serverLevel(),unit(id)))return;
            var stash=l.stash(p.getUUID());if(!(p.serverLevel().getBlockEntity(e.getPos()) instanceof BarrelBlockEntity b)||!stash.migrate(b))return;
            p.openMenu(new net.minecraft.world.SimpleMenuProvider((window,inv,player)->net.minecraft.world.inventory.ChestMenu.threeRows(window,inv,stash),Component.literal("Stash · "+label(id))));
        }
    }
    public static void breaking(BlockEvent.BreakEvent e){
        if(e.getLevel() instanceof ServerLevel l&&e.getPlayer() instanceof ServerPlayer p&&WorkshopLedger.get(l).mapBound()&&protectedUnit(e.getPos())!=0&&!admin(p))e.setCanceled(true);
    }
    public static void placing(BlockEvent.EntityPlaceEvent e){
        if(e.getLevel() instanceof ServerLevel l&&e.getEntity() instanceof ServerPlayer p&&WorkshopLedger.get(l).mapBound()&&!admin(p))
            for(int id=FIRST;id<=MAX;id++)if(e.getPos().distManhattan(unit(id).storage())<=1){e.setCanceled(true);break;}
    }
}
