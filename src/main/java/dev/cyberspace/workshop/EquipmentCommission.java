package dev.cyberspace.workshop;

import dev.cyberspace.core.CombatRules.Weapon;
import dev.cyberspace.core.WeaponProgression;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;

/** Taro's paid fabrication service, sharing the actual workshop with profession orders. */
final class EquipmentCommission {
    private EquipmentCommission(){}
    private record Work(UUID owner,Weapon weapon,long last,int elapsed){}
    private static final Map<ServerLevel,Work> jobs=new IdentityHashMap<>();
    static boolean busy(ServerLevel level){return jobs.containsKey(level);}
    static int start(ServerPlayer p,Weapon w){
        var level=p.serverLevel();var l=WorkshopLedger.get(level);var id=p.getUUID();
        if(!MechanicService.accessible(p,l)||MechanicService.busy(level)||busy(level))return msg(p,"Banco no disponible. Consulta a Taro en horario de atención.",false);
        if(w==null||!WeaponProgression.mayCommission(w,DistrictTalents.level(l,id),l.combat.blueprint(id,w),l.completedDistrictJobs(id)))return msg(p,"Servicio reservado a equipo común de T1–T3; requiere nivel y encargos del distrito.",false);
        if(!available(w))return msg(p,"El equipo no dispone de recurso externo aprobado.",false);
        if(l.credits(id)<WeaponProgression.commissionFee(w)||InventoryOps.count(p.getInventory(),36,WorkshopContent.SCRAP.get())<WeaponProgression.fabricationScrap(w)||InventoryOps.count(p.getInventory(),36,WorkshopContent.ELECTRONICS.get())<WeaponProgression.fabricationElectronics(w))return msg(p,"Faltan créditos o materiales personales.",false);
        jobs.put(level,new Work(id,w,level.getGameTime(),0));
        return msg(p,"Taro · servicio de taller · "+w.label+" · permanece aquí "+WeaponProgression.commissionTicks(w)/20+" s; pago sólo al entregar.",true);
    }
    static boolean available(Weapon w){
        return TaczCompatibility.lab()||TaczCompatibility.enabled()&&TaczCompatibility.selectedId(w)!=null&&TaczCompatibility.hasIndex(TaczCompatibility.selectedId(w))&&!w.melee();
    }
    static int cancel(ServerPlayer p){
        var job=jobs.get(p.serverLevel());
        if(job==null||!job.owner().equals(p.getUUID()))return msg(p,"No tienes un servicio en curso.",false);
        jobs.remove(p.serverLevel());return msg(p,"Servicio cancelado. No se han cobrado materiales ni créditos.",true);
    }
    static int status(ServerPlayer p){
        var job=jobs.get(p.serverLevel());
        if(job==null)return msg(p,"Sin servicio de fabricación en curso.",true);
        if(!job.owner().equals(p.getUUID()))return msg(p,"Banco ocupado por otro cliente.",true);
        return msg(p,"Taro · "+job.weapon().label+" · "+job.elapsed()*100/WeaponProgression.commissionTicks(job.weapon())+"%",true);
    }
    static void tick(ServerLevel level,WorkshopLedger l){
        var job=jobs.get(level);if(job==null)return;
        var p=level.getServer().getPlayerList().getPlayer(job.owner());long now=level.getGameTime();
        if(p==null||p.serverLevel()!=level||!MechanicService.accessible(p,l)||now-job.last()>1||MechanicService.busy(level)){
            jobs.remove(level);if(p!=null)msg(p,"Servicio interrumpido; no hubo cobro.",false);return;
        }
        if(now<=job.last())return;
        int elapsed=job.elapsed()+1,required=WeaponProgression.commissionTicks(job.weapon());
        if(elapsed<required){
            jobs.put(level,new Work(job.owner(),job.weapon(),now,elapsed));
            if(elapsed%20==0)p.displayClientMessage(Component.literal("Taro · "+elapsed*100/required+"%"),true);
            return;
        }
        jobs.remove(level);var w=job.weapon();var item=CombatArsenal.preferred(w);
        if(!item.isEmpty())WeaponQuality.write(item,w,WeaponProgression.base(w).number);
        var result=l.commission(job.owner(),p.getInventory(),36,w,item);
        msg(p,result==WorkshopLedger.CommissionResult.OK?"Entrega completada · "+w.label+" · "+WeaponProgression.commissionFee(w)+" cr pagados.":"Servicio no liquidado: "+result+" · sin cobro.",result==WorkshopLedger.CommissionResult.OK);
    }
    static void pause(ServerLevel level){jobs.remove(level);}
    static void clear(){jobs.clear();}
    private static int msg(ServerPlayer p,String text,boolean ok){p.sendSystemMessage(Component.literal(text));return ok?1:0;}
}
