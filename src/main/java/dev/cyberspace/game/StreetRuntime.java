package dev.cyberspace.game;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.logging.LogUtils;
import dev.cyberspace.Cyberspace;
import dev.cyberspace.core.Rules;
import dev.cyberspace.core.LabLayout;
import dev.cyberspace.core.Rules.*;
import static dev.cyberspace.core.Rules.*;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.slf4j.Logger;
import java.util.*;

/** One isolated overworld laboratory, main server thread only. */
public final class StreetRuntime {
    private static final Logger LOG=LogUtils.getLogger();
    private static final Map<ServerLevel,StreetRuntime> LABS=new IdentityHashMap<>();
    private static final int Y=LabLayout.FLOOR;
    private static final AABB AREA=new AABB(0,Y,0,LabLayout.WIDTH,Y+5,LabLayout.DEPTH);
    private static final AABB OBSERVE=AREA.inflate(16,12,16);
    private final ServerLevel level;
    private final Vec3 layoutOffset;
    private final EnumMap<Role,Actor> actors=new EnumMap<>(Role.class);
    private final Incident incident=new Incident();
    private final List<Bolt> bolts=new ArrayList<>();
    private long tick=0, decisions=0, routeCalls=0, routeFailures=0, hits=0, shots=0, elapsedNanos=0,maxNanos=0;
    private int pathBudget=2;
    private long lastNoise=-10000;
    private Vec3 noise=Vec3.ZERO, incidentOrigin=Vec3.ZERO;
    private boolean active=false, armed=false, fixture=false, missingLogged=false;
    private final long[] samples=new long[1200]; private int sampleCount=0;
    private static Vec3 p(int x,int z){return new Vec3(x+.5,Y+1,z+.5);}
    private static Vec3 p(LabLayout.Point p){return p(p.x(),p.z());}
    private static Vec3 home(Role r){return p(LabLayout.home(r));}
    private static Vec3 cover(Role r){return p(LabLayout.cover(r));}
    private static Vec3 exposure(Role r){return p(LabLayout.exposure(r));}
    private static Vec3[] route(Role r){return Arrays.stream(LabLayout.route(r)).map(StreetRuntime::p).toArray(Vec3[]::new);}
    private static boolean protectedZone(Vec3 v){return LabLayout.protectedArea(v.x,v.z);}
    private static boolean arrived(StreetNpc n,Vec3 v){return n.position().distanceToSqr(v)<1.5;}
    private static final class Actor {
        final Role role; final Brain brain; final RouteWatch watch=new RouteWatch(); final AlertGate gate=new AlertGate();
        StreetNpc npc; UUID uuid; Vec3 destination, progressPos,lastKnown,lastKnownEye,coverPos; int waypoint=0; boolean routeFailed=false, coverOK=false;
        long coverChecked=-10000, nextRoute=0, homeSince=-1; HelpEvent simulatedReceived; String reason="inicio"; State logged=null;
        Actor(Role r,StreetNpc n){role=r;npc=n;uuid=n.getUUID();brain=new Brain(r);}
    }
    private record Bolt(Role owner,Role target,Vec3 pos,Vec3 velocity,int age,int incidentId){}
    StreetRuntime(ServerLevel l){this(l,Vec3.ZERO);}
    private StreetRuntime(ServerLevel l,Vec3 offset){level=l;layoutOffset=offset;}
    private Vec3 world(Vec3 local){return local.add(layoutOffset);}
    private boolean inProtectedZone(Vec3 pos){return protectedZone(pos.subtract(layoutOffset));}
    private Vec3 actorHome(Role role){return world(home(role));}
    private Vec3[] actorRoute(Role role){return Arrays.stream(route(role)).map(this::world).toArray(Vec3[]::new);}

    // An isolated GameTest drives the same tick body without registering in LABS or requiring a real player.
    static StreetRuntime isolatedFixture(ServerLevel level,BlockPos floor,StreetNpc... npcs){
        StreetRuntime runtime=new StreetRuntime(level,new Vec3(floor.getX(),floor.getY()-Y,floor.getZ()));
        for(StreetNpc npc:npcs)runtime.actors.put(npc.role(),new Actor(npc.role(),npc));
        return runtime;
    }
    State actorState(Role role){return actors.get(role).brain.state;}
    // Package-private fixture controls and read-only observations; no alternate decision logic.
    void armEncounter(){armed=true;}
    int incidentId(){return incident.id;}
    boolean incidentActive(){return incident.active();}
    long incidentStarted(){return incident.started;}
    long shotCount(){return shots;}
    void recordNoise(Vec3 position){noise=position;lastNoise=tick;}

    public static void stopped(ServerStoppedEvent e){LABS.clear();}
    public static void tick(ServerTickEvent.Post e){for(StreetRuntime lab:List.copyOf(LABS.values()))lab.step();}
    public static void commands(RegisterCommandsEvent e){
        e.getDispatcher().register(Commands.literal("cyberspace").requires(s->s.hasPermission(2))
          .then(Commands.literal("setup").executes(c->setup(c.getSource())))
          .then(Commands.literal("reset").executes(c->reset(c.getSource())))
          .then(Commands.literal("status").executes(c->with(c.getSource(),l->l.status(c.getSource()))))
          .then(Commands.literal("probe").executes(c->with(c.getSource(),l->l.probe(c.getSource()))))
          .then(Commands.literal("fixture").then(Commands.argument("kind",StringArgumentType.word()).executes(c->with(c.getSource(),l->l.fixture(c.getSource(),StringArgumentType.getString(c,"kind"))))))
          .then(Commands.literal("arm").executes(c->with(c.getSource(),l->{if(l.fixture)return fail(c.getSource(),"Usa reset para salir del fixture");l.armed=true;LOG.info("CV arm tick={}",l.tick);return 1;})))
          .then(Commands.literal("peace").executes(c->with(c.getSource(),l->{l.armed=false;l.end("admin peace");return 1;})))
          .then(Commands.literal("noise").executes(c->with(c.getSource(),l->{l.recordNoise(c.getSource().getPosition());LOG.info("CV noise {}",l.noise);return 1;})))
          .then(Commands.literal("wound").then(Commands.argument("role",StringArgumentType.word()).then(Commands.argument("hp",IntegerArgumentType.integer(1,20)).executes(c->with(c.getSource(),l->{Actor a=l.actor(StringArgumentType.getString(c,"role"));if(a==null||a.npc==null)return fail(c.getSource(),"Rol inválido o incapacitado");a.npc.setHealth(IntegerArgumentType.getInteger(c,"hp"));return 1;})))))
          .then(Commands.literal("ammo").then(Commands.argument("role",StringArgumentType.word()).then(Commands.argument("mag",IntegerArgumentType.integer(0,6)).then(Commands.argument("reserve",IntegerArgumentType.integer(0,12)).executes(c->with(c.getSource(),l->{Actor a=l.actor(StringArgumentType.getString(c,"role"));if(a==null||a.role==Role.C)return fail(c.getSource(),"Combatiente inválido");a.brain.magazine=IntegerArgumentType.getInteger(c,"mag");a.brain.reserve=IntegerArgumentType.getInteger(c,"reserve");a.brain.reloadUntil=-1;return 1;}))))))
          .then(Commands.literal("down").then(Commands.argument("role",StringArgumentType.word()).executes(c->with(c.getSource(),l->{Actor a=l.actor(StringArgumentType.getString(c,"role"));if(a==null||a.npc==null)return fail(c.getSource(),"Rol inválido");l.down(a,"admin");return 1;})))));
    }
    private Actor actor(String s){try{return actors.get(Role.valueOf(s.toUpperCase(Locale.ROOT)));}catch(IllegalArgumentException e){return null;}}
    private interface Op{int run(StreetRuntime l);}
    private static int with(CommandSourceStack s,Op op){StreetRuntime l=LABS.get(s.getLevel());return l==null?fail(s,"Usa setup o reset primero"):op.run(l);}
    private static int fail(CommandSourceStack s,String m){s.sendFailure(Component.literal(m));return 0;}
    private static void tell(CommandSourceStack s,String m){s.sendSuccess(()->Component.literal(m),false);}
    private static boolean loaded(ServerLevel l){for(int x=0;x<=31;x+=16)for(int z=0;z<=23;z+=16)if(!l.hasChunkAt(new BlockPos(x,Y,z)))return false;return true;}
    private static boolean permitted(CommandSourceStack s){return s.getLevel()==s.getServer().overworld()&&loaded(s.getLevel())&&OBSERVE.contains(s.getPosition());}
    private static int setup(CommandSourceStack s){
        if(!permitted(s))return fail(s,"Solo Overworld, cerca de 16 105 12 y cuatro chunks cargados");
        ServerLevel l=s.getLevel(); if(LABS.containsKey(l)||!l.getEntitiesOfClass(StreetNpc.class,AREA.inflate(2)).isEmpty())return fail(s,"Ya hay laboratorio: usa reset");
        for(int x=0;x<32;x++)for(int z=0;z<24;z++)for(int y=Y;y<=Y+4;y++)if(!l.getBlockState(new BlockPos(x,y,z)).isAir())return fail(s,"Volumen no vacío; usa mundo plano NUEVO a Y=100");
        for(int x=0;x<32;x++)for(int z=0;z<24;z++){
            Vec3 v=p(x,z); l.setBlock(new BlockPos(x,Y,z), (protectedZone(v)?Blocks.LIME_CONCRETE:(z>=17?Blocks.GRAY_CONCRETE:Blocks.LIGHT_GRAY_CONCRETE)).defaultBlockState(),3);
            if(LabLayout.solid(x,z))for(int y=Y+1;y<=Y+3;y++)l.setBlock(new BlockPos(x,y,z),Blocks.STONE_BRICKS.defaultBlockState(),3);
        }
        for(Role r:List.of(Role.A,Role.B)){Vec3 c=cover(r);l.setBlock(BlockPos.containing(c.x,Y,c.z),Blocks.YELLOW_CONCRETE.defaultBlockState(),3);Vec3 v=exposure(r);l.setBlock(BlockPos.containing(v.x,Y,v.z),Blocks.ORANGE_CONCRETE.defaultBlockState(),3);}
        return reset(s);
    }
    private static int reset(CommandSourceStack s){
        if(!permitted(s))return fail(s,"Zona no cargada o fuera del laboratorio");ServerLevel l=s.getLevel();
        if(!l.getBlockState(new BlockPos(15,Y+2,12)).is(Blocks.STONE_BRICKS)||!l.getBlockState(new BlockPos(3,Y,3)).is(Blocks.LIME_CONCRETE))return fail(s,"No hay recinto de prueba reconocible");
        StreetRuntime old=LABS.remove(l);if(old!=null)for(Actor a:old.actors.values())if(a.npc!=null)a.npc.discard();
        for(StreetNpc n:l.getEntitiesOfClass(StreetNpc.class,AREA.inflate(2)))n.discard();
        StreetRuntime lab=new StreetRuntime(l);for(Role r:Role.values()){StreetNpc n=lab.spawn(r,route(r)[0]);if(n==null){for(Actor a:lab.actors.values())a.npc.discard();return fail(s,"Fallo spawn, revisar log");}lab.actors.put(r,new Actor(r,n));}
        LABS.put(l,lab);tell(s,"Laboratorio: 3 NPC, paz inicial. /cyberspace arm habilita encuentros.");LOG.info("CV reset actors=3");return 1;
    }
    private StreetNpc spawn(Role r,Vec3 v){StreetNpc n=Cyberspace.NPC.get().create(level);if(n==null)return null;n.assign(r);n.moveTo(v.x,v.y,v.z,0,0);if(!level.noCollision(n)||!level.addFreshEntity(n))return null;return n;}
    private void step(){
        boolean on=loaded(level)&&level.players().stream().anyMatch(p->OBSERVE.contains(p.position())&&!p.isSpectator());
        step(on);
    }
    void step(boolean on){
        if(!on){if(active){for(Actor a:actors.values())if(a.npc!=null)a.npc.getNavigation().stop();LOG.info("CV paused tick={}",tick);}active=false;return;}
        // Rebind unloaded entities by UUID; never create a replacement for an unknown record.
        for(Actor a:actors.values()) if(a.npc!=null && a.npc.isRemoved()) {
            var entity=level.getEntity(a.uuid);
            if(entity instanceof StreetNpc n && n.role()==a.role && !n.isRemoved()){a.npc=n;a.destination=null;a.nextRoute=0;}
            else {if(!missingLogged)LOG.warn("CV paused missing entity role={} uuid={}; inspect or reset",a.role,a.uuid);missingLogged=true;active=false;return;}
        }
        missingLogged=false;
        if(fixture)return;
        if(!active){LOG.info("CV resumed tick={}",tick);for(Actor a:actors.values()){a.destination=null;a.nextRoute=0;}}active=true;
        long start=System.nanoTime(); tick++;pathBudget=2;
        Actor a=actors.get(Role.A),b=actors.get(Role.B);
        if(tick%10==0&&armed&&!incident.active()&&available(a)&&available(b)&&!inProtectedZone(a.npc.position())&&!inProtectedZone(b.npc.position())&&a.npc.distanceToSqr(b.npc)<=256&&visible(a.npc,b.npc)&&incident.start(tick,true)){
            incidentOrigin=a.npc.position().add(b.npc.position()).scale(.5);LOG.info("CV incident={} warning tick={}",incident.id,tick);
        }
        if(incident.active()&&(!available(a)||!available(b)||a.brain.withdrawing||b.brain.withdrawing||inProtectedZone(a.npc.position())||inProtectedZone(b.npc.position())))end("combatiente indisponible/seguro");
        if(incident.active()&&!incident.warning(tick)&&(!pursue(a)||!pursue(b)))end("limite persecucion");
        // Offset perception: 0/3/6 ticks. All path creation goes through a two-request budget.
        for(Actor x:actors.values())if(tick%10==x.role.ordinal()*3)decide(x);
        advanceBolts();long ns=System.nanoTime()-start;elapsedNanos+=ns;maxNanos=Math.max(maxNanos,ns);samples[(int)((tick-1)%samples.length)]=ns;sampleCount=Math.min(samples.length,sampleCount+1);
        if(tick%200==0)LOG.info("CV metrics tick={} actors={} decisions={} paths={} failures={} shots={} hits={} runtimeMeanUs={} runtimeMaxUs={}",tick,actors.values().stream().filter(x->x.npc!=null).count(),decisions,routeCalls,routeFailures,shots,hits,elapsedNanos/tick/1000,maxNanos/1000);
    }
    private boolean available(Actor a){return a!=null&&a.npc!=null&&a.npc.isAlive()&&!a.brain.withdrawing;}
    private Actor enemy(Actor a){return actors.get(a.role==Role.A?Role.B:Role.A);}
    private boolean pursue(Actor a){return a.npc!=null&&Rules.pursuit(tick,a.brain.lastSeen,a.npc.position().distanceTo(incidentOrigin));}
    private boolean visible(StreetNpc a,StreetNpc b){return a.distanceToSqr(b)<=SIGHT*SIGHT&&a.hasLineOfSight(b);}
    private boolean blockClear(Vec3 from,Vec3 to,StreetNpc context){return level.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,context)).getType()==HitResult.Type.MISS;}
    private boolean covered(StreetNpc n,Vec3 pos,Vec3 lastEye){return lastEye!=null&&!blockClear(lastEye,pos.add(0,n.getEyeHeight(),0),n);}
    private LivingEntity firstLiving(Vec3 from,Vec3 to,StreetNpc owner){LivingEntity first=null;double best=Double.POSITIVE_INFINITY;for(LivingEntity e:level.getEntitiesOfClass(LivingEntity.class,new AABB(from,to).inflate(1),x->x!=owner&&x.isAlive()&&!x.isSpectator())){var hit=e.getBoundingBox().inflate(.12).clip(from,to);if(e.getBoundingBox().contains(from)||hit.isPresent()){double d=e.getBoundingBox().contains(from)?0:from.distanceToSqr(hit.orElse(from));if(d<best){first=e;best=d;}}}return first;}
    private boolean shotClear(StreetNpc n,StreetNpc target){return shotClear(n,target,inProtectedZone(n.position())||inProtectedZone(target.position()));}
    // Shared production validation; explicit zone input allows isolated GameTest worlds.
    boolean shotClear(StreetNpc n,StreetNpc target,boolean inProtectedZone){double d=n.distanceTo(target);Vec3 from=n.getEyePosition(),to=target.getBoundingBox().getCenter();return Rules.validShot(n.role(),target.role(),d,visible(n,target),blockClear(from,to,n)&&firstLiving(from,to,n)==target,inProtectedZone);}
    private boolean usableCover(Actor a,Vec3 c,Vec3 threatEye){
        Actor rival=enemy(a);
        if(threatEye==null||(rival!=null&&c.equals(rival.coverPos))||!covered(a.npc,c,threatEye))return false;
        return level.getEntitiesOfClass(LivingEntity.class,new AABB(c.add(-.7,0,-.7),c.add(.7,2,.7)),
                e->e!=a.npc&&e.isAlive()&&!e.isSpectator()).isEmpty();
    }
    // Production selection. The observation is supplied by the caller, never read from an unseen rival.
    Vec3 selectCover(Role role,Vec3 threatEye){
        Actor a=actors.get(role);
        if(a==null||a.npc==null||role==Role.C)return null;
        if(threatEye==null){a.coverPos=null;a.coverOK=false;a.coverChecked=-10000;return null;}
        // Geometry and occupancy are cheap; never trust a stale positive cache for these.
        if(a.coverPos!=null&&!usableCover(a,a.coverPos,threatEye)){
            a.coverPos=null;a.coverOK=false;a.coverChecked=-10000;
        }
        if(tick-a.coverChecked<40||pathBudget==0)return a.coverOK?a.coverPos:null;
        a.coverChecked=tick;a.coverOK=false;a.coverPos=null;
        List<Vec3> candidates=new ArrayList<>(List.of(world(cover(Role.A)),world(cover(Role.B))));
        candidates.sort(Comparator.comparingDouble(c->a.npc.position().distanceToSqr(c)));
        for(Vec3 c:candidates){
            if(!usableCover(a,c,threatEye))continue;
            if(pathBudget==0)break;
            Path path=path(a.npc,c);
            if(path!=null&&path.canReach()){a.coverOK=true;a.coverPos=c;break;}
        }
        return a.coverPos;
    }
    private Vec3 exposureFor(Actor a){return world(world(cover(Role.B)).equals(a.coverPos)?exposure(Role.B):exposure(Role.A));}
    private void decide(Actor a){
        decisions++;
        if(a.npc==null){if(a.brain.downSince>=0&&tick-a.brain.downSince>=RESPAWN){StreetNpc n=spawn(a.role,actorHome(a.role));if(n!=null){a.npc=n;a.uuid=n.getUUID();a.brain.revived();a.destination=null;a.logged=null;a.waypoint=0;a.homeSince=-1;a.lastKnown=null;a.lastKnownEye=null;a.coverPos=null;a.coverChecked=-10000;LOG.info("CV respawn role={} tick={}",a.role,tick);}}return;}
        StreetNpc n=a.npc;
        if(!n.isAlive()){down(a,"external removal");return;}
        Actor rival=a.role==Role.C?null:enemy(a);StreetNpc foe=rival==null?null:rival.npc;
        boolean seen=foe!=null&&visible(n,foe);if(seen){a.lastKnown=foe.position();a.lastKnownEye=foe.getEyePosition();}else if(!Rules.remembers(tick,a.brain.lastSeen)){a.lastKnown=null;a.lastKnownEye=null;}
        boolean heard=tick-lastNoise<=10&&n.position().distanceTo(noise)<=HEARING;
        boolean threat=a.role==Role.C?(heard||incident.active()&&actors.values().stream().anyMatch(x->x.role!=Role.C&&x.npc!=null&&visible(n,x.npc))):incident.active()&&seen;
        boolean safe=arrived(n,actorHome(a.role));
        if(safe&&!threat){if(a.homeSince<0)a.homeSince=tick;if(tick-a.homeSince>=RESTOCK){n.setHealth(n.getMaxHealth());a.brain.refill();}}else a.homeSince=-1;
        boolean fight=incident.active()&&a.role!=Role.C;
        // Use live threat position only on sight; otherwise the last observed position is for diagnostics, not tracking.
        boolean canCover=!fight||incident.warning(tick)||selectCover(a.role,a.lastKnownEye)!=null;
        boolean isCovered=fight&&a.coverPos!=null&&arrived(n,a.coverPos)&&covered(n,n.position(),a.lastKnownEye);
        boolean allowed=!fight||incident.warning(tick)||seen||pursue(a);
        Decision d=a.brain.decide(new Input(tick,n.getHealth()/n.getMaxHealth(),fight,fight&&incident.warning(tick),threat,seen,safe,isCovered,canCover,arrived(n,exposureFor(a)),foe!=null&&seen&&shotClear(n,foe),a.routeFailed,allowed,0));
        if(d.state()!=a.logged||!d.reason().equals(a.reason)){LOG.info("CV transition tick={} role={} {} -> {} reason={}",tick,a.role,a.logged,d.state(),d.reason());a.logged=d.state();a.reason=d.reason();}
        if(fight&&a.gate.emit(tick,incident.id)){
            HelpEvent event=new HelpEvent(incident.id,a.role,8,true,true,false);
            // A virtual recipient, not an extra entity. Stored as proof of dispatch within this test process.
            if(event.accepted())a.simulatedReceived=event;
            LOG.info("CV alert sent role={} incident={} receiver=SIMULATED_ALLY distance={} accepted={} spawn=0",a.role,event.incidentId(),event.distance(),event.accepted());
        }
        switch(d.action()){
            case ROUTINE -> {Vec3[] r=actorRoute(a.role);if(arrived(n,r[a.waypoint]))a.waypoint=(a.waypoint+1)%r.length;move(a,r[a.waypoint],1.0);}
            case SAFE -> move(a,actorHome(a.role),1.3);
            case COVER -> {if(a.coverPos!=null)move(a,a.coverPos,1.15);else stop(a);}
            case EXPOSE -> move(a,exposureFor(a),1.2);
            case STOP, RELOAD -> stop(a);
            case FIRE -> {stop(a);if(foe!=null&&shotClear(n,foe)&&a.brain.commitShot(tick)){n.getLookControl().setLookAt(foe,30,30);Vec3 from=n.getEyePosition(),v=foe.getBoundingBox().getCenter().subtract(from).normalize().scale(1.4);bolts.add(new Bolt(a.role,rival.role,from,v,0,incident.id));shots++;recordNoise(from);LOG.info("CV shot tick={} role={} mag={} reserve={}",tick,a.role,a.brain.magazine,a.brain.reserve);}}
            case RESPAWN -> {} // null actor branch owns re-materialization
        }
    }
    private void stop(Actor a){a.npc.getNavigation().stop();a.destination=null;a.routeFailed=false;a.nextRoute=0;}
    private Path path(StreetNpc n,Vec3 dest){if(pathBudget<=0)return null;pathBudget--;routeCalls++;return n.getNavigation().createPath(BlockPos.containing(dest),0);}
    private void move(Actor a,Vec3 dest,double speed){
        StreetNpc n=a.npc;if(arrived(n,dest)){stop(a);return;}
        if(!dest.equals(a.destination)){a.destination=dest;a.progressPos=n.position();a.watch.reset(tick);a.nextRoute=tick;a.routeFailed=false;n.getNavigation().stop();}
        boolean progress=n.position().distanceToSqr(a.progressPos)>.25;if(progress)a.progressPos=n.position();
        RouteWatch.Result r=a.watch.update(tick,progress);
        if(r==RouteWatch.Result.WAIT){n.getNavigation().stop();a.routeFailed=true;routeFailures++;LOG.info("CV route blocked role={} tick={} dest={} wait=200",a.role,tick,dest);return;}
        if(r==RouteWatch.Result.RECALCULATE||r==RouteWatch.Result.RETRY){a.nextRoute=tick;n.getNavigation().stop();LOG.info("CV route {} role={} tick={}",r,a.role,tick);}
        if(a.watch.waiting()||pathBudget==0||tick<a.nextRoute)return;
        if(n.getNavigation().isDone()||r!=RouteWatch.Result.NONE){Path path=path(n,dest);a.nextRoute=tick+100;if(path!=null&&path.canReach()){n.getNavigation().moveTo(path,speed);a.routeFailed=false;}else{routeFailures++;LOG.info("CV no path role={} tick={} dest={}",a.role,tick,dest);}}
    }
    private void advanceBolts(){
        if(!incident.active()){bolts.clear();return;}List<Bolt> next=new ArrayList<>();
        for(Bolt b:bolts){Actor a=actors.get(b.owner),target=actors.get(b.target);if(a.npc==null||target.npc==null||b.incidentId!=incident.id||b.age>=20)continue;Vec3 to=b.pos.add(b.velocity);if(!AREA.contains(to.subtract(layoutOffset))||!blockClear(b.pos,to,a.npc)) {LOG.info("CV bolt blocked wall/bounds");continue;}
            level.sendParticles(ParticleTypes.END_ROD,to.x,to.y,to.z,2,0,0,0,0);
            LivingEntity hit=firstLiving(b.pos,to,a.npc);if(hit!=null){if(hit==target.npc&&a.role.rival(target.role)&&!inProtectedZone(hit.position())&&incident.active()){float hp=hit.getHealth();if(hp<=DAMAGE){down(target,"projectile");hits++;}else if(target.npc.testHit(a.npc)){hits++;LOG.info("CV hit tick={} target={} hp={}",tick,target.role,hit.getHealth());}}else LOG.info("CV bolt blocked by neutral/other");continue;}
            next.add(new Bolt(b.owner,b.target,to,b.velocity,b.age+1,b.incidentId));
        }bolts.clear();bolts.addAll(next);
    }
    private void down(Actor a,String reason){if(a.npc!=null)a.npc.discard();a.npc=null;a.brain.downSince=tick;a.brain.state=State.INCAPACITATED;LOG.info("CV down role={} tick={} reason={}",a.role,tick,reason);if(a.role!=Role.C)end("incapacitado");}
    private void end(String why){if(incident.active()){incident.end(tick);for(Actor a:actors.values()){a.coverPos=null;a.coverOK=false;a.coverChecked=-10000;}LOG.info("CV incident end tick={} reason={}",tick,why);}}
    private long p95us(){if(sampleCount==0)return 0;long[] copy=Arrays.copyOf(samples,sampleCount);Arrays.sort(copy);return copy[(int)Math.ceil(.95*copy.length)-1]/1000;}
    private int fixture(CommandSourceStack s,String kind){
        if(!permitted(s)||actors.values().stream().anyMatch(a->a.npc==null))return fail(s,"Necesitas 3 NPC presentes");
        Vec3 pa,pb,pc;
        switch(kind){
            case "wall" -> {pa=cover(Role.A);pb=cover(Role.B);pc=home(Role.C);}
            case "neutral" -> {pa=p(10,19);pb=p(20,19);pc=p(15,19);}
            case "open" -> {pa=exposure(Role.A);pb=exposure(Role.B);pc=home(Role.C);}
            default -> {return fail(s,"Fixture: wall, neutral u open");}
        }
        armed=false;end("admin fixture");bolts.clear();fixture=true;active=false;
        for(Actor a:actors.values()){stop(a);Vec3 v=switch(a.role){case A->pa;case B->pb;case C->pc;};a.npc.moveTo(v.x,v.y,v.z,0,0);a.npc.setDeltaMovement(Vec3.ZERO);}
        LOG.info("CV ADMIN fixture={} (teleport intentionally manual)",kind);return probe(s);
    }
    private int probe(CommandSourceStack s){Actor a=actors.get(Role.A),b=actors.get(Role.B);if(a.npc==null||b.npc==null)return fail(s,"Combatientes no presentes");
        String result="CV probe sightA="+visible(a.npc,b.npc)+" sightB="+visible(b.npc,a.npc)+" shotA="+shotClear(a.npc,b.npc)+" shotB="+shotClear(b.npc,a.npc)+" distance="+a.npc.distanceTo(b.npc);
        tell(s,result);LOG.info(result);return 1;}
    private int status(CommandSourceStack s){tell(s,"CV tick="+tick+" active="+active+" armed="+armed+" incident="+incident.active()+" paths="+routeCalls+" failures="+routeFailures+" shots="+shots+" hits="+hits+" runtimeP95us="+p95us()+" fixture="+fixture);for(Actor a:actors.values())tell(s,a.role+" "+a.brain.state+" hp="+(a.npc==null?0:a.npc.getHealth())+" pos="+(a.npc==null?"down":a.npc.position())+" dest="+a.destination+" memory="+a.lastKnown+" ammo="+a.brain.magazine+"/"+a.brain.reserve+" cover="+a.coverPos+" alertReceived="+a.simulatedReceived+" reason="+a.reason);return 1;}
}
