package dev.cyberspace.workshop;

import java.util.Collection;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.PistonEvent;
import net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent;

/** Region-scoped adventure protection. Does not change global game mode or gamerules. */
public final class DistrictProtection {
    private DistrictProtection(){}
    static boolean restricted(boolean bound,BlockPos pos,boolean administrator){
        return bound&&!administrator&&WorkerCycle.DISTRICT_AREA.contains(Vec3.atCenterOf(pos));
    }
    static boolean restricted(boolean bound,boolean sewer,BlockPos pos,boolean administrator){
        return restricted(bound,pos,administrator)||bound&&sewer&&!administrator&&SewerZone.contains(Vec3.atCenterOf(pos));
    }
    private static boolean sewer(ServerLevel l){return bound(l)&&WorkshopLedger.get(l).sewerEnabled();}
    private static boolean bound(ServerLevel l){return l==l.getServer().overworld()&&WorkshopLedger.get(l).mapBound();}
    private static boolean admin(Entity e){return e instanceof ServerPlayer p&&p.isCreative()&&p.hasPermissions(2);}
    private static boolean frontier(ServerLevel l,BlockPos p){return bound(l)&&(WorkshopLedger.get(l).urbanEnabled()&&UrbanDistrict.protectedBlock(p)||WorkshopLedger.get(l).metroEnabled()&&MetroDistrict.protectedBlock(p)||HousingExpansion.contains(WorkshopLedger.get(l),Vec3.atCenterOf(p))||WorkshopLedger.get(l).danger.installed()&&(DangerZones.contains(WorkshopLedger.get(l),Vec3.atCenterOf(p))||p.getX()==90&&p.getZ()==121&&p.getY()>=50&&p.getY()<=57));}
    private static boolean restricted(ServerLevel l,BlockPos p){return restricted(bound(l),sewer(l),p,false)||frontier(l,p);}
    private static boolean blocked(ServerLevel l,BlockPos pos,Entity e){return !admin(e)&&restricted(l,pos);}
    static boolean anyRestricted(boolean bound,Collection<BlockPos> positions,boolean admin){
        return positions.stream().anyMatch(p->restricted(bound,p,admin));
    }
    static void filterExplosion(boolean bound,List<BlockPos> affected){
        if(bound)affected.removeIf(p->restricted(true,p,false));
    }
    static boolean pistonTouches(boolean bound,BlockPos base,BlockPos face,Collection<BlockPos> pushed,Collection<BlockPos> destroyed,Direction motion){
        if(!bound)return false;
        return restricted(true,base,false)||restricted(true,face,false)||anyRestricted(true,destroyed,false)
            ||pushed.stream().anyMatch(p->restricted(true,p,false)||restricted(true,p.relative(motion),false));
    }
    public static void breaking(BlockEvent.BreakEvent e){
        if(e.getLevel() instanceof ServerLevel l&&blocked(l,e.getPos(),e.getPlayer()))e.setCanceled(true);
    }
    public static void placing(BlockEvent.EntityPlaceEvent e){
        if(!(e.getLevel() instanceof ServerLevel l)||!bound(l)||admin(e.getEntity()))return;
        if(restricted(l,e.getPos())||e instanceof BlockEvent.EntityMultiPlaceEvent multi
            &&multi.getReplacedBlockSnapshots().stream().anyMatch(s->restricted(l,s.getPos())))e.setCanceled(true);
    }
    public static void explosion(ExplosionEvent.Detonate e){
        if(e.getLevel() instanceof ServerLevel l)e.getAffectedBlocks().removeIf(pos->restricted(l,pos));
    }
    public static void piston(PistonEvent.Pre e){
        if(!(e.getLevel() instanceof ServerLevel l)||!bound(l))return;
        if(restricted(l,e.getPos())||restricted(l,e.getFaceOffsetPos())){e.setCanceled(true);return;}
        var resolver=e.getStructureHelper();
        if(resolver!=null&&resolver.resolve()&&(resolver.getToPush().stream().anyMatch(pos->frontier(l,pos)||frontier(l,pos.relative(resolver.getPushDirection())))||resolver.getToDestroy().stream().anyMatch(pos->frontier(l,pos))||pistonTouches(true,e.getPos(),e.getFaceOffsetPos(),resolver.getToPush(),resolver.getToDestroy(),resolver.getPushDirection())||sewer(l)&&(resolver.getToDestroy().stream().anyMatch(pos->SewerZone.contains(Vec3.atCenterOf(pos)))||resolver.getToPush().stream().anyMatch(pos->SewerZone.contains(Vec3.atCenterOf(pos))||SewerZone.contains(Vec3.atCenterOf(pos.relative(resolver.getPushDirection())))))))e.setCanceled(true);
    }
    public static void fluid(BlockEvent.FluidPlaceBlockEvent e){
        if(e.getLevel() instanceof ServerLevel l&&restricted(l,e.getPos()))e.setCanceled(true);
    }
    public static void tool(BlockEvent.BlockToolModificationEvent e){
        if(e.getLevel() instanceof ServerLevel l&&blocked(l,e.getPos(),e.getPlayer()))e.setCanceled(true);
    }
    public static void trampling(BlockEvent.FarmlandTrampleEvent e){
        if(e.getLevel() instanceof ServerLevel l&&blocked(l,e.getPos(),e.getEntity()))e.setCanceled(true);
    }
    public static void mobDestroy(LivingDestroyBlockEvent e){
        if(e.getEntity().level() instanceof ServerLevel l&&restricted(l,e.getPos()))e.setCanceled(true);
    }
}
