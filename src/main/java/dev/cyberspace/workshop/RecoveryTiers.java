package dev.cyberspace.workshop;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Access tier and output quality are independent. No vanilla mining or damage attributes. */
final class RecoveryTiers {
    enum Tool {
        WRENCH("Llave de desmontaje",1,1,2,0,80),
        CUTTER("Martillo de precisión",2,2,3,1,140),
        DRILL("Desmontador industrial",3,3,4,2,220);
        final String label;final int power,rank,scrap,electronics,durability;
        Tool(String label,int power,int rank,int scrap,int electronics,int durability){this.label=label;this.power=power;this.rank=rank;this.scrap=scrap;this.electronics=electronics;this.durability=durability;}
        Item item(){return switch(this){case WRENCH->WorkshopContent.RECOVERY_WRENCH.get();case CUTTER->WorkshopContent.RECOVERY_CUTTER.get();case DRILL->WorkshopContent.RECOVERY_DRILL.get();};}
        static Tool of(ItemStack s){for(var t:values())if(s.is(t.item()))return t;return null;}
        static Tool parse(String id){try{return valueOf(id.toUpperCase(java.util.Locale.ROOT));}catch(RuntimeException ex){return null;}}
    }
    record Node(String label,int tier,int rank,int power,int ticks,int xp){}
    static Node node(BlockPos pos,RecoveryNodeBlock block){
        if(block.organicKind()==1)return new Node("Heces de rata",1,1,0,40,3);
        if(block.organicKind()==2)return new Node("Sustrato concentrado",3,2,2,80,8);
        boolean underground=pos.getY()<65;
        if(block.electronic())return underground?new Node("Electrónica industrial",4,3,3,100,12):new Node("Electrónica descartada",2,1,1,60,8);
        return underground?new Node("Chatarra compactada",3,2,2,80,8):new Node("Chatarra suelta",1,1,0,40,5);
    }
    static boolean allowed(Node node,int rank,ItemStack held){
        Tool tool=Tool.of(held);
        return rank>=node.rank()&&(tool==null?node.power()==0:rank>=tool.rank&&tool.power>=node.power()&&held.getDamageValue()<held.getMaxDamage());
    }
    static int duration(Node node,ItemStack held,int modifiers){var tool=Tool.of(held);return Math.max(20,node.ticks()+modifiers-(tool==null?0:tool.power*8));}
    static boolean make(WorkshopLedger l,java.util.UUID id,Container inv,int slots,Tool t){
        if(t==null||!l.mapBound()||!l.workHours()||l.profession(id,WorkshopLedger.Profession.RECOVERY).level()<t.rank)return false;
        var inputs=t.electronics==0?new ItemStack[]{new ItemStack(WorkshopContent.SCRAP.get(),t.scrap)}:new ItemStack[]{new ItemStack(WorkshopContent.SCRAP.get(),t.scrap),new ItemStack(WorkshopContent.ELECTRONICS.get(),t.electronics)};
        return InventoryOps.exchange(inv,slots,inputs,new ItemStack[]{new ItemStack(t.item())});
    }
    static int grade(Node node,ItemStack held,boolean precise,int rank,int roll){
        var t=Tool.of(held);
        int result=ResourceQuality.roll(true,t!=null,precise,rank,Math.max(0,roll-(t==null?0:5*(t.power-1))));
        // Dangerous and scarce industrial deposits always contain usable selected material.
        return node.power()>=2&&t!=null?Math.max(ResourceQuality.SELECT,result):result;
    }
    static int repairSlot(Container inv,int slots,Tool t){
        if(inv==null||slots<1||slots>inv.getContainerSize()||t==null)return -1;
        for(int i=0;i<slots;i++){var s=inv.getItem(i);if(s.is(t.item())&&s.getDamageValue()>=t.durability/4)return i;}
        return -1;
    }
    static boolean canRepair(WorkshopLedger l,java.util.UUID id,Container inv,int slots,Tool t){
        return t!=null&&l.mapBound()&&l.workHours()&&l.profession(id,WorkshopLedger.Profession.RECOVERY).level()>=t.rank&&repairSlot(inv,slots,t)>=0&&InventoryOps.count(inv,slots,WorkshopContent.SCRAP.get())>=1&&InventoryOps.count(inv,slots,WorkshopContent.ELECTRONICS.get())>=(t.power==3?1:0);
    }
    static boolean repair(WorkshopLedger l,java.util.UUID id,Container inv,int slots,Tool t){
        if(!canRepair(l,id,inv,slots,t))return false;int slot=repairSlot(inv,slots,t);var s=inv.getItem(slot).copy();
        InventoryOps.take(inv,slots,WorkshopContent.SCRAP.get(),1);if(t.power==3)InventoryOps.take(inv,slots,WorkshopContent.ELECTRONICS.get(),1);
        s.setDamageValue(Math.max(0,s.getDamageValue()-t.durability/2));inv.setItem(slot,s);inv.setChanged();return true;
    }
    static void wear(ItemStack held){if(Tool.of(held)==null)return;held.setDamageValue(held.getDamageValue()+1);if(held.getDamageValue()>=held.getMaxDamage())held.shrink(1);}
}
