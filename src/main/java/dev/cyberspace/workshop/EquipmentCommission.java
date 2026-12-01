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
        String blocked=reason(p,l,w,MechanicService.accessible(p,l));
        if(!blocked.isEmpty())return msg(p,blocked,false);
        jobs.put(level,new Work(id,w,level.getGameTime(),0));
        return msg(p,"Taro · servicio de taller · "+w.label+" · permanece aquí "+WeaponProgression.commissionTicks(w)/20+" s; pago sólo al entregar.",true);
    }
    static String reason(ServerPlayer p,WorkshopLedger l,Weapon w,boolean accessible){
        if(w==null)return "Equipo desconocido";
        var tier=WeaponProgression.base(w);var id=p.getUUID();
        if(w.sponsor()!=null||tier.number>3)return "Sólo fabricación especializada";
        if(!available(w))return "Recurso externo pendiente";
        if(DistrictTalents.level(l,id)<tier.level)return "Requiere nivel "+tier.level;
        if(l.completedDistrictJobs(id)<(tier.number-1)*3)return "Requiere "+(tier.number-1)*3+" trabajos";
        if(!l.combat.blueprint(id,w))return "Plano no disponible";
        if(!accessible)return "Taller fuera de alcance u horario";
        if(MechanicService.busy(p.serverLevel())||busy(p.serverLevel()))return "Banco ocupado";
        if(l.credits(id)<WeaponProgression.commissionFee(w))return "Créditos insuficientes";
        if(InventoryOps.count(p.getInventory(),36,WorkshopContent.SCRAP.get())<WeaponProgression.fabricationScrap(w)||InventoryOps.count(p.getInventory(),36,WorkshopContent.ELECTRONICS.get())<WeaponProgression.fabricationElectronics(w))return "Materiales insuficientes";
        var item=CombatArsenal.preferred(w);if(item.isEmpty())return "Recurso externo pendiente";
        WeaponQuality.write(item,w,tier.number);
        if(CombatArsenal.planCraft(p.getInventory(),36,item,1,WeaponProgression.fabricationScrap(w),WeaponProgression.fabricationElectronics(w))==null)return "Sin espacio para la entrega";
        return "";
    }
    static EquipmentNet.View view(ServerPlayer p){
        var l=WorkshopLedger.get(p.serverLevel());var id=p.getUUID();
        if(!MechanicService.accessible(p,l))return EquipmentNet.View.closed();
        var rows=new java.util.ArrayList<EquipmentNet.Offer>();
        for(var w:Weapon.values()){
            var t=WeaponProgression.base(w);
            rows.add(new EquipmentNet.Offer(w.id,w.label,w.technology().name(),t.number,t.level,Math.max(w.mechanicRank,t.rank),(t.number-1)*3,
                WeaponProgression.commissionFee(w),WeaponProgression.fabricationScrap(w),WeaponProgression.fabricationElectronics(w),WeaponProgression.commissionTicks(w)/20,available(w),reason(p,l,w,true)));
        }
        rows.sort(java.util.Comparator.comparingInt(EquipmentNet.Offer::tier).thenComparing(EquipmentNet.Offer::label));
        var job=jobs.get(p.serverLevel());boolean owned=job!=null&&job.owner().equals(id);
        return new EquipmentNet.View(true,l.credits(id),DistrictTalents.level(l,id),l.completedDistrictJobs(id),
            InventoryOps.count(p.getInventory(),36,WorkshopContent.SCRAP.get()),InventoryOps.count(p.getInventory(),36,WorkshopContent.ELECTRONICS.get()),
            owned?job.weapon().id:"",owned?job.elapsed()*100/WeaponProgression.commissionTicks(job.weapon()):0,busy(p.serverLevel())||MechanicService.busy(p.serverLevel()),java.util.List.copyOf(rows));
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
        if(result==WorkshopLedger.CommissionResult.OK)LinkPhoneNet.hud(p,"alert","Taro","Entrega completada. Consulta el recibo en District Link.");
        msg(p,result==WorkshopLedger.CommissionResult.OK?"Entrega completada · "+w.label+" · "+WeaponProgression.commissionFee(w)+" cr pagados.":"Servicio no liquidado: "+result+" · sin cobro.",result==WorkshopLedger.CommissionResult.OK);
    }
    static void pause(ServerLevel level){jobs.remove(level);}
    static void clear(){jobs.clear();}
    private static int msg(ServerPlayer p,String text,boolean ok){p.sendSystemMessage(Component.literal(text));return ok?1:0;}
}
