package dev.cyberspace.workshop;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

/** A real maintenance passage below the west divider; no warp or forced traversal. */
final class MetroPassage {
    static final int WEST=-208,EAST=-180,Z=-32;
    static String validate(ServerLevel l){
        for(int x=WEST;x<=EAST;x++){
            var p=new BlockPos(x,58,Z+1);
            if(!DistrictMap.walkable(l,p))return "Conducto inferior obstruido: "+p.toShortString();
        }
        for(int x:new int[]{WEST,EAST})for(int y=58;y<=65;y++){
            var p=new BlockPos(x,y,Z);
            if(!l.hasChunkAt(p)||!l.getBlockState(p).is(Blocks.LADDER)||!l.getBlockState(p.west()).is(Blocks.DEEPSLATE_BRICKS))return "Escalera de servicio incompleta: "+p.toShortString();
        }
        return null;
    }
}
