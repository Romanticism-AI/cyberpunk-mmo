package dev.cyberspace.workshop;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Optional U01 expansion; street combat boundary is unchanged. */
final class SewerZone {
    static final BlockPos ENTRY=new BlockPos(90,65,121),APPROACH=new BlockPos(89,65,121),LANDING=new BlockPos(90,58,120);
    static final AABB AREA=new AABB(70,57,110,92,65,125);
    private SewerZone(){}
    static boolean present(ServerLevel l){
        return l.hasChunkAt(ENTRY)&&l.hasChunkAt(LANDING)&&l.getBlockState(ENTRY).is(Blocks.LADDER)
            &&l.getBlockState(new BlockPos(90,58,121)).is(Blocks.LADDER)&&DistrictMap.walkable(l,LANDING);
    }
    static boolean contains(Vec3 p){return AREA.contains(p);}
    static boolean playerArea(WorkshopLedger l,Vec3 p){return WorkerCycle.DISTRICT_AREA.contains(p)||l.sewerEnabled()&&contains(p);}
    static boolean wasteNode(ServerLevel level,BlockPos pos){
        return level==level.getServer().overworld()&&(pos.equals(new BlockPos(72,58,112))||pos.equals(new BlockPos(88,58,112)))&&WorkshopLedger.get(level).sewerEnabled();
    }
    static void step(ServerLevel level,WorkshopLedger l){
        if(!l.sewerEnabled()||l.activeTicks()%20!=0)return;
        for(var m:markers()){
            if(!level.hasChunkAt(m.pos()))continue;
            var state=level.getBlockState(m.pos());
            if(!state.is(m.replacement()))continue;
            boolean electronic=state.is(WorkshopContent.ELECTRONICS_NODE.get());
            boolean depleted=l.sewerWaste(electronic)<(electronic?1:2);
            if(state.getValue(RecoveryNodeBlock.DEPLETED)!=depleted)level.setBlockAndUpdate(m.pos(),state.setValue(RecoveryNodeBlock.DEPLETED,depleted));
        }
    }
    static List<DistrictMap.Marker> markers(){return List.of(
        new DistrictMap.Marker(new BlockPos(72,58,112),Blocks.RAW_IRON_BLOCK,WorkshopContent.SCRAP_NODE.get()),
        new DistrictMap.Marker(new BlockPos(88,58,112),Blocks.REDSTONE_BLOCK,WorkshopContent.ELECTRONICS_NODE.get()));}
}
