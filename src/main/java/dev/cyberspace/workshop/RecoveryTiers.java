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
        SCOOP("Espátula de guano",2,2,2,1,100),
        DRILL("Cizalla hidráulica",3,3,20,10,220),
        CIRCUIT("Extractor de circuitos",3,3,12,14,140),
        CORER("Barrena de sustrato sellada",3,3,16,10,120),
        SAMPLER("Muestreador biológico sellado",3,3,10,9,80);
        final String label;final int power,rank,scrap,electronics,durability;
        Tool(String label,int power,int rank,int scrap,int electronics,int durability){this.label=label;this.power=power;this.rank=rank;this.scrap=scrap;this.electronics=electronics;this.durability=durability;}
        Item item(){return switch(this){case WRENCH->WorkshopContent.RECOVERY_WRENCH.get();case CUTTER->WorkshopContent.RECOVERY_CUTTER.get();case SCOOP->WorkshopContent.RECOVERY_SCOOP.get();case DRILL->WorkshopContent.RECOVERY_DRILL.get();case CIRCUIT->WorkshopContent.RECOVERY_CIRCUIT.get();case CORER->WorkshopContent.RECOVERY_CORER.get();case SAMPLER->WorkshopContent.RECOVERY_SAMPLER.get();};}
        static Tool of(ItemStack s){for(var t:values())if(s.is(t.item()))return t;return null;}
        static Tool parse(String id){try{return valueOf(id.toUpperCase(java.util.Locale.ROOT));}catch(RuntimeException ex){return null;}}
    }
    record Node(String label,int tier,int rank,int power,int ticks,int xp,Tool required){Node(String label,int tier,int rank,int power,int ticks,int xp){this(label,tier,rank,power,ticks,xp,null);}}
    static Node node(BlockPos pos,RecoveryNodeBlock block){
        var advanced=DangerZones.deposit(pos);
        if(advanced!=null)return switch(advanced){
            case SCRAP->new Node("Chatarra industrial",3,3,3,380,14,Tool.DRILL);
            case COMPONENTS->new Node("Componentes avanzados",3,3,3,440,16,Tool.CIRCUIT);
            case SUBSTRATE->new Node("Sustrato condensado · heces mutantes",3,3,3,360,12,Tool.CORER);
        };
        // Explicit mapped deposits: elevation does not determine access difficulty.
        if(block.organicKind()==1)return new Node("Heces de rata · Sustrato T1",1,1,0,120,3);
        if(block.organicKind()==3)return new Node("Guano de murciélago · Sustrato T2",2,2,2,220,8,Tool.SCOOP);
        if(block.organicKind()==2)return new Node("Reciclador antiguo (sin extracción)",2,2,2,220,8,Tool.SCOOP);
        if(block.electronic())return pos.equals(new BlockPos(88,58,112))
            ?new Node("Componentes",2,2,2,260,10)
            :new Node("Componentes",1,1,1,180,6);
        return pos.equals(new BlockPos(72,58,112))
            ?new Node("Chatarra",2,2,2,220,8)
            :new Node("Chatarra",1,1,0,140,5);
    }
    static boolean manualGuano(Node node,ItemStack held){return node.required()==Tool.SCOOP&&node.label().startsWith("Guano de murciélago")&&held.isEmpty();}
    static boolean allowed(Node node,int rank,ItemStack held){
        if(manualGuano(node,held))return rank>=1;
        Tool tool=Tool.of(held);
        if(rank<node.rank()||node.required()!=null&&tool!=node.required())return false;
        if(tool==null)return node.power()==0&&held.isEmpty();
        if(tool==Tool.SAMPLER)return false;
        if(tool==Tool.SCOOP&&node.required()!=Tool.SCOOP&&!node.label().startsWith("Heces de rata"))return false;
        if(tool==Tool.DRILL&&!node.label().startsWith("Chatarra")||tool==Tool.CIRCUIT&&!node.label().startsWith("Componentes")||tool==Tool.CORER&&node.required()!=Tool.CORER)return false;
        return rank>=tool.rank&&tool.power>=node.power()&&held.getDamageValue()<held.getMaxDamage();
    }
    static boolean allowedFor(Node node,int level,int rank,ItemStack held){var tool=Tool.of(held);return (manualGuano(node,held)?level>=1&&rank>=1:ResourceAccess.extract(level,rank,node.tier()))&&allowed(node,rank,held)&&(tool==null||ResourceAccess.recover(level,tool.rank));}
    static final int MAX_DURATION=600;
    static int duration(Node node,ItemStack held,int modifiers){
        if(manualGuano(node,held))return 360;
        var tool=Tool.of(held);
        int reduction=tool==null?0:tool.power*10;
        // Scale existing cyberware and talent tick modifiers with longer deposits.
        int talentTicks=Math.max(-node.ticks(),Math.min(0,modifiers))*Math.max(80,node.ticks())/80;
        return Math.max((node.ticks()+1)/2,Math.min(MAX_DURATION,(node.ticks()*(100-reduction)+99)/100+talentTicks));
    }
    static boolean make(WorkshopLedger l,java.util.UUID id,Container inv,int slots,Tool t){
        if(t==null||!l.mapBound()||!l.workHours()||l.profession(id,WorkshopLedger.Profession.RECOVERY).level()<t.rank||!ResourceAccess.recover(DistrictTalents.level(l,id),t.rank))return false;
        var inputs=t.electronics==0?new ItemStack[]{new ItemStack(WorkshopContent.SCRAP.get(),t.scrap)}:new ItemStack[]{new ItemStack(WorkshopContent.SCRAP.get(),t.scrap),new ItemStack(WorkshopContent.ELECTRONICS.get(),t.electronics)};
        return InventoryOps.exchange(inv,slots,inputs,new ItemStack[]{new ItemStack(t.item())});
    }
    static ResourceYield.Family family(RecoveryNodeBlock block){return block.organicKind()!=0?ResourceYield.Family.ORGANIC:block.electronic()?ResourceYield.Family.COMPONENT:ResourceYield.Family.SCRAP;}
    static int quantity(Node node,RecoveryNodeBlock block,ItemStack held,int rank,boolean precise,int roll){var t=Tool.of(held);return ResourceYield.roll(family(block),node.tier(),rank,t==null?0:t.power,precise,roll);}
    static int grade(Node node,ItemStack held,boolean precise,int rank,int roll){
        if(manualGuano(node,held))return 0;
        var t=Tool.of(held);
        // Deposit access is independent of the quality roll.
        return ResourceQuality.roll(true,t!=null,precise,rank,Math.max(0,roll-(t==null?0:5*(t.power-1))));
    }
    static int repairSlot(Container inv,int slots,Tool t){
        if(inv==null||slots<1||slots>inv.getContainerSize()||t==null)return -1;
        for(int i=0;i<slots;i++){var s=inv.getItem(i);if(s.is(t.item())&&s.getDamageValue()>=t.durability/4)return i;}
        return -1;
    }
    static int repairScrap(Tool t){return t.power==3?(t.scrap+4)/5:1;}
    static int repairElectronics(Tool t){return t.power==3?(t.electronics+4)/5:0;}
    static boolean canRepair(WorkshopLedger l,java.util.UUID id,Container inv,int slots,Tool t){
        return t!=null&&l.mapBound()&&l.workHours()&&l.profession(id,WorkshopLedger.Profession.RECOVERY).level()>=t.rank&&ResourceAccess.recover(DistrictTalents.level(l,id),t.rank)&&repairSlot(inv,slots,t)>=0&&InventoryOps.count(inv,slots,WorkshopContent.SCRAP.get())>=repairScrap(t)&&InventoryOps.count(inv,slots,WorkshopContent.ELECTRONICS.get())>=repairElectronics(t);
    }
    static boolean repair(WorkshopLedger l,java.util.UUID id,Container inv,int slots,Tool t){
        if(!canRepair(l,id,inv,slots,t))return false;int slot=repairSlot(inv,slots,t);var s=inv.getItem(slot).copy();
        InventoryOps.take(inv,slots,WorkshopContent.SCRAP.get(),repairScrap(t));if(repairElectronics(t)>0)InventoryOps.take(inv,slots,WorkshopContent.ELECTRONICS.get(),repairElectronics(t));
        s.setDamageValue(Math.max(0,s.getDamageValue()-t.durability/2));inv.setItem(slot,s);inv.setChanged();return true;
    }
    static void wear(ItemStack held){if(Tool.of(held)==null)return;held.setDamageValue(held.getDamageValue()+1);if(held.getDamageValue()>=held.getMaxDamage())held.shrink(1);}
}
