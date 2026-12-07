package dev.cyberspace.workshop;

import com.mojang.logging.LogUtils;
import dev.cyberspace.Cyberspace;
import dev.cyberspace.core.Rules;
import dev.cyberspace.core.CombatRules;
import dev.cyberspace.core.CombatRules.Weapon;
import dev.cyberspace.game.StreetNpc;
import java.util.*;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** District organization encounters. The workshop clock is the sole time authority.
 * Player engagements are opt-in, bounded and resolved by this same controller. Lab entities remain independent.
 */
public final class DistrictFactions {
    private static final Map<ServerLevel,DistrictFactions> LIVE=new IdentityHashMap<>();
    private static final AABB AREA=WorkerCycle.DISTRICT_AREA;
    // Experimental upper bound for a stalled encounter, including its warning.
    static final int MAX_INCIDENT_TICKS=1200;
    enum Duty { LEADER, GUARD, PATROL, SCOUT }
    enum Person {
        BRONCE("A01","Baltasar «Bronce» Kade",Rules.Role.A,Duty.LEADER,69,10),
        MECANICO_GUARDIA("A02","Mikael Drazic",Rules.Role.A,Duty.GUARD,74,10),
        COBRE("A03","Yara «Cobre» Sokol",Rules.Role.A,Duty.PATROL,79,10),
        TIZA("A04","Tessa «Tiza» Volkov",Rules.Role.A,Duty.SCOUT,84,10),
        SABLE("B01","Dra. Selene Voss",Rules.Role.B,Duty.LEADER,7,48),
        HILO("B02","Silas Morrow",Rules.Role.B,Duty.GUARD,12,48),
        AGUJA("B03","Nadia «Aguja» Krail",Rules.Role.B,Duty.PATROL,17,48),
        VELO("B04","Elias «Velo» Korr",Rules.Role.B,Duty.SCOUT,22,48);
        final String id,name;final Rules.Role faction;final Duty duty;final BlockPos home;
        Person(String id,String name,Rules.Role faction,Duty duty,int x,int z){this.id=id;this.name=name;this.faction=faction;this.duty=duty;this.home=DistrictMap.at(x,z);}
        boolean east(){return faction==Rules.Role.A;}
        BlockPos gate(){return east()?DistrictMap.at(77,24):DistrictMap.at(17,39);}
        BlockPos patrol(){return east()?DistrictMap.at(80,32):DistrictMap.at(15,32);}
        BlockPos patrolOuter(){return east()?DistrictMap.at(70,32):DistrictMap.at(25,32);}
        BlockPos relief(){return east()?DistrictMap.at(78,24):DistrictMap.at(18,39);}
        BlockPos scoutGate(){return east()?DistrictMap.at(79,24):DistrictMap.at(19,39);}
        BlockPos briefing(){return east()?DistrictMap.at(78,13):DistrictMap.at(16,52);}
        Person guard(){return east()?MECANICO_GUARDIA:HILO;}
        BlockPos center(){return east()?DistrictMap.at(52,32):DistrictMap.at(44,32);}
        static Person of(String id){for(Person p:values())if(p.id.equals(id))return p;return null;}
    }
    record Report(int id,String east,String west,long start,long end,int shots,int hits,String result){}
    static final class State extends SavedData {
        private static final Factory<State> FACTORY=new Factory<>(State::new,State::load,null);
        boolean enabled;long lastEnd=-Rules.GLOBAL_COOLDOWN;int incidentId;
        long unfinished=-1;
        String openEast="",openWest="";
        int openShots,openHits;
        final EnumMap<Person,Long> regroupUntil=new EnumMap<>(Person.class);
        final EnumMap<Rules.Role,Long> lastSupport=new EnumMap<>(Rules.Role.class);
        final ArrayDeque<Report> history=new ArrayDeque<>();
        final EnumSet<Person> retreating=EnumSet.noneOf(Person.class);
        void report(Report r){history.addLast(r);while(history.size()>24)history.removeFirst();setDirty();}
        void closeOpen(){unfinished=-1;openEast="";openWest="";openShots=0;openHits=0;setDirty();}
        final EnumMap<Person,UUID> identities=new EnumMap<>(Person.class);
        final EnumMap<Person,Long> downUntil=new EnumMap<>(Person.class);
        final EnumMap<Person,Integer> magazine=new EnumMap<>(Person.class),reserve=new EnumMap<>(Person.class);
        static State get(ServerLevel level){return level.getDataStorage().computeIfAbsent(FACTORY,"cyberspace_factions_experiment");}
        static State load(CompoundTag tag,HolderLookup.Provider provider){
            State s=new State();boolean current=tag.getInt("RosterSchema")==2;s.enabled=tag.getBoolean("Enabled");s.lastEnd=tag.getLong("LastEnd");s.incidentId=tag.getInt("IncidentId");
            s.unfinished=tag.contains("Unfinished")?tag.getLong("Unfinished"):-1;
            s.openEast=tag.getString("OpenEast");s.openWest=tag.getString("OpenWest");
            s.openShots=tag.getInt("OpenShots");s.openHits=tag.getInt("OpenHits");
            if(!current){s.unfinished=-1;s.openEast="";s.openWest="";s.openShots=0;s.openHits=0;s.incidentId=0;s.lastEnd=-Rules.GLOBAL_COOLDOWN;}
            for(Rules.Role role:List.of(Rules.Role.A,Rules.Role.B))if(tag.contains("Support"+role.name()))s.lastSupport.put(role,tag.getLong("Support"+role.name()));
            var log=tag.getList("History",10);
            for(int i=0;current&&i<log.size();i++){var row=log.getCompound(i);s.report(new Report(row.getInt("Id"),row.getString("East"),row.getString("West"),row.getLong("Start"),row.getLong("End"),row.getInt("Shots"),row.getInt("Hits"),row.getString("Result")));}
            var roster=tag.getCompound("Roster");
            for(Person p:Person.values()){
                var row=roster.getCompound(p.id);
                if(row.hasUUID("UUID"))s.identities.put(p,row.getUUID("UUID"));
                if(row.getBoolean("Retreating"))s.retreating.add(p);
                if(row.contains("DownUntil"))s.downUntil.put(p,row.getLong("DownUntil"));
                if(row.contains("RegroupUntil"))s.regroupUntil.put(p,row.getLong("RegroupUntil"));
                if(row.contains("Magazine"))s.magazine.put(p,row.getInt("Magazine"));
                if(row.contains("Reserve"))s.reserve.put(p,row.getInt("Reserve"));
            }
            return s;
        }
        @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider provider){
            tag.putInt("RosterSchema",2);tag.putBoolean("Enabled",enabled);tag.putLong("LastEnd",lastEnd);tag.putInt("IncidentId",incidentId);
            tag.putLong("Unfinished",unfinished);tag.putString("OpenEast",openEast);tag.putString("OpenWest",openWest);
            tag.putInt("OpenShots",openShots);tag.putInt("OpenHits",openHits);
            for(var e:lastSupport.entrySet())tag.putLong("Support"+e.getKey().name(),e.getValue());
            var log=new net.minecraft.nbt.ListTag();
            for(Report r:history){var row=new CompoundTag();row.putInt("Id",r.id());row.putString("East",r.east());row.putString("West",r.west());row.putLong("Start",r.start());row.putLong("End",r.end());row.putInt("Shots",r.shots());row.putInt("Hits",r.hits());row.putString("Result",r.result());log.add(row);}
            tag.put("History",log);
            var roster=new CompoundTag();
            for(Person p:Person.values()){
                var row=new CompoundTag();
                if(identities.containsKey(p))row.putUUID("UUID",identities.get(p));
                row.putBoolean("Retreating",retreating.contains(p));
                if(downUntil.containsKey(p))row.putLong("DownUntil",downUntil.get(p));
                if(regroupUntil.containsKey(p))row.putLong("RegroupUntil",regroupUntil.get(p));
                var weapon=CombatRules.npcWeapon(p.id);row.putInt("Magazine",magazine.getOrDefault(p,weapon.capacity));row.putInt("Reserve",reserve.getOrDefault(p,CombatRules.npcReserve(weapon)));
                roster.put(p.id,row);
            }
            tag.put("Roster",roster);return tag;
        }
    }
    private static final class Actor {
        final Person person; final StreetNpc npc;final Rules.Brain brain;final Weapon weapon;long chargeReady=-1;UUID chargeTarget;
        BlockPos destination,cover,exposure;Vec3 progress;long retry,homeSince=-1;
        final Rules.RouteWatch watch=new Rules.RouteWatch();
        Actor(Person p,StreetNpc n,State state){person=p;npc=n;weapon=CombatRules.npcWeapon(p.id);brain=new Rules.Brain(p.faction);
            brain.magazine=Math.clamp(state.magazine.getOrDefault(p,weapon.capacity),0,weapon.capacity);
            brain.reserve=Math.clamp(state.reserve.getOrDefault(p,CombatRules.npcReserve(weapon)),0,CombatRules.npcReserve(weapon));
            equip();
        }
        boolean empty(){return !weapon.melee()&&brain.magazine+brain.reserve<CombatRules.ammoCost(weapon,false);}
        boolean needsReload(){return !weapon.melee()&&brain.magazine<CombatRules.ammoCost(weapon,false);}
        void equip(){
            var old=npc.getMainHandItem();boolean external=TaczCompatibility.enabled()&&!weapon.melee()&&TaczCompatibility.selectedId(weapon)!=null&&TaczCompatibility.hasIndex(TaczCompatibility.selectedId(weapon));
            if(!TaczCompatibility.lab()&&!external){if(!old.isEmpty())npc.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,net.minecraft.world.item.ItemStack.EMPTY);return;}
            if(CombatArsenal.weapon(old)!=weapon||external!=(TaczCompatibility.managedWeapon(old)!=null)||external&&!TaczCompatibility.gunId(old).filter(TaczCompatibility.selectedId(weapon)::equals).isPresent())npc.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,CombatArsenal.equippedStack(weapon,brain.magazine));
            else if(CombatArsenal.magazine(old,weapon)!=brain.magazine)CombatArsenal.magazine(old,weapon,brain.magazine);
            npc.setDropChance(net.minecraft.world.entity.EquipmentSlot.MAINHAND,0);
        }
        void refill(){brain.refill();brain.magazine=weapon.capacity;brain.reserve=CombatRules.npcReserve(weapon);chargeReady=-1;}
        void resetPreparation(){chargeReady=-1;chargeTarget=null;}
        boolean commit(long tick,LivingEntity target){
            if(!TaczCompatibility.playable(npc.getMainHandItem(),weapon)||!CombatRules.canNpcAct(weapon,brain.magazine,tick,brain.lastShot))return false;
            int preparation=weapon.pulseCharge()?weapon.charge:weapon.neuralLink()?dev.cyberspace.core.TechnologyRules.acquisition(false):0;
            if(preparation>0){if(chargeReady<0||!target.getUUID().equals(chargeTarget)){chargeReady=tick+preparation;chargeTarget=target.getUUID();return false;}if(tick<chargeReady)return false;}
            brain.magazine-=CombatRules.ammoCost(weapon,false);brain.lastShot=tick;resetPreparation();return true;
        }
        boolean reload(long tick){
            resetPreparation();if(brain.reloadUntil<0)brain.reloadUntil=tick+weapon.reload;
            if(tick<brain.reloadUntil)return false;
            int count=CombatRules.loaded(brain.magazine,brain.reserve,weapon.capacity);brain.magazine+=count;brain.reserve-=count;brain.reloadUntil=-1;return true;
        }
    }
    private record Bolt(Person from,Person to,Vec3 position,Vec3 velocity,int age,int incident,float damage){}
    private record Threat(UUID player,long until,long warnUntil){}
    private final EnumMap<Person,Threat> threats=new EnumMap<>(Person.class);
    private final ServerLevel level;private final State state;
    private final EnumMap<Person,Actor> actors=new EnumMap<>(Person.class);
    private final List<Bolt> bolts=new ArrayList<>();
    private final EnumMap<Person,BlockPos> supportOrders=new EnumMap<>(Person.class);
    private final EnumSet<Rules.Role> supportRequested=EnumSet.noneOf(Rules.Role.class);
    private final Rules.Incident incident=new Rules.Incident();
    private Person east,west;private Vec3 origin=Vec3.ZERO;private long now,lastNoise=-10000;
    private Vec3 noise=Vec3.ZERO;int starts,hits,shots,ends;private int pathBudget,startShots,startHits;
    DistrictFactions(ServerLevel level,State state){this.level=level;this.state=state;incident.ended=state.lastEnd;incident.id=state.incidentId;}
    static boolean emergency(ServerLevel level){var runtime=LIVE.get(level);return runtime!=null&&runtime.active();}
    public static boolean enabled(ServerLevel level){return State.get(level).enabled;}
    static boolean inside(Vec3 p){return AREA.contains(p);}
    private static boolean rect(Vec3 p,int x,int X,int z,int Z){return p.x>=x&&p.x<X+1&&p.z>=z+64&&p.z<Z+65;}
    static boolean protectedZone(Vec3 p){return inside(p)&&(rect(p,4,29,2,23)||rect(p,35,60,2,23)||rect(p,35,60,40,61)||rect(p,66,91,40,61));}
    static boolean refuge(Vec3 p){return inside(p)&&(rect(p,66,91,2,23)||rect(p,4,29,40,61));}
    static boolean publicSpace(Vec3 p){return inside(p)&&!protectedZone(p)&&!refuge(p);}
    static BlockPos civilRefuge(WorkerNpc w){
        BlockPos[] safe={DistrictMap.at(15,17),DistrictMap.at(48,20),DistrictMap.at(48,44),DistrictMap.at(78,45)};
        return Arrays.stream(safe).filter(p->DistrictMap.walkable((ServerLevel)w.level(),p)).min(Comparator.comparingDouble(p->w.position().distanceToSqr(Vec3.atBottomCenterOf(p)))).orElse(WorkerCycle.Layout.district().homes().get(w.role()));
    }
    public static void protect(LivingIncomingDamageEvent event){
        if(!(event.getEntity().level() instanceof ServerLevel l))return;
        if(l==l.getServer().overworld()&&WorkshopLedger.get(l).sewerEnabled()&&SewerZone.contains(event.getEntity().position())&&event.getEntity() instanceof net.minecraft.world.entity.player.Player&&event.getSource().getEntity() instanceof net.minecraft.world.entity.player.Player){event.setCanceled(true);return;}
        if(l==l.getServer().overworld()&&DangerZones.contains(WorkshopLedger.get(l),event.getEntity().position())&&event.getEntity() instanceof net.minecraft.world.entity.player.Player&&event.getSource().getEntity() instanceof net.minecraft.world.entity.player.Player){event.setCanceled(true);return;}
        if(event.getEntity() instanceof SewerRat||event.getEntity() instanceof SewerBat)return; // Fauna validates its own habitat and attacker.
        if(!inside(event.getEntity().position())||!enabled(l))return;
        var attacker=event.getSource().getEntity();
        if(attacker instanceof net.minecraft.server.level.ServerPlayer&&event.getEntity() instanceof net.minecraft.world.entity.player.Player){event.setCanceled(true);return;}
        if(attacker instanceof LivingEntity&& (protectedZone(event.getEntity().position())||protectedZone(attacker.position())||event.getEntity() instanceof WorkerNpc))event.setCanceled(true);
    }
    public static void interact(StreetNpc n,net.minecraft.server.level.ServerPlayer player){
        Person p=Person.of(n.districtIdentity());if(p==null)return;
        State state=State.get((ServerLevel)n.level());
        if(!state.enabled||!n.getUUID().equals(state.identities.get(p)))return;
        String faction=dev.cyberspace.core.DistrictOrganization.combatSide(p.faction).label;
        String line=switch(p.duty){
            case LEADER->"Soy responsable del grupo. Incidentes registrados: "+state.history.size()+". No estamos reclutando.";
            case GUARD->"Vigilo nuestro refugio. El acceso está reservado; la calle es neutral.";
            case PATROL->"Mi ronda es la mitad "+(p.east()?"este.":"oeste.");
            case SCOUT->"Observo la calle y regreso a informar.";
        };
        if(state.retreating.contains(p))line="Ahora no. Necesito descansar.";
        if(!state.retreating.contains(p))line+=" Equipo de servicio: "+CombatRules.npcWeapon(p.id).label+".";
        if(p==Person.BRONCE&&FixerNet.openSalvage(player))return;
        if(p==Person.SABLE&&FixerNet.openChemical(player)){
            if(LinkPersonalData.get(player.serverLevel()).discover(player.getUUID(),LinkPersonalData.Contact.SABLE,true))
                player.sendSystemMessage(Component.literal("[District Link] Contacto conocido en persona: Dra. Selene Voss"));
            return;
        }
        player.sendSystemMessage(Component.literal(p.name+" · "+faction+": "+line));
    }
    public static void stopped(ServerStoppedEvent e){LIVE.clear();}
    static void pause(ServerLevel level){var r=LIVE.get(level);if(r!=null){for(Actor a:r.actors.values())a.npc.getNavigation().stop();r.bolts.clear();r.threats.clear();}}
    static StreetNpc salvageOperator(ServerLevel level){var runtime=LIVE.get(level);return runtime==null?null:runtime.salvageOperator();}
    static StreetNpc chemicalOperator(ServerLevel level){var runtime=LIVE.get(level);return runtime==null?null:runtime.chemicalOperator();}
    StreetNpc chemicalOperator(){
        var a=actors.get(Person.SABLE);
        return state.enabled&&a!=null&&a.npc.isAlive()&&a.npc.getUUID().equals(state.identities.get(Person.SABLE))&&!state.retreating.contains(Person.SABLE)&&!state.downUntil.containsKey(Person.SABLE)&&!threats.containsKey(Person.SABLE)&&now%WorkshopLedger.DAY/WorkshopLedger.PHASE==1&&at(a,ChemicalService.OPERATOR)?a.npc:null;
    }
    StreetNpc salvageOperator(){
        var a=actors.get(Person.BRONCE);
        return state.enabled&&a!=null&&a.npc.isAlive()&&a.npc.getUUID().equals(state.identities.get(Person.BRONCE))&&!state.retreating.contains(Person.BRONCE)&&!state.downUntil.containsKey(Person.BRONCE)&&!threats.containsKey(Person.BRONCE)&&now%WorkshopLedger.DAY/WorkshopLedger.PHASE==2&&at(a,SalvageService.OPERATOR)?a.npc:null;
    }
    static void tick(ServerLevel level,long now,List<WorkerNpc> workers){
        State s=State.get(level);if(!s.enabled)return;
        LIVE.computeIfAbsent(level,l->new DistrictFactions(l,s)).step(now,workers);
    }
    static String validateInfrastructure(ServerLevel l){
        for(Person p:Person.values())if(java.util.stream.Stream.of(p.home,p.gate(),p.patrol(),p.patrolOuter(),p.relief(),p.scoutGate(),p.center(),p.briefing()).anyMatch(pos->!DistrictMap.walkable(l,pos)))return "Estación inaccesible: "+p.id;
        return null;
    }
    static String validateUnbound(ServerLevel l,State s){
        if(s.enabled||!s.identities.isEmpty()||!l.getEntitiesOfClass(StreetNpc.class,AREA,n->!n.districtIdentity().isEmpty()).isEmpty())return "Las identidades ya existen; no se duplican.";
        return validateInfrastructure(l);
    }
    static int enable(CommandSourceStack source){return enable(source,WorkshopLedger.get(source.getLevel()),State.get(source.getLevel()));}
    static int enable(CommandSourceStack source,WorkshopLedger ledger,State s){
        ServerLevel l=source.getLevel();
        if(l!=source.getServer().overworld()||!inside(source.getPosition())||!ledger.mapBound())return fail(source,"Vincula primero el mapa del distrito.");
        String error=validateUnbound(l,s);if(error!=null)return fail(source,error);
        var spawned=new ArrayList<StreetNpc>();
        for(Person p:Person.values()){
            StreetNpc n=spawn(l,p,p.home);if(n==null){spawned.forEach(StreetNpc::discard);return fail(source,"No se pudo crear "+p.id);}
            spawned.add(n);
        }
        for(StreetNpc n:spawned)s.identities.put(Person.of(n.districtIdentity()),n.getUUID());
        s.enabled=true;s.setDirty();source.sendSuccess(()->Component.literal("Organizaciones activadas: 8 identidades persistentes, sin agresión al jugador neutral."),false);return 1;
    }
    static int status(CommandSourceStack source){
        State s=State.get(source.getLevel());source.sendSuccess(()->Component.literal("Facciones: "+s.enabled+" | censo "+s.identities.size()+" | incapacitados "+s.downUntil.size()+" | incidentes "+s.incidentId+" | en recuperación "+s.retreating.size()),false);
        for(Report report:s.history)source.sendSuccess(()->Component.literal("#"+report.id()+" "+report.east()+" / "+report.west()+" · "+report.result()+" · impactos "+report.hits()),false);
        return 1;
    }
    private static int fail(CommandSourceStack s,String msg){s.sendFailure(Component.literal(msg));return 0;}
    static StreetNpc spawn(ServerLevel l,Person p,BlockPos pos){
        if(!DistrictMap.walkable(l,pos))return null;
        StreetNpc n=Cyberspace.NPC.get().create(l);if(n==null)return null;
        n.assignDistrict(p.faction,p.id,p.name);n.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
        if(!l.noCollision(n)||!l.addFreshEntity(n))return null;
        return n;
    }
    private void refresh(){
        var loaded=level.getEntitiesOfClass(StreetNpc.class,AREA,n->!n.districtIdentity().isEmpty()&&n.isAlive());
        var counts=new EnumMap<Person,Integer>(Person.class);
        for(StreetNpc n:loaded){Person p=Person.of(n.districtIdentity());if(p!=null)counts.merge(p,1,Integer::sum);}
        for(Person p:Person.values()){
            Actor old=actors.get(p);
            if(old!=null&&(old.npc.isRemoved()||!old.npc.isAlive()||!inside(old.npc.position())||!old.npc.getUUID().equals(state.identities.get(p))||counts.getOrDefault(p,0)!=1||!loaded.contains(old.npc))){old.npc.getNavigation().stop();actors.remove(p);}
            if(state.downUntil.containsKey(p)&&now>=state.downUntil.get(p)&&counts.getOrDefault(p,0)==0){
                StreetNpc n=spawn(level,p,p.home);
                if(n!=null){state.identities.put(p,n.getUUID());state.downUntil.remove(p);state.retreating.remove(p);state.magazine.put(p,CombatRules.npcWeapon(p.id).capacity);state.reserve.put(p,CombatRules.npcReserve(CombatRules.npcWeapon(p.id)));state.setDirty();actors.put(p,new Actor(p,n,state));}
            }
        }
        for(StreetNpc n:loaded){
            Person p=Person.of(n.districtIdentity());if(p==null)continue;
            if(counts.get(p)!=1||!n.getUUID().equals(state.identities.get(p))||state.downUntil.containsKey(p)){n.getNavigation().stop();continue;}
            if(n.getCustomName()==null||!n.getCustomName().getString().equals(dev.cyberspace.core.DistrictOrganization.combatSide(p.faction).label+" · "+p.name))n.assignDistrict(p.faction,p.id,p.name);
            actors.computeIfAbsent(p,k->new Actor(p,n,state));
        }
    }
    boolean tracked(Person p){return actors.containsKey(p);}
    /** Roster, role, permit, zone, identity and competing encounter must all agree. */
    public static boolean canIntervene(net.minecraft.server.level.ServerPlayer p,StreetNpc target){
        if(p==null||target==null||!DistrictCombat.inStreet(p)||p.level()!=target.level()||!target.isAlive()||!publicSpace(target.position()))return false;
        var runtime=LIVE.get(p.serverLevel());if(runtime==null)return false;
        return runtime.interventionActor(p,target)!=null;
    }
    private Actor interventionActor(net.minecraft.server.level.ServerPlayer p,StreetNpc target){
        var person=Person.of(target.districtIdentity());if(person==null||!eligible(person)||!available(person)||state.downUntil.containsKey(person))return null;
        var a=actors.get(person);if(a==null||a.npc!=target||!target.getUUID().equals(state.identities.get(person))||target.getHealth()<=target.getMaxHealth()*.30f)return null;
        if(active()&&(person==east||person==west||supportOrders.containsKey(person)))return null;
        var l=WorkshopLedger.get(level);if(!dev.cyberspace.core.WeaponProgression.mayUse(a.weapon,WeaponQuality.tier(a.npc.getMainHandItem(),a.weapon),DistrictTalents.level(l,p.getUUID())))return null;
        var c=l.combat.contract(p.getUUID(),l.activeTicks());
        if(c==null||!dev.cyberspace.core.CombatRules.rival(c.sponsor(),person.faction)||!l.combat.canClaim(p.getUUID(),person.id,l.activeTicks()))return null;
        var threat=threats.get(person);if(threat!=null&&threat.until()>now&&!threat.player().equals(p.getUUID()))return null;
        // One current opponent per contractor: no multi-pull or stealing another encounter.
        if(threats.entrySet().stream().anyMatch(e->e.getKey()!=person&&e.getValue().player().equals(p.getUUID())&&e.getValue().until()>now))return null;
        return a;
    }
    static boolean playerHit(net.minecraft.server.level.ServerPlayer p,StreetNpc n,float damage,dev.cyberspace.core.CombatRules.Family family,boolean impact){
        return playerHit(p,new DistrictTechnology.Impact(n,dev.cyberspace.core.TechnologyRules.Route.DIRECT,null,null),damage,family,impact);
    }
    static boolean playerHit(net.minecraft.server.level.ServerPlayer p,DistrictTechnology.Impact resolution,float damage,dev.cyberspace.core.CombatRules.Family family,boolean impact){
        if(!Float.isFinite(damage)||damage<=0||damage>20||!DistrictTechnology.validImpact(p,resolution))return false;
        var n=resolution.target();var r=LIVE.get(p.serverLevel());var a=r.interventionActor(p,n);var l=WorkshopLedger.get(r.level);var id=p.getUUID();
        if(a==null)return false;
        boolean hit=n.contractHit(p,Math.min(damage,Math.max(0,n.getHealth()-1)));
        if(!hit)return false;
        if(!l.combat.claim(id,a.person.id,l.activeTicks()))throw new IllegalStateException("Combat claim changed on server thread");l.setDirty();
        if(n.getHealth()<=n.getMaxHealth()*.30f){
            // Withdrawal, not death or item drops. Existing roster healing/restock owns recovery.
            r.threats.remove(a.person);r.state.retreating.add(a.person);a.homeSince=-1;r.state.setDirty();r.stop(a);
            int before=l.characterXp(id);
            if(l.settleIntervention(id,a.person.faction,a.person.id,family)){
                p.sendSystemMessage(Component.literal("Intervención resuelta: rival en retirada · +"+(l.characterXp(id)-before)+" XP de personaje · reputación registrada"));
            }
        }else{
            var old=r.threats.get(a.person);
            long warn=old==null||old.until()<=r.now?r.now+40:old.warnUntil();
            if(impact)warn=Math.max(warn,r.now+12);
            r.threats.put(a.person,new Threat(id,r.now+160,warn));
            if(old==null)p.sendSystemMessage(Component.literal(a.person.name+" responde a la intervención. Puedes retirarte a una zona protegida."));
        }
        return true;
    }
    private boolean respondToPlayer(Actor a){
        var threat=threats.get(a.person);if(threat==null)return false;
        var p=level.getServer().getPlayerList().getPlayer(threat.player());var l=WorkshopLedger.get(level);
        if(p==null||p.level()!=level||!DistrictCombat.inStreet(p)||!publicSpace(a.npc.position())||l.combat.contract(p.getUUID(),l.activeTicks())==null||now>=threat.until()||a.npc.distanceToSqr(p)>18*18){
            threats.remove(a.person);a.resetPreparation();a.brain.reloadUntil=-1;stop(a);return false;
        }
        stop(a);a.npc.getLookControl().setLookAt(p,30,30);
        if(now<threat.warnUntil())return true;
        if(a.needsReload()){
            if(a.empty()){threats.remove(a.person);state.retreating.add(a.person);state.setDirty();return true;}
            if(a.reload(now))saveAmmo(a);
            return true;
        }
        Vec3 start=a.npc.getEyePosition(),end=p.getBoundingBox().getCenter();
        if(a.npc.distanceTo(p)>a.weapon.range||!a.npc.hasLineOfSight(p)||!clear(start,end,a.npc)||first(start,end,a.npc)!=p){a.resetPreparation();return true;}
        boolean starting=a.chargeReady<0;
        if(!a.commit(now,p)){
            if(starting&&a.chargeReady>=0){DistrictCombat.message(p,a.weapon.pulseCharge()?"TECH rival · pulso en preparación":"SMART rival · adquisición de señal");level.sendParticles(ParticleTypes.ELECTRIC_SPARK,start.x,start.y,start.z,8,.2,.2,.2,.02);}
            return true;
        }
        saveAmmo(a);noise=start;lastNoise=now;a.npc.swing(net.minecraft.world.InteractionHand.MAIN_HAND);CombatEffects.play(level,a.npc.position(),a.weapon);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK,end.x,end.y,end.z,5,.1,.1,.1,.02);
        if(p.getHealth()>1)p.hurt(p.damageSources().mobAttack(a.npc),Math.min(CombatRules.damage(a.weapon,a.npc.distanceTo(p),false,false,false)*.75f,p.getHealth()-1));
        if(p.getHealth()<=2&&l.combat.lose(p.getUUID(),l.activeTicks())){
            l.setDirty();threats.remove(a.person);p.sendSystemMessage(Component.literal("Intervención fallida: retirada obligatoria. Sin recompensa."));
        }
        return true;
    }
    private boolean available(Person p){Actor a=actors.get(p);return a!=null&&a.npc.isAlive()&&TaczCompatibility.playable(a.npc.getMainHandItem(),a.weapon)&&!state.retreating.contains(p)&&now>=state.regroupUntil.getOrDefault(p,-1L);}
    private boolean at(Actor a,BlockPos p){return a.npc.position().distanceToSqr(Vec3.atBottomCenterOf(p))<1.0;}
    private boolean visible(Actor a,Actor b){return a.npc.distanceToSqr(b.npc)<=Rules.SIGHT*Rules.SIGHT&&a.npc.hasLineOfSight(b.npc);}
    private boolean clear(Vec3 a,Vec3 b,StreetNpc n){return level.clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,n)).getType()==HitResult.Type.MISS;}
    private LivingEntity first(Vec3 a,Vec3 b,StreetNpc n){
        LivingEntity best=null;double distance=Double.POSITIVE_INFINITY;
        for(LivingEntity e:level.getEntitiesOfClass(LivingEntity.class,new AABB(a,b).inflate(1),v->v!=n&&v.isAlive()&&!v.isSpectator())){
            var intersection=e.getBoundingBox().inflate(.12).clip(a,b);
            if(intersection.isEmpty()&&!e.getBoundingBox().contains(a))continue;
            double d=e.getBoundingBox().contains(a)?0:a.distanceToSqr(intersection.orElse(a));
            if(d<distance){best=e;distance=d;}
        }
        return best;
    }
    boolean shotClear(StreetNpc a,StreetNpc b){
        Vec3 start=a.getEyePosition(),end=b.getBoundingBox().getCenter();
        return Rules.validShot(a.role(),b.role(),a.distanceTo(b),a.hasLineOfSight(b),clear(start,end,a)&&first(start,end,a)==b,!publicSpace(a.position())||!publicSpace(b.position()));
    }
    private boolean allowed(Actor a){return a!=null&&publicSpace(a.npc.position())&&a.npc.position().distanceTo(origin)<=Rules.RADIUS&&a.npc.getHealth()/a.npc.getMaxHealth()>.30f&&!a.empty();}
    boolean active(){return incident.active();}
    boolean warning(){return incident.warning(now);}
    void step(long tick,List<WorkerNpc> workers){
        now=tick;pathBudget=2;
        if(state.unfinished>=0&&!incident.active()){
            state.report(new Report(state.incidentId,state.openEast,state.openWest,state.unfinished,now,state.openShots,state.openHits,"reinicio: incidente interrumpido"));
            for(String id:List.of(state.openEast,state.openWest)){Person p=Person.of(id);if(p!=null)state.regroupUntil.put(p,now+Rules.RETREAT_WAIT);}
            state.lastEnd=now;incident.ended=now;state.closeOpen();
        }
        if(now%10==0){
            refresh();
            boolean rest=now%WorkshopLedger.DAY<WorkshopLedger.PHASE;
            if(incident.active()){
                Actor a=actors.get(east),b=actors.get(west);
                if(rest){end("cierre por descanso");}
                else if(now-incident.started>=MAX_INCIDENT_TICKS){end("duración máxima del incidente");}
                else if(!allowed(a)||!allowed(b)||!available(east)||!available(west)){end();}
                else if(!warning()&&(!Rules.pursuit(now,a.brain.lastSeen,a.npc.position().distanceTo(origin))||!Rules.pursuit(now,b.brain.lastSeen,b.npc.position().distanceTo(origin)))){end("límite de persecución");}
            }
            if(!rest&&!active()&&now-state.lastEnd>=Rules.GLOBAL_COOLDOWN){
                outer:for(Person p:Person.values())for(Person q:Person.values()){
                    if(!p.east()||q.east()||!eligible(p)||!eligible(q)||!available(p)||!available(q)||threats.containsKey(p)||threats.containsKey(q)||WorkshopLedger.get(level).combat.claimant(p.id,now)!=null||WorkshopLedger.get(level).combat.claimant(q.id,now)!=null)continue;
                    Actor a=actors.get(p),b=actors.get(q);
                    if(publicSpace(a.npc.position())&&publicSpace(b.npc.position())&&visible(a,b)&&incident.start(now,true)){
                        east=p;west=q;origin=a.npc.position().add(b.npc.position()).scale(.5);
                        a.brain.lastSeen=now;b.brain.lastSeen=now;starts++;startShots=shots;startHits=hits;
                        state.incidentId=incident.id;state.unfinished=now;state.openEast=p.id;state.openWest=q.id;state.openShots=0;state.openHits=0;state.setDirty();
                        LogUtils.getLogger().info("CV_FACTION incident={} warning {} {}",incident.id,p.id,q.id);break outer;
                    }
                }
            }
            for(WorkerNpc w:workers){
                if(!w.isAlive())continue;
                boolean seen=active()&&List.of(east,west).stream().map(actors::get).filter(Objects::nonNull).anyMatch(a->w.distanceToSqr(a.npc)<=Rules.SIGHT*Rules.SIGHT&&w.hasLineOfSight(a.npc));
                if(seen||now-lastNoise<=10&&w.position().distanceTo(noise)<=Rules.HEARING)w.frightened(now);
            }
        }
        // Stagger decisions over a ten-tick window, preserving a per-tick path budget.
        for(Actor a:new ArrayList<>(actors.values()))if(now%10==a.person.ordinal())decide(a);
        advanceBolts();
    }
    private static boolean eligible(Person p){return p.duty==Duty.PATROL||p.duty==Duty.SCOUT;}
    /** One existing available patrol/scout per faction and encounter; guards never abandon their posts.
     * This first support role secures an outer street post, not an extra shooter. */
    Person requestSupport(Person caller){
        if(!active()||(caller!=east&&caller!=west)||!available(caller)||supportRequested.contains(caller.faction)||now-state.lastSupport.getOrDefault(caller.faction,-(long)Rules.ALERT_COOLDOWN)<Rules.ALERT_COOLDOWN)return null;
        Actor source=actors.get(caller),best=null;double distance=24*24;
        for(Actor a:actors.values()){
            if(a.person==east||a.person==west||threats.containsKey(a.person)||WorkshopLedger.get(level).combat.claimant(a.person.id,now)!=null||a.person.faction!=caller.faction||!eligible(a.person)||!available(a.person)||a.npc.getHealth()/a.npc.getMaxHealth()<=.30f||a.empty())continue;
            double d=a.npc.distanceToSqr(source.npc);BlockPos post=a.person.patrolOuter();
            if(d>distance||!DistrictMap.walkable(level,post)||DistrictRoutes.streetRoute(level,BlockPos.containing(a.npc.getX(),65,a.npc.getZ()),post).isEmpty())continue;
            best=a;distance=d;
        }
        if(best==null)return null;
        supportRequested.add(caller.faction);supportOrders.put(best.person,best.person.patrolOuter());state.lastSupport.put(caller.faction,now);state.setDirty();
        LogUtils.getLogger().info("CV_FACTION support incident={} caller={} responder={}",incident.id,caller.id,best.person.id);
        return best.person;
    }
    boolean supporting(Person p){return supportOrders.containsKey(p);}
    private void stop(Actor a){a.npc.getNavigation().stop();a.destination=null;}
    private void move(Actor a,BlockPos target,double speed){
        if(at(a,target)){stop(a);return;}
        if(!target.equals(a.destination)){a.destination=target;a.retry=now;a.progress=a.npc.position();a.watch.reset(now);a.npc.getNavigation().stop();}
        boolean progress=a.npc.position().distanceToSqr(a.progress)>.25;
        if(progress)a.progress=a.npc.position();
        var action=a.watch.update(now,progress);
        if(action==Rules.RouteWatch.Result.WAIT){a.npc.getNavigation().stop();return;}
        if(action==Rules.RouteWatch.Result.RECALCULATE||action==Rules.RouteWatch.Result.RETRY){a.npc.getNavigation().stop();a.retry=now;}
        if(a.watch.waiting()||now<a.retry||pathBudget<=0||!a.npc.getNavigation().isDone())return;
        pathBudget--;var path=DistrictRoutes.nextPath(a.npc,target);a.retry=now+20;
        if(path!=null&&path.canReach())a.npc.getNavigation().moveTo(path,speed);
    }
    private BlockPos routine(Actor a){
        Person p=a.person;int phase=(int)(now%WorkshopLedger.DAY/WorkshopLedger.PHASE);
        return switch(p.duty){
            case LEADER->phase==0||phase==3?p.home:p==Person.BRONCE&&phase==2&&SalvageService.physical(level)?SalvageService.OPERATOR:p==Person.SABLE&&phase==1&&ChemicalService.physical(level)?ChemicalService.OPERATOR:p.briefing();
            case GUARD->phase==0?p.home:p.gate();
            case PATROL->{
                if(phase==0)yield p.relief();
                Actor guard=actors.get(p.guard());
                if(guard==null||!at(guard,p.gate()))yield p.relief();
                if(phase==1||phase==3)yield (now/600)%2==0?p.patrol():p.patrolOuter();
                yield p.home;
            }
            case SCOUT->phase==0||phase==3?p.home:phase==1?((now/600)%2==0?p.scoutGate():p.patrol()):p.center();
        };
    }
    private boolean covered(Actor a,BlockPos p,Vec3 threat){return !clear(threat,Vec3.atBottomCenterOf(p).add(0,a.npc.getEyeHeight(),0),a.npc);}
    private void chooseCover(Actor a,Actor foe){
        if(a.cover!=null&&DistrictMap.walkable(level,a.cover)&&covered(a,a.cover,foe.npc.getEyePosition()))return;
        a.cover=null;a.exposure=null;
        // Candidate markers beside the eight existing street barriers, not a new world generator.
        var points=new ArrayList<BlockPos>();
        for(int x:new int[]{12,26,65,83})for(int z:new int[]{25,38})for(int dx:new int[]{-1,2})for(int dz:new int[]{-1,1})points.add(DistrictMap.at(x+dx,z+dz));
        points.sort(Comparator.comparingDouble(p->a.npc.position().distanceToSqr(Vec3.atBottomCenterOf(p))));
        for(BlockPos p:points){
            Vec3 pos=Vec3.atBottomCenterOf(p);
            if(pos.distanceTo(origin)>Rules.RADIUS||!publicSpace(pos)||!DistrictMap.walkable(level,p)||!covered(a,p,foe.npc.getEyePosition()))continue;
            if(actors.values().stream().anyMatch(other->other!=a&&p.equals(other.cover)))continue;
            if(!level.getEntitiesOfClass(LivingEntity.class,new AABB(p).inflate(.4),v->v!=a.npc&&v.isAlive()).isEmpty())continue;
            if(DistrictRoutes.streetRoute(level,BlockPos.containing(a.npc.getX(),65,a.npc.getZ()),p).isEmpty())continue;
            for(var direction:net.minecraft.core.Direction.Plane.HORIZONTAL){
                BlockPos e=p.relative(direction,2);Vec3 eye=Vec3.atBottomCenterOf(e).add(0,a.npc.getEyeHeight(),0);
                if(publicSpace(Vec3.atBottomCenterOf(e))&&DistrictMap.walkable(level,e)&&clear(eye,foe.npc.getBoundingBox().getCenter(),a.npc)){a.cover=p;a.exposure=e;return;}
            }
        }
    }
    private void decide(Actor a){
        if(!a.npc.isAlive())return;
        if(state.retreating.contains(a.person)||a.npc.getHealth()/a.npc.getMaxHealth()<=.30f||a.empty()){
            if(state.retreating.add(a.person)){state.setDirty();a.homeSince=-1;}
            threats.remove(a.person);
            if(at(a,a.person.home)){
                stop(a);if(a.homeSince<0)a.homeSince=now;
                if(now-a.homeSince>=Rules.RESTOCK){a.npc.setHealth(a.npc.getMaxHealth());a.refill();state.retreating.remove(a.person);a.homeSince=-1;saveAmmo(a);}
            }else{a.homeSince=-1;move(a,a.person.home,1.3);}
            return;
        }
        if(now<state.regroupUntil.getOrDefault(a.person,-1L)&&now%WorkshopLedger.DAY>=WorkshopLedger.PHASE){move(a,a.person.scoutGate(),1.15);return;}
        if(respondToPlayer(a))return;
        if(active()&&supportOrders.containsKey(a.person)){move(a,supportOrders.get(a.person),1.15);return;}
        if(!active()||a.person!=east&&a.person!=west){a.resetPreparation();a.brain.reloadUntil=-1;a.cover=null;a.exposure=null;move(a,routine(a),1);return;}
        Actor foe=actors.get(a.person==east?west:east);if(foe==null){end();return;}
        boolean seen=visible(a,foe);if(seen)a.brain.lastSeen=now;
        if(warning()){stop(a);a.npc.getLookControl().setLookAt(foe.npc,30,30);return;}
        boolean clearAction=seen&&a.npc.distanceTo(foe.npc)<=a.weapon.range&&shotClear(a.npc,foe.npc);
        if(!clearAction)a.resetPreparation();
        if(clearAction&&a.commit(now,foe.npc)){
            stop(a);a.npc.getLookControl().setLookAt(foe.npc,30,30);
            Vec3 from=a.npc.getEyePosition();bolts.add(new Bolt(a.person,foe.person,from,foe.npc.getBoundingBox().getCenter().subtract(from).normalize().scale(1.4),0,incident.id,CombatRules.damage(a.weapon,a.npc.distanceTo(foe.npc),false,false,false)));
            shots++;state.openShots++;noise=from;lastNoise=now;saveAmmo(a);a.npc.swing(net.minecraft.world.InteractionHand.MAIN_HAND);CombatEffects.play(level,a.npc.position(),a.weapon);requestSupport(a.person);return;
        }
        if(clearAction&&a.chargeReady>=0){stop(a);a.npc.getLookControl().setLookAt(foe.npc,30,30);return;}
        if(seen&&a.cover==null)chooseCover(a,foe);
        if(a.needsReload()){
            if(a.cover==null){retreat(a);return;}
            if(!at(a,a.cover)){move(a,a.cover,1.1);return;}
            stop(a);if(a.reload(now))saveAmmo(a);
            return;
        }
        if(a.cover!=null&&a.exposure!=null){move(a,Math.floorMod(now,100)<60?a.cover:a.exposure,1.1);}
        else if(!seen&&Rules.remembers(now,a.brain.lastSeen))stop(a);
        else if(seen&&a.npc.distanceTo(foe.npc)<Rules.MIN_RANGE){retreat(a);}
        else if(!seen||now-a.brain.lastSeen>Rules.MEMORY){retreat(a);}
    }
    private void saveAmmo(Actor a){state.magazine.put(a.person,a.brain.magazine);state.reserve.put(a.person,a.brain.reserve);a.equip();state.setDirty();}
    private void retreat(Actor a){state.retreating.add(a.person);state.setDirty();a.homeSince=-1;end("retirada");move(a,a.person.home,1.3);}
    private void advanceBolts(){
        if(!active()){bolts.clear();return;}
        var next=new ArrayList<Bolt>();
        for(Bolt b:bolts){
            Actor from=actors.get(b.from()),target=actors.get(b.to());if(from==null||target==null||b.age()>=20||b.incident()!=incident.id)continue;
            Vec3 to=b.position().add(b.velocity());
            if(!publicSpace(to)||!clear(b.position(),to,from.npc))continue;
            level.sendParticles(ParticleTypes.END_ROD,to.x,to.y,to.z,1,0,0,0,0);
            LivingEntity hit=first(b.position(),to,from.npc);
            if(hit!=null){
                if(hit==target.npc&&publicSpace(hit.position())&&from.person.faction.rival(target.person.faction)){
                    if(hit.getHealth()<=b.damage()){hits++;state.openHits++;state.setDirty();down(target);break;}
                    if(target.npc.factionHit(from.npc,b.damage())){hits++;state.openHits++;state.setDirty();}
                }
                continue;
            }
            next.add(new Bolt(b.from(),b.to(),to,b.velocity(),b.age()+1,b.incident(),b.damage()));
        }
        bolts.clear();if(active())bolts.addAll(next);
    }
    private void down(Actor a){
        a.npc.discard();actors.remove(a.person);state.downUntil.put(a.person,now+Rules.RESPAWN);state.setDirty();end("incapacitación");
    }
    private void end(){end("fin de contacto o zona segura");}
    private void end(String reason){
        if(!active())return;
        state.report(new Report(incident.id,east.id,west.id,incident.started,now,shots-startShots,hits-startHits,reason));
        for(Person p:List.of(east,west))state.regroupUntil.put(p,now+Rules.RETREAT_WAIT);
        supportOrders.clear();supportRequested.clear();
        incident.end(now);state.lastEnd=now;state.closeOpen();ends++;bolts.clear();
        for(Actor a:actors.values()){a.cover=null;a.exposure=null;a.brain.reloadUntil=-1;a.resetPreparation();stop(a);}
        LogUtils.getLogger().info("CV_FACTION incident ended tick={}",now);
    }
}
