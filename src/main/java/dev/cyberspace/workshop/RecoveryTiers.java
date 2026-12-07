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
        if(block.electronic())return (pos.equals(new BlockPos(88,58,112))||MetroDistrict.tier2(pos,true))
            ?new Node("Componentes",2,2,2,260,10)
            :new Node("Componentes",1,1,1,180,6);
        return (pos.equals(new BlockPos(72,58,112))||MetroDistrict.tier2(pos,false))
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
    static IndustrialInputs.Need scrapNeed(Tool t){return new IndustrialInputs.Need(t.scrap,switch(t){case DRILL->4;case CIRCUIT->2;case CORER->3;case SAMPLER->2;default->0;},0);}
    static IndustrialInputs.Need electronicsNeed(Tool t){return new IndustrialInputs.Need(t.electronics,switch(t){case DRILL,CORER,SAMPLER->3;case CIRCUIT->5;default->0;},t==Tool.CIRCUIT?1:0);}
    static String recipeText(Tool t){return t.scrap+" chatarra + "+t.electronics+" componentes"+(t.power==3?" · limpios; incluye "+scrapNeed(t).advanced()+" CH T2+ y "+electronicsNeed(t).advanced()+" EL T2+"+(electronicsNeed(t).selected()>0?" (1 seleccionado o superior)":""):"");}
    static boolean eligible(WorkshopLedger l,java.util.UUID id,Tool t){return t!=null&&id!=null&&l.mapBound()&&l.workHours()&&l.profession(id,WorkshopLedger.Profession.RECOVERY).level()>=t.rank&&ResourceAccess.recover(DistrictTalents.level(l,id),t.rank);}
    static ItemStack[] makePlan(Container inv,int slots,Tool t){
        var copy=IndustrialInventory.copy(inv,slots);if(copy==null||t==null)return null;int n=copy.getContainerSize();
        if(t.power==3){if(!IndustrialInventory.take(copy,WorkshopContent.SCRAP.get(),scrapNeed(t))||!IndustrialInventory.take(copy,WorkshopContent.ELECTRONICS.get(),electronicsNeed(t)))return null;}
        else{if(InventoryOps.count(copy,n,WorkshopContent.SCRAP.get())<t.scrap||InventoryOps.count(copy,n,WorkshopContent.ELECTRONICS.get())<t.electronics)return null;InventoryOps.take(copy,n,WorkshopContent.SCRAP.get(),t.scrap);InventoryOps.take(copy,n,WorkshopContent.ELECTRONICS.get(),t.electronics);}
        return InventoryOps.planAdd(copy,n,t.item(),1);
    }
    static boolean canMake(WorkshopLedger l,java.util.UUID id,Container inv,int slots,Tool t){return eligible(l,id,t)&&makePlan(inv,slots,t)!=null;}
    static boolean make(WorkshopLedger l,java.util.UUID id,Container inv,int slots,Tool t){
        if(!eligible(l,id,t))return false;var plan=makePlan(inv,slots,t);if(plan==null)return false;InventoryOps.apply(inv,plan);return true;
    }
    static ResourceYield.Family family(RecoveryNodeBlock block){return block.organicKind()!=0?ResourceYield.Family.ORGANIC:block.electronic()?ResourceYield.Family.COMPONENT:ResourceYield.Family.SCRAP;}
    static int quantity(Node node,RecoveryNodeBlock block,ItemStack held,int rank,boolean precise,int roll){var t=Tool.of(held);return ResourceYield.roll(family(block),node.tier(),rank,t==null?0:t.power,precise,roll);}
    /** Only weather-exposed metropolitan T2 salvage can arrive contaminated. The same roll
     * determines the final grade; precision and professional rank mitigate damaged stock. */
    static int regionalGrade(BlockPos pos,Node node,ItemStack held,boolean precise,int rank,int roll){
        boolean exposed=node.tier()==2&&(pos.equals(new BlockPos(-218,65,346))||pos.equals(new BlockPos(486,65,38)));
        if(exposed&&roll>=100-Math.max(3,18-3*Math.max(0,rank-2)-(precise?6:0)))return ResourceQuality.CONTAMINATED;
        return grade(node,held,precise,rank,roll);
    }
    static int grade(Node node,ItemStack held,boolean precise,int rank,int roll){
        if(manualGuano(node,held))return 0;
        var t=Tool.of(held);
        // Deposit access is independent of the quality roll.
        return ResourceQuality.roll(true,t!=null,precise,rank,Math.max(0,roll-(t==null?0:5*(t.power-1))));
    }
    static int repairSlot(Container inv,int slots,Tool t){
        if(inv==null||slots<1||slots>inv.getContainerSize()||t==null)return -1;
        for(int i=0;i<DistrictInventory.usable(inv,slots);i++){var s=inv.getItem(i);if(s.is(t.item())&&s.getDamageValue()>=t.durability/4)return i;}
        return -1;
    }
    static int repairScrap(Tool t){return t.power==3?(t.scrap+4)/5:1;}
    static int repairElectronics(Tool t){return t.power==3?(t.electronics+4)/5:0;}
    static ItemStack[] repairPlan(Container inv,int slots,Tool t){
        int slot=repairSlot(inv,slots,t);if(slot<0)return null;
        var copy=IndustrialInventory.copy(inv,slots);if(copy==null)return null;
        int n=copy.getContainerSize(),ch=repairScrap(t),el=repairElectronics(t);
        if(t.power==3){if(!IndustrialInventory.take(copy,WorkshopContent.SCRAP.get(),new IndustrialInputs.Need(ch,1,0))||!IndustrialInventory.take(copy,WorkshopContent.ELECTRONICS.get(),new IndustrialInputs.Need(el,1,0)))return null;}
        else{if(InventoryOps.count(copy,n,WorkshopContent.SCRAP.get())<ch)return null;InventoryOps.take(copy,n,WorkshopContent.SCRAP.get(),ch);}
        var tool=copy.getItem(slot).copy();tool.setDamageValue(Math.max(0,tool.getDamageValue()-t.durability/2));copy.setItem(slot,tool);return IndustrialInventory.snapshot(copy);
    }
    static boolean canRepair(WorkshopLedger l,java.util.UUID id,Container inv,int slots,Tool t){return eligible(l,id,t)&&repairPlan(inv,slots,t)!=null;}
    static boolean repair(WorkshopLedger l,java.util.UUID id,Container inv,int slots,Tool t){
        if(!eligible(l,id,t))return false;var plan=repairPlan(inv,slots,t);if(plan==null)return false;InventoryOps.apply(inv,plan);return true;
    }
    static void wear(ItemStack held){if(Tool.of(held)==null)return;held.setDamageValue(held.getDamageValue()+1);if(held.getDamageValue()>=held.getMaxDamage())held.shrink(1);}
}
