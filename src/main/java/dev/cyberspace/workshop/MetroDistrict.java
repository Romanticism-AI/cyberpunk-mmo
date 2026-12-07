package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Runtime adapter for the independently authored V7 map. Explicit activation, no chunk tickets. */
final class MetroDistrict {
    static final int MIN_X=-448,MAX_X=575,MIN_Z=-256,MAX_Z=511;
    static final BlockPos COMPLETE=new BlockPos(49,64,145);
    record Site(String id,String title,BlockPos pos,String detail){}
    static BlockPos p(int x,int z){return new BlockPos(x,65,z);}
    static final List<Site> SITES=List.of(
        new Site("RESERVOIR","Reservorio",p(32,-160),"Distribución de agua · turno de abastecimiento."),
        new Site("RESIDENTIAL","Los Bloques",p(-160,-32),"Megacomplejo residencial · administración, comedor y armería."),
        new Site("EXCHANGE","Mercado de las Calderas",p(-352,96),"Abastecimiento nocturno de alimentos."),
        new Site("SUMP","Sumidero",p(-288,352),"Recuperación de chatarra y cámaras bajas."),
        new Site("WASTE","Vertedero de Escorias",p(32,416),"Recuperación de chatarra."),
        new Site("WORKS","Fundición Este",p(352,288),"Turno de repuestos y componentes."),
        new Site("DOCKS","Puerto Seco",p(480,32),"Recuperación de componentes."),
        new Site("CORPORATE","Cordón Corporativo",p(288,-160),"Recuperación de componentes; recinto industrial."),
        new Site("CLINIC","Bajo Puente",p(-288,-160),"Refugio, vivienda y clínica de barrio con stock compartido."));
    static final List<BlockPos> GATES=List.of(p(48,-248),p(48,503),p(-440,96),p(567,144));
    static final List<BlockPos> OUTER=List.of(p(48,-256),p(48,511),p(-448,96),p(575,144));
    static final List<BlockPos> INNER=List.of(p(48,0),p(48,223),p(-64,96),p(191,144));
    private MetroDistrict(){}
    static List<DistrictMap.Marker> markers(){
        var m=new ArrayList<DistrictMap.Marker>();
        for(var pos:List.of(p(-282,358),p(38,422),p(-346,102),p(38,-154),p(-350,90),p(-346,90),p(-282,346),p(-218,346),p(38,410),p(102,422),p(358,282),p(294,282)))
            m.add(new DistrictMap.Marker(pos,Blocks.RAW_IRON_BLOCK,WorkshopContent.SCRAP_NODE.get()));
        for(var pos:List.of(p(486,38),p(294,-154),p(358,294),p(-218,358),p(486,26),p(422,38),p(422,26),p(294,-166),p(358,-154),p(358,-166),p(350,282),p(38,-166)))
            m.add(new DistrictMap.Marker(pos,Blocks.REDSTONE_BLOCK,WorkshopContent.ELECTRONICS_NODE.get()));
        return List.copyOf(m);
    }
    static boolean horizontal(double x,double z){return x>=MIN_X&&x<MAX_X+1&&z>=MIN_Z&&z<MAX_Z+1;}
    static boolean outside(Vec3 v){return !horizontal(v.x,v.z)||v.y<46||v.y>=116;}
    static boolean protectedBlock(BlockPos pos){return horizontal(pos.getX(),pos.getZ())&&pos.getY()>=46&&pos.getY()<=116;}
    static boolean innerOpening(int x,int z){
        return (z==0||z==223)&&Math.abs(x-48)<=2 || x==-64&&Math.abs(z-96)<=2 || x==191&&Math.abs(z-144)<=2;
    }
    static BlockPos nearestGate(Vec3 v){return GATES.stream().min(java.util.Comparator.comparingDouble(pos->Vec3.atBottomCenterOf(pos).distanceToSqr(v))).orElseThrow();}
    static boolean completionMarker(ServerLevel level){return level.hasChunkAt(COMPLETE)&&level.getBlockState(COMPLETE).is(Blocks.EMERALD_BLOCK);}
    static BlockPos eventApproach(UrbanEvents.Kind k){return switch(k){case WATER->p(32,-160);case FOOD->p(-352,96);case INDUSTRY->p(352,288);};}
    static BlockPos eventTerminal(UrbanEvents.Kind k){return eventApproach(k).east(2);}
    static String eventArea(UrbanEvents.Kind k){return switch(k){case WATER->"Reservorio";case FOOD->"Mercado de las Calderas";case INDUSTRY->"Fundición Este";};}
    static LinkMissionGuide.Objective objective(String id){
        if(id==null)return null;
        for(var s:SITES)if(id.equals(LinkPublicDirectory.PREFIX+"METRO_"+s.id()))return new LinkMissionGuide.Objective(id,s.title(),s.detail(),s.pos(),-1,"");
        return null;
    }
    static List<LinkPhoneView.Row> directory(WorkshopLedger l,double x,double y,double z,String tracking){
        if(!l.metroEnabled())return List.of();
        return SITES.stream().map(s->{var o=objective(LinkPublicDirectory.PREFIX+"METRO_"+s.id());return new LinkPhoneView.Row(o.id(),"place",o.title(),LinkTracking.detail3d(o,x,y,z),MetroAtlas.description(s.id())+" · "+o.target().toShortString(),false,false,o.id().equals(tracking)?"TRACKED":"");}).toList();
    }
    static String validate(ServerLevel level,boolean bound){
        if(!completionMarker(level))return "Falta el marcador de finalización V7.";
        var life=MetroLife.validate(level,bound);if(life!=null)return life;
        for(var site:SITES)if(!DistrictMap.walkable(level,site.pos()))return "Sector no cargado o bloqueado: "+site.title();
        for(var g:GATES)if(!DistrictMap.walkable(level,g))return "Control exterior no cargado o bloqueado: "+g.toShortString();
        for(var g:OUTER)if(!level.hasChunkAt(g)||!level.getBlockState(g.above()).is(Blocks.IRON_BARS))return "Reja exterior ausente: "+g.toShortString();
        for(var g:INNER)if(!DistrictMap.walkable(level,g))return "Conector interior no transitable: "+g.toShortString();
        for(var k:UrbanEvents.Kind.values())if(!UrbanEvents.physical(level,k,true))return "Terminal V7 ausente: "+eventArea(k);
        for(var m:markers()){
            if(!level.hasChunkAt(m.pos())||!level.getBlockState(m.pos()).is(bound?m.replacement():m.vanilla()))return "Nodo V7 ausente o descargado: "+m.pos().toShortString();
            if(java.util.stream.Stream.of(m.pos().north(),m.pos().south(),m.pos().east(),m.pos().west()).noneMatch(pos->DistrictMap.walkable(level,pos)))return "Nodo sin acceso: "+m.pos().toShortString();
        }
        return null;
    }
    static boolean tier2(BlockPos pos,boolean electronic){return (electronic?List.of(p(294,-154),p(358,-154),p(486,38)):List.of(p(38,422),p(102,422),p(-218,346))).contains(pos);}
    static int prepare(CommandSourceStack source){
        var world=source.getLevel();var l=WorkshopLedger.get(world);
        if(world!=source.getServer().overworld()||source.getServer().getPlayerList().getPlayers().stream().anyMatch(pl->!AlphaAdmission.maintenanceOperator(pl))||!l.beginMetro())
            return fail(source,"V7 exige alfa urbana cerrada, nueva y sin jugadores.");
        source.sendSuccess(()->Component.literal("V7 · Instalación en curso. Acceso de supervivencia bloqueado hasta metro_activate."),true);return 1;
    }
    static int activate(CommandSourceStack source){
        var world=source.getLevel();var l=WorkshopLedger.get(world);
        if(world!=source.getServer().overworld()||!l.alphaInstalled()||!l.urbanEnabled()||l.alphaOpened()||l.metroEnabled()||!l.metroProvisioning()||l.activeTicks()!=0)
            return fail(source,"V7 requiere alfa urbana cerrada y nueva.");
        if(source.getServer().getPlayerList().getPlayers().stream().anyMatch(pl->!AlphaAdmission.maintenanceOperator(pl)))return fail(source,"No debe haber jugadores en supervivencia.");
        var error=validate(world,false);if(error!=null)return fail(source,error);
        var changed=new LinkedHashMap<BlockPos,BlockState>();
        for(var m:markers()){
            var previous=world.getBlockState(m.pos());
            if(!world.setBlockAndUpdate(m.pos(),m.replacement().defaultBlockState())){
                changed.forEach(world::setBlockAndUpdate);return fail(source,"Falló la vinculación del nodo "+m.pos().toShortString());
            }
            changed.put(m.pos(),previous);
        }
        l.enableMetro();AlphaWorldRules.configure(world);
        source.sendSuccess(()->Component.literal("V7 · 9 sectores, 24 nodos y 3 turnos vinculados. Retira tickets de instalación antes de abrir la alfa."),true);
        return 1;
    }
    static int verifyClosed(CommandSourceStack source){
        var world=source.getLevel();var l=WorkshopLedger.get(world);
        if(source.getEntity()!=null||world!=source.getServer().overworld()||!l.metroEnabled()||l.metroProvisioning()||l.alphaOpened()||l.activeTicks()!=0||!source.getServer().getPlayerList().getPlayers().isEmpty())
            return fail(source,"ND_METRO_FAIL: invalid closed state");
        var error=validate(world,true);
        if(error!=null)return fail(source,"ND_METRO_FAIL: "+error);
        source.sendSuccess(()->Component.literal("ND_METRO_PASS sites=9 nodes=24 events=3 gates=4"),false);return 1;
    }
    private static int fail(CommandSourceStack s,String message){s.sendFailure(Component.literal(message));return 0;}
}
