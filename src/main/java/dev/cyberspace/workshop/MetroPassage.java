package dev.cyberspace.workshop;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

/** Four rubble sections. Each pair of installed packages clears and reinforces one section. */
final class MetroPassage {
    static final int WEST=-208,EAST=-180,Z=-32;
    static final int EAST_WEST=240,EAST_EAST=274,EAST_Z=32;
    static final int[] SECTIONS={246,254,262,270};
    static List<BlockPos> workstations(){return java.util.Arrays.stream(SECTIONS).mapToObj(x->new BlockPos(x-2,59,EAST_Z-2)).toList();}
    static BlockPos workstation(int installed){return workstations().get(Math.min(SECTIONS.length-1,installed/MetroCollective.PER_SECTION));}
    static List<BlockPos> section(int index){
        var result=new ArrayList<BlockPos>();
        for(int y=58;y<=61;y++)for(int z=EAST_Z-1;z<=EAST_Z+1;z++)result.add(new BlockPos(SECTIONS[index],y,z));
        return List.copyOf(result);
    }
    static String validate(ServerLevel l){return validate(l,WEST,EAST,Z,-1);}
    static String validateEast(ServerLevel l,boolean opened){return validate(l,EAST_WEST,EAST_EAST,EAST_Z,opened?4:0);}
    static String validateEast(ServerLevel l,int cleared){return validate(l,EAST_WEST,EAST_EAST,EAST_Z,cleared);}
    private static String validate(ServerLevel l,int west,int east,int z,int cleared){
        for(int x=west;x<=east;x++){
            var p=new BlockPos(x,58,z+1);int section=-1;
            if(cleared>=0)for(int k=0;k<SECTIONS.length;k++)if(SECTIONS[k]==x)section=k;
            if(section>=cleared&&section>=0)continue;
            if(!DistrictMap.walkable(l,p))return "Conducto inferior obstruido: "+p.toShortString();
        }
        for(int x:new int[]{west,east})for(int y=58;y<=65;y++){
            var p=new BlockPos(x,y,z);
            if(!l.hasChunkAt(p)||!l.getBlockState(p).is(Blocks.LADDER)||!l.getBlockState(p.west()).is(Blocks.DEEPSLATE_BRICKS))return "Escalera de servicio incompleta: "+p.toShortString();
        }
        if(cleared>=0)for(int i=0;i<SECTIONS.length;i++){
            var station=workstations().get(i);if(!MetroLife.fixture(l,station)||!DistrictMap.walkable(l,station.south().below()))return "Banco de montaje incompleto: "+station.toShortString();
            for(var p:section(i))if(!l.hasChunkAt(p)||!(i<cleared?l.getBlockState(p).isAir():l.getBlockState(p).is(Blocks.COBBLED_DEEPSLATE)))return "Obra oriental incompleta: "+p.toShortString();
            var beam=new BlockPos(SECTIONS[i],62,EAST_Z);
            if(!l.hasChunkAt(beam)||!(i<cleared?l.getBlockState(beam).is(Blocks.IRON_BLOCK):l.getBlockState(beam).is(Blocks.DEEPSLATE_BRICKS)))return "Refuerzo de obra incompleto: "+beam.toShortString();
        }
        return null;
    }
    static boolean reconcile(ServerLevel level,int installed){
        boolean complete=true;
        for(int i=0;i<Math.min(SECTIONS.length,installed/MetroCollective.PER_SECTION);i++){
            var cells=section(i);var beam=new BlockPos(SECTIONS[i],62,EAST_Z);
            if(!level.hasChunkAt(beam)||cells.stream().anyMatch(p->!level.hasChunkAt(p)||!(level.getBlockState(p).isAir()||level.getBlockState(p).is(Blocks.COBBLED_DEEPSLATE)))||!(level.getBlockState(beam).is(Blocks.DEEPSLATE_BRICKS)||level.getBlockState(beam).is(Blocks.IRON_BLOCK))){complete=false;continue;}
            for(var p:cells)if(!level.getBlockState(p).isAir())level.setBlockAndUpdate(p,Blocks.AIR.defaultBlockState());
            if(!level.getBlockState(beam).is(Blocks.IRON_BLOCK))level.setBlockAndUpdate(beam,Blocks.IRON_BLOCK.defaultBlockState());
        }
        return complete;
    }
    static void step(ServerLevel level,WorkshopLedger l){
        if(l.metroEnabled()&&l.metroCollective.installed()>0&&l.activeTicks()%20==0)reconcile(level,l.metroCollective.installed());
    }
}
