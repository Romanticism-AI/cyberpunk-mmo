package dev.cyberspace.workshop;

import java.util.List;
import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import dev.cyberspace.core.CombatRules.Weapon;

/** Satellite services share existing ledgers; no second copy of municipal stocks. */
final class MetroLife {
    private MetroLife(){}
    record Residence(int x,int z,int first,int floors,String label){}
    static final List<Residence> HOMES=List.of(new Residence(-192,-64,21,6,"LB"),new Residence(-320,-192,45,1,"BP"),new Residence(448,0,49,1,"PS"));
    static BlockPos p(int x,int z){return new BlockPos(x,65,z);}
    static final BlockPos FOOD=p(-160,-36),ARMORY=p(-160,-28),MARKET=p(-352,100);
    static final List<BlockPos> DESKS=List.of(p(-158,-32),p(-286,-160),p(482,32));
    static Residence residence(int id){return HOMES.stream().filter(h->id>=h.first&&id<h.first+4*h.floors).findFirst().orElse(null);}
    static String label(int id){var h=residence(id);return h==null?"?":h.label+"-"+(id-h.first+1);}
    static HousingService.Unit unit(int id){
        var h=residence(id);if(h==null)return null;int local=id-h.first,f=local/4,room=local%4;
        int bx=h.x+(room%2==0?16:48),bz=h.z+(room<2?14:52),y=70+f*5;
        return new HousingService.Unit(id,new BlockPos(bx,y,bz),new BlockPos(bx+3,y,bz-2),new BlockPos(bx,y,h.z+(room<2?20:44)));
    }
    static BlockPos reception(int id){var h=residence(id);return h==null?p(48,96):DESKS.get(HOMES.indexOf(h));}
    static boolean nearResidence(Vec3 pos){return HOMES.stream().anyMatch(h->within(pos,h));}
    static boolean nearUnit(Vec3 pos,int id){var h=residence(id);return h!=null&&within(pos,h);}
    static boolean within(Vec3 pos,Residence h){return pos.x>=h.x&&pos.x<h.x+64&&pos.z>=h.z&&pos.z<h.z+64&&pos.y>=65&&pos.y<101;}
    static boolean fixture(ServerLevel l,BlockPos p){return l.hasChunkAt(p)&&l.getBlockState(p).is(Blocks.LODESTONE);}
    static boolean at(ServerPlayer player,BlockPos p){
        var level=player.serverLevel();var ledger=WorkshopLedger.get(level);
        return ledger.metroEnabled()&&ledger.alphaOpened()&&!ledger.metroProvisioning()&&DistrictTalentRuntime.eligible(player)&&fixture(level,p)&&RecoveryWork.visible(player,p,4.5);
    }
    static boolean atHousing(ServerPlayer p,int id){return at(p,reception(id))&&WorkshopLedger.get(p.serverLevel()).workHours();}
    static boolean atArmory(ServerPlayer p){return at(p,ARMORY)&&WorkshopLedger.get(p.serverLevel()).workHours()&&!WorkshopLedger.get(p.serverLevel()).security.flagged(p.getUUID(),WorkshopLedger.get(p.serverLevel()).activeTicks());}
    static String validate(ServerLevel level,boolean bound){
        var sites=new ArrayList<>(DESKS);sites.addAll(List.of(FOOD,ARMORY,MARKET));
        for(var site:MetroCrime.Site.values())sites.add(site.pos);
        for(var pos:sites)if(!fixture(level,pos))return "Falta puesto V8: "+pos.toShortString();
        for(int id=21;id<=HousingService.MAX;id++){
            var u=unit(id);
            if(!HousingService.ready(level,u)||!DistrictMap.walkable(level,u.entrance())||!bound&&!HousingService.allocatable(level,u))return "Vivienda V8 incompleta: "+label(id);
        }
        return null;
    }
    static int execute(ServerPlayer p,String action,String item){
        var l=WorkshopLedger.get(p.serverLevel());var id=p.getUUID();
        if(!l.metroEnabled()||!DistrictTalentRuntime.eligible(p))return say(p,"Servicios metropolitanos no disponibles.",false);
        switch(action){
            case "food" -> {if(!at(p,FOOD))return say(p,"Acércate al dispensario de Los Bloques.",false);
                var r=l.buyRation(id,p.getInventory(),36);return say(p,"Comedor satélite · "+r,r==WorkshopLedger.Trade.BOUGHT);}
            case "market" -> {if(!at(p,MARKET)||!l.workHours())return say(p,"Acércate a Calderas durante el turno.",false);
                var selected=switch(item){case "scrap"->WorkshopContent.SCRAP.get();case "electronics"->WorkshopContent.ELECTRONICS.get();case "repair"->WorkshopContent.REPAIR_KIT.get();default->null;};
                if(selected==null)return say(p,"/district metro market scrap|electronics|repair · compra del inventario comercial compartido.",true);
                var r=l.buyMaterial(id,p.getInventory(),36,selected);return say(p,"Mercado · "+r,r==WorkshopLedger.Trade.BOUGHT);}
            case "sell" -> {if(!at(p,MARKET)||!l.workHours())return say(p,"Acércate a Calderas durante el turno.",false);
                var r=l.sell(id,p.getInventory(),36,p.getMainHandItem().getItem());return say(p,"Mercado · "+r,r==WorkshopLedger.Trade.SOLD);}
            case "armory" -> {if(!atArmory(p))return say(p,"Armería de Los Bloques: horario de trabajo, sin alerta activa.",false);
                if(item.isBlank())return say(p,"Encargos de equipo: "+java.util.Arrays.stream(Weapon.values()).map(w->w.id).toList()+" · /district metro armory <id>. Planos, materiales, nivel y precio del taller.",true);
                var w=java.util.Arrays.stream(Weapon.values()).filter(v->v.id.equals(item)).findFirst().orElse(null);
                return EquipmentCommission.start(p,w);}
            case "raid" -> {
                for(var site:MetroCrime.Site.values())if(at(p,site.pos)){
                    boolean ok=l.metroTheft(id,p.getInventory(),36,site);
                    return say(p,ok?"Mercancía sustraída. El distrito pierde existencias; Militech registra la infracción.":"Sin oportunidad: turno nocturno, stock, espacio y cupos requeridos.",ok);
                }
                return say(p,"No hay depósito accesible aquí.",false);}
            default -> {return say(p,"/district metro food|market|sell|armory|raid · requiere presencia física. Viviendas: /district housing y /district rent <unidad>.",true);}
        }
    }
    record Address(String key,String label,BlockPos marker,String detail){}
    static final List<Address> ADDRESSES=List.of(
        new Address("MEGA_RENT","Los Bloques · administración",DESKS.get(0),"24 unidades privadas · /district rent 21–44"),
        new Address("MEGA_FOOD","Los Bloques · comedor",FOOD,"Dispensario · /district metro food"),
        new Address("MEGA_ARMORY","Los Bloques · armería",ARMORY,"Encargos de equipo · /district metro armory"),
        new Address("CALDERAS_TRADE","Calderas · comercio",MARKET,"Compra y venta · /district metro market|sell"),
        new Address("BP_RENT","Bajo Puente · viviendas",DESKS.get(1),"4 unidades · /district rent 45–48"),
        new Address("PS_RENT","Puerto Seco · viviendas",DESKS.get(2),"4 unidades · /district rent 49–52"));
    static LinkMissionGuide.Objective objective(String id){
        for(var a:ADDRESSES)if((LinkPublicDirectory.PREFIX+a.key).equals(id))return new LinkMissionGuide.Objective(id,a.label,a.detail,a.marker,-1,"");
        return null;
    }
    static List<LinkPhoneView.Row> directory(WorkshopLedger l,double x,double y,double z,String tracking){
        if(!l.metroEnabled())return List.of();
        return ADDRESSES.stream().map(a->{var o=objective(LinkPublicDirectory.PREFIX+a.key);return new LinkPhoneView.Row(o.id(),"place",o.title(),LinkTracking.detail3d(o,x,y,z),o.action(),false,false,o.id().equals(tracking)?"TRACKED":"");}).toList();
    }
    private static int say(ServerPlayer p,String text,boolean ok){p.sendSystemMessage(Component.literal(text));return ok?1:0;}
}
