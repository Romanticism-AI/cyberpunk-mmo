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
    static boolean choose(ServerPlayer p,WorkshopLedger ledger,String id){
        if(resolve(ledger,p.getUUID(),id)==null)return false;
        selected.put(p,id);return true;
    }
    static boolean chooseContact(ServerPlayer p,WorkshopLedger ledger,String contact){
        String id=LinkContactGuide.PREFIX+contact;
        if(LinkContactGuide.resolve(ledger,LinkPersonalData.get(p.serverLevel().getServer().overworld()),p.getUUID(),id)==null)return false;
        selected.put(p,id);return true;
    }
    static boolean choosePublic(ServerPlayer p,WorkshopLedger ledger,String id){
        if(LinkPublicDirectory.resolve(ledger,id)==null)return false;
        selected.put(p,id);return true;
    }
    static void clear(ServerPlayer p){
        if(selected.remove(p)!=null)LinkPhoneNet.hud(p,"clear","","");
    }
    static String detail(LinkMissionGuide.Objective objective,double x,double z){
        double dx=objective.target().getX()+.5-x,dz=objective.target().getZ()+.5-z;
        return Math.round(Math.hypot(dx,dz))+" bloques · "+LinkMissionGuide.direction(dx,dz);
    }
    static void update(ServerPlayer p,WorkshopLedger ledger){
        String id=current(p);if(id.isEmpty())return;
        var objective=id.startsWith(LinkContactGuide.PREFIX)
            ?LinkContactGuide.resolve(ledger,LinkPersonalData.get(p.serverLevel().getServer().overworld()),p.getUUID(),id)
            :id.startsWith(LinkPublicDirectory.PREFIX)?LinkPublicDirectory.resolve(ledger,id):resolve(ledger,p.getUUID(),id);
        if(objective==null){clear(p);return;}
        LinkPhoneNet.hud(p,"track",objective.title(),detail(objective,p.getX(),p.getZ())+" · "+objective.action());
    }
}
