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
    private int wear,half;
    int wear(){return wear;}
    boolean degraded(){return wear>=MAX;}
    int importLimit(){return importLimit(false);}
    int importLimit(boolean redundant){return degraded()?(redundant?2:1):Math.min(redundant?6:4,redundant?2*(MAX-wear)-half:MAX-wear); }
    void imported(int amount){imported(amount,false);}
    void imported(int amount,boolean redundant){
        if(amount<0||amount>importLimit(redundant))throw new IllegalArgumentException("Pump capacity");
        if(!degraded()){if(redundant){int n=half+amount;wear+=n/2;half=n%2;}else{wear+=amount;half=0;}}
    }
    boolean repair(){if(!degraded())return false;wear=0;half=0;return true;}
    String detail(){return detail(false);}
    String detail(boolean redundant){return "Desgaste "+wear+"/"+MAX+" · "+(degraded()?"Bomba degradada: "+importLimit(redundant)+" botellas/día como máximo. Mecánico R2: 1 kit propio por "+PAY+" cr o repuesto local por "+MetroKitFreight.LABOR+" cr.":"Próxima importación: hasta "+importLimit(redundant)+" botellas/día según fondos y espacio.")+(redundant?" · Alimentación redundante restaurada: menor desgaste por unidad.":" · Alimentación auxiliar desconectada en el conducto oriental.")+" · Entregas voluntarias disponibles.";}
    CompoundTag save(){var t=new CompoundTag();t.putInt("Wear",wear);t.putInt("Half",half);return t;}
    void load(CompoundTag t){int value=t.getInt("Wear"),partial=t.getInt("Half");if(value<0||value>MAX||partial<0||partial>1||value==MAX&&partial!=0)throw new IllegalStateException("Invalid pump wear");wear=value;half=partial;}
    static String validate(ServerLevel level){return MetroLife.fixture(level,PUMP)&&DistrictMap.walkable(level,PUMP.south())?null:"Planta de Bombeo V9 incompleta.";}
    static int execute(ServerPlayer p,String action){
        var l=WorkshopLedger.get(p.serverLevel());
        if(!MetroLife.at(p,PUMP))return msg(p,"Acércate a la consola de la Planta de Bombeo.",false);
        if(!"repair".equals(action))return msg(p,l.metroUtility.detail(l.metroCollective.open())+" · "+l.metroKitFreight.status(l.metroUtility)+" · /district metro pump repair",true);
        boolean ok=l.repairMetroPump(p.getUUID(),p.getInventory(),36);
        return msg(p,ok?"Bomba reparada. Se consumió un kit local o propio y se pagó el trabajo. Próxima importación recuperada.":"No hay avería o faltan rango, kit, horario, fondos o cupo.",ok);
    }
    private static int msg(ServerPlayer p,String text,boolean ok){p.sendSystemMessage(Component.literal(text));return ok?1:0;}
}
