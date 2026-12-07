package dev.cyberspace.workshop;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Continuous physical work, with revalidation at completion and no item consumption on interruption. */
final class MetroSortingService {
    private record Work(UUID owner,MetroSorting.Mode mode,long last,int elapsed,int slot,ItemStack tool){}
    private static final Map<ServerLevel,Work> work=new IdentityHashMap<>();
    static int execute(ServerPlayer p,String action){
        var level=p.serverLevel();var l=WorkshopLedger.get(level);var id=p.getUUID();var m=l.metroSorting;
        if(!l.metroEnabled()||!DistrictTalentRuntime.eligible(p))return msg(p,"Red cerrada.",false);
        if(action==null||action.isBlank()||action.equals("status"))return msg(p,m.status(l.activeTicks())+" · /district metro sorting inspect|materials|install|clean_ch|clean_el|select_ch|select_el",true);
        if(action.equals("inspect")||action.equals("materials")){
            if(!MetroLife.staffed(p,MetroSorting.DESK))return msg(p,"Visita a Vesta durante el turno.",false);
            boolean ok=action.equals("inspect")?l.inspectSorting(id):l.buySortingMaterials(id,p.getInventory(),36);
            return msg(p,ok?m.status(l.activeTicks()):"Faltan oficio, etapa, materiales, caja o cupo.",ok);
        }
        var mode=MetroSorting.Mode.parse(action);boolean install=action.equals("install");
        if(!install&&mode==null)return msg(p,"Acción no reconocida.",false);
        var w=new Work(id,mode,level.getGameTime(),0,p.getInventory().selected,p.getMainHandItem().copy());
        if(work.containsKey(level)||!eligible(p,l,w))return msg(p,"Banco ocupado o faltan acceso, herramientas, materiales, caja o cupo.",false);
        work.put(level,w);return msg(p,install?"Montaje iniciado. Permanece junto a Vesta durante 20 s.":"Tratamiento iniciado. Mantén el martillo T2 y la posición durante 15 s.",true);
    }
    private static boolean eligible(ServerPlayer p,WorkshopLedger l,Work w){
        if(w.mode==null)return MetroLife.staffed(p,MetroSorting.DESK)&&l.sortingInstallable(w.owner,p.getInventory(),36);
        var tool=p.getMainHandItem();
        return MetroLife.staffed(p,MetroSorting.BENCH)&&p.getInventory().selected==w.slot&&ItemStack.matches(tool,w.tool)&&RecoveryTiers.Tool.of(tool)==RecoveryTiers.Tool.CUTTER&&tool.getDamageValue()+MetroSorting.TOOL_WEAR<tool.getMaxDamage()&&l.sortingProcessable(w.owner,p.getInventory(),36,w.mode);
    }
    static void interact(ServerPlayer p,boolean desk,boolean confirm){
        var l=WorkshopLedger.get(p.serverLevel());var m=l.metroSorting;
        if(!confirm){execute(p,"status");return;}
        if(desk){execute(p,!m.surveyed()?"inspect":m.supplied()&&!m.purchased()?"materials":m.purchased()&&!m.open()?"install":"status");return;}
        execute(p,"status");
    }
    static void tick(ServerLevel level,WorkshopLedger l){
        var w=work.get(level);if(w==null)return;var p=level.getServer().getPlayerList().getPlayer(w.owner);long now=level.getGameTime();
        if(p==null||p.serverLevel()!=level||now-w.last>1||!eligible(p,l,w)){work.remove(level);if(p!=null)msg(p,"Trabajo interrumpido sin consumo ni pago.",false);return;}
        if(now<=w.last)return;
        int elapsed=w.elapsed+1,required=w.mode==null?MetroSorting.INSTALL_TICKS:MetroSorting.PROCESS_TICKS;
        if(elapsed>=required){
            work.remove(level);boolean ok=w.mode==null?l.installSorting(w.owner,p.getInventory(),36):l.processSorting(w.owner,p.getInventory(),36,w.mode);
            if(ok&&w.mode==null)MetroSorting.reconcile(level,true);
            if(ok&&w.mode!=null){var tool=p.getMainHandItem();tool.setDamageValue(tool.getDamageValue()+MetroSorting.TOOL_WEAR);}
            msg(p,ok?l.metroSorting.status(l.activeTicks()):"Trabajo rechazado sin consumo.",ok);
        }else{
            work.put(level,new Work(w.owner,w.mode,now,elapsed,w.slot,w.tool));
            if(elapsed%20==0)p.displayClientMessage(Component.literal("Cámara · "+elapsed*100/required+"%"),true);
        }
    }
    static void pause(ServerLevel level){work.remove(level);}
    private static int msg(ServerPlayer p,String s,boolean ok){p.sendSystemMessage(Component.literal(s));return ok?1:0;}
}
