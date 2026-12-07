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
        var list=new ArrayList<Marker>(markers());if(ledger.sewerEnabled())list.addAll(SewerZone.markers());if(ledger.agriculture.enabled())list.addAll(ledger.wild.markers());if(ledger.danger.installed())list.addAll(DangerZones.markers());if(ledger.urbanEnabled())list.addAll(UrbanDistrict.recoveryMarkers());if(ledger.metroEnabled())list.addAll(MetroDistrict.markers());return List.copyOf(list);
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
    /** Optional modules may be absent in legacy maps, but partial installations must never bind. */
    static String validateModules(ServerLevel level){
        boolean sewer=SewerZone.present(level);
        boolean sewerEvidence=level.getBlockState(SewerZone.ENTRY).is(Blocks.LADDER)
            ||level.getBlockState(new BlockPos(90,58,121)).is(Blocks.LADDER)
            ||SewerZone.markers().stream().anyMatch(m->level.getBlockState(m.pos()).is(m.vanilla()));
        if(sewerEvidence&&!sewer)return "U01 incompleto: acceso o desembarco incorrecto.";
        if(sewer){
            for(int y=58;y<=65;y++)if(!level.getBlockState(new BlockPos(90,y,121)).is(Blocks.LADDER))return "U01 incompleto: escalera en Y"+y;
            for(var m:SewerZone.markers())if(!level.getBlockState(m.pos()).is(m.vanilla()))return "Incorrect U01 marker at "+m.pos().toShortString();
        }
        boolean bio=BioFoodService.present(level);
        if(BioFoodService.evidence(level)&&!bio)return "B01 incompleto: faltan cubas de reserva.";
        boolean farm=AgricultureService.present(level);
        if(AgricultureService.evidence(level)&&(!sewer||!bio||!farm||!AgricultureService.machineMarkersPresent(level)))
            return "U02 incompleto: requiere U01, B01, estaciones y marcadores de purificación íntegros.";
        if(farm&&level.getBlockEntity(AgricultureService.FILTER) instanceof net.minecraft.world.Container c&&!c.isEmpty())
            return "U02: vacía la máquina de purificación antes de vincular.";
        return null;
    }
    static int bind(CommandSourceStack s){
        return bind(s,WorkshopLedger.get(s.getLevel()));
    }
    /** Explicit ledger allows the native geometry test to exercise production binding without altering other fixtures. */
    static int bind(CommandSourceStack s,WorkshopLedger ledger){
        ServerLevel level=s.getLevel();
        if(level!=s.getServer().overworld()||!WorkerCycle.DISTRICT_AREA.inflate(16).contains(s.getPosition()))return fail(s,"Use inside the experimental Overworld district");
        if(ledger.mapBound()||ledger.activeTicks()!=0||!WorkerCycle.inhabitants(level,ledger).isEmpty())return fail(s,"Use a new world; a workshop already exists");
        BlockPos old=new BlockPos(52,101,5);
        if(level.hasChunkAt(old)&&level.getBlockState(old).is(WorkshopContent.TERMINAL.get()))return fail(s,"Legacy workshop exists; use a new world");
        if(!level.getEntitiesOfClass(WorkerNpc.class,WorkerCycle.DISTRICT_AREA).isEmpty())return fail(s,"Workers already present");
        String error=validate(level);if(error!=null)return fail(s,error);
        error=validateModules(level);if(error!=null)return fail(s,error);
        boolean sewer=SewerZone.present(level);
        var allMarkers=new ArrayList<Marker>(markers());
        if(sewer){for(var m:SewerZone.markers())if(!level.getBlockState(m.pos()).is(m.vanilla()))return fail(s,"Incorrect U01 marker at "+m.pos().toShortString());allMarkers.addAll(SewerZone.markers());}
        // Organic patches are placed by living animals after binding.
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
        var changed=new java.util.LinkedHashMap<BlockPos,net.minecraft.world.level.block.state.BlockState>();
        for(Marker m:allMarkers){
            var replacement=m.replacement().defaultBlockState();if(m.replacement()==WorkshopContent.GUANO_NODE.get()||m.replacement()==WorkshopContent.DUNG_NODE.get())replacement=replacement.setValue(RecoveryNodeBlock.DEPLETED,true);
            var previousState=level.getBlockState(m.pos());
            if(!level.setBlock(m.pos(),replacement,Block.UPDATE_ALL)){
                spawned.forEach(WorkerNpc::discard);
                changed.forEach(level::setBlockAndUpdate);
                return fail(s,"Marker conversion failed");
            }
            changed.put(m.pos(),previousState);
        }
        ledger.bindMap();if(sewer)ledger.enableSewer();if(BioFoodService.present(level))ledger.enableBioFood();if(sewer&&ledger.bioFood()&&AgricultureService.present(level))ledger.enableAgriculture();
        // New maps contain C01; older maps can still use the administrative bind command.
        if(level.getBlockState(CLINIC).is(Blocks.SMITHING_TABLE)&&walkable(level,CLINIC_OPERATOR))ledger.setClinicStation(CLINIC);
        s.sendSuccess(()->Component.literal("Distrito 01 vinculado: nueve habitantes. El mapa se conserva; marcadores de servicios y recuperación vinculados."),false);
        return 1;
    }
    private static int fail(CommandSourceStack s,String message){s.sendFailure(Component.literal(message));return 0;}
}
