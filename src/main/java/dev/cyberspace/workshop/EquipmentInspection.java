package dev.cyberspace.workshop;

import dev.cyberspace.core.CombatRules.Weapon;
import dev.cyberspace.core.WeaponProgression;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import java.util.List;
import java.util.ArrayList;

/** Native RPG identity is visible even when the item uses an external model and item class. */
final class EquipmentInspection {
    private EquipmentInspection(){}
    static List<String> describe(ItemStack item){
        Weapon w=CombatArsenal.weapon(item);if(w==null)return List.of();
        int tier=WeaponQuality.tier(item,w);
        var module=WeaponFirmware.installed(item,w);
        var rows=new ArrayList<String>();
        rows.add(w.label+" · "+w.technology()+" · T"+tier);
        rows.add("Nivel RPG requerido: "+WeaponProgression.Tier.of(tier).level);
        if(!w.melee())rows.add("Recursos del distrito: "+CombatArsenal.magazine(item,w)+"/"+w.capacity);
        rows.add("Módulo: "+(module!=null?module.label:WeaponProgression.socket(w,tier)?"ranura libre":"sin ranura"));
        rows.add(tier<WeaponProgression.maximum(w).number?"Calibrable hasta T"+WeaponProgression.maximum(w).number:"Calidad máxima de este chasis");
        return List.copyOf(rows);
    }
    static int inspect(ServerPlayer p){
        var item=p.getMainHandItem();var w=CombatArsenal.weapon(item);
        if(w==null){p.sendSystemMessage(Component.literal("Equipa un objeto gestionado por NEON DISTRICT."));return 0;}
        for(var line:describe(item))p.sendSystemMessage(Component.literal(line));
        if(!TaczCompatibility.playable(item,w))p.sendSystemMessage(Component.literal("Presentación no disponible: objeto inactivo hasta migración autorizada."));
        else if(!DistrictCombat.permitted(p,w))p.sendSystemMessage(Component.literal("Nivel RPG insuficiente para usar este equipo."));
        return 1;
    }
    static int readiness(CommandSourceStack source){
        int available=0;
        for(var w:Weapon.values()){
            var id=TaczCompatibility.selectedId(w);
            boolean ready=TaczCompatibility.enabled()&&!w.melee()&&id!=null&&!TaczCompatibility.districtId(id)&&TaczCompatibility.hasIndex(id);
            if(ready)available++;
            String state=w.melee()?"adaptador externo melee pendiente":!TaczCompatibility.enabled()?"TaCZ no habilitado":id==null?"sin recurso seleccionado":TaczCompatibility.districtId(id)?"sólo laboratorio":!TaczCompatibility.hasIndex(id)?"índice ausente":"índice disponible";
            source.sendSuccess(()->Component.literal(w.id+" · "+w.technology()+" · T"+WeaponProgression.base(w).number+" · "+state+(id==null?"":" · "+id)),false);
        }
        int count=available;
        source.sendSuccess(()->Component.literal("Recursos disponibles: "+count+"/"+Weapon.values().length+". Índice no equivale a validación gráfica; defensa externa pendiente."),false);
        return count;
    }
}
