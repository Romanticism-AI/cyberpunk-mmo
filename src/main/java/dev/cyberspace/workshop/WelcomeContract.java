package dev.cyberspace.workshop;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;

/** Mara's one-time introductory commission. No extra contract slot, currency or XP. */
final class WelcomeContract {
    static final int OPENING_BAGS=HousingService.LAST-HousingService.FIRST+1, CONTRIBUTION=2;
    record Contribution(net.minecraft.world.item.ItemStack[] inventory,int[] lots){}
    static Contribution contribution(net.minecraft.world.Container inv,int slots){
        var copy=IndustrialInventory.copy(inv,slots);if(copy==null)return null;
        var item=WorkshopContent.SCRAP.get();int left=CONTRIBUTION;int[] lots=new int[MaterialLots.SIZE];
        // Do not consume retail, contaminated material or more valuable T2/T3 by accident.
        // Prefer standard before selected or superior; preserve each grade in the receiving market.
        for(int grade=ResourceQuality.STANDARD;grade<=ResourceQuality.PREMIUM;grade++){
            for(int i=0;i<copy.getContainerSize()&&left>0;i++){
                var stack=copy.getItem(i);
                if(!stack.is(item)||!ResourceQuality.harvested(stack)||ResourceQuality.tier(stack)!=1||ResourceQuality.grade(stack)!=grade)continue;
                int n=Math.min(left,stack.getCount());lots[grade]+=n;left-=n;
                var remaining=stack.copy();remaining.shrink(n);copy.setItem(i,remaining.isEmpty()?net.minecraft.world.item.ItemStack.EMPTY:remaining);
            }
        }
        return left==0?new Contribution(IndustrialInventory.snapshot(copy),lots):null;
    }
    enum Path { LOGISTICS("Logística"), RECOVERY("Recuperación"), FOOD("Alimentación"), TECHNICAL("Taller y química");
        final String label;Path(String label){this.label=label;}}
    enum Stage { NEW, ACTIVE, READY, CLAIMED }
    private record Entry(Stage stage,EnumSet<Path> paths){}
    private final Map<UUID,Entry> entries=new HashMap<>();
    private final Map<UUID,WorkshopLedger.Profession> focus=new HashMap<>();
    private int bags;
    void initialize(){if(!entries.isEmpty()||bags!=0)throw new IllegalStateException("Introductory stock already initialized");bags=OPENING_BAGS;}
    int stock(){return bags;}
    Stage stage(UUID id){var e=entries.get(id);return e==null?Stage.NEW:e.stage();}
    WorkshopLedger.Profession focus(UUID id){return focus.get(id);}
    boolean chooseFocus(UUID id,WorkshopLedger.Profession skill){
        if(stage(id)!=Stage.CLAIMED||focus.get(id)==skill)return false;
        if(skill==null)focus.remove(id);else focus.put(id,skill);return true;
    }
    int variety(UUID id){var e=entries.get(id);return e==null?0:e.paths().size();}
    boolean practiced(UUID id,Path path){var e=entries.get(id);return e!=null&&e.paths().contains(path);}
    boolean start(UUID id){
        if(id==null||stage(id)!=Stage.NEW)return false;
        entries.put(id,new Entry(Stage.ACTIVE,EnumSet.noneOf(Path.class)));return true;
    }
    boolean complete(UUID id,Path path){
        var e=entries.get(id);if(e==null||path==null)return false;
        boolean added=e.paths().add(path);
        if(e.stage()==Stage.ACTIVE){entries.put(id,new Entry(Stage.READY,e.paths()));return true;}
        return added;
    }
    boolean claim(UUID id){
        if(stage(id)!=Stage.READY)return false;
        var e=entries.get(id);entries.put(id,new Entry(Stage.CLAIMED,e.paths()));
        if(bags>0)bags--;return true;
    }
    CompoundTag save(){
        var tag=new CompoundTag();tag.putInt("Bags",bags);var players=new CompoundTag();
        entries.forEach((id,e)->{var row=new CompoundTag();row.putString("Stage",e.stage().name());int bits=0;for(var p:e.paths())bits|=1<<p.ordinal();row.putInt("Paths",bits);if(focus.containsKey(id))row.putString("Focus",focus.get(id).name());players.put(id.toString(),row);});
        tag.put("Players",players);return tag;
    }
    void load(CompoundTag tag){
        entries.clear();focus.clear();bags=tag.getInt("Bags");
        if(bags<0||bags>OPENING_BAGS)throw new IllegalStateException("Invalid introductory equipment stock");
        var players=tag.getCompound("Players");for(String key:players.getAllKeys()){
            var row=players.getCompound(key);
            try{
                var id=UUID.fromString(key);var stage=Stage.valueOf(row.getString("Stage"));
                int bits=row.getInt("Paths");if(bits<0||bits>=(1<<Path.values().length)||stage==Stage.NEW||((stage==Stage.ACTIVE)!=(bits==0)))throw new IllegalStateException("Invalid introductory commission");
                var paths=EnumSet.noneOf(Path.class);for(var p:Path.values())if((bits&(1<<p.ordinal()))!=0)paths.add(p);
                entries.put(id,new Entry(stage,paths));
                if(row.contains("Focus")){if(stage!=Stage.CLAIMED)throw new IllegalStateException("Focus before welcome completion");focus.put(id,WorkshopLedger.Profession.valueOf(row.getString("Focus")));}
            }catch(IllegalArgumentException malformed){throw new IllegalStateException("Invalid introductory commission account",malformed);}
        }
        long claimed=entries.values().stream().filter(e->e.stage()==Stage.CLAIMED).count();
        if(bags!=Math.max(0,OPENING_BAGS-claimed))throw new IllegalStateException("Introductory stock has no corresponding settlement");
    }
}
