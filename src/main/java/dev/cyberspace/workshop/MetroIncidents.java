package dev.cyberspace.workshop;

import java.util.EnumMap;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** At most one live loss record per district cache. Goods carry its exact origin. */
final class MetroIncidents {
    static final long WINDOW=WorkshopLedger.DAY;
    record Loss(UUID key,UUID offender,long tick,int original,int remaining,int replaced,boolean bonded,boolean witnessed){
        boolean active(long now){return remaining>0&&now>=tick&&now-tick<WINDOW;}
    }
    private final EnumMap<MetroCrime.Site,Loss> cases=new EnumMap<>(MetroCrime.Site.class);
    Loss get(MetroCrime.Site site){return cases.get(site);}
    static String label(MetroCrime.Site s){return switch(s){case SUMIDERO->"Sumidero";case PUERTO->"Puerto Seco";case CALDERAS->"Calderas";};}
    static BlockPos post(MetroCrime.Site s){return switch(s){case SUMIDERO->MetroDistrict.p(-300,352);case PUERTO->MetroDistrict.p(480,32);case CALDERAS->MetroDistrict.p(-352,96);};}
    static BlockPos control(MetroCrime.Site site,Loss loss){return site==MetroCrime.Site.PUERTO&&loss!=null&&loss.bonded()?MetroCustoms.STORE:site.pos;}
    static String label(MetroCrime.Site site,Loss loss){return site==MetroCrime.Site.PUERTO&&loss!=null&&loss.bonded()?"Puerto Seco · Aduana":label(site);}
    static BlockPos sign(MetroCrime.Site s){return s.pos.offset(-2,0,1);}
    static BlockPos patrolTarget(MetroCrime.Site s){return switch(s){case SUMIDERO->MetroDistrict.p(-288,355);case PUERTO->MetroDistrict.p(480,35);case CALDERAS->MetroDistrict.p(-352,93);};}
    boolean active(MetroCrime.Site s,long now){var x=get(s);return x!=null&&x.active(now);}
    void record(MetroCrime.Site s,UUID key,UUID offender,long now,int count,boolean bonded,boolean witnessed){
        cases.put(s,new Loss(key,offender,now,count,count,0,bonded,witnessed));
    }
    static ItemStack tagged(MetroCrime.Site s,UUID key,int count){
        var stack=MetroCrime.stolenStack(s.item(),count);
        var tag=stack.get(DataComponents.CUSTOM_DATA).copyTag();tag.putString("NdLossSite",s.name());tag.putUUID("NdLossId",key);
        stack.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));return stack;
    }
    int returnable(MetroCrime.Site s,ItemStack stack,long now){
        var x=get(s);if(x==null||!x.active(now)||stack.isEmpty()||!stack.is(s.item())||!MetroCrime.stolen(stack))return 0;
        var tag=stack.get(DataComponents.CUSTOM_DATA).copyTag();
        return tag.hasUUID("NdLossId")&&tag.getUUID("NdLossId").equals(x.key)&&tag.getString("NdLossSite").equals(s.name())?Math.min(stack.getCount(),x.remaining):0;
    }
    boolean restore(MetroCrime.Site s,int count,long now){
        var x=get(s);if(x==null||!x.active(now)||count<1||count>x.remaining)return false;
        cases.put(s,new Loss(x.key,x.offender,x.tick,x.original,x.remaining-count,x.replaced,x.bonded,x.witnessed));return true;
    }
    boolean replace(MetroCrime.Site s,int count,long now){
        var x=get(s);if(x==null||!x.active(now)||count!=x.remaining)return false;
        cases.put(s,new Loss(x.key,x.offender,x.tick,x.original,0,x.replaced+count,x.bonded,x.witnessed));return true;
    }
    static int unitPrice(MetroCrime.Site s,Loss x){return switch(s){case SUMIDERO->6;case PUERTO->x.bonded?30:16;case CALDERAS->3;};}
    static boolean legal(MetroCrime.Site site,Loss x,ItemStack item){
        if(item.isEmpty()||!item.is(site.item())||MetroCrime.stolen(item))return false;
        return site==MetroCrime.Site.CALDERAS||ResourceQuality.harvested(item)&&ResourceQuality.tier(item)==(x.bonded?2:1)&&ResourceQuality.grade(item)==ResourceQuality.STANDARD;
    }
    String status(MetroCrime.Site s,long now){
        var x=get(s);
        if(x==null)return "Sin incidencia registrada";
        if(x.remaining==0)return x.replaced==0?"Mercancía recuperada":"Stock repuesto · "+x.replaced+" u. nuevas";
        if(!x.active(now))return "Expediente cerrado · pérdida "+x.remaining+"/"+x.original;
        return "Inspección local · faltan "+x.remaining+"/"+x.original+" · "+((WINDOW-(now-x.tick)+19)/20)+" s activos";
    }
    CompoundTag save(){
        var t=new CompoundTag();cases.forEach((s,x)->{var a=new CompoundTag();a.putUUID("Key",x.key);a.putUUID("Offender",x.offender);a.putLong("Tick",x.tick);a.putInt("Original",x.original);a.putInt("Remaining",x.remaining);a.putInt("Replaced",x.replaced);a.putBoolean("Bonded",x.bonded);a.putBoolean("Witnessed",x.witnessed);t.put(s.name(),a);});return t;
    }
    void load(CompoundTag t,long now){
        cases.clear();
        for(String key:t.getAllKeys()){
            var s=MetroCrime.Site.valueOf(key);var a=t.getCompound(key);var x=new Loss(a.getUUID("Key"),a.getUUID("Offender"),a.getLong("Tick"),a.getInt("Original"),a.getInt("Remaining"),a.getInt("Replaced"),a.getBoolean("Bonded"),a.getBoolean("Witnessed"));
            if(x.tick<0||x.tick>now||x.original!=s.quantity||x.remaining<0||x.remaining>x.original||x.replaced<0||x.replaced>x.original-x.remaining||x.bonded&&s!=MetroCrime.Site.PUERTO)throw new IllegalStateException("Invalid loss record");
            cases.put(s,x);
        }
    }
}
