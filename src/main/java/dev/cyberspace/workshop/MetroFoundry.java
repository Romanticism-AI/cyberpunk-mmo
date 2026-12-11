package dev.cyberspace.workshop;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;

/** Local physical warehouse, not a second interface onto Taro's stock. */
final class MetroFoundry {
    static final int CH_CAP=16,CH_TARGET=12,EL_CAP=8,KIT_CAP=6,PAY=18,WORK_TICKS=240;
    // Small emergency shelf: bulk deliveries remain the primary supply chain.
    static final int LOCAL_CH_LIMIT=4,LOCAL_EL_LIMIT=2,LOCAL_RESERVE=160;
    enum Input {
        CH("Chatarra T1",7,LOCAL_CH_LIMIT), EL("Componentes T1",19,LOCAL_EL_LIMIT);
        final String label;final int pay,limit;
        Input(String label,int pay,int limit){this.label=label;this.pay=pay;this.limit=limit;}
        net.minecraft.world.item.Item item(){return this==CH?WorkshopContent.SCRAP.get():WorkshopContent.ELECTRONICS.get();}
    }
    record Job(UUID id,UUID owner,int quantity,long deadline){
        Job{if(id==null||owner==null||quantity<1||quantity>2||deadline<1)throw new IllegalArgumentException("Invalid foundry order");}
        int pay(){return quantity*PAY;}
    }
    private int scrap,electronics,kits;
    private Job job;
    int scrap(){return scrap;}int electronics(){return electronics;}int kits(){return kits;}Job job(){return job;}
    boolean hasJob(UUID id){return job!=null&&job.owner.equals(id);}
    boolean needsReplacements(int reserved){return (scrap+reserved<CH_TARGET||electronics<4)&&scrap+reserved+2<=CH_CAP&&electronics+1<=EL_CAP;}
    void receive(int ch,int el){
        if(ch<0||el<0||ch>CH_CAP-scrap||el>EL_CAP-electronics)throw new IllegalStateException("Foundry receiving capacity");
        scrap+=ch;electronics+=el;
    }
    int productionRoom(){return Math.min(KIT_CAP-kits,Math.min(scrap/2,electronics));}
    boolean reserve(UUID id,int quantity,long now){
        if(job!=null||id==null||quantity<1||quantity>2||quantity>productionRoom())return false;
        job=new Job(UUID.randomUUID(),id,quantity,now+WorkshopLedger.DAY);return true;
    }
    boolean complete(UUID owner,UUID id,long now){
        if(job==null||!job.owner.equals(owner)||!job.id.equals(id)||now>=job.deadline||productionRoom()<job.quantity)return false;
        scrap-=job.quantity*2;electronics-=job.quantity;kits+=job.quantity;job=null;return true;
    }
    boolean cancel(UUID id){if(!hasJob(id))return false;job=null;return true;}
    boolean sellKit(){if(kits==0)return false;kits--;return true;}
    String status(){return "Fundición · CH "+scrap+"/"+CH_CAP+" · EL "+electronics+"/"+EL_CAP+" · kits "+kits+"/"+KIT_CAP+" · "+(job==null?"banco libre":"pedido reservado")+". Producción: 2 CH + 1 EL por kit; venta 55 cr.";}
    CompoundTag save(){
        var t=new CompoundTag();t.putInt("CH",scrap);t.putInt("EL",electronics);t.putInt("Kits",kits);
        if(job!=null){var r=new CompoundTag();r.putUUID("Id",job.id);r.putUUID("Owner",job.owner);r.putInt("Quantity",job.quantity);r.putLong("Deadline",job.deadline);t.put("Job",r);}return t;
    }
    void load(CompoundTag t,long now){
        scrap=t.getInt("CH");electronics=t.getInt("EL");kits=t.getInt("Kits");job=null;
        if(scrap<0||scrap>CH_CAP||electronics<0||electronics>EL_CAP||kits<0||kits>KIT_CAP)throw new IllegalStateException("Invalid foundry stock");
        if(t.contains("Job")){var r=t.getCompound("Job");job=new Job(r.getUUID("Id"),r.getUUID("Owner"),r.getInt("Quantity"),r.getLong("Deadline"));if(job.deadline>now+WorkshopLedger.DAY||job.quantity>productionRoom())throw new IllegalStateException("Invalid foundry reservation");}
    }
}
