package dev.cyberspace.workshop;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

/** Real maintenance passages below the dividers; no warp or forced traversal. */
final class MetroPassage {
    static final int WEST=-208,EAST=-180,Z=-32;
    static final int EAST_WEST=240,EAST_EAST=274,EAST_Z=32,GATE=256;
    static List<BlockPos> gate(){
        var result=new ArrayList<BlockPos>();
        for(int y=58;y<=61;y++)for(int z=EAST_Z-1;z<=EAST_Z+1;z++)result.add(new BlockPos(GATE,y,z));
        return List.copyOf(result);
    }
    static String validate(ServerLevel l){return validate(l,WEST,EAST,Z,false,false);}
    static String validateEast(ServerLevel l,boolean opened){return validate(l,EAST_WEST,EAST_EAST,EAST_Z,true,opened);}
    private static String validate(ServerLevel l,int west,int east,int z,boolean gated,boolean opened){
        for(int x=west;x<=east;x++){
            var p=new BlockPos(x,58,z+1);
            if(gated&&x==GATE&&!opened)continue;
            if(!DistrictMap.walkable(l,p))return "Conducto inferior obstruido: "+p.toShortString();
        }
        for(int x:new int[]{west,east})for(int y=58;y<=65;y++){
            var p=new BlockPos(x,y,z);
            if(!l.hasChunkAt(p)||!l.getBlockState(p).is(Blocks.LADDER)||!l.getBlockState(p.west()).is(Blocks.DEEPSLATE_BRICKS))return "Escalera de servicio incompleta: "+p.toShortString();
        }
        if(gated)for(var p:gate())if(!l.hasChunkAt(p)||!(opened?l.getBlockState(p).isAir():l.getBlockState(p).is(Blocks.IRON_BARS)))return "Compuerta oriental incompleta: "+p.toShortString();
        return null;
    }
    static boolean openEast(ServerLevel level){
        for(var p:gate())if(!level.hasChunkAt(p)||!(level.getBlockState(p).isAir()||level.getBlockState(p).is(Blocks.IRON_BARS)))return false;
        for(var p:gate())if(!level.getBlockState(p).isAir())level.setBlockAndUpdate(p,Blocks.AIR.defaultBlockState());
        return gate().stream().allMatch(p->level.getBlockState(p).isAir());
    }
    static void step(ServerLevel level,WorkshopLedger l){
        if(l.metroEnabled()&&l.metroCollective.open()&&l.activeTicks()%20==0)openEast(level);
    }
}
