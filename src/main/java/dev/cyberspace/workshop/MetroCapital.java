package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

/** Serialised structural stock; not a renewable gathering node or an inventory item. */
final class MetroCapital {
    static final List<String> NAMES=List.of("Desguace de estructuras","Almacén de equipos retirados","Depósito de carga abandonada");
    static final List<BlockPos> DEPOTS=List.of(MetroDistrict.p(-288,416),MetroDistrict.p(352,-96),MetroDistrict.p(480,96));
    static final BlockPos WEST_SCALE=MetroDistrict.p(-160,164);
    static int site(int frame){return frame/8;}
    static BlockPos scale(int site){return site==0?WEST_SCALE:MetroCollective.SCALE;}
    static BlockPos marker(int frame){
        var depot=DEPOTS.get(site(frame));int local=frame%8;
        int dx=new int[]{-24,-14,12,22}[local%4],dz=local<4?-18:14;
        return depot.offset(dx,0,dz);
    }
    static List<BlockPos> markers(){var result=new ArrayList<BlockPos>();for(int i=0;i<MetroCollective.PACKAGES;i++)result.add(marker(i));return List.copyOf(result);}
    static List<BlockPos> metal(int frame){
        var p=marker(frame);var result=new ArrayList<BlockPos>();
        for(int dx:new int[]{-1,1})for(int dy=0;dy<3;dy++)result.add(p.offset(dx,dy,2));
        for(int dx=-1;dx<=1;dx++)result.add(p.offset(dx,3,2));
        return result;
    }
    static boolean intact(ServerLevel l,int frame){
        return frame>=0&&frame<MetroCollective.PACKAGES&&MetroLife.fixture(l,marker(frame))&&metal(frame).stream().allMatch(p->l.hasChunkAt(p)&&l.getBlockState(p).is(Blocks.IRON_BLOCK));
    }
    static String validate(ServerLevel l){
        for(int i=0;i<MetroCollective.PACKAGES;i++)if(!intact(l,i)||!DistrictMap.walkable(l,marker(i).north()))return "Bastidor de capital incompleto: "+i;
        for(var p:DEPOTS)if(!MetroLife.fixture(l,p)||!DistrictMap.walkable(l,p.south()))return "Almacén de capital incompleto: "+p.toShortString();
        return MetroLife.fixture(l,WEST_SCALE)&&DistrictMap.walkable(l,WEST_SCALE.south())?null:"Control occidental de obra ausente.";
    }
    static void reconcile(ServerLevel l,MetroCollective project){
        for(int i=0;i<MetroCollective.PACKAGES;i++)if(project.frameUsed(i)){
            var cells=metal(i);
            if(cells.stream().anyMatch(p->!l.hasChunkAt(p)||!(l.getBlockState(p).is(Blocks.IRON_BLOCK)||l.getBlockState(p).isAir())))continue;
            for(var p:cells)if(l.getBlockState(p).is(Blocks.IRON_BLOCK))l.setBlockAndUpdate(p,Blocks.AIR.defaultBlockState());
        }
    }
}
