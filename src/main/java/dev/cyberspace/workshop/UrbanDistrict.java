package dev.cyberspace.workshop;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** External geometry adapter. Does not create chunks or build the map from Java. */
final class UrbanDistrict {
    static final int MIN_X=-64,MAX_X=191,MIN_Z=0,MAX_Z=223;
    record Site(String id,String label,BlockPos pos,String detail){}
    static final List<Site> SITES=List.of(
        new Site("FOSA","La Fosa · mercado de pasajes",new BlockPos(-30,65,96),"Mercado de recuperación y recorridos entre puestos."),
        new Site("AGUJAS","Las Agujas · avenida residencial",new BlockPos(48,65,16),"Intercambio y tránsito bajo el viaducto."),
        new Site("DRENAJE","Drenaje Sur · patio industrial",new BlockPos(48,65,184),"Instalaciones industriales y suministros de mantenimiento."),
        new Site("ADUANA","Aduana Este · explanada logística",new BlockPos(156,65,144),"Terminal de carga y acceso al siguiente territorio."),
        new Site("ENLACE","Enlace oriental",new BlockPos(156,65,116),"Ruta alternativa hacia el núcleo; no pasa por el desguace S03."));
    static final List<BlockPos> GATES=List.of(new BlockPos(48,65,8),new BlockPos(48,65,215),new BlockPos(182,65,144),new BlockPos(-49,65,96));
    static final List<BlockPos> OUTER=List.of(new BlockPos(48,66,0),new BlockPos(48,66,223),new BlockPos(191,66,144),new BlockPos(-64,66,96));
    private UrbanDistrict(){}
    static List<DistrictMap.Marker> recoveryMarkers(){return List.of(
        new DistrictMap.Marker(new BlockPos(-36,65,96),Blocks.RAW_IRON_BLOCK,WorkshopContent.SCRAP_NODE.get()),
        new DistrictMap.Marker(new BlockPos(-15,65,143),Blocks.RAW_IRON_BLOCK,WorkshopContent.SCRAP_NODE.get()),
        new DistrictMap.Marker(new BlockPos(37,65,183),Blocks.RAW_IRON_BLOCK,WorkshopContent.SCRAP_NODE.get()),
        new DistrictMap.Marker(new BlockPos(143,65,143),Blocks.RAW_IRON_BLOCK,WorkshopContent.SCRAP_NODE.get()),
        new DistrictMap.Marker(new BlockPos(42,65,176),Blocks.REDSTONE_BLOCK,WorkshopContent.ELECTRONICS_NODE.get()),
        new DistrictMap.Marker(new BlockPos(166,65,116),Blocks.REDSTONE_BLOCK,WorkshopContent.ELECTRONICS_NODE.get()));}
    static void bind(ServerLevel level){for(var m:recoveryMarkers())level.setBlockAndUpdate(m.pos(),m.replacement().defaultBlockState());}
    static boolean horizontal(double x,double z){return x>=MIN_X&&x<MAX_X+1&&z>=MIN_Z&&z<MAX_Z+1;}
    static boolean contains(Vec3 p){return horizontal(p.x,p.z)&&p.y>=56&&p.y<101;}
    static boolean extension(Vec3 p){return contains(p)&&(!WorkerCycle.DISTRICT_AREA.contains(p));}
    static boolean protectedBlock(BlockPos p){return horizontal(p.getX(),p.getZ())&&p.getY()>=49&&p.getY()<=102;}
    static boolean gatePatrol(BlockPos p){return GATES.stream().anyMatch(g->g.distManhattan(p)<=9);}
    static boolean signalState(boolean bound,boolean urban,boolean loaded,boolean terminal){return bound&&(loaded?terminal:urban);}
    static boolean signal(ServerLevel level,WorkshopLedger l){boolean loaded=level.hasChunkAt(DistrictMap.TERMINAL);return signalState(l.mapBound(),l.urbanEnabled(),loaded,loaded&&level.getBlockState(DistrictMap.TERMINAL).is(WorkshopContent.TERMINAL.get()));}
    static String validate(ServerLevel level,boolean bound){return validate(level,bound,false);}
    static String validate(ServerLevel level,boolean bound,boolean metro){
        for(int x=MIN_X;x<=MAX_X;x+=16)for(int z=MIN_Z;z<=MAX_Z;z+=16)
            if(!level.hasChunkAt(new BlockPos(x,65,z)))return "Chunk urbano no cargado: "+x+","+z;
        if(!level.getBlockState(new BlockPos(48,64,144)).is(Blocks.LODESTONE))return "Falta el módulo urban_build.";
        for(var g:OUTER)if(!metro&&!level.getBlockState(g).is(Blocks.IRON_BARS))return "Cierre físico ausente: "+g.toShortString();
        // Check a complete ring at head height, no hole through which a walking player can leave.
        for(int x=MIN_X;x<=MAX_X;x++)for(int z:new int[]{MIN_Z,MAX_Z})
            if(!(metro&&MetroDistrict.innerOpening(x,z))&&level.getBlockState(new BlockPos(x,66,z)).isAir())return "Cierre perimetral abierto: "+x+","+z;
        for(int z=MIN_Z;z<=MAX_Z;z++)for(int x:new int[]{MIN_X,MAX_X})
            if(!(metro&&MetroDistrict.innerOpening(x,z))&&level.getBlockState(new BlockPos(x,66,z)).isAir())return "Cierre perimetral abierto: "+x+","+z;
        var start=new BlockPos(48,65,96);var distance=new HashMap<BlockPos,Integer>();var q=new ArrayDeque<BlockPos>();
        if(!DistrictMap.walkable(level,start))return "Núcleo no transitable";
        q.add(start);distance.put(start,0);
        while(!q.isEmpty()){
            var p=q.remove();int d=distance.get(p);
            for(var dir:Direction.Plane.HORIZONTAL){var next=p.relative(dir);if(!horizontal(next.getX(),next.getZ())||distance.containsKey(next)||!DistrictMap.walkable(level,next))continue;distance.put(next,d+1);q.add(next);}
        }
        for(var k:UrbanEvents.Kind.values())if(!UrbanEvents.physical(level,k))return "Terminal de turno ausente: "+k.area;
        for(var m:recoveryMarkers()){
            var state=level.getBlockState(m.pos());if(!state.is(bound?m.replacement():m.vanilla()))return "Nodo urbano ausente: "+m.pos().toShortString();
            if(java.util.stream.Stream.of(m.pos().north(),m.pos().south(),m.pos().east(),m.pos().west()).noneMatch(distance::containsKey))return "Nodo urbano sin acceso: "+m.pos().toShortString();
        }
        for(var site:SITES)if(distance.getOrDefault(site.pos(),0)<60)return "Recorrido urbano ausente o demasiado corto: "+site.label();
        for(var gate:GATES)if(!distance.containsKey(gate))return "Control sin recorrido: "+gate.toShortString();
        if(distance.size()<30000)return "Superficie conectada insuficiente: "+distance.size();
        return null;
    }
    static LinkMissionGuide.Objective objective(String id){
        if(id==null)return null;
        for(var s:SITES)if(id.equals(LinkPublicDirectory.PREFIX+"URBAN_"+s.id()))return new LinkMissionGuide.Objective(id,s.label(),s.detail(),s.pos(),-1,"");
        return null;
    }
    static List<LinkPhoneView.Row> directory(WorkshopLedger l,double x,double y,double z,String tracking){
        if(!l.urbanEnabled())return List.of();
        return SITES.stream().map(s->{var o=objective(LinkPublicDirectory.PREFIX+"URBAN_"+s.id());return new LinkPhoneView.Row(o.id(),"place",o.title(),LinkTracking.detail3d(o,x,y,z),o.action()+" · "+o.target().toShortString(),false,false,o.id().equals(tracking)?"TRACKED":"");}).toList();
    }
    static BlockPos nearestGate(Vec3 pos){return GATES.stream().min(java.util.Comparator.comparingDouble(p->Vec3.atBottomCenterOf(p).distanceToSqr(pos))).orElseThrow();}
    static boolean outside(Vec3 p){return !horizontal(p.x,p.z)||p.y<46||p.y>=110;}
    static void enforce(ServerPlayer p,ServerLevel world,WorkshopLedger l){
        if(!l.urbanEnabled()||AlphaAdmission.maintenanceOperator(p)||!p.isAlive())return;
        boolean dimension=p.serverLevel()!=world;
        boolean outside=l.metroEnabled()?MetroDistrict.outside(p.position()):outside(p.position());
        if(!dimension&&!outside)return;
        // Void fall / dimension return is safety recovery, not a simulated crime.
        boolean crossing=!dimension&&p.getY()>=64&&!(l.metroEnabled()?MetroDistrict.horizontal(p.getX(),p.getZ()):horizontal(p.getX(),p.getZ()));
        var target=crossing?(l.metroEnabled()?MetroDistrict.nearestGate(p.position()):nearestGate(p.position())):AlphaWorldRules.spawn(l);
        if(!world.hasChunkAt(target)||!DistrictMap.walkable(world,target))target=AlphaWorldRules.spawn(l);
        if(crossing&&l.security.record(p.getUUID(),l.activeTicks())){
            l.factionPenalty(p.getUUID(),FactionAffinity.Faction.MILITECH,4);l.setDirty();
        }
        RecoveryWork.release(p.getUUID());p.stopRiding();
        p.teleportTo(world,target.getX()+.5,target.getY(),target.getZ()+.5,p.getYRot(),p.getXRot());p.fallDistance=0;
        p.displayClientMessage(Component.literal(crossing?"MILITECH · Cruce no autorizado. Registro de infracción y retorno al control.":"RED DEL DISTRITO · Traslado de seguridad al núcleo."),true);
    }
}
