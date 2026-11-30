package dev.calleviva.workshop;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Adventure-like boundary for mapped districts; no global game mode mutation. */
public final class DistrictProtection {
    private DistrictProtection(){}
    static boolean restricted(boolean bound,BlockPos pos,boolean administrator){
        return bound&&!administrator&&WorkerCycle.DISTRICT_AREA.contains(Vec3.atCenterOf(pos));
    }
    private static boolean blocked(ServerLevel l,BlockPos pos,ServerPlayer p){
        return l==l.getServer().overworld()&&restricted(WorkshopLedger.get(l).mapBound(),pos,p.isCreative()&&p.hasPermissions(2));
    }
    public static void breaking(BlockEvent.BreakEvent e){
        if(e.getLevel() instanceof ServerLevel l&&e.getPlayer() instanceof ServerPlayer p&&blocked(l,e.getPos(),p))e.setCanceled(true);
    }
    public static void placing(BlockEvent.EntityPlaceEvent e){
        if(e.getLevel() instanceof ServerLevel l&&e.getEntity() instanceof ServerPlayer p&&blocked(l,e.getPos(),p))e.setCanceled(true);
    }
}
