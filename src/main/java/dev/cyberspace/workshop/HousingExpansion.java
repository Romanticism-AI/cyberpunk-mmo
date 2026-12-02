package dev.cyberspace.workshop;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class HousingExpansion {
    static final AABB AREA=new AABB(4,64,43,58,91,64);
    static final BlockPos MARKER=new BlockPos(30,65,60);
    static boolean contains(WorkshopLedger l,Vec3 p){return l.housingExpansion()&&AREA.contains(p);}
    static int bind(CommandSourceStack source){
        var level=source.getLevel();var l=WorkshopLedger.get(level);
        if(level!=source.getServer().overworld()||!l.mapBound()||l.housingExpansion()||!level.hasChunkAt(MARKER)||!level.getBlockState(MARKER).is(Blocks.LODESTONE))return fail(source,"Construye H02/H03 con su función, en distrito vinculado.");
        for(int id=9;id<=HousingService.LAST;id++)if(!HousingService.ready(level,HousingService.unit(id))||!DistrictMap.walkable(level,HousingService.unit(id).entrance()))return fail(source,"Unidad incompleta: "+HousingService.label(id));
        for(int x:new int[]{4,34})for(int y=65;y<=85;y++)if(!level.hasChunkAt(new BlockPos(x+11,y,46))||!level.getBlockState(new BlockPos(x+11,y,46)).is(Blocks.LADDER))return fail(source,"Escalera residencial incompleta.");
        l.enableHousingExpansion();source.sendSuccess(()->Component.literal("H02/H03 habilitados: 12 departamentos adicionales para jugadores, cuatro reservados para NPC."),true);return 1;
    }
    private static int fail(CommandSourceStack s,String message){s.sendFailure(Component.literal(message));return 0;}
}
