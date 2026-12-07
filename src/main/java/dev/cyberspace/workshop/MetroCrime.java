package dev.cyberspace.workshop;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Item;

/** Night opportunities withdraw real shared stock, once per depot/day and account/day. */
final class MetroCrime {
    enum Site {
        SUMIDERO(-288,356,2),PUERTO(480,36,1),CALDERAS(-352,92,2);
        final BlockPos pos;final int quantity;
        Site(int x,int z,int quantity){pos=new BlockPos(x,65,z);this.quantity=quantity;}
        Item item(){return switch(this){case SUMIDERO->WorkshopContent.SCRAP.get();case PUERTO->WorkshopContent.ELECTRONICS.get();case CALDERAS->WorkshopContent.RATION.get();};}
    }
    private long day=-1;
    private final EnumSet<Site> hit=EnumSet.noneOf(Site.class);
    private final HashSet<UUID> accounts=new HashSet<>();
    boolean available(UUID id,Site s,long now){return id!=null&&s!=null&&now>=0&&now>=day&&(now>day||!hit.contains(s)&&!accounts.contains(id));}
    boolean take(UUID id,Site s,long now){
        if(!available(id,s,now))return false;
        if(now>day){day=now;hit.clear();accounts.clear();}
        hit.add(s);accounts.add(id);return true;
    }
    CompoundTag save(){
        var t=new CompoundTag();t.putLong("Day",day);
        var sites=new CompoundTag();for(var s:hit)sites.putBoolean(s.name(),true);t.put("Sites",sites);
        var a=new CompoundTag();for(var id:accounts)a.putBoolean(id.toString(),true);t.put("Accounts",a);return t;
    }
    void load(CompoundTag t,long now){
        day=t.getLong("Day");hit.clear();accounts.clear();
        if(day< -1||day>now)throw new IllegalStateException("Invalid raid day");
        var sites=t.getCompound("Sites");for(var s:Site.values())if(sites.getBoolean(s.name()))hit.add(s);
        var a=t.getCompound("Accounts");for(var id:a.getAllKeys())if(a.getBoolean(id))accounts.add(UUID.fromString(id));
        if(hit.size()!=accounts.size()||day<0&&!hit.isEmpty())throw new IllegalStateException("Invalid raid settlement");
    }
}
