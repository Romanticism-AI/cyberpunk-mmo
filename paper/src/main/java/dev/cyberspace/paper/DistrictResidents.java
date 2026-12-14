package dev.cyberspace.paper;

import java.io.IOException;
import java.util.*;
import java.util.function.Predicate;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import static dev.cyberspace.paper.ResidentRoutine.*;

/** One native actor per identity; real paths, no chunk tickets or teleport recovery.
 * Offscreen actors are transient; economic custody remains in the resident ledger. */
final class DistrictResidents {
    private final World world;
    private final ResidentEconomy economy;private final CivicGarden civic;private final TerritorialContracts interventions;
    private final FactionPatrols.Engagement engagement=new FactionPatrols.Engagement();
    private final NamespacedKey key;
    private final Map<Role,Villager> actors=new EnumMap<>(Role.class);
    private final Map<Role,Point> last=new EnumMap<>(Role.class);
    private final Map<Role,Plan> plans=new EnumMap<>(Role.class);
    private final Map<Role,Integer> retry=new EnumMap<>(Role.class);
    DistrictResidents(JavaPlugin plugin,World world,ResidentEconomy economy,CivicGarden civic,TerritorialContracts interventions){
        this.world=world;this.economy=economy;this.civic=civic;this.interventions=interventions;key=new NamespacedKey(plugin,"district_resident");
    }
    private Location at(Point p){return new Location(world,p.x()+.5,p.y(),p.z()+.5);}
    private Point point(Location p){return new Point(p.getBlockX(),p.getBlockY(),p.getBlockZ());}
    private boolean safe(Point p){
        return world.isChunkLoaded(p.x()>>4,p.z()>>4)&&world.getBlockAt(p.x(),p.y(),p.z()).isPassable()&&
            world.getBlockAt(p.x(),p.y()+1,p.z()).isPassable()&&world.getBlockAt(p.x(),p.y()-1,p.z()).getType().isSolid();
    }
    private boolean near(Location p,List<Player> players,double range){return players.stream().anyMatch(x->x.getLocation().distanceSquared(p)<=range*range);}
    private boolean arrived(Role role,Point dest){
        Villager v=actors.get(role);return v!=null&&v.isValid()&&!v.isDead()&&safe(dest)&&v.getLocation().distanceSquared(at(dest))<=2.25;
    }
    boolean staffed(Role role){
        Plan p=plans.get(role);return p!=null&&p.service()&&arrived(role,p.destination());
    }
    boolean nearby(Player p,Role role){
        Villager v=actors.get(role);return p!=null&&p.getWorld()==world&&v!=null&&v.isValid()&&p.getEyeLocation().distanceSquared(v.getLocation().add(0,1,0))<=25&&p.hasLineOfSight(v);
    }
    boolean accessible(Player p,String page){
        Role role=ResidentRoutine.service(page);if(role==null||p==null||p.getWorld()!=world||!staffed(role))return false;
        Villager v=actors.get(role);
        return p.getEyeLocation().distanceSquared(v.getLocation().add(0,1,0))<=25&&p.hasLineOfSight(v);
    }
    boolean tagged(Entity e){return e.getPersistentDataContainer().has(key,PersistentDataType.STRING);}
    Role role(Entity e){
        String id=e.getPersistentDataContainer().get(key,PersistentDataType.STRING);
        if(id==null)return null;
        try{Role role=Role.valueOf(id);return actors.get(role)==e?role:null;}catch(IllegalArgumentException ex){return null;}
    }
    String activity(Role role){Plan p=plans.get(role);return p==null?"Fuera de servicio":p.activity();}
    private void remove(Role role){
        Villager v=actors.remove(role);
        if(v!=null&&v.isValid()){last.put(role,point(v.getLocation()));v.remove();}
        retry.remove(role);
    }
    void close(){for(Role role:Role.values())remove(role);plans.clear();engagement.reset();}
    private Villager spawn(Role role,Point pos){
        return world.spawn(at(pos),Villager.class,v->{
            v.getPersistentDataContainer().set(key,PersistentDataType.STRING,role.name());
            v.setPersistent(false);v.setRemoveWhenFarAway(false);v.setAdult();v.setAgeLock(true);
            v.setCanPickupItems(false);v.setSilent(true);v.setCollidable(false);v.setInvulnerable(true);
            v.setRecipes(List.of());v.setProfession(role.guard()||role.faction()?Villager.Profession.ARMORER:Villager.Profession.NONE);
            v.customName(Component.text(role.label));v.setCustomNameVisible(true);
            Bukkit.getMobGoals().removeAllGoals(v);
        });
    }
    void tick(DistrictClock clock,List<Player> players)throws IOException{
        int tick=clock.tick();
        if(players.isEmpty()){close();return;}
        int day=tick/24000;
        var incident=interventions.incident();
        for(Role role:Role.values()){
            Plan civicPlan=role==Role.ADA?civic.plan(tick):civic.mealPlan(role,tick);
            Plan patrol=FactionPatrols.plan(role,tick,incident);
            Plan plan=civicPlan!=null?civicPlan:patrol!=null?patrol:ResidentRoutine.plan(role,tick,economy.rookCargo(),economy.transferDue(day));
            plans.put(role,plan);
            Villager v=actors.get(role);
            if(v!=null&&(!v.isValid()||v.isDead()||!near(v.getLocation(),players,64))){remove(role);v=null;}
            if(v==null){
                boolean custody=role==Role.ROOK&&economy.rookCargo()||role==Role.ADA&&(civic.cargo()>0||civic.nutrient()==2);
                Point origin=role==Role.ROOK&&economy.rookCargo()?ROOK_WORKSHOP:role==Role.ADA&&civicPlan!=null?civic.origin():civicPlan!=null?role.work:plan.destination();
                if(patrol!=null)origin=role.work;
                Point pos=last.getOrDefault(role,origin);
                if(!custody&&civicPlan==null&&patrol==null&&(!safe(pos)||!near(at(pos),players,56)))pos=plan.destination();
                if(!safe(pos)||!near(at(pos),players,56))continue;
                v=spawn(role,pos);actors.put(role,v);
            }
            if(arrived(role,plan.destination())){
                v.getPathfinder().stopPathfinding();v.setAI(false);
                v.customName(Component.text(role.label+" · "+plan.activity()));
                if(civicPlan!=null){
                    if(role==Role.ADA){var task=civic.task(tick);if(task==CivicGarden.Task.PLANT||task==CivicGarden.Task.HARVEST||task==CivicGarden.Task.PICKUP&&staffed(Role.NELA)||task==CivicGarden.Task.DELIVER&&staffed(Role.IVO)){clock.flush();civic.act(task,tick);}}
                    else if(staffed(Role.IVO)){clock.flush();civic.citizenMeal(role,tick);}
                }
                if(role==Role.ROOK){
                    if(economy.rookCargo()){
                        if(plan.destination().equals(ROOK_MARKET)&&staffed(Role.NELA)){clock.flush();economy.deliverRookKit(day);}
                        else if(plan.destination().equals(ROOK_WORKSHOP)){clock.flush();economy.returnRookKit();}
                    }else if(plan.destination().equals(ROOK_WORKSHOP)&&tick%24000>=12000&&tick%24000<18000&&staffed(Role.TARO)&&economy.transferDue(day)){clock.flush();economy.reserveRookKit(day);}
                }
                continue;
            }
            v.customName(Component.text(role.label+" · En camino"));
            if(!safe(plan.destination())){v.getPathfinder().stopPathfinding();v.setAI(false);continue;}
            if(tick>=retry.getOrDefault(role,0)){
                v.setAI(true);
                boolean started=v.getPathfinder().moveTo(at(plan.destination()),.9);
                if(!started){v.getPathfinder().stopPathfinding();v.setAI(false);v.customName(Component.text(role.label+" · Ruta bloqueada"));}
                retry.put(role,tick+100);
            }
        }
        resolvePatrol(clock,incident,players);
    }
    private int present(TerritorialContracts.Incident i,boolean defender,Villager opponent,int tick){
        int count=0;Role[] team=FactionPatrols.team(i,defender);
        for(int rank=0;rank<team.length;rank++){
            Role role=team[rank];Point dest=FactionPatrols.position(i,defender,rank);
            Plan plan=FactionPatrols.plan(role,tick,i);
            if(plan==null||!plan.destination().equals(dest)||!arrived(role,dest))continue;
            Villager v=actors.get(role);
            if(v.hasLineOfSight(opponent)&&v.getLocation().distanceSquared(opponent.getLocation())<=36){
                count++;
                if(tick%40==0)v.swingMainHand();
            }
        }
        return count;
    }
    private void resolvePatrol(DistrictClock clock,TerritorialContracts.Incident i,List<Player> players)throws IOException{
        int tick=clock.tick();
        if(!FactionPatrols.mobilized(i,tick)||!arrived(FactionPatrols.defender(i),FactionPatrols.position(i,true))||!arrived(FactionPatrols.challenger(i),FactionPatrols.position(i,false))){engagement.reset();return;}
        Villager a=actors.get(FactionPatrols.defender(i)),b=actors.get(FactionPatrols.challenger(i));
        if(!a.hasLineOfSight(b)||a.getLocation().distanceSquared(b.getLocation())>16||!near(a.getLocation(),players,32)){engagement.reset();return;}
        int defenders=present(i,true,b,tick),challengers=present(i,false,a,tick);
        Boolean lost=engagement.observe(i.serial(),tick,defenders,challengers);
        if(lost==null)return;
        clock.flush();
        if(interventions.autonomous(i.serial(),tick,lost)){
            for(Player p:players)if(p.getLocation().distanceSquared(a.getLocation())<=400)p.sendActionBar(Component.text(lost?"Disputa local: cargamento perdido":"Disputa local: cargamento protegido"));
        }
        engagement.reset();
    }
}
