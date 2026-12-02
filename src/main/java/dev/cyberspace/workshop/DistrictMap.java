package dev.cyberspace.workshop;

import java.util.List;
import java.util.ArrayList;
import dev.cyberspace.Cyberspace;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Adapter for an externally authored vanilla map. Never constructs streets or buildings. */
final class DistrictMap {
    private DistrictMap(){}
    static BlockPos at(int x,int z){return new BlockPos(x,65,z+64);}
    static final BlockPos TERMINAL=at(48,5);
    static final BlockPos CLINIC=new BlockPos(40,65,84);
    static final BlockPos CLINIC_OPERATOR=new BlockPos(40,65,83);
    record Marker(BlockPos pos,Block vanilla,Block replacement){}
    static List<Marker> markers(){return List.of(
        new Marker(at(74,50),Blocks.RAW_IRON_BLOCK,WorkshopContent.SCRAP_NODE.get()),
        new Marker(at(74,54),Blocks.RAW_IRON_BLOCK,WorkshopContent.SCRAP_NODE.get()),
        new Marker(at(78,50),Blocks.REDSTONE_BLOCK,WorkshopContent.ELECTRONICS_NODE.get()),
        new Marker(TERMINAL,Blocks.LODESTONE,WorkshopContent.TERMINAL.get()),
        new Marker(at(42,11),Blocks.WAXED_CUT_COPPER,WorkshopContent.MARKET.get()),
        new Marker(at(54,11),Blocks.HAY_BLOCK,WorkshopContent.FOOD_STALL.get()));}
    static List<Marker> recoveryMarkers(WorkshopLedger ledger){
        var list=new ArrayList<Marker>(markers());if(ledger.sewerEnabled())list.addAll(SewerZone.markers());if(ledger.agriculture.enabled())list.addAll(SewerZone.organicMarkers());if(ledger.danger.installed())list.addAll(DangerZones.markers());return List.copyOf(list);
    }
    static boolean walkable(ServerLevel level,BlockPos p){
        return level.hasChunkAt(p)&&level.getBlockState(p).isAir()&&level.getBlockState(p.above()).isAir()
            &&level.getBlockState(p.below()).isFaceSturdy(level,p.below(),net.minecraft.core.Direction.UP);
    }
    static List<BlockPos> stations(){
        var g=WorkerCycle.Layout.district();
        var p=new ArrayList<>(g.homes().values());
        p.addAll(List.of(g.collect(),g.depot(),g.depot().west(),g.depot().south(),g.mechanic(),g.workshop(),g.merchant(),g.market(),g.food(),g.fixer(),g.reception(),g.inspection(),g.assistant(),g.dispatch(),at(48,32),at(74,49),at(74,53)));
        return p;
    }
    static String validate(ServerLevel level){
        for(int x=0;x<96;x+=16)for(int z=64;z<128;z+=16)if(!level.hasChunkAt(new BlockPos(x,65,z)))return "Map chunks not loaded";
        for(Marker m:markers())if(!level.getBlockState(m.pos()).is(m.vanilla()))return "Incorrect marker at "+m.pos().toShortString();
        for(BlockPos p:stations())if(!walkable(level,p))return "Blocked station at "+p.toShortString();
        return null;
    }
    static int bind(CommandSourceStack s){
        ServerLevel level=s.getLevel();
        if(level!=s.getServer().overworld()||!WorkerCycle.DISTRICT_AREA.inflate(16).contains(s.getPosition()))return fail(s,"Use inside the experimental Overworld district");
        WorkshopLedger ledger=WorkshopLedger.get(level);
        if(ledger.mapBound()||ledger.activeTicks()!=0||!WorkerCycle.inhabitants(level,ledger).isEmpty())return fail(s,"Use a new world; a workshop already exists");
        BlockPos old=new BlockPos(52,101,5);
        if(level.hasChunkAt(old)&&level.getBlockState(old).is(WorkshopContent.TERMINAL.get()))return fail(s,"Legacy workshop exists; use a new world");
        if(!level.getEntitiesOfClass(WorkerNpc.class,WorkerCycle.DISTRICT_AREA).isEmpty())return fail(s,"Workers already present");
        String error=validate(level);if(error!=null)return fail(s,error);
        boolean sewer=SewerZone.present(level);
        var allMarkers=new ArrayList<Marker>(markers());
        if(sewer){for(var m:SewerZone.markers())if(!level.getBlockState(m.pos()).is(m.vanilla()))return fail(s,"Incorrect U01 marker at "+m.pos().toShortString());allMarkers.addAll(SewerZone.markers());}
        if(sewer&&AgricultureService.present(level)&&SewerZone.organicMarkers().stream().allMatch(m->level.getBlockState(m.pos()).is(m.vanilla())))allMarkers.addAll(SewerZone.organicMarkers());
        if(sewer&&AgricultureService.present(level)&&AgricultureService.machineMarkersPresent(level))allMarkers.addAll(AgricultureService.machineMarkers());
        var spawned=new ArrayList<WorkerNpc>();
        for(var role:WorkerNpc.Role.values()){
            WorkerNpc w=Cyberspace.WORKER.get().create(level);
            if(w==null){spawned.forEach(WorkerNpc::discard);return fail(s,"Cannot create worker");}
            BlockPos p=WorkerCycle.Layout.district().homes().get(role);
            w.assign(role);w.moveTo(p.getX()+.5,p.getY(),p.getZ()+.5,0,0);
            if(!level.addFreshEntity(w)){spawned.forEach(WorkerNpc::discard);return fail(s,"Cannot spawn worker");}
            spawned.add(w);
        }
        var changed=new ArrayList<Marker>();
        for(Marker m:allMarkers){
            var replacement=m.replacement().defaultBlockState();if(m.replacement()==WorkshopContent.GUANO_NODE.get()||m.replacement()==WorkshopContent.DUNG_NODE.get())replacement=replacement.setValue(RecoveryNodeBlock.DEPLETED,true);
            if(!level.setBlock(m.pos(),replacement,Block.UPDATE_ALL)){
                spawned.forEach(WorkerNpc::discard);
                for(Marker previous:changed)level.setBlockAndUpdate(previous.pos(),previous.vanilla().defaultBlockState());
                return fail(s,"Marker conversion failed");
            }
            changed.add(m);
        }
        ledger.bindMap();if(sewer)ledger.enableSewer();if(BioFoodService.present(level))ledger.enableBioFood();if(AgricultureService.present(level))ledger.enableAgriculture();
        // New maps contain C01; older maps can still use the administrative bind command.
        if(level.getBlockState(CLINIC).is(Blocks.SMITHING_TABLE)&&walkable(level,CLINIC_OPERATOR))ledger.setClinicStation(CLINIC);
        s.sendSuccess(()->Component.literal("Distrito 01 vinculado: nueve habitantes. El mapa se conserva; marcadores de servicios y recuperación vinculados."),false);
        return 1;
    }
    private static int fail(CommandSourceStack s,String message){s.sendFailure(Component.literal(message));return 0;}
}
