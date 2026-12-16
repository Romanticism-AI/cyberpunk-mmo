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
import dev.cyberspace.core.CombatRules;

/** Native encounter stand-in, not a service NPC. All target and damage authorization
 * resolves against the current incident and exclusive resident claim. */
final class TerritorialActors {
    private final World world;private final TerritorialContracts contracts;private final NamespacedKey key;
    private Husk actor;private int serial;private InterventionTactics tactics;private InterventionTactics.Profile profile;private InterventionTactics.Phase phase=InterventionTactics.Phase.CHASE;
    private final CombatantArt art;private Player striking;private double strikeDamage;
    TerritorialActors(JavaPlugin plugin,World world,TerritorialContracts contracts){this.world=world;this.contracts=contracts;key=new NamespacedKey(plugin,"territorial_actor");art=new CombatantArt(plugin);}
    boolean tagged(Entity e){return e.getPersistentDataContainer().has(key,PersistentDataType.INTEGER);}
    void close(){art.close();if(actor!=null&&actor.isValid())actor.remove();actor=null;serial=0;tactics=null;profile=null;striking=null;strikeDamage=0;phase=InterventionTactics.Phase.CHASE;}
    boolean allowed(Player p,int tick){
        var c=contracts.contract(p.getUniqueId());Location l=p.getLocation();
        return p.getWorld()==world&&c!=null&&contracts.active(p.getUniqueId(),tick)&&c.sponsor().arena(l.getX(),l.getY(),l.getZ());
    }
    private boolean inArena(Entity e,TerritorialContracts.Sponsor s){Location l=e.getLocation();return e.getWorld()==world&&s.arena(l.getX(),l.getY(),l.getZ());}
    boolean target(Player p,Entity e,double range,int tick){
        var i=contracts.incident();
        return i!=null&&e!=null&&actor==e&&e.isValid()&&serial==i.serial()&&allowed(p,tick)&&contracts.mayFight(p.getUniqueId(),tick)&&inArena(e,i.sponsor())&&
            p.getEyeLocation().distanceSquared(e.getLocation().add(0,.9,0))<=range*range&&p.hasLineOfSight(e);
    }
    boolean hostile(Entity e,Player p,int tick){return striking==p&&profile!=null&&target(p,e,profile.range+1,tick);}
    double damage(){return strikeDamage;}
    void visualTick(){if(actor==null||profile==null){art.close();return;}art.sync(actor,profile==InterventionTactics.Profile.ENFORCER?CombatantArt.ENFORCER:CombatantArt.PULSE,DistrictArt.weapon(profile==InterventionTactics.Profile.ENFORCER?CombatRules.Weapon.INDUSTRIAL_RAM:CombatRules.Weapon.TECH),phase==InterventionTactics.Phase.WARNING);}
    private Location home(TerritorialContracts.Sponsor a){return new Location(world,a.x+.5,a.y,a.z+.5);}
    private boolean safe(Location l){return world.isChunkLoaded(l.getBlockX()>>4,l.getBlockZ()>>4)&&l.getBlock().isPassable()&&l.clone().add(0,1,0).getBlock().isPassable()&&l.clone().subtract(0,1,0).getBlock().getType().isSolid();}
    void tick(int tick,List<Player> players){
        var i=contracts.incident();
        if(i==null||i.reserved()!=1||tick>=i.ends()){close();return;}
        Player owner=players.stream().filter(p->allowed(p,tick)).findFirst().orElse(null);
        if(owner==null){close();return;}
        if(actor!=null&&(!actor.isValid()||actor.isDead()||serial!=i.serial()||!inArena(actor,i.sponsor())))close();
        if(actor==null){
            Location h=home(i.sponsor());
            if(!safe(h)||players.stream().anyMatch(p->p.getLocation().distanceSquared(h)<9))return;
            actor=world.spawn(h,Husk.class,a->{
                a.getPersistentDataContainer().set(key,PersistentDataType.INTEGER,i.serial());a.setPersistent(false);a.setRemoveWhenFarAway(false);
                a.setAdult();a.setCanPickupItems(false);a.setSilent(true);a.setAI(false);a.setCollidable(false);a.getEquipment().clear();
                var health=a.getAttribute(Attribute.GENERIC_MAX_HEALTH);if(health!=null)health.setBaseValue(TerritorialContracts.HP2/2.0);
                a.setHealth(i.health()/2.0);a.customName(Component.text("Intervención · agente de "+i.sponsor().rival().side.label));a.setCustomNameVisible(true);
                Bukkit.getMobGoals().removeAllGoals(a);
            });serial=i.serial();
            profile=i.sponsor().rival()==TerritorialContracts.Sponsor.SALVAGE?InterventionTactics.Profile.ENFORCER:InterventionTactics.Profile.PULSE;
            tactics=new InterventionTactics(profile);
        }
        boolean hostile=contracts.mayFight(owner.getUniqueId(),tick);
        double distance=actor.getLocation().distance(owner.getLocation());
        var frame=tactics.tick(tick,hostile,actor.hasLineOfSight(owner),distance);phase=frame.phase();
        actor.setAI(hostile);
        if(frame.move()&&hostile)actor.getPathfinder().moveTo(owner,.85);
        else actor.getPathfinder().stopPathfinding();
        if(hostile){var direction=owner.getEyeLocation().toVector().subtract(actor.getEyeLocation().toVector());
            if(direction.lengthSquared()>.001){var l=actor.getLocation();l.setDirection(direction);actor.setRotation(l.getYaw(),0);}}
        String activity=!hostile?"Advertencia":switch(phase){case CHASE->"Avanza";case WARNING->profile==InterventionTactics.Profile.PULSE?"CARGANDO PULSO":"PREPARA IMPACTO";case RECOVER->"Recuperación";case RELOAD->"Recargando";};
        actor.customName(Component.text(i.sponsor().rival().side.label+" · "+i.health()/2.0+" VIT · "+activity));
        if(frame.strike()&&target(owner,actor,profile.range+1,tick)){
            actor.swingMainHand();
            world.spawnParticle(Particle.CRIT,owner.getLocation().add(0,1,0),4,.2,.2,.2,0);
            striking=owner;strikeDamage=profile.damage;
            try{owner.damage(strikeDamage,actor);}finally{striking=null;strikeDamage=0;}
        }
    }
    boolean hit(Player p,Entity target,double damage,double range,CombatRules.Family family,int tick,int day)throws IOException{
        if(!target(p,target,range,tick)||damage<=0||!Double.isFinite(damage))return false;
        var result=contracts.strike(p.getUniqueId(),serial,(int)Math.max(1,Math.round(2*damage)),family,tick,day);
        if(result==null)return false;
        if(result.won()){close();p.sendActionBar(Component.text("Intervención resuelta · +18 cr · +1 mérito de Mara"));}
        else actor.setHealth(result.health()/2.0);
        return true;
    }
}
