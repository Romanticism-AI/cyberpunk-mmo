package dev.cyberspace.workshop;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

/** One prepaid three-unit lot. The night broker and S02 share a treasury, not duplicated inventories. */
final class MetroNightExchange {
    static final BlockPos DESK=MetroDistrict.p(-242,-13);
    static final int PACK=3, PAY=12, RESERVE=12;
    static final long CUSTODY=2L*WorkshopLedger.DAY;
    record Purchase(int scrap,int electronics,ItemStack[] plan){int cost(){return 3*scrap+8*electronics;}}
    private int scrap,electronics;
    private UUID carrier;
    private long deadline,lastPurchase=-1;
    boolean prepared(){return scrap+electronics==PACK;}
    int scrap(){return scrap;} int electronics(){return electronics;}
    UUID carrier(){return carrier;} long deadline(){return deadline;}
    boolean carrying(UUID id){return id!=null&&id.equals(carrier);}
    static boolean hours(long now){return now%WorkshopLedger.DAY>=18000;}
    boolean available(long now){return !prepared()&&now/WorkshopLedger.DAY>lastPurchase;}
    boolean prepare(Purchase p,long now){if(p==null||!available(now)||p.scrap<0||p.electronics<0||p.scrap+p.electronics!=PACK)return false;scrap=p.scrap;electronics=p.electronics;lastPurchase=now/WorkshopLedger.DAY;return true;}
    boolean pickup(UUID id,long now){if(!prepared()||carrier!=null||id==null||!hours(now))return false;carrier=id;deadline=now+CUSTODY;return true;}
    boolean release(UUID id){if(!carrying(id))return false;carrier=null;deadline=0;return true;}
    boolean expire(long now){return carrier!=null&&now>=deadline&&release(carrier);}
    boolean deliver(UUID id,long now){if(!carrying(id)||now>=deadline)return false;carrier=null;deadline=0;scrap=electronics=0;return true;}
    static Purchase plan(Container inv,int slots){
        var c=IndustrialInventory.copy(inv,slots);if(c==null)return null;
        int ch=0,el=0;
        for(int i=0;i<c.getContainerSize()&&ch+el<PACK;i++){
            var s=c.getItem(i);if(s.isEmpty()||!MetroCrime.stolen(s))continue;
            boolean raw=s.is(WorkshopContent.SCRAP.get()),part=s.is(WorkshopContent.ELECTRONICS.get());if(!raw&&!part)continue;
            int n=Math.min(PACK-ch-el,s.getCount());if(raw)ch+=n;else el+=n;
            var rest=s.copy();rest.shrink(n);c.setItem(i,rest.isEmpty()?ItemStack.EMPTY:rest);
        }
        return ch+el==PACK?new Purchase(ch,el,IndustrialInventory.snapshot(c)):null;
    }
    String status(WorkshopLedger l){return "Pasaje del Humo · "+(prepared()?"lote "+scrap+" CH + "+electronics+" EL · "+(carrier==null?"espera repartidor":"en tránsito"):"sin lote pendiente")+" · caja S02 "+l.salvageFunds()+" cr · "+(hours(l.activeTicks())?"turno nocturno":"puesto cerrado");}
    static LinkMissionGuide.Objective objective(WorkshopLedger l,UUID id){
        var m=l.metroNightExchange;if(!l.metroEnabled()||!m.carrying(id))return null;
        return new LinkMissionGuide.Objective("night_exchange_freight","Consignación de los Chatarreros","Entrega a S02 en su turno de tarde",SalvageService.OPERATOR,Math.max(0,(m.deadline-l.activeTicks())/20),"s activos");
    }
    CompoundTag save(){var t=new CompoundTag();t.putInt("Scrap",scrap);t.putInt("Electronics",electronics);t.putLong("LastPurchase",lastPurchase);if(carrier!=null)t.putUUID("Carrier",carrier);t.putLong("Deadline",deadline);return t;}
    void load(CompoundTag t,long now){
        scrap=t.getInt("Scrap");electronics=t.getInt("Electronics");lastPurchase=t.contains("LastPurchase")?t.getLong("LastPurchase"):-1;carrier=MetroSorting.read(t,"Carrier");deadline=t.getLong("Deadline");
        if(scrap<0||scrap>PACK||electronics<0||electronics>PACK||scrap+electronics!=0&&scrap+electronics!=PACK||lastPurchase< -1||lastPurchase>now/WorkshopLedger.DAY||prepared()&&lastPurchase<0||carrier!=null&&(!prepared()||deadline<=0||deadline>now+CUSTODY)||carrier==null&&deadline!=0)throw new IllegalStateException("Invalid night exchange");expire(now);
    }
    void validateParticipants(WorkshopLedger l){
        if(l.salvageRaw()+scrap>WorkshopLedger.SALVAGE_RAW_CAP||l.salvageElectronics()+electronics>WorkshopLedger.SALVAGE_OUTPUT_CAP||carrier!=null&&(!l.welcomeEnabled(carrier)||!l.specialist(carrier,WorkshopLedger.Profession.LOGISTICS)||l.activeDelivery(carrier)!=null||l.metroRecovery.carrying(carrier)||l.metroCollective.carrying(carrier)||l.metroMeals.carrying(carrier)||l.metroKitFreight.carrying(carrier)||l.metroMicrozones.carrying(carrier)||l.metroSubstation.carrying(carrier)||l.metroTriage.carrying(carrier)))throw new IllegalStateException("Invalid night exchange capacity or custody");
    }
}
