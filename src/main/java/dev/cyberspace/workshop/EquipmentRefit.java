package dev.cyberspace.workshop;

import dev.cyberspace.core.WeaponProgression;
import dev.cyberspace.core.CombatRules.Weapon;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerPlayer;
import java.util.UUID;
import java.util.ArrayList;
import java.util.List;

/** Paid workshop refit; shares the same existing item and never produces a duplicate. */
final class EquipmentRefit {
    private EquipmentRefit(){}
    record Quote(String id,String label,int tier,int level,int jobs,int fee,int scrap,int electronics,int seconds,String blocked){}
    static int fee(int tier){return 12*tier;}
    static int seconds(int tier){return 4+2*tier;}
    static String label(String id){if("upgrade".equals(id))return "Calibración";var m=WeaponFirmware.Module.parse(id);return m==null?"":m.label;}
    static boolean validId(String id){return id!=null&&("upgrade".equals(id)||WeaponFirmware.Module.parse(id)!=null);}
    static Quote quote(WorkshopLedger l,UUID player,Container inv,int slots,ItemStack stack,String id){
        if(!validId(id))return null;
        var w=CombatArsenal.weapon(stack);if(w==null)return null;
        int quality=WeaponQuality.tier(stack,w),tier=quality,material,el;
        boolean upgrade="upgrade".equals(id);
        var m=upgrade?null:WeaponFirmware.Module.parse(id);
        if(upgrade){tier=WeaponProgression.maximum(w).number;material=WeaponProgression.upgradeScrap(w);el=WeaponProgression.upgradeElectronics(w);}
        else {material=m.scrap;el=m.electronics;}
        int required=WeaponProgression.Tier.of(tier).level,jobs=3*(tier-1);
        String blocked="";
        if(!l.mapBound()||!l.workHours())blocked="Taller cerrado";
        else if(!TaczCompatibility.playable(stack,w))blocked="Recurso externo no autorizado";
        else if(w.sponsor()!=null||tier>3)blocked="Sólo especialista autorizado";
        else if(stack.getCount()!=1)blocked="Equipo individual requerido";
        else if(DistrictTalents.level(l,player)<required)blocked="Requiere nivel "+required;
        else if(l.completedDistrictJobs(player)<jobs)blocked="Requiere "+jobs+" trabajos";
        else if(!l.combat.blueprint(player,w))blocked="Plano no disponible";
        else if(upgrade&&!WeaponProgression.mayUpgrade(w,quality,DistrictTalents.level(l,player),3,true,l.combat.mastery(player,w.family)))blocked="Chasis o familiaridad insuficiente";
        else if(!upgrade&&(m.rank>3||m.type!=w.technology()||quality<m.minTier||!WeaponProgression.socket(w,quality)||WeaponFirmware.installed(stack,w)!=null))blocked="Sin ranura compatible libre";
        else if(l.credits(player)<fee(tier))blocked="Créditos insuficientes";
        else if(InventoryOps.count(inv,slots,WorkshopContent.SCRAP.get())<material||InventoryOps.count(inv,slots,WorkshopContent.ELECTRONICS.get())<el)blocked="Materiales insuficientes";
        return new Quote(id,label(id),tier,required,jobs,fee(tier),material,el,seconds(tier),blocked);
    }
    static List<Quote> quotes(ServerPlayer p,WorkshopLedger l){
        var stack=p.getMainHandItem();var w=CombatArsenal.weapon(stack);if(w==null)return List.of();
        var rows=new ArrayList<Quote>();rows.add(quote(l,p.getUUID(),p.getInventory(),36,stack,"upgrade"));
        for(var m:WeaponFirmware.Module.values())if(m.type==w.technology())rows.add(quote(l,p.getUUID(),p.getInventory(),36,stack,m.id));
        return List.copyOf(rows);
    }
    static boolean apply(WorkshopLedger l,UUID player,Container inv,int slots,ItemStack stack,String id){
        var q=quote(l,player,inv,slots,stack,id);if(q==null||!q.blocked().isEmpty())return false;
        var w=CombatArsenal.weapon(stack);
        return "upgrade".equals(id)?WeaponQuality.upgrade(inv,slots,stack,DistrictTalents.level(l,player),3,l.combat.blueprint(player,w),l.combat.mastery(player,w.family)):
            WeaponFirmware.install(inv,slots,stack,WeaponFirmware.Module.parse(id),3);
    }
}
