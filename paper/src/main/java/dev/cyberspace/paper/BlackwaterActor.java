package dev.cyberspace.paper;
import java.io.IOException;
import java.util.*;
import java.util.function.Predicate;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
/** One bounded physical projection of the durable scrubber organism.
 * Native entity only provides ray tracing and hitbox; no native attacks/loot. */
final class BlackwaterActor {
    private final World world;private final BlackwaterBoss boss;private final ContainmentOperation operation;private final NamespacedKey key;
    private final FaunaArt art;private Husk actor;private int serial;private BlackwaterPattern pattern;private BlackwaterPattern.Frame frame;private Player striking;private double damage;
    private List<Player> present=List.of();
    BlackwaterActor(JavaPlugin plugin,World world,BlackwaterBoss boss,ContainmentOperation operation){
        this.world=world;this.boss=boss;this.operation=operation;key=new NamespacedKey(plugin,"blackwater_actor");art=new FaunaArt(plugin);
    }
    boolean tagged(Entity e){return e!=null&&e.getPersistentDataContainer().has(key,PersistentDataType.INTEGER);}
    private Location home(){return new Location(world,116.5,50,117.5);}
    private boolean inArena(Entity e){var l=e.getLocation();return e.getWorld()==world&&BlackwaterBoss.arena(l.getX(),l.getY(),l.getZ());}
    private boolean eligible(Player p){return p!=null&&p.isOnline()&&!p.isDead()&&inArena(p)&&operation.permitted(p.getUniqueId());}
    void close(){art.close();if(actor!=null&&actor.isValid())actor.remove();actor=null;serial=0;pattern=null;frame=null;striking=null;present=List.of();}
    boolean target(Player p,Entity e,double range,int tick){
        return e==actor&&actor!=null&&actor.isValid()&&boss.running(tick)&&boss.state().serial()==serial&&eligible(p)&&p.hasLineOfSight(actor)&&p.getEyeLocation().distanceSquared(actor.getLocation().add(0,1,0))<=range*range;
    }
    boolean hostile(Entity e,Player p,int tick){return e==actor&&striking==p&&boss.running(tick)&&eligible(p);}
    double damage(){return damage;}
    void visualTick(){
        if(actor==null){art.close();return;}
        var b=boss.state();int model=BlackwaterBoss.shield(b)?FaunaArt.BW_SHIELDED:frame!=null?FaunaArt.BW_WARNING:FaunaArt.BW_CORE;
        art.sync(List.of(actor),model,1.75f);
    }
    boolean hit(Player p,Entity e,double amount,double range,int tick,Predicate<Player> admitted,dev.cyberspace.core.CombatRules.Family family)throws IOException{
        if(!target(p,e,range,tick)||!Double.isFinite(amount)||amount<=0)return false;
        long players=world.getPlayers().stream().filter(admitted).filter(this::eligible).count();
        int hp=boss.hit(p.getUniqueId(),serial,(int)Math.min(Integer.MAX_VALUE,Math.max(1,Math.round(amount*2))),tick,players>=2,family);
        if(hp<0){p.sendActionBar(Component.text(players<2?"Blackwater · requiere dos residentes presentes":"Núcleo blindado · acciona ambas válvulas"));return false;}
        if(hp==0){close();p.sendActionBar(Component.text("Blackwater · núcleo neutralizado · sella el depurador"));}else actor.setHealth(hp/2.0);
        return true;
    }
    void tick(int tick,List<Player> players,Predicate<Player> vulnerable){
        if(!boss.running(tick)){close();return;}
        present=players.stream().filter(this::eligible).filter(vulnerable).toList();
        if(present.isEmpty()){close();return;}
        var b=boss.state();Location h=home();
        if(actor!=null&&(!actor.isValid()||actor.isDead()||serial!=b.serial())){close();present=players.stream().filter(this::eligible).filter(vulnerable).toList();}
        if(actor==null){
            if(!world.isChunkLoaded(h.getBlockX()>>4,h.getBlockZ()>>4)||!h.getBlock().isPassable()||!h.clone().add(0,1,0).getBlock().isPassable()||present.stream().anyMatch(p->p.getLocation().distanceSquared(h)<2.25))return;
            actor=world.spawn(h,Husk.class,a->{
                a.getPersistentDataContainer().set(key,PersistentDataType.INTEGER,b.serial());a.setPersistent(false);a.setRemoveWhenFarAway(false);a.setAdult();a.setSilent(true);a.setAI(false);a.setCanPickupItems(false);a.setCollidable(false);a.getEquipment().clear();Bukkit.getMobGoals().removeAllGoals(a);
                var attribute=a.getAttribute(Attribute.GENERIC_MAX_HEALTH);if(attribute!=null)attribute.setBaseValue(BlackwaterBoss.HP2/2.0);
                a.setHealth(b.hp()/2.0);a.setCustomNameVisible(true);
            });serial=b.serial();pattern=new BlackwaterPattern();
        }
        Player nearest=present.stream().min(Comparator.comparingDouble(p->p.getLocation().distanceSquared(h))).orElse(null);
        if(nearest==null)return;
        var l=nearest.getLocation();
        frame=pattern.tick(tick,true,b.unlock()==2,new BlackwaterPattern.Point(h.getX(),h.getZ()),new BlackwaterPattern.Point(l.getX(),l.getZ()));
        actor.customName(Component.text("BW-03 · "+b.hp()/2.0+" VIT · "+(BlackwaterBoss.shield(b)?"BLINDAJE":frame==null?"Recuperación":frame.attack()==BlackwaterPattern.Attack.SWEEP?"BARRIDO":"NUBE DE ESPORAS")));
        if(frame==null)return;
        var centre=frame.centre();double radius=BlackwaterPattern.radius(frame.attack());
        for(int i=0;i<20;i++){double angle=i*Math.PI/10;world.spawnParticle(frame.impact()?Particle.CRIT:Particle.DUST,new Location(world,centre.x()+Math.cos(angle)*radius,50.15,centre.z()+Math.sin(angle)*radius),1,0,0,0,0,frame.impact()?null:new Particle.DustOptions(Color.fromRGB(220,80,40),1.1f));}
        if(!frame.impact())return;
        for(Player p:present){
            if(!eligible(p)||!vulnerable.test(p)||!BlackwaterPattern.inside(frame,p.getLocation().getX(),p.getLocation().getZ())||!p.hasLineOfSight(actor))continue;
            striking=p;damage=BlackwaterPattern.damage(frame.attack());try{p.damage(damage,actor);}finally{striking=null;damage=0;}
        }
        frame=null;
    }
}
