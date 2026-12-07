package dev.cyberspace.workshop;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Wear is driven by actual water imports, not arbitrary random punishment. */
final class MetroUtility {
    static final int MAX=12,PAY=65;
    static final BlockPos PUMP=MetroDistrict.p(32,-92);
    private int wear;
    int wear(){return wear;}
    boolean degraded(){return wear>=MAX;}
    int importLimit(){return degraded()?1:Math.min(4,MAX-wear);}
    void imported(int amount){
        if(amount<0||amount>importLimit())throw new IllegalArgumentException("Pump capacity");
        if(!degraded())wear+=amount;
    }
    boolean repair(){if(!degraded())return false;wear=0;return true;}
    String detail(){return "Desgaste "+wear+"/"+MAX+" · "+(degraded()?"Bomba degradada: 1 botella importada/día como máximo. Mecánico R2: trae 1 kit de reparación por "+PAY+" cr y restablece el servicio.":"Capacidad de importación: hasta "+importLimit()+" botellas en el próximo día activo, según fondos y espacio.")+" · Las entregas voluntarias de agua siguen disponibles.";
    }
    CompoundTag save(){var t=new CompoundTag();t.putInt("Wear",wear);return t;}
    void load(CompoundTag t){int value=t.getInt("Wear");if(value<0||value>MAX)throw new IllegalStateException("Invalid pump wear");wear=value;}
    static String validate(ServerLevel level){return MetroLife.fixture(level,PUMP)&&DistrictMap.walkable(level,PUMP.south())?null:"Planta de Bombeo V9 incompleta.";}
    static int execute(ServerPlayer p,String action){
        var l=WorkshopLedger.get(p.serverLevel());
        if(!MetroLife.at(p,PUMP))return msg(p,"Acércate a la consola de la Planta de Bombeo.",false);
        if(!"repair".equals(action))return msg(p,l.metroUtility.detail()+" · /district metro pump repair",true);
        boolean ok=l.repairMetroPump(p.getUUID(),p.getInventory(),36);
        return msg(p,ok?"Bomba reparada. Se consumió un kit y se pagó el trabajo. Próxima importación recuperada.":"No hay avería o faltan rango, kit, horario, fondos o cupo.",ok);
    }
    private static int msg(ServerPlayer p,String text,boolean ok){p.sendSystemMessage(Component.literal(text));return ok?1:0;}
}
