package dev.cyberspace.workshop;

import java.util.*;
import java.util.function.IntPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import static dev.cyberspace.workshop.DialogueView.*;

/** One canonical nearby worker and one short-lived, rotating quote per player. */
final class DialogueService{
    private DialogueService(){}
    static Speaker speaker(WorkerNpc.Role r){try{return Speaker.valueOf(r.name());}catch(IllegalArgumentException ex){return null;}}
    static boolean nearby(ServerPlayer p,WorkerNpc npc,WorkshopLedger l){
        if(p.serverLevel()!=p.serverLevel().getServer().overworld()||!p.isAlive()||p.isCreative()||p.isSpectator()||!l.mapBound()||npc==null||npc.level()!=p.serverLevel()||!npc.isAlive()||speaker(npc.role())==null||p.distanceToSqr(npc)>16||!p.hasLineOfSight(npc))return false;
        return WorkerCycle.unique(WorkerCycle.inhabitants(p.serverLevel(),l)).get(npc.role())==npc;
    }
    private static BlockPos station(WorkerNpc.Role role,WorkshopLedger l){
        var g=WorkerCycle.Layout.district();return switch(role){
            case MARA->g.fixer();case NELA->g.merchant();case TARO->g.mechanic();
            case IVO->g.food();case VERA->g.reception();case ADA->l.phase()==1?g.assistant():g.dispatch();default->g.origin();
        };
    }
    static boolean serving(ServerPlayer p,WorkerNpc npc,WorkshopLedger l){
        var pos=station(npc.role(),l);
        return l.workHours()&&!npc.panicked(l.activeTicks())&&WorkerCycle.at(npc,pos)&&p.position().distanceToSqr(Vec3.atBottomCenterOf(pos))<=16;
    }
    static DialogueView build(WorkshopLedger l,UUID player,Speaker s,boolean open,UUID token,IntPredicate ready){
        int funds=l.credits(player);var rows=new ArrayList<Option>();
        var contact=switch(s){case MARA->ContactStanding.Contact.MARA;case NELA->ContactStanding.Contact.NELA;case TARO->ContactStanding.Contact.TARO;default->null;};
        int trust=contact==null?0:l.contact(player,contact).points();
        switch(s){
            case MARA->{
                rows.add(new Option(Action.MISSIONS,0,0,Reason.AVAILABLE));rows.add(new Option(Action.PROFILE,0,0,Reason.AVAILABLE));
                if(player.equals(l.owner())){
                    rows.add(new Option(Action.SUPPLY_DELIVER,0,0,open?Reason.AVAILABLE:Reason.CLOSED));
                    rows.add(new Option(Action.SUPPLY_CANCEL,0,0,open?Reason.AVAILABLE:Reason.CLOSED));
                }else rows.add(new Option(Action.SUPPLY_ACCEPT,0,0,!open?Reason.CLOSED:l.published()&&l.available()?Reason.AVAILABLE:Reason.UNAVAILABLE));
            }
            case NELA->{
                rows.add(new Option(Action.MISSIONS,0,0,Reason.AVAILABLE));
                buy(rows,Action.BUY_SCRAP,10,l.merchantScrap()-l.reservedMerchantScrap(),funds,open);
                buy(rows,Action.BUY_ELECTRONICS,28,l.merchantElectronics(),funds,open);
                buy(rows,Action.BUY_KIT,55,l.merchantKits(),funds,open);
            }
            case TARO,ADA->{rows.add(new Option(Action.MISSIONS,0,0,Reason.AVAILABLE));rows.add(new Option(Action.PROFILE,0,0,Reason.AVAILABLE));}
            case IVO->buy(rows,Action.BUY_RATION,5,l.rations(),funds,open);
            case VERA->{
                for(int i=5;i<=8;i++){
                    var action=Action.valueOf("RENT_0"+i);
                    var reason=l.home(player)==i?Reason.OWNED:!open?Reason.CLOSED:l.home(player)!=0||l.occupant(i)!=null||!ready.test(i)?Reason.UNAVAILABLE:funds<WorkshopLedger.RENT?Reason.NO_FUNDS:Reason.AVAILABLE;
                    rows.add(new Option(action,WorkshopLedger.RENT,0,reason));
                }
            }
        }
        return new DialogueView(token,s,open,funds,trust,rows);
    }
    private static void buy(List<Option> rows,Action a,int price,int stock,int funds,boolean open){rows.add(new Option(a,price,Math.max(0,Math.min(64,stock)),DialogueView.purchase(open,stock,funds,price)));}
    static DialogueView view(ServerPlayer p,WorkerNpc npc,WorkshopLedger l,UUID token){
        return build(l,p.getUUID(),speaker(npc.role()),serving(p,npc,l),token,id->HousingService.ready(p.serverLevel(),HousingService.unit(id)));
    }
    static void execute(ServerPlayer p,WorkshopLedger l,Action action){
        var id=p.getUUID();var inv=p.getInventory();
        switch(action){
            case MISSIONS->MissionNet.open(p);
            case PROFILE->ProfessionNet.open(p);
            case SUPPLY_ACCEPT,SUPPLY_DELIVER,SUPPLY_CANCEL->{
                var result=switch(action){case SUPPLY_ACCEPT->l.accept(id);case SUPPLY_DELIVER->l.deliver(id,inv,36);default->l.cancel(id);};
                p.sendSystemMessage(Component.translatable("workshop.cyberspace.contract."+result.name().toLowerCase(Locale.ROOT)));
            }
            case BUY_SCRAP,BUY_ELECTRONICS,BUY_KIT,BUY_RATION->{
                var result=action==Action.BUY_RATION?l.buyRation(id,inv,36):l.buyMaterial(id,inv,36,switch(action){case BUY_SCRAP->WorkshopContent.SCRAP.get();case BUY_ELECTRONICS->WorkshopContent.ELECTRONICS.get();default->WorkshopContent.REPAIR_KIT.get();});
                p.sendSystemMessage(Component.translatable("workshop.cyberspace.trade."+result.name().toLowerCase(Locale.ROOT)));
            }
            case RENT_05,RENT_06,RENT_07,RENT_08->HousingService.rent(p,Integer.parseInt(action.name().substring(5)));
        }
    }
}
