package dev.cyberspace.workshop;

import java.util.List;
import java.util.ArrayList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Existing fictional resource recipes, selectable in batches. No credit/XP grant. */
final class EquipmentSupply {
    private EquipmentSupply(){}
    enum Batch {
        KINETIC_1("kinetic","Cargas cinéticas",false,1),
        KINETIC_3("kinetic_3","Cargas cinéticas",false,3),
        KINETIC_5("kinetic_5","Cargas cinéticas",false,5),
        CELL_1("cell","Celdas de pulso",true,1),
        CELL_3("cell_3","Celdas de pulso",true,3),
        CELL_5("cell_5","Celdas de pulso",true,5);
        final String id,label;
        final boolean cell;
        final int batches;
        Batch(String id,String label,boolean cell,int batches){
            this.id=id;this.label=label;this.cell=cell;this.batches=batches;
        }
        int count(){return (cell?4:6)*batches;}
        int scrap(){return (cell?1:2)*batches;}
        int electronics(){return (cell?2:1)*batches;}
        Item item(){return cell?CombatArsenal.CELL.get():CombatArsenal.KINETIC.get();}
        static Batch parse(String id){
            for(var b:values())if(b.id.equals(id))return b;
            return null;
        }
    }
    static String reason(Container inv,int slots,Batch b){
        if(b==null)return "Suministro desconocido";
        if(InventoryOps.count(inv,slots,WorkshopContent.SCRAP.get())<b.scrap()
            ||InventoryOps.count(inv,slots,WorkshopContent.ELECTRONICS.get())<b.electronics())return "Materiales insuficientes";
        return CombatArsenal.planCraft(inv,slots,new ItemStack(b.item()),b.count(),b.scrap(),b.electronics())==null
            ?"Sin espacio para la entrega":"";
    }
    static boolean produce(Container inv,int slots,Batch b){
        return b!=null&&CombatArsenal.craft(inv,slots,b.item(),b.count(),b.scrap(),b.electronics());
    }
    static int produce(ServerPlayer p,String id){
        var b=Batch.parse(id);var l=WorkshopLedger.get(p.serverLevel());
        if(b==null||!DistrictTalentRuntime.eligible(p)||!MechanicService.accessible(p,l)
            ||MechanicService.busy(p.serverLevel())||EquipmentCommission.busy(p.serverLevel())){
            p.sendSystemMessage(Component.literal("Requiere banco libre de Taro y atención presencial."));return 0;
        }
        boolean ok=produce(p.getInventory(),36,b);
        p.sendSystemMessage(Component.literal(ok?b.label+" · "+b.count()+" unidades fabricadas.":"Materiales o espacio insuficientes."));
        return ok?1:0;
    }
    static List<EquipmentNet.Supply> quotes(ServerPlayer p,boolean busy){
        var result=new ArrayList<EquipmentNet.Supply>();
        for(var b:Batch.values())result.add(new EquipmentNet.Supply(b.id,b.label,b.count(),b.scrap(),b.electronics(),
            InventoryOps.count(p.getInventory(),36,b.item()),busy?"Banco ocupado":reason(p.getInventory(),36,b)));
        return List.copyOf(result);
    }
}
