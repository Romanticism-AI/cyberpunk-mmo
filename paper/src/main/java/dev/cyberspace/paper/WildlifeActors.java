package dev.cyberspace.paper;
import java.io.IOException;
import java.util.*;
import java.util.function.Predicate;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import static dev.cyberspace.paper.Wildlife.Species.*;

/** Physical native bats and silverfish placeholders for mutants. Corpse and guano
 * interactions resolve against persistent serials, never native entity loot. */
final class WildlifeActors {
    private static final int[][] ROOSTS={{76,62,112},{80,62,113},{84,62,115},{86,62,119},{89,62,117},{89,62,112}};
    private static final int[][] DEEP={{76,50,114},{79,50,116},{74,50,119},{72,50,115},{96,50,116},{102,50,119},{112,50,116},{118,50,119}};
    private record Slot(Wildlife.Species type,int id){}
    private record Mark(Slot slot,boolean guano){}
    private record Visual(Interaction hit,ItemDisplay display,Wildlife.Pile pile){}
    private record Gathering(Mark mark,Wildlife.Pile pile,int due,boolean skilled,int held){}
    private final World world;private final Wildlife wild;private final NamespacedKey key;
    private final Map<Slot,LivingEntity> animals=new HashMap<>();
    private final FaunaArt fauna;
    private final Map<Slot,MutantAttack> attacks=new HashMap<>();
    private LivingEntity striking;private Player victim;private double strikeDamage;
    private final Map<Mark,Visual> piles=new HashMap<>();
    private final Map<UUID,Gathering> gathering=new HashMap<>();
    WildlifeActors(JavaPlugin plugin,World world,Wildlife wild){this.world=world;this.wild=wild;key=new NamespacedKey(plugin,"wildlife");fauna=new FaunaArt(plugin);}
    static boolean habitat(Location p,Wildlife.Species t){return t==BAT?SewerActors.habitat(p):DistrictCampaign.zone(p.getX(),p.getY(),p.getZ())==DistrictCampaign.Zone.DEEP;}
    boolean allowed(Player p){return habitat(p.getLocation(),BAT)||habitat(p.getLocation(),MUTANT)&&wild.permitted(p.getUniqueId(),MUTANT);}
    boolean tagged(Entity e){return e.getPersistentDataContainer().has(key,PersistentDataType.STRING);}
    private void tag(Entity e,String id){e.getPersistentDataContainer().set(key,PersistentDataType.STRING,id);e.setPersistent(false);}
    private Location at(int[] p){return new Location(world,p[0]+.5,p[1],p[2]+.5);}
    private boolean loaded(Location p){return world.isChunkLoaded(p.getBlockX()>>4,p.getBlockZ()>>4);}
    private boolean safe(Location p,Wildlife.Species t,boolean floor){
        return loaded(p)&&habitat(p,t)&&p.getBlock().isEmpty()&&(floor?p.clone().add(0,1,0).getBlock().isEmpty()&&p.clone().subtract(0,1,0).getBlock().getType().isSolid():p.clone().subtract(0,1,0).getBlock().isEmpty());
    }
    private int cell(Location l){return 1+(l.getBlockX()-70)*256+(l.getBlockZ()-110)*16+(l.getBlockY()-48);}
    private Location location(int cell){int n=cell-1;return new Location(world,70+n/256+.5,48+n%16,110+(n%256)/16+.5);}
    private Location floor(Location l,Wildlife.Species t){
        Location p=new Location(world,l.getBlockX()+.5,l.getBlockY(),l.getBlockZ()+.5);
        for(int i=0;i<8&&habitat(p,t);i++,p.subtract(0,1,0))if(safe(p,t,true))return p;
        return null;
    }
    private void remove(Slot slot){attacks.remove(slot);LivingEntity a=animals.remove(slot);if(a!=null&&a.isValid())a.remove();}
    private void remove(Mark mark){Visual v=piles.remove(mark);if(v!=null){v.hit.remove();v.display.remove();}}
    void release(UUID p){gathering.remove(p);}
    boolean busy(UUID p){return gathering.containsKey(p);}
    void visualTick(){fauna.sync(animals.entrySet().stream().filter(e->e.getKey().type==MUTANT).map(Map.Entry::getValue).toList(),a->{Slot s=slot(a);return s!=null&&s.id>=4?FaunaArt.SPORE_MUTANT:FaunaArt.MUTANT;},.67f);}
    void close(){fauna.close();for(var slot:List.copyOf(animals.keySet()))remove(slot);for(var mark:List.copyOf(piles.keySet()))remove(mark);gathering.clear();}
    private Slot slot(Entity target){for(var row:animals.entrySet())if(row.getValue()==target)return row.getKey();return null;}
    private Mark mark(Entity target){for(var row:piles.entrySet())if(row.getValue().hit==target)return row.getKey();return null;}
    private boolean near(Player p,Entity target,Wildlife.Species type,double range){
        return p.getWorld()==world&&habitat(p.getLocation(),type)&&habitat(target.getLocation(),type)&&wild.permitted(p.getUniqueId(),type)&&p.getEyeLocation().distanceSquared(target.getLocation().add(0,.2,0))<=range*range&&p.hasLineOfSight(target);
    }
    boolean target(Player p,Entity target,double range){Slot slot=slot(target);return slot!=null&&target.isValid()&&near(p,target,slot.type,range);}
    boolean hostile(Entity attacker,Player p){return attacker==striking&&p==victim&&attacker!=null&&near(p,attacker,MUTANT,9);}
    double damage(){return strikeDamage;}
    private static MutantAttack.Point point(Location p){return new MutantAttack.Point(p.getX(),p.getY(),p.getZ());}
    private boolean territory(Slot slot,Location p){return habitat(p,MUTANT)&&MutantAttack.territory(slot.id,point(at(DEEP[slot.id])),point(p));}
    boolean hit(Player p,Entity target,double damage,double range,int tick,int day)throws IOException{
        Slot slot=slot(target);if(slot==null||!target(p,target,range)||damage<=0||!Double.isFinite(damage))return false;
        LivingEntity a=animals.get(slot);if(a.getNoDamageTicks()>0)return false;
        Location ground=floor(a.getLocation(),slot.type);if(ground==null)ground=at(slot.type==BAT?ROOSTS[slot.id]:DEEP[slot.id]);
        if(slot.type==BAT)ground=floor(ground,BAT);
        if(ground==null||!safe(ground,slot.type,true))return false;
        Wildlife.Animal old=wild.animal(slot.type,slot.id);
        int hp=wild.strike(p.getUniqueId(),slot.type,slot.id,old.generation(),Math.max(1,(int)Math.round(damage*2)),tick,cell(ground),day);
        if(hp<0)return false;
        if(hp==0){remove(slot);p.sendActionBar(Component.text("Cadáver recuperable · prioridad al mayor daño · 20 s"));}
        else{a.setHealth(hp/2.0);a.setNoDamageTicks(10);}
        return true;
    }
    void interact(Player p,Entity target,int tick,Predicate<Player> hand)throws IOException{
        Mark m=mark(target);if(m==null||!near(p,target,m.slot.type,5)||!hand.test(p)||busy(p.getUniqueId()))return;
        Visual v=piles.get(m);boolean skilled=m.guano&&wild.specialist(p.getUniqueId(),AdvancedRecovery.Tool.SCOOP);
        if(m.slot.type==MUTANT&&!wild.specialist(p.getUniqueId(),AdvancedRecovery.Tool.SAMPLER)){p.sendActionBar(Component.text("Requiere muestreador biológico N15/R3"));return;}
        int duration=m.guano?(skilled?220:360):m.slot.type==MUTANT?240:20;
        if(tick>Integer.MAX_VALUE-duration)return;
        gathering.put(p.getUniqueId(),new Gathering(m,v.pile,tick+duration,skilled,p.getInventory().getHeldItemSlot()));
        p.sendActionBar(Component.text("Recuperando recurso · "+duration/20+" s"));
    }
    void tick(int tick,int day,Predicate<Player> admitted,Predicate<Player> hand,Predicate<Player> vulnerable)throws IOException{
        int livingMutants=0;
        for(Wildlife.Species t:Wildlife.Species.values()){
            List<Player> present=world.getPlayers().stream().filter(p->admitted.test(p)&&habitat(p.getLocation(),t)&&wild.permitted(p.getUniqueId(),t)).toList();
            for(int i=0;i<t.cap;i++){
                Slot slot=new Slot(t,i);LivingEntity a=animals.get(slot);
                if(a!=null&&(!a.isValid()||a.isDead()||!habitat(a.getLocation(),t)||present.isEmpty())){remove(slot);a=null;}
                if(a==null&&!present.isEmpty()){
                    Location home=at(t==BAT?ROOSTS[i]:DEEP[i]);
                    if(safe(home,t,t==MUTANT)&&present.stream().noneMatch(p->p.getLocation().distanceSquared(home)<9)&&wild.admit(t,i,tick,java.util.concurrent.ThreadLocalRandom.current().nextInt(1201))){
                        Wildlife.Animal state=wild.animal(t,i);
                        a=t==BAT?world.spawn(home,Bat.class,b->{b.setAwake(true);}):world.spawn(home,Silverfish.class,b->{b.setRemoveWhenFarAway(false);b.setCanPickupItems(false);b.setCollidable(false);Bukkit.getMobGoals().removeAllGoals(b);});
                        tag(a,t.name()+i);a.customName(Component.text(t==BAT?"Murciélago U01":MutantAttack.kind(i).label));a.setCustomNameVisible(t==MUTANT);a.setSilent(true);
                        var health=a.getAttribute(Attribute.GENERIC_MAX_HEALTH);if(health!=null)health.setBaseValue(t.hp2/2.0);a.setHealth(state.health()/2.0);animals.put(slot,a);
                    }
                }
                if(a!=null){
                    if(t==MUTANT){livingMutants++;mutantTick(slot,(Silverfish)a,present,tick,vulnerable);
                    }else{
                        Location ground=floor(a.getLocation(),BAT);
                        if(ground!=null&&wild.guano(i)==null)wild.produceGuano(i,wild.animal(t,i).generation(),tick,cell(ground),java.util.concurrent.ThreadLocalRandom.current().nextInt(1201));
                    }
                }
                sync(new Mark(slot,false),wild.corpse(t,i),tick,present);
                if(t==BAT)sync(new Mark(slot,true),wild.guano(i),tick,present);
            }
        }
        if(livingMutants>=2)wild.condensed(tick,livingMutants);
        for(var id:List.copyOf(gathering.keySet())){
            Gathering g=gathering.get(id);Visual v=piles.get(g.mark);Player p=Bukkit.getPlayer(id);
            if(p==null||!admitted.test(p)||v==null||!v.pile.equals(g.pile)||!near(p,v.hit,g.mark.slot.type,5)||p.getInventory().getHeldItemSlot()!=g.held||!hand.test(p)){release(id);continue;}
            if(tick<g.due){p.sendActionBar(Component.text("Recuperando · "+((g.due-tick+19)/20)+" s"));continue;}
            release(id);
            if(wild.collect(id,g.mark.slot.type,g.mark.slot.id,g.pile,g.mark.guano,g.skilled,tick,day)){remove(g.mark);p.sendActionBar(Component.text("Recurso recuperado"));}
            else p.sendActionBar(Component.text("Sin capacidad, prioridad ajena o herramienta no válida"));
        }
    }
    private void mutantTick(Slot slot,Silverfish mutant,List<Player> present,int tick,Predicate<Player> vulnerable){
        Location pos=mutant.getLocation(),home=at(DEEP[slot.id]);
        boolean local=territory(slot,pos);
        Player nearest=local?present.stream().filter(vulnerable).filter(p->territory(slot,p.getLocation())&&p.getLocation().distanceSquared(pos)<100&&p.hasLineOfSight(mutant))
            .min(Comparator.comparingDouble(p->p.getLocation().distanceSquared(pos))).orElse(null):null;
        var kind=MutantAttack.kind(slot.id);var pattern=attacks.computeIfAbsent(slot,k->new MutantAttack(kind));
        // Preserve a committed warning if the victim dodges; damage checks the
        // fixed circle rather than a homing target.
        var frame=pattern.tick(tick,local,point(pos),nearest==null?null:point(nearest.getLocation()));
        if(frame!=null){
            mutant.getPathfinder().stopPathfinding();mutant.setAI(false);
            mutant.customName(Component.text(kind.label+(frame.impact()?" · impacto":kind==MutantAttack.Kind.BITE?" · ¡MORDIDA!":" · ¡ESPORAS!")));
            var centre=frame.centre();
            for(int i=0;i<12;i++){
                double angle=i*Math.PI/6;
                Location mark=new Location(world,centre.x()+Math.cos(angle)*kind.radius,centre.y()+.1,centre.z()+Math.sin(angle)*kind.radius);
                if(loaded(mark))world.spawnParticle(frame.impact()?Particle.CRIT:Particle.DUST,mark,1,0,0,0,0,frame.impact()?null:new Particle.DustOptions(kind==MutantAttack.Kind.BITE?Color.fromRGB(206,105,49):Color.fromRGB(132,199,74),.8f));
            }
            if(frame.impact())for(Player p:present){
                if(!vulnerable.test(p)||!territory(slot,p.getLocation())||!MutantAttack.inside(frame,point(p.getLocation()))||!near(p,mutant,MUTANT,9))continue;
                striking=mutant;victim=p;strikeDamage=kind.damage;try{p.damage(strikeDamage,mutant);}finally{striking=null;victim=null;strikeDamage=0;}
            }
            return;
        }
        mutant.customName(Component.text(kind.label+" · "+wild.animal(MUTANT,slot.id).health()/2.0+" VIT"));
        Location goal=nearest==null?home:nearest.getLocation();
        if(!loaded(goal)||pos.distanceSquared(goal)<.7||nearest!=null&&kind==MutantAttack.Kind.SPORE&&pos.distanceSquared(goal)<=16){mutant.getPathfinder().stopPathfinding();mutant.setAI(false);return;}
        mutant.setAI(true);
        if(!mutant.getPathfinder().moveTo(goal,.85)){mutant.getPathfinder().stopPathfinding();mutant.setAI(false);}
    }
    private void sync(Mark mark,Wildlife.Pile pile,int tick,List<Player> present)throws IOException{
        if(pile!=null&&tick>=pile.expiry()){wild.expire(mark.slot.type,mark.slot.id,mark.guano,tick);pile=null;}
        if(pile==null||present.isEmpty()){remove(mark);return;}
        Location at=location(pile.cell());
        if(!safe(at,mark.slot.type,true)){remove(mark);return;}
        Visual old=piles.get(mark);if(old!=null&&old.pile.equals(pile)&&old.hit.isValid()&&old.display.isValid())return;
        remove(mark);
        Interaction hit=world.spawn(at,Interaction.class,e->{e.setInteractionWidth(.8f);e.setInteractionHeight(.5f);e.setResponsive(true);tag(e,"pile");});
        ItemDisplay display=world.spawn(at.clone().add(0,.25,0),ItemDisplay.class,e->{e.setItemStack(FaunaArt.model(mark.guano?FaunaArt.GUANO:mark.slot.type==BAT?FaunaArt.BAT_BODY:FaunaArt.MUTANT_BODY));e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);e.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(),new org.joml.Quaternionf(),new org.joml.Vector3f(.65f),new org.joml.Quaternionf()));tag(e,"pile");});
        piles.put(mark,new Visual(hit,display,pile));
    }
}
