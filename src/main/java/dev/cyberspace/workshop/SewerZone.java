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
    static final BlockPos RAT_HOME=new BlockPos(86,58,114);
    static List<BlockPos> ratSpawnPositions(){return List.of(new BlockPos(76,58,112),new BlockPos(80,58,112),new BlockPos(83,58,113),RAT_HOME,new BlockPos(88,58,115),new BlockPos(86,58,117),new BlockPos(89,58,113),new BlockPos(87,58,119),new BlockPos(89,58,117),new BlockPos(89,58,122));}
    private static final AABB RAT_HABITAT=new AABB(70,57,110,92,64,125);
    static boolean ratHabitat(Vec3 p){return RAT_HABITAT.contains(p);}
    static final BlockPos DUNG=new BlockPos(87,58,113);
    static List<DistrictMap.Marker> organicMarkers(){var out=new java.util.ArrayList<DistrictMap.Marker>();out.add(new DistrictMap.Marker(DUNG,Blocks.BROWN_MUSHROOM_BLOCK,WorkshopContent.DUNG_NODE.get()));for(var p:BatColony.GUANO)out.add(new DistrictMap.Marker(p,Blocks.AIR,WorkshopContent.GUANO_NODE.get()));return List.copyOf(out);}
    static boolean faunaReady(ServerLevel l){return BatColony.GUANO.stream().allMatch(p->l.hasChunkAt(p)&&l.getBlockState(p).is(WorkshopContent.GUANO_NODE.get()));}
    static int bindFauna(net.minecraft.commands.CommandSourceStack source){
        var l=source.getLevel();var w=WorkshopLedger.get(l);
        if(l!=source.getServer().overworld()||!w.sewerEnabled()||!w.agriculture.enabled()){source.sendFailure(net.minecraft.network.chat.Component.literal("Vincula U01/U02 antes."));return 0;}
        for(var p:BatColony.GUANO)if(!l.hasChunkAt(p)||!l.getBlockState(p).is(WorkshopContent.GUANO_NODE.get())&&!DistrictMap.walkable(l,p)){source.sendFailure(net.minecraft.network.chat.Component.literal("Suelo de guano ocupado: "+p.toShortString()));return 0;}
        if(BatColony.ROOSTS.stream().anyMatch(p->!BatColony.safeRoost(l,p))){source.sendFailure(net.minecraft.network.chat.Component.literal("Refugios aéreos no libres."));return 0;}
        var changed=new java.util.ArrayList<BlockPos>();
        for(var p:BatColony.GUANO)if(!l.getBlockState(p).is(WorkshopContent.GUANO_NODE.get())){if(!l.setBlockAndUpdate(p,WorkshopContent.GUANO_NODE.get().defaultBlockState().setValue(RecoveryNodeBlock.DEPLETED,true))){for(var q:changed)l.setBlockAndUpdate(q,Blocks.AIR.defaultBlockState());return 0;}changed.add(p);}
        var old=AgricultureService.ORGANIC_PROCESSOR;
        if(l.hasChunkAt(old)&&l.getBlockState(old).is(WorkshopContent.SUBSTRATE_NODE.get()))l.setBlockAndUpdate(old,Blocks.SMOKER.defaultBlockState());
        if(w.danger.installed()&&l.hasChunkAt(DangerZones.SUBSTRATE)&&l.getBlockState(DangerZones.SUBSTRATE).is(WorkshopContent.DUNG_NODE.get()))l.setBlockAndUpdate(DangerZones.SUBSTRATE,WorkshopContent.CONDENSED_NODE.get().defaultBlockState().setValue(RecoveryNodeBlock.DEPLETED,w.danger.stock(DangerZones.Deposit.SUBSTRATE)==0));
        source.sendSuccess(()->net.minecraft.network.chat.Component.literal("Fauna U01: dos depósitos de guano, seis refugios. Q03 actualizado si vinculado."),false);return 1;
    }
    static boolean organicNode(ServerLevel l,BlockPos p){return l==l.getServer().overworld()&&WorkshopLedger.get(l).agriculture.enabled()&&organicMarkers().stream().anyMatch(m->m.pos().equals(p)&&l.getBlockState(p).is(m.replacement()));}
    private SewerZone(){}
    static boolean present(ServerLevel l){
        return l.hasChunkAt(ENTRY)&&l.hasChunkAt(LANDING)&&l.getBlockState(ENTRY).is(Blocks.LADDER)
            &&l.getBlockState(new BlockPos(90,58,121)).is(Blocks.LADDER)&&DistrictMap.walkable(l,LANDING);
    }
    static boolean contains(Vec3 p){return AREA.contains(p);}
    static boolean playerArea(WorkshopLedger l,Vec3 p){return WorkerCycle.DISTRICT_AREA.contains(p)||l.sewerEnabled()&&contains(p)||DangerZones.contains(l,p)||HousingExpansion.contains(l,p);}
    static boolean wasteNode(ServerLevel level,BlockPos pos){
        return level==level.getServer().overworld()&&(pos.equals(new BlockPos(72,58,112))||pos.equals(new BlockPos(88,58,112)))&&WorkshopLedger.get(level).sewerEnabled();
    }
    static void step(ServerLevel level,WorkshopLedger l){
        if(!l.sewerEnabled()||l.activeTicks()%20!=0)return;
        if(l.bioFood()&&l.activeTicks()%200==0){stepEcology(level,l);if(faunaReady(level))l.batColony.step(level,l);}
        AgricultureService.tick(level,l);
        for(var m:organicMarkers()){if(!level.hasChunkAt(m.pos()))continue;var s=level.getBlockState(m.pos());if(!s.is(m.replacement()))continue;boolean depleted=m.pos().equals(DUNG)?l.sewerEcology.dung()==0:l.batColony.guano(m.pos())==0;if(s.getValue(RecoveryNodeBlock.DEPLETED)!=depleted)level.setBlockAndUpdate(m.pos(),s.setValue(RecoveryNodeBlock.DEPLETED,depleted));}
        for(var m:markers()){
            if(!level.hasChunkAt(m.pos()))continue;
            var state=level.getBlockState(m.pos());
            if(!state.is(m.replacement()))continue;
            boolean electronic=state.is(WorkshopContent.ELECTRONICS_NODE.get());
            boolean depleted=l.sewerWaste(electronic)<(electronic?1:2);
            if(state.getValue(RecoveryNodeBlock.DEPLETED)!=depleted)level.setBlockAndUpdate(m.pos(),state.setValue(RecoveryNodeBlock.DEPLETED,depleted));
        }
    }
    private static void stepEcology(ServerLevel level,WorkshopLedger l){
        // Both possible habitat chunks must be loaded before reconciling persisted identities.
        if(!level.hasChunkAt(RAT_HOME)||!level.hasChunkAt(new BlockPos(72,58,114))||!present(level)||level.players().stream().noneMatch(p->SewerRat.hunter(p,level)&&contains(p.position())))return;
        var e=l.sewerEcology;long now=l.activeTicks();
        int living=0;
        for(var id:e.identities()){
            if(level.getEntity(id) instanceof SewerRat rat&&rat.isAlive()){e.seen(id,now);living++;}
            else if(e.missing(id,now)&&e.lost(id,now,false))l.setDirty();
        }
        if(e.produceDung(now,living))l.setDirty();
        if(!e.canArrive(now,false))return;
        for(var pos:ratSpawnPositions()){
            if(e.identities().stream().anyMatch(id->level.getEntity(id) instanceof SewerRat n&&pos.equals(n.assignedHabitat())))continue;
            if(!DistrictMap.walkable(level,pos)||!level.getEntitiesOfClass(SewerRat.class,new AABB(pos).inflate(.75)).isEmpty()||level.players().stream().anyMatch(p->p.isAlive()&&p.distanceToSqr(Vec3.atBottomCenterOf(pos))<9))continue;
            var rat=dev.cyberspace.Cyberspace.SEWER_RAT.get().create(level);if(rat==null)return;
            rat.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,level.getRandom().nextFloat()*360,0);
            rat.assignHabitat(pos);
            if(level.addFreshEntity(rat)){
                if(!e.arrive(rat.getUUID(),now,false))rat.discard();else l.setDirty();
            }
            return;
        }
    }
    static List<DistrictMap.Marker> markers(){return List.of(
        new DistrictMap.Marker(new BlockPos(72,58,112),Blocks.RAW_IRON_BLOCK,WorkshopContent.SCRAP_NODE.get()),
        new DistrictMap.Marker(new BlockPos(88,58,112),Blocks.REDSTONE_BLOCK,WorkshopContent.ELECTRONICS_NODE.get()));}
}
