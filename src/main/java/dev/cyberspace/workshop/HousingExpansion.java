package dev.cyberspace.workshop;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class HousingExpansion {
    static final AABB AREA=new AABB(4,64,43,58,91,64);
    static final BlockPos MARKER=new BlockPos(30,65,60);
    static final int RESIDENTS=4;
    private static final String[] NAMES={"Inés","Rui","Nika","Dante"};
    static HousingService.Unit residentUnit(int i){
        int x=i<2?4:34;boolean west=i%2==0;return new HousingService.Unit(-1-i,new BlockPos(x+(west?4:19),70,49),new BlockPos(x+(west?6:17),70,48),new BlockPos(x+(west?10:13),70,56));
    }
    static boolean residentFixture(BlockPos p){for(int i=0;i<RESIDENTS;i++){var u=residentUnit(i);if(p.equals(u.bed())||p.equals(u.bed().north())||p.equals(u.storage()))return true;}return false;}
    private static String residentId(int i){return "RES-"+i;}
    private static int index(String id){for(int i=0;i<RESIDENTS;i++)if(residentId(i).equals(id))return i;return -1;}
    public static boolean canonical(dev.cyberspace.game.StreetNpc n){
        if(!(n.level() instanceof net.minecraft.server.level.ServerLevel level)||level!=level.getServer().overworld())return false;
        var w=WorkshopLedger.get(level);int i=index(n.districtIdentity());
        return w.housingExpansion()&&i>=0&&n.getUUID().equals(w.residentialNpc[i]);
    }
    public static boolean interact(dev.cyberspace.game.StreetNpc n,net.minecraft.server.level.ServerPlayer p){
        if(index(n.districtIdentity())<0)return false;
        if(canonical(n))p.sendSystemMessage(Component.literal(n.getName().getString()+" · "+(WorkshopLedger.get(p.serverLevel()).phase()==0?"Todavía es temprano.":"La renta no espera a nadie.")));return true;
    }
    static void step(net.minecraft.server.level.ServerLevel level,WorkshopLedger w){
        if(!w.housingExpansion()||!level.players().stream().anyMatch(p->AREA.contains(p.position())))return;
        for(int i=0;i<RESIDENTS;i++){
            var u=residentUnit(i);var home=u.bed().south();var hall=u.entrance();var destination=w.phase()==0||w.phase()==3?home:hall;
            if(!HousingService.ready(level,u)||!level.isPositionEntityTicking(home)||!level.isPositionEntityTicking(hall))continue;
            var id=w.residentialNpc[i];
            if(id==null){
                var n=dev.cyberspace.Cyberspace.NPC.get().create(level);if(n==null)continue;
                n.assignResidence(residentId(i),NAMES[i]);n.moveTo(home.getX()+.5,home.getY(),home.getZ()+.5,0,0);
                if(level.addFreshEntity(n)){w.residentialNpc[i]=n.getUUID();w.residentSeen[i]=w.activeTicks();w.setDirty();}
            }else if(level.getEntity(id) instanceof dev.cyberspace.game.StreetNpc n&&n.isAlive()){
                w.residentSeen[i]=w.activeTicks();
                if(n.position().distanceToSqr(Vec3.atBottomCenterOf(destination))<1)n.getNavigation().stop();
                else n.getNavigation().moveTo(destination.getX()+.5,destination.getY(),destination.getZ()+.5,.85);
            }else if(w.activeTicks()-w.residentSeen[i]>=2400){w.residentialNpc[i]=null;w.setDirty();}
        }
    }
    static boolean contains(WorkshopLedger l,Vec3 p){return l.housingExpansion()&&AREA.contains(p);}
    static int bind(CommandSourceStack source){
        var level=source.getLevel();var l=WorkshopLedger.get(level);
        if(level!=source.getServer().overworld()||!l.mapBound()||l.housingExpansion()||!level.hasChunkAt(MARKER)||!level.getBlockState(MARKER).is(Blocks.LODESTONE))return fail(source,"Construye H02/H03 con su función, en distrito vinculado.");
        for(int id=9;id<=HousingService.LAST;id++)if(!HousingService.ready(level,HousingService.unit(id))||!DistrictMap.walkable(level,HousingService.unit(id).entrance()))return fail(source,"Unidad incompleta: "+HousingService.label(id));
        for(int x:new int[]{4,34})for(int y=65;y<=85;y++)if(!level.hasChunkAt(new BlockPos(x+11,y,46))||!level.getBlockState(new BlockPos(x+11,y,46)).is(Blocks.LADDER))return fail(source,"Escalera residencial incompleta.");
        for(int i=0;i<RESIDENTS;i++)if(!HousingService.ready(level,residentUnit(i))||!DistrictMap.walkable(level,residentUnit(i).bed().south()))return fail(source,"Vivienda NPC incompleta.");
        l.enableHousingExpansion();source.sendSuccess(()->Component.literal("H02/H03 habilitados: 12 departamentos adicionales para jugadores, cuatro reservados para NPC."),true);return 1;
    }
    private static int fail(CommandSourceStack s,String message){s.sendFailure(Component.literal(message));return 0;}
}
