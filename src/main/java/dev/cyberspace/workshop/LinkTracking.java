package dev.cyberspace.workshop;

import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;

/** A session-local navigation preference, never a contract or world mutation. */
final class LinkTracking {
    private static final WeakHashMap<ServerPlayer,String> selected=new WeakHashMap<>();
    static String current(ServerPlayer p){return selected.getOrDefault(p,"");}
    static LinkMissionGuide.Objective resolve(WorkshopLedger ledger,UUID player,String id){
        if(id==null||id.isBlank())return null;
        return LinkMissionGuide.objectives(ledger,player).stream().filter(o->o.id().equals(id)).findFirst().orElse(null);
    }
    static LinkMissionGuide.Objective resolve(WorkshopLedger ledger,ServerPlayer p,String id){
        if(id==null||id.isBlank())return null;
        return LinkMissionGuide.objectives(ledger,p.getUUID(),p.getInventory(),36).stream().filter(o->o.id().equals(id)).findFirst().orElse(null);
    }
    static boolean choose(ServerPlayer p,WorkshopLedger ledger,String id){
        if(resolve(ledger,p,id)==null)return false;
        selected.put(p,id);return true;
    }
    static boolean chooseContact(ServerPlayer p,WorkshopLedger ledger,String contact){
        String id=LinkContactGuide.PREFIX+contact;
        if(LinkContactGuide.resolve(ledger,LinkPersonalData.get(p.serverLevel().getServer().overworld()),p.getUUID(),id)==null)return false;
        selected.put(p,id);return true;
    }
    static LinkMissionGuide.Objective personalHome(WorkshopLedger l,UUID owner,String id){
        if(!"home:own".equals(id)||owner==null||!l.mapBound())return null;
        var unit=HousingService.unit(l.home(owner));
        if(unit==null||!owner.equals(l.occupant(unit.id())))return null;
        return new LinkMissionGuide.Objective(id,"Tu vivienda · "+HousingService.label(unit.id()),"Entrada de tu unidad · usa escaleras y pasillos",unit.entrance(),-1,"");
    }
    static boolean choosePublic(ServerPlayer p,WorkshopLedger ledger,String id){
        if(LinkPublicDirectory.resolve(ledger,id)==null&&personalHome(ledger,p.getUUID(),id)==null
            &&!(StarterGuide.ID.equals(id)&&StarterGuide.resolve(ledger,p.getUUID(),p.getInventory(),36)!=null))return false;
        selected.put(p,id);return true;
    }
    static void clear(ServerPlayer p){
        if(selected.remove(p)!=null)LinkPhoneNet.hud(p,"clear","","");
    }
    static String detail(LinkMissionGuide.Objective objective,double x,double z){
        double dx=objective.target().getX()+.5-x,dz=objective.target().getZ()+.5-z;
        return Math.round(Math.hypot(dx,dz))+" bloques · "+LinkMissionGuide.direction(dx,dz);
    }
    static String detail3d(LinkMissionGuide.Objective o,double x,double y,double z){
        double dx=o.target().getX()+.5-x,dz=o.target().getZ()+.5-z,dy=o.target().getY()-y;
        long vertical=Math.round(Math.abs(dy));
        String horizontal=Math.hypot(dx,dz)<2&&vertical>=2?"Alineado en planta":detail(o,x,z);
        return horizontal+(vertical>=2?" · "+vertical+" bloques "+(dy>0?"arriba":"abajo"):"");
    }
    static void update(ServerPlayer p,WorkshopLedger ledger){
        String id=current(p);if(id.isEmpty())return;
        var objective=id.startsWith(LinkContactGuide.PREFIX)
            ?LinkContactGuide.resolve(ledger,LinkPersonalData.get(p.serverLevel().getServer().overworld()),p.getUUID(),id)
            :id.startsWith(LinkPublicDirectory.PREFIX)?LinkPublicDirectory.resolve(ledger,id):id.equals("home:own")?personalHome(ledger,p.getUUID(),id):StarterGuide.ID.equals(id)?StarterGuide.resolve(ledger,p.getUUID(),p.getInventory(),36):resolve(ledger,p,id);
        if(objective==null){clear(p);return;}
        LinkPhoneNet.hud(p,"track",objective.title(),detail3d(objective,p.getX(),p.getY(),p.getZ())+" · "+objective.action());
    }
}
