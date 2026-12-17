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
    private final ResidentEconomy economy;private final CivicGarden civic;private final TerritorialContracts interventions;private final IndustrialCooperation cooperation;private final NightSupply nightSupply;
    private final PatrolSkirmish engagement=new PatrolSkirmish();
    private final NamespacedKey key;private final ResidentArt art;private final ResidentPathing pathing;
    private final Map<Role,Villager> actors=new EnumMap<>(Role.class);
    private final Map<Role,Point> last=new EnumMap<>(Role.class);
    private final Map<Role,Plan> plans=new EnumMap<>(Role.class);
    private final Map<Role,Integer> retry=new EnumMap<>(Role.class);
    private final Map<Role,Point> movementTarget=new EnumMap<>(Role.class),movementGoal=new EnumMap<>(Role.class);
    DistrictResidents(JavaPlugin plugin,World world,ResidentEconomy economy,CivicGarden civic,TerritorialContracts interventions,IndustrialCooperation cooperation,NightSupply nightSupply){
        this.world=world;this.economy=economy;this.civic=civic;this.interventions=interventions;this.cooperation=cooperation;this.nightSupply=nightSupply;key=new NamespacedKey(plugin,"district_resident");art=new ResidentArt(plugin);pathing=new ResidentPathing(plugin);
    }
    void configurePaths(java.util.function.Supplier<WalkGraph> graph){pathing.configure(graph);}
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
        art.remove(role);Villager v=actors.remove(role);
        if(v!=null&&v.isValid()){last.put(role,point(v.getLocation()));v.remove();}
        retry.remove(role);movementTarget.remove(role);movementGoal.remove(role);pathing.remove(role);
    }
    void visualTick(){art.sync(actors);}
    void close(){art.close();for(Role role:Role.values())remove(role);pathing.clear();plans.clear();engagement.reset();}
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
            Plan projectPlan=role==Role.ROOK?cooperation.transportPlan(tick):null;
            Plan nightPlan=role==Role.LIO?nightSupply.npcPlan(tick):null;
            Plan patrol=FactionPatrols.plan(role,tick,incident);
            Plan plan=nightPlan!=null?nightPlan:projectPlan!=null?projectPlan:civicPlan!=null?civicPlan:patrol!=null?patrol:ResidentRoutine.plan(role,tick,economy.rookCargo(),economy.transferDue(day));
            if(FactionPatrols.patrol(role)&&interventions.injuredUntil(role)>tick){patrol=null;plan=new Plan(role.home,"Recuperación de lesiones",false);}
            plans.put(role,plan);
            Villager v=actors.get(role);
            if(v!=null&&(!v.isValid()||v.isDead()||!near(v.getLocation(),players,64))){remove(role);v=null;}
            if(v!=null&&FactionPatrols.patrol(role)&&(patrol==null||interventions.injuredUntil(role)>tick))v.getEquipment().setItemInMainHand(null);
            if(v==null){
                boolean custody=role==Role.LIO&&nightSupply.npcCarrying()||role==Role.ROOK&&(economy.rookCargo()||cooperation.pending()&&cooperation.transit()==IndustrialCooperation.Transit.CARRYING)||role==Role.ADA&&(civic.cargo()>0||civic.nutrient()==2);
                Point origin=role==Role.ROOK&&economy.rookCargo()?ROOK_WORKSHOP:role==Role.ADA&&civicPlan!=null?civic.origin():civicPlan!=null?role.work:plan.destination();
                if(nightPlan!=null)origin=nightSupply.npcCarrying()?NightSupply.PICKUP:role.work;
                if(patrol!=null)origin=role.work;
                if(projectPlan!=null)origin=cooperation.transit()==IndustrialCooperation.Transit.CARRYING?IndustrialCooperation.TERMINAL:role.work;
                Point pos=last.getOrDefault(role,origin);
                if(!custody&&civicPlan==null&&patrol==null&&projectPlan==null&&nightPlan==null&&(!safe(pos)||!near(at(pos),players,56)))pos=plan.destination();
                if(!safe(pos)||!near(at(pos),players,56))continue;
                v=spawn(role,pos);actors.put(role,v);
            }
            if(arrived(role,plan.destination())){
                v.getPathfinder().stopPathfinding();v.setAI(false);movementTarget.remove(role);movementGoal.remove(role);pathing.remove(role);retry.remove(role);
                v.customName(Component.text(role.label+" · "+plan.activity()));
                if(FactionPatrols.patrol(role)&&!FactionPatrols.mobilized(incident,tick))v.getEquipment().setItemInMainHand(null);
                if(civicPlan!=null){
                    if(role==Role.ADA){var task=civic.task(tick);if(task==CivicGarden.Task.PLANT||task==CivicGarden.Task.HARVEST||task==CivicGarden.Task.PICKUP&&staffed(Role.NELA)||task==CivicGarden.Task.DELIVER&&staffed(Role.IVO)){clock.flush();civic.act(task,tick);}}
                    else if(staffed(Role.IVO)){clock.flush();civic.citizenMeal(role,tick);}
                }
                if(role==Role.LIO&&nightPlan!=null){
                    if(nightSupply.npcCarrying()){
                        if(staffed(Role.NIGHT_COOK)){clock.flush();nightSupply.npcDeliver(tick);}
                    }else if(staffed(Role.IVO)){clock.flush();nightSupply.npcPickup(tick);}
                }
                if(role==Role.ROOK){
                    if(projectPlan!=null){if(cooperation.transit()!=IndustrialCooperation.Transit.WAITING||staffed(Role.DISPATCHER)){clock.flush();cooperation.carry(tick,cooperation.transit());}}
                    else if(economy.rookCargo()){
                        if(plan.destination().equals(ROOK_MARKET)&&staffed(Role.NELA)){clock.flush();economy.deliverRookKit(day);}
                        else if(plan.destination().equals(ROOK_WORKSHOP)){clock.flush();economy.returnRookKit();}
                    }else if(plan.destination().equals(ROOK_WORKSHOP)&&tick%24000>=12000&&tick%24000<18000&&staffed(Role.TARO)&&economy.transferDue(day)){clock.flush();economy.reserveRookKit(day);}
                }
                continue;
            }
            v.customName(Component.text(role.label+(role==Role.LIO&&nightSupply.npcCarrying()?" · Transportando víveres":" · En camino")));
            Point goal=plan.destination();
            Point prior=movementTarget.get(role);
            boolean changed=!goal.equals(movementGoal.get(role));
            boolean reached=prior!=null&&v.getLocation().distanceSquared(at(prior))<=1.0;
            if(!changed&&!reached&&tick<retry.getOrDefault(role,0))continue;
            Point next=pathing.target(role,point(v.getLocation()),goal,tick);
            if(!safe(next)){
                // Do not force-load a destination chunk or bridge an unloaded gap.
                v.getPathfinder().stopPathfinding();v.setAI(false);movementTarget.remove(role);movementGoal.put(role,goal);
                retry.put(role,tick+40);continue;
            }
            v.setAI(true);
            boolean started=v.getPathfinder().moveTo(at(next),.9);
            movementTarget.put(role,next);movementGoal.put(role,goal);
            if(!started){v.getPathfinder().stopPathfinding();v.setAI(false);v.customName(Component.text(role.label+" · Ruta bloqueada"));}
            retry.put(role,tick+(next.equals(goal)?100:40));
        }
        resolvePatrol(clock,incident,players);
    }
    private int present(TerritorialContracts.Incident i,boolean defender,int tick){
        int mask=0;Role[] team=FactionPatrols.team(i,defender);
        for(int rank=0;rank<team.length;rank++){
            Role role=team[rank];Point dest=FactionPatrols.position(i,defender,rank);
            Plan plan=plans.get(role);
            if(plan==null||!plan.destination().equals(dest)||!arrived(role,dest))continue;
            mask|=1<<rank;
        }
        return mask;
    }
    private Villager fighter(TerritorialContracts.Incident i,int index){return actors.get(FactionPatrols.role(i,index));}
    private void pose(Villager v,Role role,int hp){
        var w=FactionPatrols.weapon(role);
        if(hp<=0){v.getEquipment().setItemInMainHand(null);v.customName(Component.text(role.label+" · Herido / fuera de combate"));return;}
        var item=new org.bukkit.inventory.ItemStack(Material.PAPER);
        var meta=item.getItemMeta();meta.setCustomModelData(DistrictArt.weapon(w));item.setItemMeta(meta);
        if(!item.equals(v.getEquipment().getItemInMainHand())){v.getEquipment().setItemInMainHand(item);v.getEquipment().setItemInMainHandDropChance(0);}
        v.customName(Component.text(role.label+" · "+hp+" VIT"));
    }
    private void resolvePatrol(DistrictClock clock,TerritorialContracts.Incident i,List<Player> players)throws IOException{
        int tick=clock.tick();
        if(!FactionPatrols.mobilized(i,tick)||!arrived(FactionPatrols.defender(i),FactionPatrols.position(i,true))||!arrived(FactionPatrols.challenger(i),FactionPatrols.position(i,false))){engagement.reset();return;}
        Villager a=actors.get(FactionPatrols.defender(i)),b=actors.get(FactionPatrols.challenger(i));
        if(!a.hasLineOfSight(b)||a.getLocation().distanceSquared(b.getLocation())>16||!near(a.getLocation(),players,32)){engagement.reset();return;}
        int defenders=present(i,true,tick),challengers=present(i,false,tick),links=0;
        for(int x=0;x<3;x++)for(int y=0;y<3;y++)if((defenders&(1<<x))!=0&&(challengers&(1<<y))!=0){
            Villager u=fighter(i,x),v=fighter(i,y+3);
            if(u.getLocation().distanceSquared(v.getLocation())<=36&&u.hasLineOfSight(v)&&v.hasLineOfSight(u))links|=1<<(3*x+y);
        }
        var frame=engagement.observe(i.serial(),tick,defenders,challengers,links);
        for(int index=0;index<6;index++)if(((defenders|(challengers<<3))&(1<<index))!=0)pose(fighter(i,index),FactionPatrols.role(i,index),engagement.health(index));
        for(var action:frame.actions()){
            Villager from=fighter(i,action.from());
            if(action.reload()){from.customName(Component.text(FactionPatrols.role(i,action.from()).label+" · Recargando"));continue;}
            Villager to=fighter(i,action.target());
            var direction=to.getLocation().toVector().subtract(from.getLocation().toVector());
            from.setRotation((float)Math.toDegrees(Math.atan2(-direction.getX(),direction.getZ())),0);
            from.swingMainHand();world.spawnParticle(Particle.CRIT,to.getLocation().add(0,1,0),5,.15,.15,.15,0);
        }
        if(frame.lost()==null)return;
        clock.flush();
        if(interventions.autonomous(i.serial(),tick,frame.lost(),frame.injuredMask())){
            for(Player p:players)if(p.getLocation().distanceSquared(a.getLocation())<=400)p.sendActionBar(Component.text(frame.lost()?"Disputa local: cargamento perdido":"Disputa local: cargamento protegido"));
        }
        engagement.reset();
    }
}
