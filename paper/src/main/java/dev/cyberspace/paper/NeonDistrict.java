package dev.cyberspace.paper;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.command.*;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.RayTraceResult;
import dev.cyberspace.cyberware.Cyberware;
import dev.cyberspace.paper.ResidentEconomy.Career;

/** Canonical Paper runtime; all item quantities and economy remain in the resident ledger. */
// MockBukkit 4.0 subclasses the plugin in its test class loader.
public class NeonDistrict extends JavaPlugin implements Listener {
    private World world;
    private ResidentStore store;
    private ResidentEconomy economy;
    private DistrictClock clock;
    private Canteen canteen;
    private Clinic clinic;
    private TraumaService trauma;
    private final Map<UUID,Integer> lastInjury=new HashMap<>();
    private static final int[] TRAUMA={53,65,84},TRAUMA_BAY={55,65,83};
    private Housing housing;
    private final Set<Integer> builtHomes=new HashSet<>();
    private final Map<UUID,Integer> housingWarnings=new HashMap<>();
    private int housingTicks;
    private SewerFood sewer;
    private UtilityService utility;
    private CivicGarden civic;private CropDisplays crops;
    private PizzaKitchen pizza;
    private SewerActors sewerActors;
    private DistrictResidents residents;
    private UrbanServices urban;private IndustrialCooperation cooperation;
    private final WayfindingDisplay wayfinding=new WayfindingDisplay();private DepositDisplays depositDisplays;private ImplantDisplays implantDisplays;
    private DistrictSecurity security;
    private Factions factions;
    private ChemicalWorks chemistry;
    private StreetEquipment equipment;
    private EquipmentPresentation presentation;
    private EquipmentTuning tuning;
    private ResidentTalents talents;
    private ProfessionalSpecialization professions;
    private ClinicalSpecialization clinicalSpecialization;
    private record Focus(Location anchor,int since){}
    private final Map<UUID,Focus> focusStates=new HashMap<>();
    private EquipmentExchange equipmentExchange;private MaterialExchange materialExchange;
    private final Map<UUID,NeuralLock> neuralLocks=new HashMap<>();
    private AdvancedRecovery advanced;
    private AdvancedMarket advancedMarket;
    private PriorityContracts priorities;
    private Sanitation sanitation;private WasteDisposal disposal;private WorkBoard workBoard;private NightSupply nightSupply;
    private WaterCooperation waterProject;
    private RelayCommons relayCommons;private DistrictDiscovery discovery;private ContainmentOperation containment;private BlackwaterBoss blackwater;private BlackwaterActor blackwaterActor;
    private TerritorialContracts interventions;
    private TerritorialActors interventionActors;
    private Wildlife wildlife;
    private BiologicalCommerce biology;
    private WildlifeActors wildlifeActors;
    private record AdvancedJob(AdvancedRecovery.Deposit deposit,long deadline,int slot,ExtractionTiming timing){}
    private final Map<UUID,AdvancedJob> advancedJobs=new HashMap<>();
    private DistrictCampaign campaign;
    private final Map<UUID,int[]> needsBatch=new HashMap<>();
    private int survivalTicks;
    private UUID packId;
    private String url,hash;
    private boolean bound,active;
    private PhysicalMapAudit physicalAudit;
    private final Set<UUID> ready=new HashSet<>();
    private final Map<UUID,Long> packPending=new HashMap<>();
    private boolean mayLogin(Player p){return AdmissionPolicy.mayLogin(p.hasPermission("district.admin"),active,bound,Bukkit.getServer().hasWhitelist());}
    private void closeAdmission(){
        for(Player p:List.copyOf(Bukkit.getOnlinePlayers()))if(!mayLogin(p))p.kick(Component.text("Distrito en mantenimiento · no hay sesión jugable."));
    }
    private record Node(String id,int[] pos,ResidentEconomy.Material material,Material marker,int duration){}
    private static Node node(String id,int x,int y,int z,boolean electronics){
        return new Node(id,new int[]{x,y,z},electronics?ResidentEconomy.Material.COMPONENT:ResidentEconomy.Material.SCRAP,
            electronics?Material.REDSTONE_BLOCK:Material.RAW_IRON_BLOCK,electronics?180:140);
    }
    private static final List<Node> NODES=List.of(node("0",74,65,114,false),node("1",74,65,118,false),
        node("2",-36,65,96,false),node("3",-15,65,143,false),node("4",37,65,183,false),node("5",143,65,143,false),
        node("el0",78,65,114,true),node("el1",42,65,176,true),node("el2",166,65,116,true));
    private record Recovery(Node node,long deadline,int heldSlot,boolean tool){}
    private final Map<UUID,Recovery> recovery=new HashMap<>();
    private final Map<String,UUID> reserved=new HashMap<>();
    private static final int[][] LANDMARKS={{-30,65,96},{48,65,16},{48,65,184},{156,65,144}};
    private static final int[] MARA={48,65,69},MARKET={42,65,75},CLINIC={40,65,84},FOOD={54,65,75},WORKSHOP={37,66,107},WATER={72,58,119},FILTER={74,58,121},LAB={76,58,119},VERA={30,65,60};
    private static final int[][] PLOTS={{86,58,116},{88,58,116},{76,58,121},{78,58,121},{-9,65,53},{-7,65,53}};
    private static final int[] MILL={80,58,121};
    @Override public void onEnable(){
        // Installed only on the dedicated district server; guard even if initialization aborts.
        Bukkit.getPluginManager().registerEvents(new Listener(){
            @EventHandler(priority=EventPriority.HIGHEST) public void login(PlayerLoginEvent e){
                if(e.getResult()==PlayerLoginEvent.Result.ALLOWED&&!mayLogin(e.getPlayer()))
                    e.disallow(PlayerLoginEvent.Result.KICK_OTHER,"Distrito en mantenimiento");
            }
        },this);
        closeAdmission();
        saveDefaultConfig();
        if(!getConfig().getBoolean("enabled")){getLogger().info("ND_PAPER_DISABLED");return;}
        world=Bukkit.getWorld(getConfig().getString("world","nd_paper"));
        url=getConfig().getString("pack-url","");hash=getConfig().getString("pack-sha1","").toLowerCase(Locale.ROOT);
        try{
            URI uri=URI.create(url);
            if(world==null||!world.getName().equals("nd_paper")||!Bukkit.getOnlineMode()||!Bukkit.getServer().hasWhitelist()||!Bukkit.getMinecraftVersion().equals("1.21.1")||
                !hash.matches("[0-9a-f]{40}")||uri.getHost()==null||!Set.of("http","https").contains(uri.getScheme()))throw new IllegalArgumentException("Configuration");
            var ledger=getDataFolder().toPath().resolve("residents.properties");
            boolean fresh=!java.nio.file.Files.exists(ledger);
            store=new ResidentStore(ledger);
            if(fresh)new DistrictClock(store).startAtOpening();
            economy=new ResidentEconomy(store);clock=new DistrictClock(store);canteen=new Canteen(store,economy);clinic=new Clinic(store,economy);trauma=new TraumaService(store,economy);clinicalSpecialization=new ClinicalSpecialization(store,economy);housing=new Housing(store,economy);sewer=new SewerFood(store,economy);utility=new UtilityService(store,economy);civic=new CivicGarden(store,economy);crops=new CropDisplays(this,world,utility,civic,PLOTS);pizza=new PizzaKitchen(store,economy);sewerActors=new SewerActors(this,world,sewer);urban=new UrbanServices(store,economy);cooperation=new IndustrialCooperation(store,economy);security=new DistrictSecurity(store);factions=new Factions(store,economy);chemistry=new ChemicalWorks(store,economy);equipment=new StreetEquipment(store,economy);tuning=new EquipmentTuning(store,economy,equipment);talents=new ResidentTalents(store,economy);professions=new ProfessionalSpecialization(store,economy);equipmentExchange=new EquipmentExchange(store,economy,equipment);materialExchange=new MaterialExchange(store,economy);campaign=new DistrictCampaign(store,economy);relayCommons=new RelayCommons(store,economy,campaign);discovery=new DistrictDiscovery(store,economy,campaign);containment=new ContainmentOperation(store,economy,campaign);blackwater=new BlackwaterBoss(store,containment);blackwaterActor=new BlackwaterActor(this,world,blackwater,containment);advanced=new AdvancedRecovery(store,economy,campaign);advancedMarket=new AdvancedMarket(store,economy);priorities=new PriorityContracts(store,economy);sanitation=new Sanitation(store,economy);disposal=new WasteDisposal(store);waterProject=new WaterCooperation(store,economy);nightSupply=new NightSupply(store,economy);workBoard=new WorkBoard(economy,canteen,utility,urban,priorities,chemistry,campaign,sanitation,pizza,clinic,cooperation,waterProject,relayCommons,containment,nightSupply);interventions=new TerritorialContracts(store,economy,factions,campaign);residents=new DistrictResidents(this,world,economy,civic,interventions,cooperation,nightSupply);interventionActors=new TerritorialActors(this,world,interventions);wildlife=new Wildlife(store,economy,advanced,campaign);biology=new BiologicalCommerce(store,economy);wildlifeActors=new WildlifeActors(this,world,wildlife);
        }catch(Exception e){getLogger().severe("ND_PAPER_CONFIG_REJECTED: "+e.getClass().getSimpleName());return;}
        packId=UUID.nameUUIDFromBytes(("neon-district:"+hash).getBytes(StandardCharsets.UTF_8));
        active=true;physicalAudit=new PhysicalMapAudit(this,world);residents.configurePaths(physicalAudit::graph);wayfinding.configure(this,physicalAudit::graph,this::routePolicy,this::admitted);implantDisplays=new ImplantDisplays(this);depositDisplays=new DepositDisplays(this);presentation=new EquipmentPresentation(this,this::admitted,economy,equipment,advanced);
        Bukkit.getPluginManager().registerEvents(this,this);Bukkit.getPluginManager().registerEvents(new WorldProtection(world),this);Bukkit.getPluginManager().registerEvents(presentation,this);
        Bukkit.getScheduler().runTaskTimer(this,this::tick,10L,10L);
        Bukkit.getScheduler().runTaskTimer(this,()->{if(active&&bound){sewerActors.visualTick();wildlifeActors.visualTick();blackwaterActor.visualTick();residents.visualTick();interventionActors.visualTick();precisionFeedback();implantDisplays.sync(world.getPlayers().stream().filter(this::admitted).toList(),clinic);}},2L,2L);
        Bukkit.getOnlinePlayers().forEach(this::request);
        getLogger().info("ND_PAPER_ACTIVE (migration, not release)");
    }
    @Override public void onDisable(){
        wayfinding.close();if(physicalAudit!=null)physicalAudit.invalidate();
        if(presentation!=null)Bukkit.getOnlinePlayers().forEach(presentation::clear);
        if(sewerActors!=null)sewerActors.close();if(wildlifeActors!=null)wildlifeActors.close();if(blackwaterActor!=null)blackwaterActor.close();if(interventionActors!=null)interventionActors.close();
        if(residents!=null)residents.close();if(crops!=null)crops.close();if(depositDisplays!=null)depositDisplays.close();if(implantDisplays!=null)implantDisplays.close();
        if(equipmentExchange!=null)equipmentExchange.clear();if(materialExchange!=null)materialExchange.clear();
        if(clock!=null)try{clock.flush();}catch(IOException e){getLogger().severe("Clock flush failed");}
        if(canteen!=null)try{flushNeedsGroup(List.copyOf(needsBatch.keySet()));}catch(IOException e){getLogger().severe("ND_PAPER_NEEDS_SHUTDOWN_FAILED");}
        for(Player p:world==null?List.<Player>of():world.getPlayers())p.setWalkSpeed(.2f);
        recovery.clear();advancedJobs.clear();reserved.clear();ready.clear();packPending.clear();active=false;bound=false;closeAdmission();
    }
    private void request(Player p){
        if(presentation!=null)presentation.clear(p);
        UUID id=p.getUniqueId();ready.remove(id);packPending.put(id,System.nanoTime());
        p.setResourcePack(packId,url,hash,Component.text("NEON DISTRICT"),true);
    }
    @EventHandler public void join(PlayerJoinEvent e){
        Player p=e.getPlayer();
        if(!mayLogin(p)){
            p.kick(Component.text("Distrito en mantenimiento · espera a que se complete la auditoría."));
            return;
        }
        request(p);
    }
    @EventHandler public void quit(PlayerQuitEvent e){UUID id=e.getPlayer().getUniqueId();if(discovery!=null)discovery.clear(id);wayfinding.clear(id);if(implantDisplays!=null)implantDisplays.clear(id);ready.remove(id);packPending.remove(id);housingWarnings.remove(id);lastInjury.remove(id);release(id);clinic.revokeParticipant(id);if(equipmentExchange!=null)equipmentExchange.revoke(id);if(materialExchange!=null)materialExchange.revoke(id);flushNeeds(id);e.getPlayer().setWalkSpeed(.2f);}
    @EventHandler public void pack(PlayerResourcePackStatusEvent e){
        if(!packId.equals(e.getID()))return;
        Player p=e.getPlayer();UUID id=p.getUniqueId();var state=AdmissionPolicy.packState(e.getStatus().name());
        if(state==AdmissionPolicy.PackState.WAIT)return;
        if(state==AdmissionPolicy.PackState.READY){if(packPending.remove(id)!=null)ready.add(id);return;}
        packPending.remove(id);ready.remove(id);if(presentation!=null)presentation.clear(p);
        release(id);clinic.revokeParticipant(id);equipmentExchange.revoke(id);materialExchange.revoke(id);p.closeInventory();flushNeeds(id);
        if(!p.hasPermission("district.admin"))p.kick(Component.text("No se pudo cargar el paquete obligatorio de Neon District."));
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true) public void waitForPack(PlayerMoveEvent e){
        Player p=e.getPlayer();Location to=e.getTo();
        if(p.hasPermission("district.admin")||ready.contains(p.getUniqueId())||to==null)return;
        Location from=e.getFrom();
        if(from.getX()!=to.getX()||from.getY()!=to.getY()||from.getZ()!=to.getZ()||from.getWorld()!=to.getWorld()){
            Location hold=from.clone();hold.setYaw(to.getYaw());hold.setPitch(to.getPitch());e.setTo(hold);
        }
    }
    private void packTimeouts(){
        long now=System.nanoTime();
        for(var row:List.copyOf(packPending.entrySet()))if(AdmissionPolicy.expired(row.getValue(),now)){
            packPending.remove(row.getKey());Player p=Bukkit.getPlayer(row.getKey());
            if(p!=null&&!p.hasPermission("district.admin"))p.kick(Component.text("Tiempo de carga del paquete agotado · vuelve a conectar."));
        }
    }
    private boolean baseAdmission(Player p){return active&&bound&&p!=null&&p.isOnline()&&!p.isDead()&&p.getWorld()==world&&!DistrictSecurity.outside(p.getLocation().getX(),p.getLocation().getY(),p.getLocation().getZ())&&p.getGameMode()==GameMode.SURVIVAL&&ready.contains(p.getUniqueId())&&trauma.pending(p.getUniqueId())==0;}
    private boolean admitted(Player p){
        if(!baseAdmission(p))return false;
        Location l=p.getLocation();
        return routePolicy(p).allowedPosition(l.getX(),l.getY(),l.getZ());
    }
    private Location location(int[] p){return new Location(world,p[0]+.5,p[1]+.5,p[2]+.5);}
    private boolean at(Player p,int[] pos){return p.getWorld()==world&&p.getEyeLocation().distanceSquared(location(pos))<=25;}
    private Block block(int[] pos){return world.getBlockAt(pos[0],pos[1],pos[2]);}
    private boolean loaded(int[] pos){return world.isChunkLoaded(pos[0]>>4,pos[2]>>4);}
    private UtilityService.Operator presentFilterOperator(){
        var q=utility.operator(clock.tick());if(q==null)return null;Player worker=Bukkit.getPlayer(q.player());
        return worker!=null&&visible(worker,FILTER)&&block(FILTER).getType()==Material.BLAST_FURNACE?q:null;
    }
    private boolean visible(Player p,int[] pos){
        if(!admitted(p)||!routePolicy(p).allowedPosition(pos[0]+.5,pos[1]+.5,pos[2]+.5)||!loaded(pos)||!at(p,pos))return false;
        Location eye=p.getEyeLocation();var direction=location(pos).toVector().subtract(eye.toVector());
        if(direction.lengthSquared()<.001)return true;
        RayTraceResult hit=world.rayTraceBlocks(eye,direction.clone().normalize(),direction.length()+.01,FluidCollisionMode.NEVER,true);
        return hit==null||block(pos).equals(hit.getHitBlock());
    }
    private boolean bind(){
        bound=false;
        if(sewerActors!=null)sewerActors.close();if(wildlifeActors!=null)wildlifeActors.close();if(blackwaterActor!=null)blackwaterActor.close();if(interventionActors!=null)interventionActors.close();
        if(residents!=null)residents.close();if(crops!=null)crops.close();if(depositDisplays!=null)depositDisplays.close();if(implantDisplays!=null)implantDisplays.close();
        if(clinic!=null)clinic.expire(0,id->false);
        if(!active||!Bukkit.getServer().hasWhitelist()||physicalAudit==null||!physicalAudit.passed()||!physicalAudit.allLoaded()||!loaded(TRAUMA)||block(TRAUMA).getType()!=Material.LECTERN||!walkable(TRAUMA_BAY)||!loaded(MARA)||block(MARA).getType()!=Material.LODESTONE||
           !loaded(MARKET)||block(MARKET).getType()!=Material.WAXED_CUT_COPPER||!loaded(WORKSHOP)||block(WORKSHOP).getType()!=Material.OAK_SIGN||!loaded(FOOD)||block(FOOD).getType()!=Material.HAY_BLOCK||!loaded(CLINIC)||block(CLINIC).getType()!=Material.SMITHING_TABLE)return false;
        for(int[] p:LANDMARKS)if(!loaded(p)||!block(p).isEmpty()||!block(new int[]{p[0],p[1]-1,p[2]}).getType().isSolid())return false;
        for(Node n:NODES)if(!loaded(n.pos)||block(n.pos).getType()!=n.marker)return false;
        for(var d:AdvancedRecovery.Deposit.values())if(!loaded(d.pos())||block(d.pos()).getType()!=advancedMarker(d))return false;
        if(!loaded(new int[]{90,65,121})||!loaded(new int[]{90,58,121})||block(new int[]{90,65,121}).getType()!=Material.LADDER||block(new int[]{90,58,121}).getType()!=Material.LADDER)return false;
        if(!loaded(NightSupply.RECEIVER)||block(NightSupply.RECEIVER).getType()!=Material.BARREL||!walkable(NightSupply.APPROACH))return false;
        if(!loaded(NightLocker.TERMINAL)||block(NightLocker.TERMINAL).getType()!=Material.DISPENSER||!walkable(NightLocker.APPROACH))return false;
        if(!loaded(SouthIntake.TERMINAL)||block(SouthIntake.TERMINAL).getType()!=Material.WATER_CAULDRON||!walkable(SouthIntake.APPROACH))return false;
        if(!loaded(WATER)||block(WATER).getType()!=Material.WATER_CAULDRON||!loaded(FILTER)||block(FILTER).getType()!=Material.BLAST_FURNACE||!loaded(LAB)||block(LAB).getType()!=Material.BREWING_STAND)return false;
        for(int[] p:PLOTS)if(!loaded(p)||block(p).getType()!=Material.COMPOSTER)return false;
        if(!loaded(Canteen.ANNEX_BENCH)||block(Canteen.ANNEX_BENCH).getType()!=Material.SMOKER||!walkable(Canteen.ANNEX_APPROACH))return false;
        for(var k:Sanitation.Kind.values())if(!cleanupPhysical(k))return false;
        if(!loaded(WaterCooperation.DEPOT)||block(WaterCooperation.DEPOT).getType()!=Material.LODESTONE)return false;
        for(int[] lamp:new int[][]{{103,69,36},{104,69,36},{119,69,44},{93,90,55}})if(!loaded(lamp)||block(lamp).getType()!=Material.REDSTONE_LAMP)return false;
        for(var landmark:DistrictDiscovery.Landmark.values())if(!walkable(landmark.pos()))return false;
        for(var site:RelayCommons.Site.values())if(!loaded(site.pos())||block(site.pos()).getType()!=(site==RelayCommons.Site.BOARD?Material.LECTERN:Material.LODESTONE))return false;
        for(int[] pos:List.of(ContainmentOperation.START,ContainmentOperation.CONTROL,BlackwaterBoss.NORTH,BlackwaterBoss.SOUTH))if(!loaded(pos)||block(pos).getType()!=Material.LODESTONE)return false;
        int[] garden={CivicGarden.PLOT.x(),CivicGarden.PLOT.y(),CivicGarden.PLOT.z()};if(!loaded(garden)||block(garden).getType()!=Material.COMPOSTER||!walkable(new int[]{CivicGarden.GARDEN.x(),CivicGarden.GARDEN.y(),CivicGarden.GARDEN.z()})||!walkable(new int[]{CivicGarden.FOOD.x(),CivicGarden.FOOD.y(),CivicGarden.FOOD.z()}))return false;
        if(!loaded(MILL)||block(MILL).getType()!=Material.STONECUTTER)return false;
        for(var z:DistrictCampaign.Zone.values())if(!walkable(z.exit()))return false;
        for(var sponsor:TerritorialContracts.Sponsor.values()){
            if(!walkable(new int[]{sponsor.x,sponsor.y,sponsor.z}))return false;
            for(int dx:new int[]{-2,0,2})for(int z:new int[]{95,97})if(!walkable(new int[]{sponsor.x+dx,65,z}))return false;
        }
        if(!loaded(new int[]{114,65,93})||block(new int[]{114,65,93}).getType()!=Material.RAW_IRON_BLOCK||
           !loaded(new int[]{121,65,105})||block(new int[]{121,65,105}).getType()!=Material.REDSTONE_BLOCK||
           !loaded(new int[]{75,50,113})||block(new int[]{75,50,113}).getType()!=Material.BROWN_MUSHROOM_BLOCK)return false;
        for(var k:UrbanServices.Kind.values())if(!loaded(k.pos())||block(k.pos()).getType()!=Material.LODESTONE)return false;
        for(var gate:DistrictSecurity.Gate.values())if(!loaded(gate.bars())||block(gate.bars()).getType()!=Material.IRON_BARS||!walkable(gate.interior()))return false;
        builtHomes.clear();
        if(loaded(VERA)&&block(VERA).getType()==Material.LODESTONE)
            for(int i=Housing.FIRST;i<=Housing.LAST;i++)if(homeReady(Housing.unit(i)))builtHomes.add(i);
        if(builtHomes.size()!=Housing.LAST-Housing.FIRST+1)return false;
        for(var role:ResidentRoutine.Role.values())for(var point:List.of(role.home,role.work))if(!walkable(new int[]{point.x(),point.y(),point.z()}))return false;
        // The real vanilla spawn must be on an audited public street, not in the void/flat terrain.
        if(!walkable(new int[]{48,65,96}))return false;
        Location spawn=world.getSpawnLocation();
        if((spawn.getBlockX()!=48||spawn.getBlockY()!=65||spawn.getBlockZ()!=96)&&!world.setSpawnLocation(48,65,96))return false;
        if(!world.setGameRule(GameRule.SPAWN_RADIUS,0))return false;
        bound=true;return true;
    }
    private Material advancedMarker(AdvancedRecovery.Deposit d){return d.family.equals("scrap")?Material.RAW_IRON_BLOCK:d.family.equals("component")?Material.REDSTONE_BLOCK:Material.BROWN_MUSHROOM_BLOCK;}
    private boolean walkable(int[] p){
        return loaded(p)&&block(p).isPassable()&&block(new int[]{p[0],p[1]+1,p[2]}).isPassable()&&block(new int[]{p[0],p[1]-1,p[2]}).getType().isSolid();
    }
    private boolean securityReturn(Player p){
        if(!active||!bound||p==null||p.isDead()||p.getGameMode()!=GameMode.SURVIVAL||!ready.contains(p.getUniqueId()))return false;
        Location l=p.getLocation();boolean dimension=p.getWorld()!=world;
        if(!dimension&&!DistrictSecurity.outside(l.getX(),l.getY(),l.getZ()))return false;
        boolean crossing=!dimension&&DistrictSecurity.crossing(l.getX(),l.getY(),l.getZ());
        int[] target=crossing?DistrictSecurity.nearest(l.getX(),l.getZ()).interior():new int[]{48,65,96};
        if(!walkable(target))target=new int[]{48,65,96};
        // Do not generate terrain or teleport into unchecked blocks.
        if(!walkable(target)){p.kick(Component.text("Distrito no disponible: punto seguro sin cargar"));return true;}
        try{if(crossing){clock.flush();security.record(p.getUniqueId(),clock.tick());}}
        catch(IOException ex){bound=false;p.kick(Component.text("Registro de seguridad no disponible"));return true;}
        release(p.getUniqueId());clinic.revokeParticipant(p.getUniqueId());equipmentExchange.revoke(p.getUniqueId());materialExchange.revoke(p.getUniqueId());p.closeInventory();p.leaveVehicle();
        Location dest=new Location(world,target[0]+.5,target[1],target[2]+.5,l.getYaw(),l.getPitch());
        if(!p.teleport(dest)){p.kick(Component.text("No se pudo efectuar el retorno de seguridad"));return true;}
        p.setFallDistance(0);
        msg(p,crossing?"MILITECH · Cruce no autorizado. Retorno al control.":"Red del distrito · Retorno de seguridad.");
        return true;
    }
    private boolean territorialReturn(Player p){
        if(!baseAdmission(p))return false;
        Location l=p.getLocation();var zone=DistrictCampaign.zone(l.getX(),l.getY(),l.getZ());
        if(zone==null||campaign.permitted(p.getUniqueId(),zone))return false;
        int[] target=zone.exit();if(!walkable(target))target=new int[]{48,65,96};
        release(p.getUniqueId());clinic.revokeParticipant(p.getUniqueId());equipmentExchange.revoke(p.getUniqueId());materialExchange.revoke(p.getUniqueId());p.closeInventory();p.leaveVehicle();
        if(!walkable(target)||!p.teleport(new Location(world,target[0]+.5,target[1],target[2]+.5,l.getYaw(),l.getPitch()))){p.kick(Component.text("Retorno territorial no disponible"));return true;}
        p.setFallDistance(0);msg(p,"Acceso restringido · "+campaign.denial(p.getUniqueId(),zone));return true;
    }
    private boolean homeReady(Housing.Unit unit){
        int[] bed=unit.bed().coords(),head={bed[0],bed[1],bed[2]-1},storage=unit.storage().coords(),door=unit.entrance().coords();
        if(!loaded(bed)||!loaded(head)||!loaded(storage)||!loaded(door))return false;
        if(block(bed).getType()!=Material.CYAN_BED||block(head).getType()!=Material.CYAN_BED||!(block(storage).getState() instanceof org.bukkit.block.Barrel barrel))return false;
        return barrel.getInventory().isEmpty()&&block(door).isEmpty()&&block(new int[]{door[0],door[1]+1,door[2]}).isEmpty()&&block(new int[]{door[0],door[1]-1,door[2]}).getType().isSolid();
    }
    private boolean homeStorage(Player p,int unit){
        if(unit<Housing.FIRST||unit>Housing.LAST||!housing.access(p.getUniqueId(),unit,Housing.now()))return false;
        int[] pos=Housing.unit(unit).storage().coords();return visible(p,pos)&&block(pos).getType()==Material.BARREL;
    }
    private int deniedHome(Player p,Location loc){
        if(loc.getWorld()!=world)return 0;
        int unit=Housing.roomAt(loc.getX(),loc.getY(),loc.getZ());
        return unit!=0&&builtHomes.contains(unit)&&!housing.access(p.getUniqueId(),unit,Housing.now())?unit:0;
    }
    private void housingWarning(Player p,int unit){
        UUID id=p.getUniqueId();int tick=clock.tick();
        if(tick-housingWarnings.getOrDefault(id,-100)>=60){housingWarnings.put(id,tick);msg(p,"Acceso privado · "+Housing.unit(unit).label()+" · consulta a Vera");}
    }
    @EventHandler(priority=EventPriority.HIGH,ignoreCancelled=true) public void housingEntry(PlayerMoveEvent e){
        Player p=e.getPlayer();Location to=e.getTo();if(to==null||!baseAdmission(p)||e.getFrom().getBlockX()==to.getBlockX()&&e.getFrom().getBlockY()==to.getBlockY()&&e.getFrom().getBlockZ()==to.getBlockZ())return;
        int unit=deniedHome(p,to);if(unit==0)return;
        if(deniedHome(p,e.getFrom())==0){e.setTo(e.getFrom());housingWarning(p,unit);}
    }
    private boolean housingReturn(Player p){
        if(!baseAdmission(p))return false;int unit=deniedHome(p,p.getLocation());if(unit==0)return false;
        int[] exit=Housing.unit(unit).entrance().coords();if(!walkable(exit))exit=new int[]{48,65,96};
        release(p.getUniqueId());clinic.revokeParticipant(p.getUniqueId());equipmentExchange.revoke(p.getUniqueId());materialExchange.revoke(p.getUniqueId());p.closeInventory();p.leaveVehicle();
        if(!walkable(exit)||!p.teleport(new Location(world,exit[0]+.5,exit[1],exit[2]+.5))){p.kick(Component.text("Vera · acceso privado sin punto de retorno"));return true;}
        p.setFallDistance(0);housingWarning(p,unit);return true;
    }
    private void housingSweep()throws IOException{
        int now=Housing.now();
        for(UUID id:housing.tenants()){
            housing.update(id,now);
            int unit=housing.home(id);
            if(housing.evict(id,now)){
                Player p=Bukkit.getPlayer(id);
                if(p!=null){p.sendMessage(Component.text("Vera · Renta vencida. "+Housing.unit(unit).label()+" liberado; stash sellado hasta nueva vivienda."));
                    if(p.getOpenInventory().getTopInventory().getHolder() instanceof Page q&&q.kind.startsWith("stash"))p.closeInventory();}
            }
        }
    }
    private String resourceLabel(String key){
        return switch(key){
            case "scrap"->"CH original";case "scrap_retail"->"CH comprado";case "component"->"EL original";case "component_retail"->"EL comprado";
            case "rat_body"->"Cuerpo de rata";case "rat_dung"->"Sustrato T1";case "bottle"->"Botella vacía";case "raw_water"->"Agua estancada";
            case "clean_water"->"Agua tratada";case "packed_ration"->"Ración sellada";case "serum"->"Suero T1";case "serum_t2"->"Suero T2";case "serum_t3"->"Suero T3";case "bat_body"->"Cuerpo de murciélago";case "bat_meat"->"Carne de murciélago";case "guano_dirty"->"Guano contaminado T2";case "guano_clean"->"Guano limpio T2";case "mutant_meat"->"Carne mutante T3";case "effort_cell"->"Celda de esfuerzo";case "kinetic_charge"->"Carga cinética";case "pulse_cell"->"Celda de pulso";case "seed"->"Semilla de remolacha";case "grain_seed"->"Semilla de grano";case "grain1","grain2","grain3"->"Grano · calidad "+key.substring(key.length()-1);case "fortified1","fortified2","fortified3"->"Grano reforzado · calidad "+key.substring(key.length()-1);case "flour1","flour2","flour3"->"Harina · calidad "+key.substring(key.length()-1);case "beet1"->"Remolacha estándar";case "beet2"->"Remolacha seleccionada";case "beet3"->"Remolacha superior";default->AdvancedRecovery.label(key);};
    }
    private int day(){return (int)Math.floorDiv(System.currentTimeMillis(),86_400_000L);}
    @Override public boolean onCommand(CommandSender s,Command c,String label,String[] args){
        if(c.getName().equals("district")&&args.length==1&&args[0].equals("status")){
            s.sendMessage("Paper migration: active="+active+" bound="+bound+" packReady="+ready.size()+" physicalAudit="+(physicalAudit==null?"NOT_RUN":physicalAudit.status()));return true;
        }
        if(c.getName().equals("district")&&args.length==1&&args[0].equals("audit")){
            if(s.hasPermission("district.admin")&&active){bound=false;s.sendMessage(physicalAudit.start(s::sendMessage));}return true;
        }
        if(c.getName().equals("district")&&args.length==1&&args[0].equals("bind")){
            if(s.hasPermission("district.admin"))s.sendMessage(bind()?"ND_PAPER_BIND_PASS (snapshot and marker checks)":"Bind refused: audit, whitelist, chunks, markers or housing incomplete");return true;
        }
        if(!(s instanceof Player p)||!admitted(p))return true;
        if(c.getName().equals("cyberware")){return cyberCommand(p,args);}
        if(args.length>0&&Set.of("trade","tradeoffer","traderevoke").contains(args[0]))return materialCommand(p,args);
        if(args.length>0&&Set.of("gearoffer","gearaccept","gearrevoke").contains(args[0]))return exchangeCommand(p,args);
        if(args.length==1&&Set.of("fire","reload","effort").contains(args[0]))return combatCommand(p,args[0]);
        if(args.length==1&&args[0].equals("start")){open(p,"onboarding");return true;}
        if(args.length==1&&args[0].equals("journal")){open(p,"journal");return true;}
        if(args.length==1&&args[0].equals("missions")){open(p,"workboard");return true;}
        if(args.length==1&&args[0].equals("route")){open(p,"route");return true;}
        if(args.length==1&&args[0].equals("untrack")){wayfinding.clear(p.getUniqueId());return true;}
        if(args.length==1&&args[0].equals("profession")){open(p,"profession");return true;}
        if(args.length==1&&args[0].equals("talents")){open(p,"talents");return true;}
        if(args.length==1&&Set.of("signal","reboot").contains(args[0]))return neuralCommand(p,args[0]);
        if(args.length==1&&args[0].equals("gear")){open(p,"gear");return true;}
        if(args.length==1&&args[0].equals("recovery")){open(p,"advanced");return true;}
        open(p,args.length==1&&args[0].equals("bag")?"bag":"link");return true;
    }
    private PublicRoutePolicy routePolicy(Player p){UUID id=p.getUniqueId();int home=housing.home(id);return new PublicRoutePolicy(campaign.permitted(id,DistrictCampaign.Zone.YARD),campaign.permitted(id,DistrictCampaign.Zone.DEEP),housing.access(id,home,Housing.now())?home:0);}
    private boolean workshopPresence(Player p){return admitted(p)&&clock.workHours()&&residents.accessible(p,"workshop");}
    // The public market square remains available for residents even after Nela closes her counter.
    private boolean marketPresence(Player p){return admitted(p)&&visible(p,MARKET)&&block(MARKET).getType()==Material.WAXED_CUT_COPPER;}
    private boolean materialCommand(Player p,String[] args){
        UUID id=p.getUniqueId();
        if(args[0].equals("traderevoke")){materialExchange.cancelOutgoing(id);msg(p,"Oferta de materiales retirada");return true;}
        if(!marketPresence(p)){wayfinding.select(p,DistrictWayfinding.Destination.NELA);msg(p,"Comercio entre residentes · acércate al mostrador del mercado");return true;}
        if(args[0].equals("trade")&&args.length==1){open(p,"peertrade");return true;}
        if(args[0].equals("tradeoffer")&&args.length==5)try{
            Player buyer=Bukkit.getPlayerExact(args[1]);String key=args[2];int amount=Integer.parseInt(args[3]),price=Integer.parseInt(args[4]);
            if(!marketPresence(buyer)){msg(p,"El comprador debe estar presente en el mercado");return true;}
            var offer=materialExchange.offer(id,buyer.getUniqueId(),key,amount,price,clock.tick());
            if(offer==null){msg(p,"Oferta no válida · oficio inicial, cantidad, saldo, espacio o límite de ofertas");return true;}
            notifyMaterialOffer(p,buyer,offer);return true;
        }catch(IllegalArgumentException ex){msg(p,"Cantidad o precio inválido");return true;}
        p.sendMessage(Component.text("/district tradeoffer <jugador> <id material> <cantidad 1–64> <precio total 1–10000> · /district trade · /district traderevoke"));
        return true;
    }
    private void notifyMaterialOffer(Player seller,Player buyer,MaterialExchange.Offer offer){
        var q=offer.quote();
        buyer.sendMessage(Component.text(seller.getName()+" ofrece "+q.quantity()+" × "+resourceLabel(q.key())+" por "+q.price()+" cr en total. ")
            .append(Component.text("[Revisar / aceptar]").clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand("/district trade"))));
        msg(seller,"Oferta enviada · 60 s activos · sin reserva de materiales");
    }
    private List<Player> marketBuyers(Player seller){
        return world.getPlayers().stream().filter(p->!p.getUniqueId().equals(seller.getUniqueId())&&marketPresence(p)&&economy.intro(p.getUniqueId())==ResidentEconomy.CLAIMED)
            .sorted(Comparator.comparing(Player::getName,String.CASE_INSENSITIVE_ORDER).thenComparing(Player::getUniqueId)).toList();
    }
    private static final Map<Integer,Integer> TRADE_QTY=Map.of(10,-1,11,-8,12,-64,14,1,15,8,16,64);
    private static final Map<Integer,Integer> TRADE_PRICE=Map.of(19,-1,20,-10,21,-100,22,-1000,24,1,25,10,26,100,27,1000);
    private boolean exchangeCommand(Player p,String[] args){
        UUID id=p.getUniqueId();
        if(args[0].equals("gearrevoke")){equipmentExchange.revoke(id);msg(p,"Oferta revocada");return true;}
        if(!workshopPresence(p)){msg(p,"Intercambio únicamente ante Taro durante el turno");return true;}
        try{
            clock.flush();
            if(args[0].equals("gearoffer")&&args.length==4){
                Player buyer=Bukkit.getPlayerExact(args[1]);var w=dev.cyberspace.core.CombatRules.Weapon.parse(args[2]);int price=Integer.parseInt(args[3]);
                if(!workshopPresence(buyer)){msg(p,"Comprador no presente en taller");return true;}
                var o=equipmentExchange.offer(id,buyer.getUniqueId(),w,price,clock.tick());
                if(o==null){msg(p,"Equipo no transferible, saldo, nivel o espacio insuficiente");return true;}
                buyer.sendMessage(Component.text("Oferta de "+p.getName()+": "+w.label+" T"+o.quote().tier()+" · "+equipment.finish(id,w).label+" · "+(equipment.module(id,w)==null?"sin módulo":equipment.module(id,w).label)+" · "+price+" cr. Aceptar dentro de 30 s activos: /district gearaccept "+p.getName()+" "+o.token()));
                msg(p,"Oferta enviada. Espera consentimiento del comprador.");return true;
            }
            if(args[0].equals("gearaccept")&&args.length==3){
                Player seller=Bukkit.getPlayerExact(args[1]);
                if(!workshopPresence(seller)){msg(p,"Vendedor no presente");return true;}
                boolean ok=equipmentExchange.accept(id,seller.getUniqueId(),UUID.fromString(args[2]),clock.tick());
                msg(p,ok?"Intercambio registrado":"Oferta vencida o modificada");if(ok)msg(seller,"Equipo entregado y pago recibido");return true;
            }
            p.sendMessage(Component.text("/district gearoffer <jugador> <id> <precio> | gearaccept <vendedor> <token> | gearrevoke"));
        }catch(IllegalArgumentException ex){msg(p,"Precio o identificador inválido");}
        catch(IOException ex){bound=false;getLogger().severe("ND_PAPER_EXCHANGE_HALTED");}
        return true;
    }
    private boolean neuralCommand(Player p,String action){
        UUID id=p.getUniqueId();
        try{
            clock.flush();if(action.equals("reboot")){boolean ok=equipment.reboot(id,clock.tick());if(ok)clinic.revokeParticipant(id);msg(p,ok?"Recarga implantada reducida":"Reinicio no disponible");return true;}
            if(!equipment.signal(id,clock.tick())){msg(p,"Sondeo: requiere Interfaz neural, cyberdeck y RAM");return true;}
            int found=0;double range=talents.has(id,ResidentTalents.Talent.NETWORK_MAPPING)?20:16;
            for(Node node:NODES)if(signalNode(p,node.pos,range,node.marker)&&economy.due(node.id)<=System.currentTimeMillis()){p.spawnParticle(Particle.END_ROD,location(node.pos).add(0,.6,0),8,.15,.15,.15,.01);found++;}
            for(var d:AdvancedRecovery.Deposit.values())if((d.zone==null||campaign.permitted(id,d.zone))&&advanced.stock(d)>0&&advanced.due(d)<=System.currentTimeMillis()&&signalNode(p,d.pos(),range,advancedMarker(d))){p.spawnParticle(Particle.END_ROD,location(d.pos()).add(0,.6,0),8,.15,.15,.15,.01);found++;}
            msg(p,"Sondeo · "+found+" depósitos visibles · RAM "+equipment.ram(id,clock.tick())+"/"+equipment.ramMax(id));
        }catch(IOException ex){bound=false;getLogger().severe("ND_PAPER_NEURAL_HALTED");}return true;
    }
    private boolean signalNode(Player p,int[] pos,double range,Material marker){
        if(!loaded(pos)||block(pos).getType()!=marker)return false;
        Location origin=p.getEyeLocation(),dest=location(pos).add(0,.5,0);var delta=dest.toVector().subtract(origin.toVector());double distance=delta.length();
        if(distance<=.01||distance>range)return false;
        var hit=world.rayTraceBlocks(origin,delta.normalize(),distance+.01,FluidCollisionMode.NEVER,true);
        return hit==null||hit.getHitBlock()!=null&&hit.getHitBlock().equals(block(pos));
    }
    private boolean focused(Player p){
        UUID id=p.getUniqueId();Focus focus=focusStates.get(id);
        return focus!=null&&focus.anchor.getWorld()==p.getWorld()&&focus.anchor.distanceSquared(p.getLocation())<=.01&&talents.has(id,ResidentTalents.Talent.COMPOSURE)&&clock.tick()-focus.since>=(talents.has(id,ResidentTalents.Talent.CONTROLLED_BREATH)?20:40);
    }
    private void trackFocus(Player p){
        UUID id=p.getUniqueId();Location l=p.getLocation();Focus old=focusStates.get(id);
        if(!combatArea(p)||!talents.has(id,ResidentTalents.Talent.COMPOSURE)||!p.isOnGround()||p.isSprinting()){focusStates.remove(id);return;}
        if(old==null||old.anchor.getWorld()!=l.getWorld()||old.anchor.distanceSquared(l)>.01)focusStates.put(id,new Focus(l,clock.tick()));
    }
    private Entity aim(Player p,dev.cyberspace.core.CombatRules.Weapon w){
        var origin=p.getEyeLocation();var hit=world.rayTrace(origin,origin.getDirection(),w.range,FluidCollisionMode.NEVER,true,.1,entity->entity instanceof org.bukkit.entity.LivingEntity&&entity!=p);
        return hit==null?null:hit.getHitEntity();
    }
    private boolean combatArea(Player p){return !trauma.grace(p.getUniqueId(),clock.tick())&&(wildlifeActors.allowed(p)||interventionActors.allowed(p,clock.tick()));}
    private boolean huntTarget(Player p,Entity target,double range){
        return !trauma.grace(p.getUniqueId(),clock.tick())&&target!=null&&(sewerActors.target(p,target,range)||wildlifeActors.target(p,target,range)||blackwaterActor.target(p,target,range,clock.tick())||interventionActors.target(p,target,range,clock.tick()));
    }
    private void applyHunt(Player p,Entity target,double damage,double range,int tick)throws IOException{
        if(target!=null&&sewerActors.target(p,target,range))sewerActors.hit(p,target,damage,range,tick,day(),this::admitted);
        else if(target!=null&&wildlifeActors.target(p,target,range))wildlifeActors.hit(p,target,damage,range,tick,day());
        else if(target!=null&&blackwaterActor.target(p,target,range,tick)){var w=equipment.equipped(p.getUniqueId());blackwaterActor.hit(p,target,damage,range,tick,a->admitted(a)&&!trauma.grace(a.getUniqueId(),tick),w==null?dev.cyberspace.core.CombatRules.Family.BLUNT:w.family);}
        else if(target!=null&&interventionActors.target(p,target,range,tick)){var w=equipment.equipped(p.getUniqueId());interventionActors.hit(p,target,damage,range,w==null?dev.cyberspace.core.CombatRules.Family.BLUNT:w.family,tick,day());}
    }
    private void trackNeural(Player p){
        UUID id=p.getUniqueId();var w=equipment.equipped(id);
        if(w==null||!w.neuralLink()||!equipment.smartHardware(id)||!combatArea(p)||!presentation.hand(p,PresentationPolicy.WEAPON)){neuralLocks.remove(id);return;}
        Entity target=aim(p,w);if(!huntTarget(p,target,w.range)){neuralLocks.remove(id);return;}
        neuralLocks.put(id,NeuralLock.observe(neuralLocks.get(id),target.getUniqueId(),clock.tick()));
    }
    private boolean combatHud(Player p){
        UUID id=p.getUniqueId();var w=equipment.equipped(id);
        if(w==null||!combatArea(p)||!presentation.hand(p,PresentationPolicy.WEAPON)||recovery.containsKey(id)||advancedJobs.containsKey(id)||wildlifeActors.busy(id)||p.getOpenInventory().getType()!=org.bukkit.event.inventory.InventoryType.CRAFTING)return false;
        int tick=clock.tick();String status="";
        if(equipment.reloading(id))status=" · RECARGA";
        else if(w.pulseCharge()&&equipment.chargeReady(id)!=0){
            int due=equipment.chargeReady(id);status=tick<due?" · CARGANDO":tick<due+60L?" · PULSO LISTO":" · CARGA VENCIDA";
        }else if(w.neuralLink()){
            NeuralLock lock=neuralLocks.get(id);
            status=" · RAM "+equipment.ram(id,tick)+"/"+equipment.ramMax(id)+" · "+(!equipment.smartHardware(id)?"SIN HARDWARE":lock==null?"SIN OBJETIVO":lock.ready(lock.target(),tick,equipment.trainedLock(id))?"FIJADO":"ADQUIRIENDO");
        }
        msg(p,w.label+" T"+equipment.tier(id,w)+" · E "+equipment.effort(id,tick)+"/100"+(w.melee()?"":" · "+equipment.magazine(id)+"/"+w.capacity)+status+(focused(p)?" · CONCENTRADO":""));
        return true;
    }
    @EventHandler public void combatControl(PlayerSwapHandItemsEvent e){
        Player p=e.getPlayer();
        if(!admitted(p)||!combatArea(p))return;
        var w=equipment.equipped(p.getUniqueId());
        if(w==null||w.melee()||!presentation.hand(p,PresentationPolicy.WEAPON)||!p.getInventory().getItemInOffHand().getType().isAir())return;
        e.setCancelled(true);
        if(recovery.containsKey(p.getUniqueId())||advancedJobs.containsKey(p.getUniqueId())||wildlifeActors.busy(p.getUniqueId()))return;
        combatCommand(p,p.isSneaking()?"reload":"fire");
    }
    private boolean combatCommand(Player p,String action){
        UUID id=p.getUniqueId();
        if(!admitted(p)||!presentation.hand(p,PresentationPolicy.WEAPON))return true;
        try{
            clock.flush();int tick=clock.tick();
            if(action.equals("effort")){msg(p,equipment.useCell(id,tick)?"Esfuerzo +30":"Celda no disponible: requiere 30 de esfuerzo gastado");return true;}
            if(action.equals("reload")){
                boolean ok=equipment.finishReload(id,tick)||equipment.startReload(id,tick);
                msg(p,ok?"Recarga · "+equipment.magazine(id)+"/"+equipment.capacity(id):"Recarga no disponible");return true;
            }
            var w=equipment.equipped(id);
            if(w==null||w.melee()||!combatArea(p)){msg(p,"Equipo a distancia · fauna o intervención autorizada");return true;}
            equipment.finishReload(id,tick);
            if(w.pulseCharge()){
                int due=equipment.chargeReady(id);
                if(due==0||tick>=due+60L){msg(p,equipment.charge(id,tick)?"TECH · cargando; vuelve a activar tras "+equipment.chargeTicks(id,w)+" ticks":"TECH · sin carga o esfuerzo");return true;}
                if(tick<due){msg(p,"TECH · cargando");return true;}
            }
            Entity target=aim(p,w);boolean locked=false;
            if(w.neuralLink()){
                NeuralLock lock=neuralLocks.get(id);
                locked=equipment.smartHardware(id)&&huntTarget(p,target,w.range)&&lock!=null&&lock.ready(target.getUniqueId(),tick,equipment.trainedLock(id));
                if(!locked){msg(p,"SMART · requiere cyberdeck, manos y mantener objetivo visible");return true;}
            }
            double distance=target==null?w.range+1:p.getEyeLocation().distance(target.getLocation().add(0,.3,0));
            var attack=equipment.attack(id,true,distance,tick,locked,focused(p));
            if(attack==null){msg(p,"Sin esfuerzo, cargas, RAM o ritmo disponible");return true;}
            release(id);p.swingMainHand();
            if(w.neuralLink()&&target!=null){
                UUID targetId=target.getUniqueId();var shotWorld=world;
                Bukkit.getScheduler().runTaskLater(this,()->{
                    Entity actual=Bukkit.getEntity(targetId);
                    if(!admitted(p)||p.getWorld()!=shotWorld||equipment.equipped(id)!=w||!equipment.smartHardware(id)||!combatArea(p)||!huntTarget(p,actual,w.range))return;
                    try{clock.flush();applyHunt(p,actual,attack.damage(),w.range,clock.tick());}catch(IOException ex){bound=false;getLogger().severe("ND_PAPER_COMBAT_HALTED");}
                },dev.cyberspace.core.TechnologyRules.GUIDED_DELAY);
            }else applyHunt(p,target,attack.damage(),w.range,tick);
            msg(p,w.label+" · "+attack.magazine()+"/"+w.capacity+" · esfuerzo "+attack.effort()+(w.neuralLink()?" · RAM "+equipment.ram(id,tick)+"/"+equipment.ramMax(id)+"":""));
        }catch(IOException ex){bound=false;getLogger().severe("ND_PAPER_COMBAT_HALTED");}
        return true;
    }
    private boolean clinicalPresence(Player p){return admitted(p)&&clock.workHours()&&residents.accessible(p,"clinic");}
    private void notifyClinicalConsent(Player patient,Player operator,Clinic.Consent consent){
        var q=consent.quote();
        patient.sendMessage(Component.text("Autorizado: "+operator.getName()+" · "+q.id()+" · "+q.cost()+" cr. Válido 30 s. ")
            .append(Component.text("[Revocar]").clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand("/cyberware revoke"))));
        operator.sendMessage(Component.text("Paciente "+patient.getName()+" autoriza "+q.id()+" · "+q.cost()+" cr. ")
            .append(Component.text("[Realizar operación]").clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand("/cyberware treat "+patient.getName()+" "+consent.token()))));
    }
    private List<Player> qualifiedOperators(Player patient,String part){
        return world.getPlayers().stream().filter(p->!p.getUniqueId().equals(patient.getUniqueId())&&clinicalPresence(p)&&clinic.qualifiedFor(p.getUniqueId(),part))
            .sorted(Comparator.comparing(Player::getName,String.CASE_INSENSITIVE_ORDER).thenComparing(Player::getUniqueId)).toList();
    }
    private boolean implantPulse(Player p,String partId)throws IOException{
        UUID id=p.getUniqueId();var part=Cyberware.find(partId).orElse(null);
        if(part==null||!Clinic.advancedPart(partId)||!clinic.profile(id).installed().containsValue(partId))return false;
        var job=recovery.get(id);var advancedJob=advancedJobs.get(id);long now=world.getGameTime();
        switch(part.ability()){
            case WORK_BURST -> {
                if(job==null&&advancedJob==null||job!=null&&job.deadline-now<=20||advancedJob!=null&&advancedJob.deadline-now<=20)return false;
            }
            case KICKSTART -> {if(!p.isOnGround()||p.isInsideVehicle()||p.isFlying()||p.getLocation().add(0,2,0).getBlock().getType().isSolid())return false;}
            case BRACE,RUSH -> {}
            default -> {return false;}
        }
        flushNeeds(id);if(!bound)return false;clock.flush();
        if(!clinic.pulse(id,partId,clock.tick()))return false;
        switch(part.ability()){
            case WORK_BURST -> {
                if(job!=null)recovery.put(id,new Recovery(job.node,Math.max(now+20,job.deadline-10),job.heldSlot,job.tool));
                else advancedJobs.put(id,new AdvancedJob(advancedJob.deposit,Math.max(now+20,advancedJob.deadline-10),advancedJob.slot,advancedJob.timing));
            }
            case KICKSTART -> {var v=p.getVelocity();v.setY(.5);p.setVelocity(v);}
            default -> {}
        }
        applyNeeds(p);return true;
    }
    private boolean cyberCommand(Player p,String[] args){
        UUID id=p.getUniqueId();
        if(args.length==0){open(p,"profile");return true;}
        if(args.length==1&&args[0].equals("revoke")){clinic.revoke(id);msg(p,"Consentimiento revocado");return true;}
        try{
            if(args.length==2&&args[0].equals("pulse")){boolean ok=implantPulse(p,args[1]);if(ok){var part=Cyberware.find(args[1]).orElseThrow();world.spawnParticle(Particle.DUST,p.getLocation().add(0,1,0),8,.18,.3,.18,0,new Particle.DustOptions(Color.fromRGB(part.maker().color&0xffffff),.65f));}msg(p,ok?"Pulso implantado activado":"Implante, contexto, energía o recarga insuficiente");return true;}
            if(args.length==1&&args[0].equals("scan")){
                clock.flush();
                if(!clinic.activateScan(id,clock.tick())){msg(p,"Óptica no instalada o en recarga");return true;}
                var origin=p.getEyeLocation();int found=0;
                for(Node node:NODES){
                    if(!loaded(node.pos)||block(node.pos).getType()!=node.marker||economy.due(node.id)>System.currentTimeMillis())continue;
                    var delta=location(node.pos).toVector().subtract(origin.toVector());double distance=delta.length();
                    if(distance<.01||distance>clinic.profile(id).scanRange())continue;
                    var hit=world.rayTraceBlocks(origin,delta.normalize(),distance+.01,FluidCollisionMode.NEVER,true);
                    if(hit!=null&&!block(node.pos).equals(hit.getHitBlock()))continue;
                    p.spawnParticle(Particle.END_ROD,location(node.pos).add(0,.65,0),5,.15,.15,.15,.01);
                    p.sendMessage(Component.text(node.material.label+" · "+node.pos[0]+", "+node.pos[1]+", "+node.pos[2]));found++;
                }
                msg(p,"Sabueso S-6 · "+found+" depósitos visibles · recarga 20 s");return true;
            }
            if(!clinicalPresence(p)){msg(p,"Operación disponible en C01 durante el turno");return true;}
            if(args.length==3&&args[0].equals("consent")){
                Player operator=Bukkit.getPlayerExact(args[1]);
                if(!clinicalPresence(operator)||operator.getUniqueId().equals(id)){msg(p,"Matasanos no disponible");return true;}
                var consent=clinic.consent(id,operator.getUniqueId(),args[2],clock.tick());
                if(consent==null){msg(p,"No se puede autorizar: stock, capacidad, fondos o acreditación");return true;}
                notifyClinicalConsent(p,operator,consent);return true;
            }
            if(args.length==3&&args[0].equals("treat")){
                Player patient=Bukkit.getPlayerExact(args[1]);if(!clinicalPresence(patient)){msg(p,"Paciente no disponible");return true;}
                UUID token;try{token=UUID.fromString(args[2]);}catch(IllegalArgumentException ex){msg(p,"Consentimiento inválido");return true;}
                clock.flush();
                if(clinic.treat(id,patient.getUniqueId(),token,clock.tick(),day())){
                    release(patient.getUniqueId());applyNeeds(patient);
                    msg(p,"Tratamiento completado; honorario registrado");msg(patient,"Implante instalado");
                }else msg(p,"Consentimiento caducado o condiciones modificadas");
                return true;
            }
        }catch(IOException ex){bound=false;getLogger().severe("ND_PAPER_CLINIC_HALTED");return true;}
        msg(p,"/cyberware | scan | pulse <implante> | consent <matasanos> <implante> | treat <paciente> <token> | revoke");return true;
    }
    private boolean urbanStaff(UrbanServices.Kind kind){return residents.staffed(ResidentRoutine.operator(kind));}
    private boolean urbanIntake(UrbanServices.Kind kind){return urbanStaff(kind)||urban.emergency(kind);}
    private void service(Player p,String page){
        if(residents.accessible(p,page))open(p,page);
        else msg(p,"Personal ausente o fuera de turno. Consulta District Link.");
    }
    private void msg(Player p,String text){p.sendActionBar(Component.text(text));}
    private ItemStack icon(Material material,String name,String... lore){
        ItemStack item=new ItemStack(material);ItemMeta meta=item.getItemMeta();meta.displayName(Component.text(name));
        meta.lore(Arrays.stream(lore).map(Component::text).toList());item.setItemMeta(meta);return item;
    }
    private ItemStack completionIcon(UUID id,Page q,boolean premium){
        var order=q.gearOrder;var recipe=equipment.recipe(id,order.weapon(),premium);if(premium)q.premiumRecipe=recipe;else q.gearRecipe=recipe;
        List<String> lines=new ArrayList<>();lines.add(clock.tick()<order.ready()?"En preparación":"Listo para confirmar");lines.add("Tarifa reservada en oferta: "+order.fee()+" cr");
        if(recipe==null)lines.add("Faltan materiales, rango o espacio");else{lines.add("Acabado "+recipe.finish().label+" · -"+recipe.finish().saving+" esfuerzo/acción (mín. 5)");if(order.fee()==0)lines.add("XP profesional nominal: "+equipment.nominalCraftXp(id,order.weapon(),recipe.finish()));lines.add("Consumo exacto al confirmar:");for(var row:new TreeMap<>(recipe.inputs()).entrySet())lines.add(row.getValue()+" × "+resourceLabel(row.getKey()));}
        lines.add("Si cambia el lote, debe confirmar de nuevo");return icon(recipe==null?Material.BARRIER:Material.CRAFTING_TABLE,(premium?"Acabado premium · ":"Completar ")+order.weapon().label,lines.toArray(String[]::new));
    }
    private ItemStack modelIcon(int model,String name,String... lore){return DistrictArt.apply(icon(Material.PAPER,name,lore),model);}
    private ItemStack materialIcon(String key,String name,String... lore){int model=MaterialArt.model(key);return model==0?icon(Material.PAPER,name,lore):modelIcon(model,name,lore);}
    private ItemStack materialOffer(String key,boolean available,String name,String... lore){return available?materialIcon(key,name,lore):icon(Material.BARRIER,name,lore);}
    private static final class Page implements InventoryHolder {
        int directoryIndex;
        final UUID player;final String kind;final long expiry=System.nanoTime()+30_000_000_000L;
        final Map<Integer,ResidentEconomy.Quote> quotes=new HashMap<>();
        final Map<Integer,ResidentEconomy.Procurement> procurements=new HashMap<>();
        final Map<Integer,Career> careers=new HashMap<>();
        ResidentEconomy.Delivery cargo;ResidentEconomy.Mechanic mechanic;MechanicInspection.Question inspection;int deliveryQty;boolean toolOwned,mechanicOffer;int toolDur,workEl,workCash,heldEl;
        Inventory inventory;boolean spent;int introStage;
        final Map<Integer,Canteen.Quote> meals=new HashMap<>();
        Canteen.PackedQuote packed;Canteen.PrivateQuote privatePrep,privateMixed;Canteen.RationSupply rationSupply;Canteen.MealBarter mealBarter;NightLocker.Deposit lockerDeposit;NightLocker.Return lockerReturn;NightLocker.Sale lockerSale;NightLocker.Broker lockerBroker;SouthIntake.Screen southScreen;SouthIntake.Service southService;UtilityService.PumpQuote pump;UtilityService.PartsQuote pumpParts;UtilityService.Operator filterOperator;UtilityService.BarterQuote filterBarter;UtilityService.BottleQuote bottle;UtilityWaste.Offer wasteOffer;UtilityWaste.Claim wasteClaim;SurplusFreight.Offer surplusOffer;SurplusFreight.Lot surplusLot;PumpFreight.Order pumpOrder;PumpFreight.Offer pumpFreightOffer;PumpFreight.Lot pumpFreightLot;
        final Map<Integer,Clinic.Quote> implants=new HashMap<>(),cooperativeImplants=new HashMap<>();
        final Map<Integer,UUID> clinicalOperators=new HashMap<>();Clinic.Quote clinicalPreview;
        UrbanServices.Kind eventKind;UrbanServices.Offer eventOffer;IndustrialCooperation.Quote cooperationQuote;
        final Map<Integer,DistrictWayfinding.Destination> destinations=new HashMap<>();
        ChemicalWorks.Job chemicalJob;boolean chemicalOffer;int chemicalQuantity;
        boolean advancedWorkshop;final Map<Integer,AdvancedRecovery.Tool> advancedTools=new HashMap<>();
        final Map<Integer,BiologicalCommerce.Quote> bioQuotes=new HashMap<>();
        final Map<Integer,AdvancedMarket.Quote> advancedQuotes=new HashMap<>();
        final Map<Integer,UtilityService.MediaQuote> mediaQuotes=new HashMap<>();
        RelayCommons.State relayState;ContainmentOperation.State containmentState;BlackwaterBoss.State bossState;
        final Map<Integer,WaterCooperation.Quote> waterQuotes=new HashMap<>();
        final Map<Integer,Sanitation.Job> cleanupQuotes=new HashMap<>();Sanitation.Claim cleanupClaim;
        final Map<Integer,PriorityContracts.Offer> priorityQuotes=new HashMap<>();PriorityContracts.Order priorityOrder;
        final Map<Integer,Factions.Mediation> mediations=new HashMap<>();
        final Map<Integer,ResidentTalents.Attribute> attributes=new HashMap<>();final Map<Integer,ResidentTalents.Talent> perks=new HashMap<>();
        TerritorialContracts.Incident interventionOffer;TerritorialContracts.Contract interventionOrder;
        EquipmentTuning.Upgrade upgrade;final Map<Integer,EquipmentTuning.Installation> modules=new HashMap<>();
        StreetEquipment.Order gearOrder;StreetEquipment.Recipe gearRecipe,premiumRecipe,manualRecipe;Map<String,Integer> materialDraft;String materialFamily;final Map<Integer,String> materialPlus=new HashMap<>(),materialMinus=new HashMap<>();final Map<Integer,dev.cyberspace.core.CombatRules.Weapon> gearOffers=new HashMap<>();
        DistrictCampaign.Stage storyStage;int storyCustody;Factions.Side side;ResidentRoutine.Role recruiter;final Map<Integer,Factions.Quote> factionQuotes=new HashMap<>();
        final Map<Integer,MaterialExchange.Offer> tradeAccept=new HashMap<>(),tradeDecline=new HashMap<>();
        final Map<Integer,UUID> tradeBuyers=new HashMap<>();final Map<Integer,String> tradeLots=new HashMap<>();
        MaterialExchange.Draft tradeDraft;MaterialExchange.Quote tradePreview;
        final Map<Integer,String> disposalKeys=new HashMap<>();final Map<Integer,WasteDisposal.Quote> disposalQuotes=new HashMap<>();
        final Map<Integer,Housing.Offer> leases=new HashMap<>();final Map<Integer,Housing.Transfer> stashTransfers=new HashMap<>();int leaseDue,stashUnit;
        final Map<Integer,String> fabrication=new HashMap<>();
        final Map<Integer,ClinicalSpecialization.Node> clinicalPerks=new HashMap<>();
        CivicGarden.Supply civicSupply;CivicGarden.Relief civicRelief;
        final Map<Integer,TraumaService.Quote> traumaQuotes=new HashMap<>();
        final Map<Integer,ProfessionalSpecialization.Node> professionPerks=new HashMap<>();SewerFood.Sale ratLot;UtilityService.FreshOrder freshOrder;PizzaKitchen.Job pizzaJob;PizzaKitchen.Meal pizzaMeal;boolean pizzaOffer;final Map<Integer,UtilityService.FlourQuote> flourQuotes=new HashMap<>();
        final Map<Integer,String> clinicalPractice=new HashMap<>(),clinicalSupply=new HashMap<>();int clinicalTraining;
        FosaDispatch.Producer fosaProducer;FosaDispatch.Offer fosaOffer;FosaDispatch.Lot fosaLot;Canteen.Kitchen kitchen;boolean kitchenOffer;NightSupply.Offer nightOffer;NightSupply.Lot nightLot;SewerFood.Sale ratSale;int kitStock,kitBalance,filterFee,plotIndex=-1;UtilityService.Plot plot;
        final Map<Integer,UtilityService.Fresh> freshSales=new HashMap<>();
        Page(UUID p,String kind){player=p;this.kind=kind;}
        @Override public Inventory getInventory(){return inventory;}
    }
    private void openManualRecipe(Player p,StreetEquipment.Order order,Map<String,Integer> draft,String family){
        UUID id=p.getUniqueId();
        if(!workshopPresence(p)||order==null||!order.equals(equipment.order(id))||economy.career(id)!=Career.MECHANIC)return;
        Page q=new Page(id,"manualrecipe");q.gearOrder=order;q.materialFamily=family;q.materialDraft=Map.copyOf(draft);
        q.inventory=Bukkit.createInventory(q,54,Component.text("ND // LOTES · "+(family.equals("scrap")?"CHATARRA":"COMPONENTES")));
        var w=order.weapon();int slot=0;
        for(String key:IndustrialMaterials.keys(family)){
            int selected=draft.getOrDefault(key,0),held=store.get(id,key);
            q.materialMinus.put(slot,key);q.inventory.setItem(slot++,icon(Material.RED_STAINED_GLASS_PANE,"−1 · "+resourceLabel(key)));
            q.inventory.setItem(slot++,materialIcon(key,resourceLabel(key),"Elegidos "+selected+" / "+held));
            q.materialPlus.put(slot,key);q.inventory.setItem(slot++,icon(Material.LIME_STAINED_GLASS_PANE,"+1 · "+resourceLabel(key)));
        }
        int ch=draft.entrySet().stream().filter(r->r.getKey().startsWith("scrap")).mapToInt(Map.Entry::getValue).sum(),el=draft.entrySet().stream().filter(r->r.getKey().startsWith("component")).mapToInt(Map.Entry::getValue).sum();
        int needCH=dev.cyberspace.core.WeaponProgression.fabricationScrap(w),needEL=dev.cyberspace.core.WeaponProgression.fabricationElectronics(w);
        q.inventory.setItem(45,icon(Material.BOOK,w.label,"CH "+ch+"/"+needCH+" · EL "+el+"/"+needEL,"Mínimos T2+: CH "+equipment.advancedCH(w)+" · EL "+equipment.advancedEL(w),"EL selecto mínimo: "+equipment.selectedEL(w)));
        q.manualRecipe=equipment.customRecipe(id,w,draft);
        q.inventory.setItem(46,icon(Material.PAPER,"Acabado previsto",q.manualRecipe==null?"Lote incompleto, inválido o sin espacio":q.manualRecipe.finish().label+" · -"+q.manualRecipe.finish().saving+" esfuerzo",q.manualRecipe!=null&&order.fee()==0?"XP nominal "+equipment.nominalCraftXp(id,w,q.manualRecipe.finish()):"Sin XP de fabricación"));
        q.inventory.setItem(48,icon(Material.COMPASS,"Cambiar familia",family.equals("scrap")?"Ver componentes":"Ver chatarra"));
        q.inventory.setItem(49,icon(Material.BARRIER,"Volver a Taro","Borrador no consume materiales"));
        q.inventory.setItem(50,icon(q.manualRecipe==null?Material.BARRIER:Material.CRAFTING_TABLE,"Confirmar selección manual",order.fee()+" cr",clock.tick()<order.ready()?"En preparación":"Confirmación atómica"));
        q.inventory.setItem(51,icon(Material.CHEST,"Restaurar lote económico"));
        q.inventory.setItem(52,icon(Material.BUCKET,"Vaciar selección de esta familia"));
        p.openInventory(q.inventory);
    }
    private void waterProjectOption(Page q,UUID id,int slot,WaterCooperation.Step step,String name,String detail){
        var quote=step==WaterCooperation.Step.PICKUP&&!residents.staffed(ResidentRoutine.Role.CUSTOMS_CLERK)?null:waterProject.quote(id,step,0,clock.tick(),day());q.inventory.setItem(slot,icon(quote==null?Material.BARRIER:Material.CHEST,name,detail));if(quote!=null)q.waterQuotes.put(slot,quote);
    }
    private void directoryControls(Page q,int page,int size){
        q.directoryIndex=page;
        if(page>0)q.inventory.setItem(45,icon(Material.ARROW,"Página anterior"));
        if(page+1<DirectoryPage.pages(size))q.inventory.setItem(53,icon(Material.ARROW,"Página siguiente"));
        q.inventory.setItem(46,icon(Material.PAPER,"Página "+(page+1)+"/"+DirectoryPage.pages(size)));
    }
    private boolean directoryClick(Player p,Page q,int slot,String base){
        if(slot!=45&&slot!=53)return false;
        if(q.inventory.getItem(slot)==null)return true;
        int page=q.directoryIndex+(slot==45?-1:1);
        q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,base+":"+Math.max(0,page));});return true;
    }
    private void open(Player p,String kind){
        UUID id=p.getUniqueId();Page q=new Page(id,kind);
        q.inventory=Bukkit.createInventory(q,54,Component.text("ND // "+kind.toUpperCase(Locale.ROOT)));
        int stage=economy.intro(id);q.introStage=stage;q.kitchen=canteen.job(id);q.cargo=economy.delivery(id);q.toolOwned=economy.wrenchOwned(id);q.toolDur=economy.wrenchDurability(id);q.mechanic=economy.mechanic(id);
        if(kind.equals("link")){
            q.inventory.setItem(4,icon(Material.COMPASS,"District Link","Nivel "+RulesBridge.level(economy.xp(id)),"Créditos "+economy.credits(id),"Turno "+clock.hour()+":00"));
            q.inventory.setItem(14,icon(Material.REDSTONE,"Relay Commons",relayCommons.status(clock.tick()),"Restauración de la red municipal · dos oficios"));
            q.inventory.setItem(13,icon(Material.WRITABLE_BOOK,"Diario de residente",ProgressJournal.character(economy.xp(id)).text(),"Progresión, permisos, encargos activos y rutas"));
            q.inventory.setItem(20,icon(Material.MAP,"La Fosa","-30 / 96"));
            q.inventory.setItem(21,icon(Material.MAP,"Las Agujas","48 / 16"));
            q.inventory.setItem(22,icon(Material.MAP,"Drenaje Sur","48 / 184"));
            q.inventory.setItem(23,icon(Material.MAP,"Aduana Este","156 / 144"));
            q.inventory.setItem(31,icon(Material.CHEST,"Inventario de recursos",economy.used(id)+"/"+economy.capacity(id)+" espacios","Abrir"));
            var next=Onboarding.next(economy,id,day(),clock.hour());
            q.inventory.setItem(32,icon(Material.PAPER,"Primeros pasos · "+next.title(),next.detail(),"Clic: guía y ruta física"));
            Career career=economy.career(id);
            q.inventory.setItem(33,icon(Material.BOOK,"Carrera",career==null?"Sin especialización":career.label,"XP profesional "+economy.professionalXp(id),"Rango "+economy.rank(id),"Abrir especialización profesional"));
            q.inventory.setItem(43,icon(Material.LADDER,"U01 · Alcantarillas","Entrada 90 / 121","Caza y sustrato T1"));
            int home=housing.home(id);
            q.inventory.setItem(37,icon(Material.RED_DYE,"Trauma Team · C02","53 / 84 · servicio 24 h","Deuda "+trauma.debt(id)+" cr · caídas "+trauma.deaths(id),trauma.covered(id,clock.day())?"Cobertura activa":"Sin cobertura",trauma.injured(id,clock.tick())?"Lesión activa":"Sin lesión"));
            q.inventory.setItem(36,icon(Material.BOOK,"Atributos y talentos","Atributos disponibles "+talents.attributePoints(id),"Talentos disponibles "+talents.perkPoints(id)));
            q.inventory.setItem(35,icon(Material.IRON_SWORD,"Equipo y esfuerzo","/district gear","Esfuerzo "+equipment.effort(id,clock.tick())+"/100"));
            q.inventory.setItem(34,icon(Material.WRITABLE_BOOK,campaign.title(),campaign.progress(),"Campaña compartida · 3 oficios distintos","Clic: próximos objetivos"));
            q.inventory.setItem(29,icon(Material.WATER_BUCKET,"Deuda bajo el asfalto",waterProject.status(clock.tick()),"Aduana → Las Agujas → U02"));
            q.inventory.setItem(28,icon(Material.IRON_BARS,"Blackwater Works · Q03",containment.status(clock.tick()),"Acceso profundo · pacto y autorización local"));
            q.inventory.setItem(30,icon(Material.WRITABLE_BOOK,"Tablón de trabajo","Encargos, turnos, demanda y custodias","Consulta desde District Link; liquida en el lugar"));
            q.inventory.setItem(39,icon(Material.COMPASS,"Navegación del distrito","Selecciona un destino público","Rumbo directo · sin teletransporte"));
            q.inventory.setItem(38,icon(Material.CRAFTING_TABLE,"Proyecto industrial colectivo",cooperation.status(clock.tick()),"Foundry Dispatch 85 / 159 → Taro 43 / 111"));
            q.inventory.setItem(46,icon(Material.SHIELD,"Facciones", "Militech "+factions.standing(id,Factions.Side.MILITECH)+" · "+security.affinity(id),"Chatarreros "+factions.score(id,Factions.Side.CHATARREROS),"Quimiobarones "+factions.score(id,Factions.Side.QUIMIOBARONES),"Afiliación: "+(factions.member(id)==null?"Ninguna":factions.member(id).label)));
            int es=47;for(var k:UrbanServices.Kind.values())q.inventory.setItem(es++,icon(Material.PAPER,k.label,k.area+" · "+k.x+" / "+k.z,urban.status(k,clock.tick()),k.input+" · "+k.pay+" cr"));
            q.inventory.setItem(45,icon(Material.CYAN_BED,"Vivienda · Vera",home==0?"Sin unidad":Housing.unit(home).label(),"Recepción 15 / 81","Renta cada 15 días reales"));
            q.inventory.setItem(44,icon(Material.BREWING_STAND,"U02 · Agua y cultivo","Filtro 74 / 121 · Laboratorio 76 / 119","Prácticas químicas "+Integer.bitCount(utility.training(id))+"/2"));
            q.inventory.setItem(42,icon(Material.COOKED_BEEF,"Comedor · Ivo","54 / 75","Hambre "+canteen.needs(id).hunger()+"/20 · Sed "+canteen.needs(id).thirst()+"/20"));
            q.inventory.setItem(41,icon(Material.CRAFTING_TABLE,"Mecánica",q.mechanic==null?"Consultar en Taro: 43 / 111":"Orden activa en Taro"));
            q.inventory.setItem(40,icon(Material.PAPER,"Logística",q.cargo==null?"Consultar en Nela: 42 / 75":q.cargo.phase()==1?"Recoger en Nela: 42 / 75":"Entregar a Taro: 37 / 107",q.cargo==null?"Sin reserva":"Lote: "+q.cargo.quantity()));
        }else if(kind.equals("onboarding")){
            var step=Onboarding.next(economy,id,day(),clock.hour());
            q.inventory.setItem(4,icon(Material.WRITABLE_BOOK,"Bienvenido a Neon District","Distrito compartido · no necesitas mods","El inventario y los créditos son del servidor"));
            q.inventory.setItem(22,icon(Material.COMPASS,step.title(),step.detail(),"Clic: seguir ruta"));q.destinations.put(22,step.destination());
            q.inventory.setItem(29,icon(Material.CHEST,"Inventario","/district bag · "+economy.used(id)+"/"+economy.capacity(id)+" espacios","Objetos registrados, no extraigas bloques del mapa"));
            q.inventory.setItem(31,icon(Material.COOKED_BEEF,"Supervivencia","Ivo vende agua y alimento con stock real","Vende chatarra a Nela para pagar suministros"));q.destinations.put(31,DistrictWayfinding.Destination.IVO);
            q.inventory.setItem(33,icon(Material.GOLD_NUGGET,"Mercado · Nela","Compra y venta de lotes originales y retail","Clic: seguir ruta"));q.destinations.put(33,DistrictWayfinding.Destination.NELA);
            q.inventory.setItem(49,icon(Material.PAPER,"Volver a District Link"));
        }else if(kind.startsWith("careerconfirm:")){
            Career candidate=Career.valueOf(kind.substring(14));
            q.inventory.setItem(4,icon(Material.WRITABLE_BOOK,candidate.label,Onboarding.description(candidate),"Elección permanente · no se cambia al confirmar"));
            q.inventory.setItem(22,icon(Material.EMERALD,"Confirmar oficio",candidate.label,"Solo ante Mara y sin oficio anterior"));
            q.inventory.setItem(49,icon(Material.BARRIER,"Cancelar y comparar"));
        }else if(kind.startsWith("relaycommons:")){
            var site=RelayCommons.Site.valueOf(kind.substring(13));q.relayState=relayCommons.state();
            q.inventory.setItem(4,icon(Material.REDSTONE,"Relay Commons · "+site.name(),relayCommons.status(clock.tick()),"Red municipal · requiere pacto de trabajo (Network)"));
            if(site==RelayCommons.Site.BOARD){
                if(relayCommons.powered(clock.tick())){
                    q.inventory.setItem(20,icon(Material.CHEST,"Mercado · lectura",economy.stock(ResidentEconomy.Material.SCRAP)+" CH · "+economy.stock(ResidentEconomy.Material.COMPONENT)+" EL","Caja "+economy.treasury()+" cr"));
                    q.inventory.setItem(22,icon(Material.WATER_BUCKET,"Agua y alimentos",store.global("drinking")+" aguas tratadas · "+store.global("rations")+" raciones"));
                    q.inventory.setItem(24,icon(Material.CRAFTING_TABLE,"Taller",economy.workshopStock()+" CH · "+economy.workshopComponents()+" EL","Kits "+store.global("workshop_kits")));
                    int i=28;for(var k:UrbanServices.Kind.values()){q.destinations.put(i,switch(k){case WATER->DistrictWayfinding.Destination.WATER;case INDUSTRY->DistrictWayfinding.Destination.INDUSTRY;case FOOD->DistrictWayfinding.Destination.FOOD;});q.inventory.setItem(i++,icon(Material.PAPER,k.label,urban.status(k,clock.tick()),"Clic: seguir destino"));}
                }else q.inventory.setItem(22,icon(Material.BARRIER,"Sin señal","Restaura el intercambiador y prueba ambos circuitos"));
            }else q.inventory.setItem(31,icon(Material.LEVER,site==RelayCommons.Site.EXCHANGE?"Instalar repuestos":site==RelayCommons.Site.SWITCH?"Registrar prueba A":"Registrar prueba B",site==RelayCommons.Site.EXCHANGE?"Mecánico R2 · 1 CH + 1 EL originales · 30 cr":"Repartidor R2 · mismo residente en A y B",site==RelayCommons.Site.ANTENNA?"10 cr · 1 cupo · activa red 2 días de distrito":site==RelayCommons.Site.SWITCH?"Custodia 90 s activos · recuperable al caducar":"Requiere presencia física"));
            q.inventory.setItem(49,icon(Material.BARRIER,"Cerrar"));
        }else if(kind.equals("campaignguide")){
            q.inventory.setItem(4,icon(Material.WRITABLE_BOOK,campaign.title(),campaign.progress(),"Progreso colectivo · no se reinicia por jugador"));
            int i=20;for(var objective:campaign.guide(id,clock.tick())){
                q.inventory.setItem(i,icon(objective.available()?Material.PAPER:Material.GRAY_DYE,objective.label(),objective.detail(),objective.available()?"Clic: ruta física":"Pendiente de otro paso u oficio"));
                if(objective.available())q.destinations.put(i,objective.destination());i++;
            }
            q.inventory.setItem(49,icon(Material.PAPER,"Volver a District Link"));
        }else if(kind.equals("fieldguide")){
            q.inventory.setItem(4,icon(Material.WRITABLE_BOOK,"Registro de fauna",FieldGuide.recorded(store,id)+"/"+FieldGuide.Entry.values().length+" expedientes con participación","Información pública · sin recompensa por consultar"));
            int i=20;for(var entry:FieldGuide.Entry.values()){
                int count=FieldGuide.count(store,id,entry);boolean permit=entry.tier<3||campaign.permitted(id,DistrictCampaign.Zone.DEEP);
                String[] lore={entry.habitat,"T"+entry.tier+" · "+entry.hp2/2.0+" VIT",entry.behavior,entry.recovery,"Participaciones verificadas: "+count,permit?"Clic: ruta física":"Acceso territorial pendiente"};
                q.inventory.setItem(i,modelIcon(entry.model,entry.label,lore));if(permit)q.destinations.put(i,entry.destination);i++;
            }
            q.inventory.setItem(49,icon(Material.PAPER,"Volver al diario"));
        }else if(kind.equals("discoveries")){
            int count=discovery.count(id);q.inventory.setItem(4,icon(Material.MAP,"District Atlas",count+"/"+DistrictDiscovery.Landmark.values().length+" descubrimientos","Permanece 2 s junto a un punto de interés","XP única · sin recompensa monetaria"));
            int slot=10;for(var l:DistrictDiscovery.Landmark.values()){
                boolean known=discovery.known(id,l),permit=discovery.permitted(id,l);
                q.inventory.setItem(slot,icon(known?Material.FILLED_MAP:permit?Material.MAP:Material.BARRIER,l.label,known?"Descubierto":permit?"Sin visitar":"Acceso pendiente",known?l.lore:"Explora para registrar su historia",permit?"Clic: seguir destino":"Requiere autorización"));
                if(permit)q.destinations.put(slot,l.destination);slot++;
            }
            q.inventory.setItem(49,icon(Material.PAPER,"Volver al diario"));
        }else if(kind.equals("journal")){
            var xp=ProgressJournal.character(economy.xp(id));var px=ProgressJournal.profession(economy.professionalXp(id));var today=ProgressJournal.today(store,economy,id,day());
            q.inventory.setItem(4,icon(Material.WRITABLE_BOOK,"Diario de residente","Nivel "+xp.rank()+" · "+xp.text(),"XP total "+xp.value(),"Oficio y personaje progresan por separado"));
            q.inventory.setItem(10,icon(Material.EXPERIENCE_BOTTLE,"Práctica de hoy",today.practiceRemaining()+" / "+today.practiceCap()+" XP restantes","Se renueva por día UTC · no por turno del distrito"));
            q.inventory.setItem(11,icon(Material.BOOK,"Profesión · "+(economy.career(id)==null?"sin elegir":economy.career(id).label),"R"+px.rank()+" · "+px.text(),"XP total "+px.value(),"XP a tasa completa restante "+today.fullRemaining(),"Después: 25% del excedente · no es un bloqueo"));
            q.inventory.setItem(12,icon(Material.PAPER,"Cupos de encargos",today.ordinary()+"/3 ordinarios · "+priorities.remaining(id,day())+"/1 extraordinario","Se renuevan por día UTC"));
            q.inventory.setItem(13,icon(Material.GOLD_NUGGET,"Economía personal",economy.credits(id)+" cr",economy.used(id)+"/"+economy.capacity(id)+" espacios","Deuda Trauma "+trauma.debt(id)+" cr"));
            q.inventory.setItem(14,icon(Material.BOOK,campaign.title(),campaign.progress(),"Campaña de todo el distrito; no se repite por personaje","Seguir a Mara"));q.destinations.put(14,DistrictWayfinding.Destination.MARA);
            q.inventory.setItem(15,icon(Material.IRON_BARS,"Permiso S03",campaign.permitted(id,DistrictCampaign.Zone.YARD)?"Autorizado":campaign.denial(id,DistrictCampaign.Zone.YARD)));
            q.inventory.setItem(16,icon(Material.IRON_BARS,"Permiso Q03",campaign.permitted(id,DistrictCampaign.Zone.DEEP)?"Autorizado":campaign.denial(id,DistrictCampaign.Zone.DEEP)));
            int ms=19;for(var m:ProgressJournal.MILESTONES){
                q.inventory.setItem(ms++,icon(xp.rank()>=m.level()?Material.EMERALD:Material.GRAY_DYE,"T"+m.tier()+" · "+m.label(),"N"+m.level()+" · R"+m.rank()+" para fabricar","Nivel: "+(xp.rank()>=m.level()?"cumplido":"pendiente")+" · rango: "+(px.rank()>=m.rank()?"cumplido":"pendiente"),m.requirements()));
            }
            if(q.cargo!=null){q.inventory.setItem(28,icon(Material.CHEST,"Transporte reservado",q.cargo.quantity()+" CH · "+(q.cargo.phase()==1?"Recoger en Nela":"Entregar a Taro"),"Restan "+Math.max(0,(q.cargo.deadline()-clock.tick()+19)/20)+" s activos","Clic: seguir destino"));q.destinations.put(28,q.cargo.phase()==1?DistrictWayfinding.Destination.NELA:DistrictWayfinding.Destination.TARO);}
            if(q.mechanic!=null){q.inventory.setItem(29,icon(Material.CRAFTING_TABLE,"Kit en taller",clock.tick()>=q.mechanic.ready()?"Listo":"En preparación","Restan "+Math.max(0,(q.mechanic.deadline()-clock.tick()+19)/20)+" s activos","Clic: seguir a Taro"));q.destinations.put(29,DistrictWayfinding.Destination.TARO);}
            var gear=equipment.order(id);if(gear!=null){q.inventory.setItem(30,modelIcon(DistrictArt.weapon(gear.weapon()),"Fabricación · "+gear.weapon().label,clock.tick()>=gear.ready()?"Listo":"En preparación","Restan "+Math.max(0,(gear.due()-clock.tick()+19)/20)+" s activos","Clic: seguir a Taro"));q.destinations.put(30,DistrictWayfinding.Destination.TARO);}
            var urgent=priorities.order(id);if(urgent!=null){q.inventory.setItem(31,icon(Material.GOLD_NUGGET,"Emergencia · "+urgent.kind().site.label,urgent.kind().inputs(),"Restan "+Math.max(0,(urgent.deadline()-clock.tick()+19)/20)+" s activos","Clic: seguir punto de entrega"));q.destinations.put(31,switch(urgent.kind()){case WATER->DistrictWayfinding.Destination.WATER;case INDUSTRY->DistrictWayfinding.Destination.INDUSTRY;case FOOD->DistrictWayfinding.Destination.FOOD;});}
            if(q.kitchen!=null||pizza.job(id)!=null){
                boolean night=q.kitchen!=null&&Canteen.nightShift(q.kitchen.ready());
                q.inventory.setItem(32,icon(Material.COOKED_BEEF,pizza.job(id)!=null?"Encargo de pizza activo":"Encargo de cocina activo",night?"Clic: The Night Kitchen · La Fosa":"Clic: seguir al comedor de Ivo"));
                q.destinations.put(32,night?DistrictWayfinding.Destination.FOOD:DistrictWayfinding.Destination.IVO);
            }
            if(chemistry.job(id)!=null){q.inventory.setItem(33,icon(Material.BREWING_STAND,"Encargo químico activo","Clic: seguir a Selene"));q.destinations.put(33,DistrictWayfinding.Destination.CHEMICAL);}
            var nightLot=nightSupply.custody(id);
            if(nightLot!=null){q.inventory.setItem(34,icon(Material.CHEST,"Reparto municipal a La Fosa",nightLot.rations()+" raciones + "+nightLot.water()+" aguas","Depósito 12–23 · 6 cr · mínimo 45 s","Restan "+Math.max(0,(nightLot.deadline()-clock.tick()+19)/20)+" s activos"));q.destinations.put(34,DistrictWayfinding.Destination.NIGHT_RECEIVER);}
            q.inventory.setItem(37,icon(Material.WATER_BUCKET,"Deuda bajo el asfalto",waterProject.status(clock.tick()),"Clic: seguir depósito"));q.destinations.put(37,DistrictWayfinding.Destination.WATER_DEPOT);
            q.inventory.setItem(38,icon(Material.CRAFTING_TABLE,"Proyecto industrial",cooperation.status(clock.tick()),"Clic: seguir recepción"));q.destinations.put(38,DistrictWayfinding.Destination.INDUSTRY);
            q.inventory.setItem(39,icon(Material.IRON_BARS,"Blackwater Works",containment.status(clock.tick()),campaign.permitted(id,DistrictCampaign.Zone.DEEP)?"Clic: seguir contención":"Requiere autorización"));if(campaign.permitted(id,DistrictCampaign.Zone.DEEP))q.destinations.put(39,DistrictWayfinding.Destination.BLACKWATER);
            q.inventory.setItem(42,icon(Material.WRITABLE_BOOK,"Registro de fauna",FieldGuide.recorded(store,id)+"/"+FieldGuide.Entry.values().length+" expedientes con participación","Comportamiento, hábitat, recuperación y bajas verificadas"));
            q.inventory.setItem(41,icon(Material.MAP,"District Atlas",discovery.count(id)+"/"+DistrictDiscovery.Landmark.values().length+" descubrimientos","Lugares, historia y seguimiento"));
            q.inventory.setItem(40,icon(Material.IRON_SWORD,"Familiaridad de combate",Arrays.stream(dev.cyberspace.core.CombatRules.Family.values()).map(v->v.name()+": "+store.get(id,"mastery_"+v.name())).toArray(String[]::new)));
            q.inventory.setItem(49,icon(Material.PAPER,"Volver a District Link"));
            q.inventory.setItem(50,icon(Material.COMPASS,"Actualizar diario"));
        }else if(kind.equals("waterarchive")||kind.equals("watercontrol")){
            q.inventory.setItem(4,icon(Material.WRITABLE_BOOK,kind.equals("waterarchive")?"Blue Line · Folio 17":"Blue Line · Pressure Log","Registro público de la red · solo lectura"));
            q.inventory.setItem(20,icon(Material.BOOK,campaign.title(),campaign.progress(),"La red de servicios depende de aportes de carreras distintas."));
            q.inventory.setItem(22,icon(Material.WATER_BUCKET,"Reserva tratada",store.global("drinking")+" unidades · red comercial","Cargas U02 "+store.global("filter_charges")+"/24 · demanda "+store.global("filter_demand")+"/12","Repuesto: "+(utility.queuedGrade()==0?"ninguno":"G"+utility.queuedGrade())));
            q.inventory.setItem(24,icon(Material.CHEST,"Manifiesto de sustrato",waterProject.status(clock.tick()),"Aduana · Blue Line · U02"));
            q.inventory.setItem(31,icon(Material.PAPER,"Responsable del turno","Edda Vale · 06–10","Archivo y control públicos, sin pagos ni registros ficticios."));
            q.inventory.setItem(49,icon(Material.BARRIER,"Cerrar"));
        }else if(kind.startsWith("bwvalve:")){
            q.bossState=blackwater.state();q.inventory.setItem(4,icon(Material.LODESTONE,"Blackwater · válvula "+kind.substring(8),BlackwaterBoss.status(store,q.bossState.serial(),clock.tick()),"Blindaje: dos válvulas opuestas · dos residentes · 12 segundos"));
            q.inventory.setItem(31,icon(Material.LEVER,"Abrir derivación","No elimina materiales ni genera recompensas"));q.inventory.setItem(49,icon(Material.BARRIER,"Cerrar"));
        }else if(kind.startsWith("containment:")){
            q.containmentState=containment.state();q.bossState=blackwater.state();var state=q.containmentState;
            q.inventory.setItem(4,icon(Material.LODESTONE,"Blackwater Works · Q03",containment.status(clock.tick()),"Operación compartida · una por día activo"));
            q.inventory.setItem(20,icon(Material.BONE,"Colonia occidental",ContainmentOperation.west(state.mask())+"/2 bajas válidas"));
            q.inventory.setItem(21,icon(Material.BONE,"Galerías orientales",ContainmentOperation.east(state.mask())+"/2 bajas válidas"));
            q.inventory.setItem(22,icon(Material.PAPER,"Equipo",containment.contributors(state)+"/2 participantes distintos","Solo cuentan bajas reales en cada hábitat"));
            int points=BlackwaterRewards.points(store,state.serial()).getOrDefault(id,0);q.inventory.setItem(24,icon(Material.GOLD_NUGGET,"Participación registrada",points+" puntos · bolsa fija de 24 cr","Daño efectivo y válvulas completadas","XP de práctica T3 · familiaridad por daño real","Último reparto: "+store.get(id,"bw_last_reward")+" cr"));
            if(kind.equals("containment:start"))q.inventory.setItem(31,icon(Material.LEVER,"Abrir operación","48 000 ticks activos · sin instancia privada","Reserva química: 42 cr (18 técnico + 24 equipo)","Primera baja válida por participante: mérito y reputación"));
            else if(BlackwaterBoss.defeated(store,state.serial()))q.inventory.setItem(31,icon(Material.BREWING_STAND,"Sellar depurador","Alquimista R3 acreditado · 1 suero T2","18 cr del presupuesto químico · 1 cupo","Pausa de reaparición de los ejemplares eliminados: 5 min activos"));
            if(kind.equals("containment:control")&&!BlackwaterBoss.defeated(store,state.serial()))q.inventory.setItem(31,icon(Material.IRON_BLOCK,"Activar núcleo BW-03","2 bajas por galería · dos participantes","Dos residentes presentes para infligir daño · dos válvulas al 66% y 33%"));
            q.inventory.setItem(49,icon(Material.PAPER,"Cerrar"));
        }else if(kind.startsWith("waterproject:")){
            String site=kind.substring(13);
            q.inventory.setItem(4,icon(Material.WATER_BUCKET,"Deuda bajo el asfalto",waterProject.status(clock.tick()),"Proyecto cooperativo · sustrato T3 real",site.equals("depot")?"Oren Pike · "+(residents.staffed(ResidentRoutine.Role.CUSTOMS_CLERK)?"En puesto":"Recepción cerrada"):"Verificación local"));
            if(site.equals("depot")){
                for(int grade=1;grade<=3;grade++){var offer=residents.staffed(ResidentRoutine.Role.CUSTOMS_CLERK)?waterProject.quote(id,WaterCooperation.Step.SUPPLY,grade,clock.tick(),day()):null;int slot=19+grade;
                    q.inventory.setItem(slot,icon(offer==null?Material.BARRIER:Material.BROWN_MUSHROOM,"Depositar sustrato original G"+grade,dev.cyberspace.workshop.PaperDomainAccess.filterPrice(grade)+" cr · Recolector/Comerciante R3"));if(offer!=null)q.waterQuotes.put(slot,offer);}
                waterProjectOption(q,id,31,WaterCooperation.Step.PICKUP,"Recoger lote sellado","Repartidor R2 · luego Las Agujas");
                q.surplusLot=economy.surplus().custody(id);q.inventory.setItem(33,icon(q.surplusLot!=null&&residents.staffed(ResidentRoutine.Role.CUSTOMS_CLERK)?Material.CHEST:Material.BARRIER,"Liquidar flete comercial",q.surplusLot==null?"8 CH → comprador exterior":"8 CH → comprador exterior · "+q.surplusLot.wage()+" cr al repartidor","Recepción Oren · tránsito mínimo 45 s"));
            }else if(site.equals("inspection"))waterProjectOption(q,id,22,WaterCooperation.Step.INSPECT,"Verificar sello y manifiesto","Luego U02 · sin pago adicional");
            else if(site.equals("filter")){
                waterProjectOption(q,id,21,WaterCooperation.Step.DELIVER,"Entregar lote verificado","8 cr · cupo ordinario");
                waterProjectOption(q,id,23,WaterCooperation.Step.INSTALL,"Instalar medio filtrante","Alquimista R3 acreditado · 10 cr · cupo ordinario · reserva sin desperdicio");
            }
            q.inventory.setItem(49,icon(Material.PAPER,"Volver"));
        }else if(kind.equals("workboard")||kind.startsWith("workboard:")){
            q.inventory.setItem(4,icon(Material.WRITABLE_BOOK,"Tablón de trabajo · "+clock.hour()+":00","Ordinarios "+economy.remaining(id,day())+"/3 · extraordinario "+priorities.remaining(id,day())+"/1","Consulta informativa · no reserva ni paga a distancia"));
            var entries=workBoard.entries(id,clock.tick(),day());int page=DirectoryPage.index(kind,entries.size());
            int slot=9;for(var item:DirectoryPage.slice(entries,page)){
                if(slot>=45)break;
                Material color=switch(item.state()){case READY->Material.LIME_DYE;case RESERVED->Material.GOLD_NUGGET;case PREPARE->Material.PAPER;case CLOSED->Material.GRAY_DYE;};
                String state=switch(item.state()){case READY->"Requisitos de registro cumplidos";case RESERVED->"Custodia activa";case PREPARE->"Preparar materiales/requisitos";case CLOSED->"Fuera de turno";};
                var point=item.destination().point;boolean permitted=routePolicy(p).allowed(new WalkGraph.Point(point.x(),point.y(),point.z()));
                q.inventory.setItem(slot,icon(color,item.label(),state,item.detail(),item.destination().label,permitted?"Clic: seguir ruta · verifica servicio local":"Acceso restringido"));
                if(permitted)q.destinations.put(slot,item.destination());slot++;
            }
            directoryControls(q,page,entries.size());
            q.inventory.setItem(47,icon(Material.COMPOSTER,"Encargos de sanidad","Consultar reservas y residuos"));
            q.inventory.setItem(49,icon(Material.PAPER,"Volver a District Link"));
            q.inventory.setItem(50,icon(Material.COMPASS,"Actualizar"));
        }else if(kind.equals("missions")){
            q.cleanupClaim=sanitation.claim(id);q.inventory.setItem(4,icon(Material.WRITABLE_BOOK,"Sanidad del distrito","Cada unidad retirada paga desde el fondo reservado","Recolector · sin botín de combate"));
            for(var k:Sanitation.Kind.values()){
                var job=sanitation.job(k);int slot=20+k.ordinal();
                q.cleanupQuotes.put(slot,job);q.inventory.setItem(slot,icon(Material.COMPOSTER,k.label,"Restan "+job.left()+" · "+k.pay+" cr por unidad","R"+k.rank+" · "+(job.claimed()!=0?"Reservado":"Disponible si hay residuos"),"Contenedor "+k.x+" / "+k.z,"Emisor "+(k==Sanitation.Kind.MARKET?"Nela":"Mara")));
            }
            if(q.cleanupClaim!=null){var k=q.cleanupClaim.kind();q.inventory.setItem(31,icon(Material.CHEST,"Custodia activa · "+k.label,"Recoge con mano vacía · "+k.x+" / "+k.z));q.inventory.setItem(32,icon(Material.BARRIER,"Cerrar o abandonar encargo","Conserva pagos ya cobrados; libera residuos restantes"));}
            q.inventory.setItem(49,icon(Material.PAPER,"Volver"));
        }else if(kind.equals("route")||kind.startsWith("route:")){
            q.inventory.setItem(4,icon(Material.COMPASS,"District Link · navegación","Ruta por geometría auditada · respeta permisos","No sustituye colisiones reales ni autorización"));
            var policy=routePolicy(p);var entries=Arrays.stream(DistrictWayfinding.Destination.values()).filter(dest->{var point=dest.point;return policy.allowed(new WalkGraph.Point(point.x(),point.y(),point.z()));}).toList();
            int page=DirectoryPage.index(kind,entries.size()),slot=9;for(var dest:DirectoryPage.slice(entries,page)){
                var point=dest.point;
                q.destinations.put(slot,dest);q.inventory.setItem(slot++,icon(Material.MAP,dest.label,point.x()+" / "+point.y()+" / "+point.z(),"Activar seguimiento"));
            }
            directoryControls(q,page,entries.size());
            q.inventory.setItem(48,icon(Material.BARRIER,"Desactivar seguimiento"));q.inventory.setItem(49,icon(Material.PAPER,"Volver a District Link"));
        }else if(kind.equals("advancedmarket2")||kind.equals("advancedmarket3")){
            int tier=kind.endsWith("2")?2:3;
            q.inventory.setItem(4,icon(Material.GOLD_NUGGET,"Nela · mercado T"+tier,"Caja "+economy.treasury()+" cr","Original y comprado conservan procedencia"));
            int i=9;for(var d:AdvancedRecovery.Deposit.values())if(d.tier==tier)for(int grade=1;grade<=3;grade++){
                for(var action:AdvancedMarket.Action.values()){
                    var quote=advancedMarket.quote(id,d,grade,action);
                    int price=action==AdvancedMarket.Action.BUY?AdvancedMarket.ask(d,grade):AdvancedMarket.bid(d,grade);
                    q.inventory.setItem(i,materialOffer(action==AdvancedMarket.Action.BUY||action!=AdvancedMarket.Action.SELL?d.item(grade)+"_retail":d.item(grade),quote!=null,(action==AdvancedMarket.Action.BUY?"Comprar ":action==AdvancedMarket.Action.SELL?"Vender original ":"Revender ")+AdvancedRecovery.label(d.item(grade)),price+" cr · 1 unidad","Stock "+advancedMarket.stock(d,grade)+" · familia "+advancedMarket.total(d)+"/"+AdvancedMarket.capacity(d)));
                    if(quote!=null)q.advancedQuotes.put(i,quote);i++;
                }
            }
            q.inventory.setItem(49,icon(Material.PAPER,"Volver a Nela"));
        }else if(kind.equals("biofood")||kind.equals("biochemical")){
            boolean food=kind.equals("biofood");
            q.inventory.setItem(4,icon(food?Material.PHANTOM_MEMBRANE:Material.BREWING_STAND,food?"Ivo · fauna T2":"Selene · materia biológica",food?"Despensa "+biology.batStock()+"/4":"Muestras de investigación "+store.global("mutant_samples")+"/2"));
            int slot=10;for(var deal:BiologicalCommerce.Deal.values())if(deal.food==food){
                var quote=biology.quote(id,deal);q.inventory.setItem(slot,icon(quote==null?Material.BARRIER:Material.PAPER,deal.label,deal.price+" cr"));
                if(quote!=null)q.bioQuotes.put(slot,quote);slot++;
            }
        }else if(kind.equals("advanced")||kind.equals("advancedworkshop")){
            q.advancedWorkshop=kind.equals("advancedworkshop");q.inventory.setItem(4,icon(Material.IRON_PICKAXE,"Recuperación especializada","N6/R2 · N15/R3","Barra 3: herramienta avanzada · barra 2: llave básica"));
            int i=10;for(var t:AdvancedRecovery.Tool.values()){
                q.advancedTools.put(i,t);q.inventory.setItem(i++,modelIcon(DistrictArt.tool(t),t.label,
                    advanced.owns(id,t)?"Durabilidad "+advanced.durability(id,t)+"/"+t.durability: t.ch+" CH + "+t.el+" EL",
                    "T2+ "+t.advancedCH+" CH / "+t.advancedEL+" EL · EL selecto "+t.selectedEL,
                    q.advancedWorkshop?"Fabricar o reparar":advanced.equipped(id)==t?"Equipada":advanced.owns(id,t)?"Equipar":"Sin fabricar"));
            }
            if(!q.advancedWorkshop)q.inventory.setItem(22,icon(Material.PAPER,"Desequipar herramienta avanzada"));
            int j=27;for(var d:AdvancedRecovery.Deposit.values())q.inventory.setItem(j++,materialIcon(d.item(1),d.label,
                "Stock "+advanced.stock(d)+"/"+d.cap,"Ubicación "+d.x+", "+d.y+", "+d.z,
                "Estándar "+store.get(id,d.item(1))+" · Selecto "+store.get(id,d.item(2))+" · Superior "+store.get(id,d.item(3))));
        }else if(kind.equals("trauma")){
            q.inventory.setItem(4,icon(Material.RED_DYE,"Trauma Team · C02","Caja "+trauma.cash()+" cr · kits "+trauma.kits()+"/4","Deuda "+trauma.debt(id)+" cr · rescates "+trauma.deaths(id),"Lesión "+Math.max(0,(trauma.injuryUntil(id)-clock.tick()+19)/20)+" s activos"));
            int slot=19;for(var deal:TraumaService.Deal.values()){
                var quote=trauma.quote(id,deal,clock.tick(),p.getHealth()<maxHealth(p));
                String title=switch(deal){case PLAN->"Cobertura · 30 cr";case CARE->"Tratamiento · 12 cr";case DEBT->"Pagar deuda · hasta 12 cr";};
                String lore=switch(deal){case PLAN->"Un rescate durante 3 días activos · sujeto a kit";case CARE->"Consume 1 kit · elimina lesión y restaura hasta 8 HP";case DEBT->"Sin XP ni recompensas";};
                q.inventory.setItem(slot,icon(quote==null?Material.BARRIER:Material.PAPER,title,lore,quote==null?"No disponible":"Confirmar "+quote.price()+" cr"));if(quote!=null)q.traumaQuotes.put(slot,quote);slot++;
            }
            q.inventory.setItem(49,icon(Material.PAPER,"Volver a District Link"));
        }else if(kind.equals("profession")){
            var career=economy.career(id);
            q.inventory.setItem(4,icon(Material.BOOK,career==null?"Sin oficio":career.label,"Rango "+economy.rank(id),"Puntos "+(career==Career.RIPPERDOC?clinicalSpecialization.points(id):professions.points(id)),ProgressJournal.profession(economy.professionalXp(id)).text()));
            int slot=19;
            if(career==Career.RIPPERDOC){for(var perk:ClinicalSpecialization.Node.values()){q.clinicalPerks.put(slot,perk);q.inventory.setItem(slot++,icon(clinicalSpecialization.has(id,perk)?Material.ENCHANTED_BOOK:clinicalSpecialization.canUnlock(id,perk)?Material.BOOK:Material.BARRIER,perk.label,perk.description,"R"+perk.rank));}}
            else for(var perk:ProfessionalSpecialization.Node.values())if(perk.career==career){
                q.professionPerks.put(slot,perk);q.inventory.setItem(slot++,icon(professions.has(id,perk)?Material.ENCHANTED_BOOK:professions.canUnlock(id,perk)?Material.BOOK:Material.BARRIER,perk.label,perk.description,"R"+perk.rank,"Requisitos: "+perk.needs.stream().map(x->x.label).collect(java.util.stream.Collectors.joining(" + "))));
            }
            q.inventory.setItem(49,icon(Material.PAPER,"Volver a District Link"));
        }else if(kind.equals("talents")||kind.startsWith("talents:")){
            q.inventory.setItem(4,icon(Material.BOOK,"Especialización RPG","Nivel "+talents.level(id),"Atributos "+talents.attributePoints(id)+" · talentos "+talents.perkPoints(id),"Elecciones persistentes"));
            if(kind.equals("talents")){
                int slot=11;for(var a:ResidentTalents.Attribute.values()){q.inventory.setItem(slot,icon(Material.BOOK,a.label+" · "+talents.attribute(id,a)+"/20","Abrir rama"));q.attributes.put(slot,a);slot++;}
            }else{
                var attr=ResidentTalents.Attribute.valueOf(kind.substring(8));
                q.attributes.put(13,attr);q.inventory.setItem(13,icon(Material.EMERALD,attr.label+" · "+talents.attribute(id,attr)+"/20","Aumentar por 1 punto de atributo"));
                int slot=19;for(var t:ResidentTalents.Talent.values())if(t.attribute==attr){
                    var status=talents.check(id,t);q.perks.put(slot,t);q.inventory.setItem(slot++,icon(status==ResidentTalents.Result.OWNED?Material.ENCHANTED_BOOK:status==ResidentTalents.Result.OK?Material.BOOK:Material.BARRIER,t.label,t.description,"Atributo "+t.rank+" · coste "+t.cost(),t.prerequisite==null?"Sin requisito previo":"Requiere "+t.prerequisite.label,status.name()));
                }
                if(attr==ResidentTalents.Attribute.INTELLIGENCE)q.inventory.setItem(45,icon(Material.REDSTONE,"Funciones neurales","/district signal · /district reboot","RAM "+equipment.ram(id,clock.tick())+"/"+equipment.ramMax(id)));
            }
            q.inventory.setItem(49,icon(Material.PAPER,"Volver"));
        }else if(kind.equals("tuning")||kind.startsWith("tuning:")){
            q.inventory.setItem(4,icon(Material.REDSTONE,"Taro · calibración industrial","Equipo propio, descargado y desequipado","Mecánico · nivel, rango, familiaridad y materiales"));
            if(kind.equals("tuning")){
                int slot=10;for(var w:StreetEquipment.AVAILABLE)if(equipment.owns(id,w)){var m=tuning.module(id,w);q.gearOffers.put(slot,w);q.inventory.setItem(slot++,modelIcon(DistrictArt.weapon(w),w.label+" · T"+equipment.tier(id,w)+" · "+equipment.finish(id,w).label,m==null?"Sin módulo":m.label,"Familiaridad "+tuning.familiarity(id,w)));}
            }else{
                var w=dev.cyberspace.core.CombatRules.Weapon.parse(kind.substring(7));
                if(w==null||!equipment.owns(id,w))return;
                q.upgrade=tuning.upgradeQuote(id,w,clock.tick());var tier=dev.cyberspace.core.WeaponProgression.maximum(w);
                q.inventory.setItem(13,icon(q.upgrade==null?Material.BARRIER:Material.ANVIL,w.label+" · T"+equipment.tier(id,w)+" → T"+tier.number,"N"+tier.level+" · R"+tier.rank+" · familiaridad "+tier.number,dev.cyberspace.core.WeaponProgression.upgradeScrap(w)+" CH / "+dev.cyberspace.core.WeaponProgression.upgradeElectronics(w)+" EL · incluye T2+"));
                int slot=19;for(var m:EquipmentTuning.Module.values())if(m.technology==w.technology()){
                    var offer=tuning.moduleQuote(id,w,m,clock.tick());q.inventory.setItem(slot,icon(offer==null?Material.BARRIER:Material.REDSTONE,m.label,m.description,"T"+m.minTier+" / R"+m.rank+" · "+m.scrap+" CH + "+m.electronics+" EL",tuning.module(id,w)==m?"Instalado · permanente":"Una ranura por equipo"));if(offer!=null)q.modules.put(slot,offer);slot++;
                }
            }
            q.inventory.setItem(49,icon(Material.PAPER,"Volver"));
        }else if(kind.equals("techworkshop")){
            q.gearOrder=equipment.order(id);
            q.inventory.setItem(4,icon(Material.CRAFTING_TABLE,"Taro · catálogo tecnológico","Trabajos registrados "+economy.completedJobs(id),"Nivel 6/12 · 3/6 trabajos o mecánico cualificado"));
            int i=10;for(var w:StreetEquipment.AVAILABLE.subList(3,StreetEquipment.AVAILABLE.size())){
                var tier=dev.cyberspace.core.WeaponProgression.base(w);
                q.gearOffers.put(i,w);q.inventory.setItem(i++,modelIcon(DistrictArt.weapon(w),w.label+" · "+w.technology()+" T"+tier.number,equipment.canOrder(id,w,clock.tick())?"Disponible":"Requisitos pendientes",
                    dev.cyberspace.core.WeaponProgression.fabricationScrap(w)+" CH + "+dev.cyberspace.core.WeaponProgression.fabricationElectronics(w)+" EL","Dentro de receta: "+equipment.advancedCH(w)+" CH T2+ / "+equipment.advancedEL(w)+" EL T2+ / "+equipment.selectedEL(w)+" EL selecto","N"+tier.level+" · "+equipment.fee(id,w)+" cr",!equipment.blueprint(id,w)?"Plano bloqueado · reputación de intervención y familiaridad":w.sponsor()!=null||tier.number>=4?"Fabricación exclusiva de mecánicos":"Encargo o fabricación"));
            }
            q.inventory.setItem(37,icon(Material.REDSTONE,"Fabricar 4 celdas de pulso","1 CH + 2 EL"));
            if(q.gearOrder!=null){q.inventory.setItem(38,completionIcon(id,q,false));q.inventory.setItem(39,icon(Material.BARRIER,"Cancelar encargo"));if(economy.career(id)==Career.MECHANIC&&economy.rank(id)>=3)q.inventory.setItem(47,completionIcon(id,q,true));if(economy.career(id)==Career.MECHANIC)q.inventory.setItem(48,icon(Material.CHEST,"Selección manual de materiales","Elegir lotes, tier, calidad y procedencia"));}
            q.inventory.setItem(49,icon(Material.PAPER,"Volver a Taro"));
        }else if(kind.equals("gear")){
            q.inventory.setItem(4,icon(Material.IRON_SWORD,"Equipo de calle","Esfuerzo "+equipment.effort(id,clock.tick())+"/100","Cargas "+equipment.magazine(id)+"/"+equipment.capacity(id)+" · reserva "+equipment.reserveAmmo(id),"Celda de esfuerzo "+equipment.cells(id)));
            int i=9;for(var w:StreetEquipment.AVAILABLE){q.inventory.setItem(i,modelIcon(DistrictArt.weapon(w),w.label+(equipment.owns(id,w)?" · T"+equipment.tier(id,w)+" · "+equipment.finish(id,w).label:" · Sin fabricar"),equipment.equipped(id)==w?"Equipado":equipment.owns(id,w)?"Equipar":w.sponsor()!=null||dev.cyberspace.core.WeaponProgression.base(w).number>=4?"Mecánico especializado":"Encargar a Taro","ID "+w.id,equipment.module(id,w)==null?"Sin módulo":equipment.module(id,w).label));q.gearOffers.put(i++,w);}
            q.inventory.setItem(22,icon(Material.PAPER,"Desequipar"));q.inventory.setItem(23,icon(Material.REDSTONE,"Usar celda de esfuerzo"));q.inventory.setItem(24,icon(Material.LEVER,"Recargar equipo"));q.inventory.setItem(25,icon(Material.REDSTONE,"Descargar equipo","Devuelve las cargas a la mochila"));q.inventory.setItem(32,icon(Material.PAPER,"Comercio entre residentes","Ante Taro, equipo descargado y desequipado","/district gearoffer jugador id precio","/district gearaccept vendedor token"));q.inventory.setItem(31,icon(Material.BOOK,"Tecnologías","Barra 1: arma · clic derecho al aire o F · agachado: recargar","/district fire | reload como alternativa","SMART: fijar objetivo · TECH: cargar y activar","Sin PvP ni ataques a civiles"));
        }else if(kind.startsWith("disposal:")){
            String[] parts=kind.split(":");var site=Sanitation.Kind.valueOf(parts[1]);int page=Integer.parseInt(parts[2]);
            var keys=Housing.resources();int offset=36*page;
            if(offset<0||offset>=keys.size())return;
            q.inventory.setItem(4,icon(Material.COMPOSTER,"Punto de residuos", "Desecho irreversible · sin pago, XP ni mérito","Solo materiales de mochila · el encargo de limpieza es independiente"));
            for(int i=offset;i<Math.min(keys.size(),offset+36);i++){
                String k=keys.get(i);int held=store.get(id,k);
                if(held>0){int slot=9+i-offset;q.disposalKeys.put(slot,k);q.inventory.setItem(slot,materialIcon(k,resourceLabel(k),"Cantidad "+held,"Clic: revisar antes de desechar"));}
            }
            if(page>0)q.inventory.setItem(48,icon(Material.PAPER,"Anterior"));
            q.inventory.setItem(49,icon(Material.BARRIER,"Cerrar"));
            if(offset+36<keys.size())q.inventory.setItem(50,icon(Material.PAPER,"Siguiente"));
        }else if(kind.startsWith("discard:")){
            String[] parts=kind.split(":");String key=parts[3];
            q.inventory.setItem(4,materialIcon(key,resourceLabel(key),"Cantidad actual "+store.get(id,key),"Esta acción elimina el material definitivamente"));
            for(int slot:new int[]{20,24}){
                var offer=disposal.quote(id,key,slot==24);
                if(offer!=null){q.disposalQuotes.put(slot,offer);q.inventory.setItem(slot,icon(Material.BARRIER,"Desechar "+offer.amount()+" unidad(es)","Sin devolución, pago ni experiencia","Clic: confirmar"));}
            }
            q.inventory.setItem(49,icon(Material.PAPER,"Cancelar · volver"));
        }else if(kind.startsWith("resources:")){
            int page=Integer.parseInt(kind.substring(10));var keys=Housing.resources();
            int offset=36*page;
            if(offset<0||offset>=keys.size())return;
            q.inventory.setItem(4,icon(Material.CHEST,"Inventario · página "+(page+1),economy.used(id)+"/"+economy.capacity(id)+" espacios","Venta, stash o desecho en contenedores públicos","Clic en el mapa inferior: punto de residuos"));
            for(int i=offset;i<Math.min(keys.size(),offset+36);i++){
                String k=keys.get(i);int held=store.get(id,k);q.inventory.setItem(9+i-offset,materialIcon(k,resourceLabel(k),"Cantidad "+held,"ID "+k));
            }
            if(page>0)q.inventory.setItem(48,icon(Material.PAPER,"Anterior"));
            q.inventory.setItem(49,icon(Material.PAPER,"Volver a mochila"));
            if(offset+36<keys.size())q.inventory.setItem(50,icon(Material.PAPER,"Siguiente"));
            q.inventory.setItem(46,icon(Material.COMPOSTER,"Punto de residuos","Agachado + clic derecho en contenedor comercial","Clic: seguir ruta · no elimina nada"));
        }else if(kind.equals("bag")){
            int i=10;for(var m:ResidentEconomy.Material.values()){
                q.inventory.setItem(i++,materialIcon(m.key,m.label,
                    "Extracción original: "+economy.count(id,m,false),"Reventa: "+economy.count(id,m,true)));
            }
            q.inventory.setItem(4,icon(Material.CHEST,"Espacios",economy.used(id)+"/"+economy.capacity(id),"Registro virtual del servidor; no es un cofre vanilla"));
            q.inventory.setItem(14,materialIcon("rat_body","Cuerpos de rata",Integer.toString(sewer.count(id,"rat_body"))));
            q.inventory.setItem(15,materialIcon("rat_dung","Heces de rata · T1",Integer.toString(sewer.count(id,"rat_dung"))));
            q.inventory.setItem(16,materialIcon("bat_body","Fauna T2/T3","Cuerpos "+store.get(id,"bat_body")+" · Carne "+store.get(id,"bat_meat"),"Guano limpio "+store.get(id,"guano_clean")+" · contaminado "+store.get(id,"guano_dirty"),"Carne mutante "+store.get(id,"mutant_meat")));
            q.inventory.setItem(24,materialIcon("bottle","Botellas vacías",Integer.toString(utility.count(id,"bottle"))));
            q.inventory.setItem(25,materialIcon("raw_water","Agua estancada · beber",Integer.toString(utility.count(id,"raw_water")),"65% malestar · 25% veneno"));
            q.inventory.setItem(26,materialIcon("clean_water","Agua tratada · beber",Integer.toString(utility.count(id,"clean_water")),"+8 sed"));
            q.inventory.setItem(27,materialIcon(Canteen.PACKED_KEY,"Ración sellada · comer",Integer.toString(store.get(id,Canteen.PACKED_KEY)),"+"+Canteen.RATION_NUTRITION+" hambre · sin pago ni XP"));
            q.inventory.setItem(30,materialIcon("seed","Semillas de remolacha",Integer.toString(utility.count(id,"seed"))));
            q.inventory.setItem(31,materialIcon("serum","Sueros de crecimiento","T1 "+utility.count(id,"serum")+" · T2 "+utility.count(id,"serum_t2")+" · T3 "+utility.count(id,"serum_t3")));
            q.inventory.setItem(32,materialIcon("beet1","Remolachas limpias","Estándar "+utility.count(id,"beet1"),"Seleccionadas "+utility.count(id,"beet2"),"Superiores "+utility.count(id,"beet3")));
            for(int grade=1;grade<=3;grade++){
                String key="beet"+grade;
                q.inventory.setItem(36+grade,materialIcon(key,"Comer · "+resourceLabel(key),"En mochila "+utility.count(id,key),"Consume 1 · +2 hambre · sin pago ni XP"));
            }
            q.inventory.setItem(33,materialIcon("grain_seed","Semillas de grano",Integer.toString(utility.count(id,"grain_seed"))));
            int gslot=34;for(String family:List.of("grain","fortified","flour"))q.inventory.setItem(gslot++,materialIcon(family+"1",resourceLabel(family+"1").split(" · ")[0],"Estándar "+store.get(id,family+"1"),"Seleccionado "+store.get(id,family+"2"),"Superior "+store.get(id,family+"3")));
            q.inventory.setItem(40,icon(Material.CHEST,"Inventario completo","Ver originales, comprados y recursos de todos los tiers"));
            q.inventory.setItem(23,icon(Material.IRON_PICKAXE,"Herramientas y recursos T2–T3","Abrir /district recovery"));
            q.inventory.setItem(22,modelIcon(DistrictArt.wrench(),"Llave de desmontaje",q.toolOwned?"Durabilidad "+q.toolDur+"/80":"Fabricar en Taro",economy.wrenchEquipped(id)?"Equipada · clic para retirar":"Clic para equipar"));
        }else if(kind.equals("mara")){
            q.inventory.setItem(43,icon(Material.COMPOSTER,"Sanidad · encargos","Residuos de incidentes"));
            q.inventory.setItem(42,icon(Material.PAPER,"Mediación y restitución","Reparar hostilidad sin borrar historial"));
            q.inventory.setItem(41,icon(Material.IRON_SWORD,"Intervenciones territoriales","Victorias "+interventions.wins(id),"Cupo extraordinario compartido"));
            q.inventory.setItem(40,icon(Material.COMPASS,"Red de emergencia",priorities.merits(id)+"/12 encargos extraordinarios",priorities.order(id)==null?"Consultar escasez":"Encargo reservado"));
            switch(stage){
                case ResidentEconomy.NEW -> q.inventory.setItem(13,icon(Material.PAPER,"Aceptar · Una mano en el distrito","Entrega de confianza; sin pago"));
                case ResidentEconomy.ACTIVE -> q.inventory.setItem(13,icon(Material.RAW_IRON,"Entregar favor",economy.count(id,ResidentEconomy.Material.SCRAP,false)+"/2 CH T1 originales","55 XP nominal; consume un cupo","Excedente del mercado: reparación cívica"));
                case ResidentEconomy.READY -> q.inventory.setItem(13,icon(Material.CHEST,"Reclamar mochila","9 espacios adicionales","Una por cuenta"));
                case ResidentEconomy.CLAIMED -> {
                    Career c=economy.career(id);
                    if(c==null){int i=19;for(Career candidate:Career.values()){
                        q.inventory.setItem(i,icon(candidate.enabled?Material.BOOK:Material.BARRIER,candidate.label,
                            Onboarding.description(candidate),"Clic: revisar y confirmar elección"));
                        if(candidate.enabled)q.careers.put(i,candidate);i++;
                    }}else q.inventory.setItem(13,icon(Material.BOOK,c.label,"Rango "+economy.rank(id),"XP "+economy.professionalXp(id)));
                }
                default -> {}
            }
        }else if(kind.equals("mediations")){
            q.inventory.setItem(4,icon(Material.PAPER,"Mara · mediación","Solo hostilidad (-12 o inferior)","Sin XP ni mérito · máximo una por facción/día activo"));
            int i=19;for(var side:Factions.Side.values()){
                var quote=factions.mediationQuote(id,side,clock.day());
                q.inventory.setItem(i,icon(quote==null?Material.BARRIER:Material.PAPER,side.label+" · "+factions.score(id,side),"Restitución: 12 cr + 2 CH originales + 1 EL original","+6 reputación sujeto a límite diario","No puede mediar durante intervención o afiliación rival"));
                if(quote!=null)q.mediations.put(i,quote);i++;
            }q.inventory.setItem(49,icon(Material.PAPER,"Volver a Mara"));
        }else if(kind.equals("interventions")){
            var incident=interventions.incident();q.interventionOrder=interventions.contract(id);q.interventionOffer=interventions.quote(id,clock.tick(),day());
            q.inventory.setItem(4,icon(Material.IRON_SWORD,"Mara · intervenciones", "Victorias "+interventions.wins(id),"N6 · reputación local +12 · pacto colectivo"));
            if(q.interventionOrder!=null){var c=q.interventionOrder;q.inventory.setItem(13,icon(Material.COMPASS,"Intervención en curso",c.sponsor().side.label,"Calle central · "+c.sponsor().x+" / "+c.sponsor().z,"Lote reservado: "+c.sponsor().cargo(),"Plazo "+Math.max(0,(c.deadline()-clock.tick()+19)/20)+" s activos","18 cr · +1 mérito"));q.inventory.setItem(22,icon(Material.BARRIER,"Retirarse","Devuelve reserva al patrocinador"));}
            else if(incident!=null){var a=incident.sponsor();q.inventory.setItem(13,icon(q.interventionOffer==null?Material.BARRIER:Material.PAPER,"Intervenir a favor de "+a.side.label,"Disputa de suministro · "+a.x+" / "+a.z,"Lote: "+a.cargo(),"18 cr · +1 mérito · un cupo extraordinario","Solo el agente designado; civiles protegidos"));}
            else q.inventory.setItem(13,icon(Material.BARRIER,"Sin disputa publicada","Turno industrial 12–16 · excedente y presupuesto reales"));
            q.inventory.setItem(49,icon(Material.PAPER,"Volver a Mara"));
        }else if(kind.equals("priorities")){
            q.priorityOrder=priorities.order(id);
            q.inventory.setItem(4,icon(Material.PAPER,"Mara · red de emergencia","Cupo extraordinario "+priorities.remaining(id,day())+"/1","Méritos "+priorities.merits(id)+"/12 · acceso N15 tras el pacto"));
            if(q.priorityOrder!=null){var order=q.priorityOrder;var k=order.kind();q.inventory.setItem(13,icon(Material.COMPASS,k.site.label,k.inputs(),k.site.area+" · "+k.site.x+" / "+k.site.z,"Plazo "+Math.max(0,(order.deadline()-clock.tick()+19)/20)+" s · "+k.pay+" cr"));q.inventory.setItem(22,icon(Material.BARRIER,"Liberar encargo","No consume cupo ni paga"));}
            else {int i=19;for(var k:PriorityContracts.Kind.values()){
                var offer=priorities.quote(id,k,clock.tick(),day());q.inventory.setItem(i,icon(offer==null?Material.BARRIER:Material.PAPER,k.site.label,k.inputs(),k.pay+" cr · "+k.site.area,!priorities.critical(k)?"Sin escasez crítica":!priorities.funded(k)?"Sin fondos":"Espera mínima "+((priorities.waitTicks(k,clock.tick())+19)/20)+" s; oferta condicionada a demanda"));
                if(offer!=null)q.priorityQuotes.put(i,offer);i++;
            }}q.inventory.setItem(49,icon(Material.PAPER,"Volver a Mara"));
        }else if(kind.startsWith("peerbuyers:")){
            if(!marketPresence(p)||stage!=ResidentEconomy.CLAIMED)return;
            int page=Integer.parseInt(kind.substring(11)),offset=page*36;
            var candidates=marketBuyers(p);
            q.inventory.setItem(4,icon(Material.GOLD_INGOT,"Seleccionar comprador","Residentes presentes en este mercado","Página "+(page+1)));
            for(int i=offset;i<Math.min(offset+36,candidates.size());i++){
                Player buyer=candidates.get(i);int slot=9+i-offset;q.tradeBuyers.put(slot,buyer.getUniqueId());
                q.inventory.setItem(slot,icon(Material.PLAYER_HEAD,buyer.getName(),"Clic: elegir material"));
            }
            if(candidates.isEmpty())q.inventory.setItem(22,icon(Material.BARRIER,"No hay compradores presentes","Invita a otro residente al mercado"));
            if(page>0)q.inventory.setItem(48,icon(Material.PAPER,"Anterior"));
            q.inventory.setItem(49,icon(Material.PAPER,"Volver a ofertas"));
            if(offset+36<candidates.size())q.inventory.setItem(50,icon(Material.PAPER,"Siguiente"));
        }else if(kind.startsWith("peerlots:")){
            if(!marketPresence(p)||stage!=ResidentEconomy.CLAIMED)return;
            String[] parts=kind.split(":");UUID buyerId=UUID.fromString(parts[1]);Player buyer=Bukkit.getPlayer(buyerId);
            if(!marketPresence(buyer))return;
            int page=Integer.parseInt(parts[2]),offset=page*36;var keys=Housing.resources();
            q.inventory.setItem(4,icon(Material.CHEST,"Material para "+buyer.getName(),"Solo lotes en la mochila · conserva origen y grado","Página "+(page+1)));
            for(int i=offset;i<Math.min(offset+36,keys.size());i++){
                String key=keys.get(i);int held=store.get(id,key),slot=9+i-offset;
                if(held>0){q.tradeLots.put(slot,key);q.inventory.setItem(slot,materialIcon(key,resourceLabel(key),"Disponible "+held,"Clic: cantidad y precio"));}
            }
            if(page>0)q.inventory.setItem(48,icon(Material.PAPER,"Anterior"));
            q.inventory.setItem(49,icon(Material.PAPER,"Cambiar comprador"));
            if(offset+36<keys.size())q.inventory.setItem(50,icon(Material.PAPER,"Siguiente"));
        }else if(kind.startsWith("peerdraft:")){
            if(!marketPresence(p)||stage!=ResidentEconomy.CLAIMED)return;
            String[] parts=kind.split(":");UUID buyerId=UUID.fromString(parts[1]);Player buyer=Bukkit.getPlayer(buyerId);String key=parts[2];
            if(!marketPresence(buyer)||!Housing.resources().contains(key))return;
            var draft=new MaterialExchange.Draft(buyerId,key,Integer.parseInt(parts[3]),Integer.parseInt(parts[4]),Integer.parseInt(parts[5]));q.tradeDraft=draft;
            q.tradePreview=materialExchange.quote(id,buyerId,key,draft.quantity(),draft.price());
            q.inventory.setItem(4,materialIcon(key,"Oferta a "+buyer.getName(),resourceLabel(key),"En mochila "+store.get(id,key),"Sin reserva ni pago hasta aceptación"));
            q.inventory.setItem(13,icon(Material.CHEST,"Cantidad "+draft.quantity(),"1–64 unidades"));
            q.inventory.setItem(23,icon(Material.GOLD_NUGGET,"Precio total "+draft.price()+" cr","No es precio por unidad"));
            for(var row:TRADE_QTY.entrySet())q.inventory.setItem(row.getKey(),icon(row.getValue()>0?Material.LIME_DYE:Material.RED_DYE,(row.getValue()>0?"+":"")+row.getValue()+" unidades"));
            for(var row:TRADE_PRICE.entrySet())q.inventory.setItem(row.getKey(),icon(row.getValue()>0?Material.LIME_DYE:Material.RED_DYE,(row.getValue()>0?"+":"")+row.getValue()+" cr al total"));
            q.inventory.setItem(31,icon(q.tradePreview!=null?Material.EMERALD:Material.BARRIER,"Resumen · "+draft.quantity()+" unidades / "+draft.price()+" cr",q.tradePreview!=null?"Saldo y capacidad suficientes":"Cantidad, saldo o espacio insuficiente"));
            q.inventory.setItem(40,icon(q.tradePreview!=null?Material.EMERALD:Material.BARRIER,"Enviar oferta","El comprador debe aceptar en 60 s activos"));
            q.inventory.setItem(49,icon(Material.PAPER,"Cancelar · volver a materiales"));
        }else if(kind.equals("peertrade")){
            if(!marketPresence(p))return;
            q.inventory.setItem(4,icon(Material.GOLD_NUGGET,"Mercado de residentes","Saldo "+economy.credits(id)+" cr · "+economy.used(id)+"/"+economy.capacity(id)+" espacios","Ofertas directas, no afectan stock NPC ni conceden XP"));
            int index=0;for(var offer:materialExchange.incoming(id,clock.tick())){
                var quote=offer.quote();Player seller=Bukkit.getPlayer(quote.seller());if(!marketPresence(seller))continue;
                int a=10+index,b=19+index;
                q.inventory.setItem(a,materialIcon(quote.key(),"Comprar "+quote.quantity()+" × "+resourceLabel(quote.key()),"De "+seller.getName(),quote.price()+" cr en total","Clic: aceptar y pagar · "+Math.max(0,(offer.expires()-clock.tick()+19)/20)+" s activos"));
                q.inventory.setItem(b,icon(Material.BARRIER,"Rechazar oferta de "+seller.getName()));q.tradeAccept.put(a,offer);q.tradeDecline.put(b,offer);index++;
            }
            var outgoing=materialExchange.outgoing(id,clock.tick());
            if(outgoing!=null){var qout=outgoing.quote();q.inventory.setItem(31,materialIcon(qout.key(),"Oferta enviada",qout.quantity()+" × "+resourceLabel(qout.key()),qout.price()+" cr · "+Math.max(0,(outgoing.expires()-clock.tick()+19)/20)+" s activos"));q.inventory.setItem(32,icon(Material.BARRIER,"Retirar mi oferta"));}
            q.inventory.setItem(38,icon(Material.EMERALD,"Crear oferta","Selecciona comprador, material, cantidad y precio"));
            q.inventory.setItem(39,icon(Material.BOOK,"Cómo ofrecer","/district tradeoffer jugador id cantidad precio_total","Los IDs aparecen en el inventario completo","1–64 unidades · 1–10000 cr · ambos presentes"));
            q.inventory.setItem(49,icon(Material.BARRIER,"Cerrar"));q.inventory.setItem(50,icon(Material.PAPER,"Actualizar ofertas"));
        }else if(kind.equals("market")){
            q.inventory.setItem(4,icon(Material.GOLD_NUGGET,"Nela · caja",economy.treasury()+" cr","Saldo personal "+economy.credits(id)));
            q.inventory.setItem(47,icon(Material.GOLD_INGOT,"Comercio entre residentes","Compra directa · conserva calidad y procedencia","Clic: ofertas"));
            q.civicSupply=civic.quote(id,clock.tick());q.inventory.setItem(45,materialOffer("guano_clean",q.civicSupply!=null,"Guano limpio · huerto vecinal","20 cr · solo escasez crítica y presupuesto","Ada recoge el nutriente en Nela"));
            q.inventory.setItem(46,icon(Material.COMPOSTER,"Limpieza del mercado","Encargos de sanidad"));
            q.inventory.setItem(43,icon(Material.RAW_IRON,"Mercado T2","Materiales por calidad y procedencia"));q.inventory.setItem(44,icon(Material.REDSTONE,"Mercado T3","Materiales industriales y sustrato"));
            int row=0;for(var m:ResidentEconomy.Material.values()){
                int start=10+row*9;Material icon=m.electronic?Material.REDSTONE:Material.RAW_IRON;
                q.inventory.setItem(start-1,materialIcon(m.key,m.label,"Stock "+economy.stock(m)+"/"+m.limit,"Compra NPC "+m.bid()+" / venta NPC "+m.ask()));
                int slot=start;
                for(boolean buy:new boolean[]{false,true})for(int qty:new int[]{1,3}){
                    boolean retail=buy;
                    var quote=economy.quote(id,m,buy,retail,qty);
                    q.inventory.setItem(slot,materialOffer(buy?m.bought():m.key,quote!=null,(buy?"Comprar ":"Vender original ")+qty,m.label,quote==null?"Sin requisitos":quote.total()+" cr"));
                    if(quote!=null)q.quotes.put(slot,quote);slot++;
                }
                var resold=economy.quote(id,m,false,true,1);
                q.inventory.setItem(slot,materialOffer(m.bought(),resold!=null,"Revender 1",m.label,resold==null?"Sin requisitos":resold.total()+" cr"));
                if(resold!=null)q.quotes.put(slot,resold);
                var procurement=economy.procurement(id,m,day(),clock.day());
                if(procurement!=null){
                    q.inventory.setItem(start+5,icon(Material.BOOK,"Pedido comercial",procurement.quantity()+" "+m.label,procurement.total()+" cr","Consume un cupo ordinario"));
                    q.procurements.put(start+5,procurement);
                }
                row++;
            }
            var hydraulic=utility.freight();q.pumpOrder=hydraulic.order(id,clock.tick());q.pumpFreightOffer=hydraulic.quote(id,clock.tick());q.pumpFreightLot=hydraulic.custody(id);
            if(economy.career(id)==ResidentEconomy.Career.TRADER)q.inventory.setItem(28,icon(q.pumpOrder!=null?Material.IRON_INGOT:Material.BARRIER,"Pedido hidráulico · "+PumpFreight.BROKER+" cr",hydraulic.status(clock.tick()),"2 CH + 1 EL del mercado · presupuesto de U02"));
            if(economy.career(id)==ResidentEconomy.Career.LOGISTICS){q.inventory.setItem(29,icon(q.pumpFreightOffer!=null||q.pumpFreightLot!=null?Material.CHEST:Material.BARRIER,"Recoger kit hidráulico · "+PumpFreight.COURIER+" cr",hydraulic.status(clock.tick()),"Entrega en U02 · mínimo 30 s · sin cupo"));if(q.pumpFreightLot!=null)q.inventory.setItem(30,icon(Material.BARRIER,"Devolver kit hidráulico","Sin salario · queda sellado en Nela"));}
            q.surplusOffer=economy.surplus().quote(id,clock.tick());q.surplusLot=economy.surplus().custody(id);
            q.inventory.setItem(42,icon(q.surplusOffer!=null||q.surplusLot!=null?Material.CHEST:Material.BARRIER,"Flete de excedentes a Aduana","8 CH selladas · "+(q.surplusLot!=null?q.surplusLot.wage():q.surplusOffer!=null?q.surplusOffer.wage():SurplusFreight.WAGE)+" cr · sin cupo",economy.surplus().status(clock.tick()),"Comprador exterior · no ocupa mochila"));
            if(q.surplusLot!=null)q.inventory.setItem(39,icon(Material.BARRIER,"Devolver lote de exportación","Sin salario · reintegra stock"));
            if(q.cargo==null){
                q.deliveryQty=economy.deliveryOffer(id,day());
                q.inventory.setItem(40,icon(q.deliveryQty>0?Material.PAPER:Material.BARRIER,"Transporte a Taro","Cantidad "+q.deliveryQty,"Salario "+(q.deliveryQty>0?20+5*q.deliveryQty:0)+" cr","Reserva real de mercancía y presupuesto"));
            }else{
                if(q.cargo.phase()==1)q.inventory.setItem(40,icon(Material.CHEST,"Recoger lote",q.cargo.quantity()+" CH","Caducidad: día "+q.cargo.deadline()/24000));
                q.inventory.setItem(41,icon(Material.BARRIER,q.cargo.phase()==1?"Cancelar reserva":"Devolver lote completo","Sin salario"));
            }
        }else if(kind.equals("inspection")){
            if(!workshopPresence(p)||q.mechanic==null||economy.career(id)!=Career.MECHANIC)return;
            q.inspection=economy.inspection(id,clock.tick());
            q.inventory.setItem(4,icon(Material.CRAFTING_TABLE,"Banco de diagnóstico",economy.inspectionStep(id)+"/3 verificaciones","Aciertos "+economy.inspectionHits(id)+" · XP adicional al liquidar"));
            if(q.inspection!=null){q.inventory.setItem(13,icon(Material.PAPER,"Diagnóstico "+(q.inspection.stage()+1),q.inspection.fault().clue));
                int slot=20;for(var option:q.inspection.options())q.inventory.setItem(slot++,icon(Material.IRON_NUGGET,option.label,"Selecciona una única respuesta"));}
            else q.inventory.setItem(13,icon(Material.BARRIER,"Sin verificación disponible","Espera preparación o vuelve al taller"));
            q.inventory.setItem(49,icon(Material.PAPER,"Volver al taller"));
        }else if(kind.equals("workshop")){
            q.workEl=economy.workshopComponents();q.workCash=economy.workshopCash();q.heldEl=economy.count(id,ResidentEconomy.Material.COMPONENT,false);
            q.inventory.setItem(4,icon(Material.LODESTONE,"Taro · taller","CH "+economy.workshopStock()+"/12 · EL "+q.workEl+"/6","Kits "+economy.workshopKits()+"/6","Caja libre "+q.workCash+" cr"));
            q.inventory.setItem(13,modelIcon(DistrictArt.wrench(),q.toolOwned?"Reparar llave":"Fabricar llave de desmontaje",q.toolOwned?"1 CH · hasta 40 usos":"2 CH · 80 usos","Necesaria para componentes T1"));
            if(q.cargo!=null&&q.cargo.phase()==2)q.inventory.setItem(40,icon(Material.CHEST,"Entregar lote",q.cargo.quantity()+" CH","Salario "+(20+5*q.cargo.quantity())+" cr"));
            if(q.mechanic==null){
                q.mechanicOffer=economy.mechanicOffer(id,day(),clock.tick());
                q.inventory.setItem(21,icon(q.mechanicOffer?Material.CRAFTING_TABLE:Material.BARRIER,"Orden de mecánica","2 CH + 1 EL del taller","1 kit · 14 cr · cupo ordinario"));
            }else{
                q.inventory.setItem(21,icon(Material.CRAFTING_TABLE,"Finalizar orden",clock.tick()>=q.mechanic.ready()?"Lista":"En preparación"));
                q.inventory.setItem(22,icon(Material.BARRIER,"Cancelar orden","Devuelve reservas"));
                if(economy.career(id)==Career.MECHANIC)q.inventory.setItem(46,icon(Material.COMPARATOR,"Inspección de precisión",economy.inspectionStep(id)+"/3 verificaciones · "+economy.inspectionHits(id)+" aciertos","Opcional · hasta 24 XP profesional al liquidar"));
            }
            q.inventory.setItem(42,icon(Material.IRON_PICKAXE,"Banco de recuperación avanzada","Fabricación y reparación"));
            q.gearOrder=equipment.order(id);
            for(int i=0;i<3;i++){var w=StreetEquipment.AVAILABLE.get(i);int slot=34+i;
                q.inventory.setItem(slot,modelIcon(DistrictArt.weapon(w),w.label,equipment.canOrder(id,w,clock.tick())?"Disponible":"Requisitos pendientes",w.scrap+" CH + "+w.electronics+" EL",equipment.fee(id,w)+" cr · encargo de banco"));q.gearOffers.put(slot,w);}
            q.inventory.setItem(37,icon(Material.REDSTONE,"Fabricar 6 cargas cinéticas","2 CH + 1 EL"));
            q.inventory.setItem(43,icon(Material.IRON_SWORD,"Catálogo tecnológico","Equipos T2–T4 y planos exclusivos"));
            q.inventory.setItem(44,icon(Material.REDSTONE,"Banco de firmware","Mejoras permanentes · Mecánica · equipo descargado"));
            q.cooperationQuote=cooperation.quote(id,IndustrialCooperation.Step.ASSEMBLE,clock.tick(),day());
            q.inventory.setItem(45,icon(q.cooperationQuote==null?Material.BARRIER:Material.CRAFTING_TABLE,"Proyecto industrial · ensamblar",cooperation.status(clock.tick()),"Mecánico R2 · 14 cr · un cupo","Produce 1 kit real tras la entrega de Rook"));
            if(q.gearOrder!=null){q.inventory.setItem(38,completionIcon(id,q,false));q.inventory.setItem(39,icon(Material.BARRIER,"Cancelar encargo de equipo"));if(economy.career(id)==Career.MECHANIC&&economy.rank(id)>=3)q.inventory.setItem(47,completionIcon(id,q,true));if(economy.career(id)==Career.MECHANIC)q.inventory.setItem(48,icon(Material.CHEST,"Selección manual de materiales","Elegir lotes, tier, calidad y procedencia"));}
            q.inventory.setItem(31,icon(q.workEl<2&&q.heldEl>0&&q.workCash>=18?Material.REDSTONE:Material.BARRIER,"Abastecer componente original","18 cr desde caja del taller","Solo déficit real"));
        }else if(kind.equals("food")){
            flushNeeds(id);
            q.inventory.setItem(4,icon(Material.COOKED_BEEF,"Ivo · comedor",canteen.rations()+" raciones · "+canteen.waterStock()+" aguas","Caja "+canteen.cash()+" cr","Hambre "+canteen.needs(id).hunger()+" · Sed "+canteen.needs(id).thirst()));
            int i=11;
            for(var type:Canteen.Purchase.values()){
                var quote=canteen.quote(id,type,clock.day());
                q.inventory.setItem(i,icon(type==Canteen.Purchase.RATION?Material.COOKED_BEEF:type==Canteen.Purchase.WATER?Material.POTION:Material.BREAD,
                    switch(type){case RATION->"Comer perrito sintético · 5 cr";case WATER->"Beber agua potable · 7 cr";case RELIEF->"Asistencia básica · 0 cr";case FRESH->"Plato fresco · 27 cr";},
                    quote==null?"Requisitos no satisfechos":(quote.food()?"Comida ":"")+(quote.drink()?"Agua":""),
                    quote!=null&&quote.drink()?(quote.returnBottle()?"Incluye botella vacía reutilizable":"Sin espacio · envase se descarta"):switch(type){case RATION->"+"+Canteen.RATION_NUTRITION+" hambre";case FRESH->"+"+Canteen.FRESH_NUTRITION+" hambre";case RELIEF->"+"+Canteen.RELIEF_NUTRITION+" hambre si incluye comida";case WATER->"+8 sed";}));
                if(quote!=null)q.meals.put(i,quote);i++;
            }
            q.packed=canteen.packedQuote(id,clock.tick(),false);
            q.inventory.setItem(20,materialOffer(Canteen.PACKED_KEY,q.packed!=null,"Ración sellada · 6 cr","Para llevar · +4 hambre","Hasta 2 en mochila al comprar · 2 raciones reservadas al comedor"));
            q.privatePrep=canteen.privateQuote(id,clock.tick(),false);
            q.inventory.setItem(21,materialOffer(Canteen.PACKED_KEY,q.privatePrep!=null,"Preparación privada · 2 raciones","Cocinero · 2 cuerpos de rata + 2 cr de servicio",canteen.privateStatus(clock.tick(),false),"Producto propio · puedes venderlo a residentes · sin XP ni cupo"));
            q.privateMixed=canteen.mixedQuote(id,clock.tick(),false);
            q.inventory.setItem(22,materialOffer(Canteen.PACKED_KEY,q.privateMixed!=null,"Preparación mixta · 4 raciones","2 cuerpos de rata + 2 remolachas de igual calidad + 2 cr",canteen.privateStatus(clock.tick(),false),q.privateMixed==null?"Sin ingredientes o mesa":"Consume calidad G"+q.privateMixed.grade(),"Producto para comercio · misma mesa · sin XP ni cupo"));
            q.rationSupply=canteen.rationSupply(id,clock.tick(),false);q.mealBarter=canteen.mealBarter(id,clock.tick(),false);
            q.fosaLot=canteen.dispatch().custody(id);q.inventory.setItem(29,icon(q.fosaLot!=null?Material.CHEST:Material.BARRIER,"Entregar lote cooperativo · 6 cr","4 raciones selladas · mínimo 30 s desde La Fosa","Requiere recepción de Ivo"));
            q.inventory.setItem(27,materialOffer(Canteen.PACKED_KEY,q.rationSupply!=null,"Abastecer comedor · 10 cr","Cocinero/comerciante · 2 raciones propias · solo bajo stock","Compra real desde caja del comedor · sin XP ni cupo"));
            q.inventory.setItem(28,icon(q.mealBarter==null?Material.BARRIER:Material.IRON_NUGGET,"Comer mediante trueque","1 chatarra original · consume 1 ración real","Solo sin 5 cr · máximo 2 por jornada"));
            q.kitStock=utility.packs();q.kitBalance=economy.credits(id);
            q.inventory.setItem(24,icon(Material.BEETROOT_SEEDS,"Kit básico de remolacha · 2 cr","Botella + semilla","Existencias "+q.kitStock));
            q.inventory.setItem(26,icon(Material.WHEAT_SEEDS,"Kit de grano · 2 cr","Botella + semilla","Existencias compartidas "+q.kitStock));
            q.civicRelief=civic.relief(id,clock.tick());q.inventory.setItem(42,icon(q.civicRelief==null?Material.BARRIER:Material.BEETROOT,"Asistencia vecinal","Huerto "+civic.stock()+"/4 · +2 hambre","Escasez · pocos créditos · una asistencia/día"));
            q.inventory.setItem(41,icon(Material.WHEAT,"Harina y pizza","Existencias harina "+pizza.flour()+"/12 · pizzas "+pizza.stock()+"/4"));
            for(int grade=1;grade<=3;grade++){var offer=utility.quote(id,grade);q.inventory.setItem(33+grade,icon(offer==null?Material.BARRIER:Material.BEETROOT,"Vender 3 remolachas · calidad "+grade,"Pago "+(3*(3+grade))+" cr"));if(offer!=null)q.freshSales.put(33+grade,offer);}
            q.ratSale=sewer.quote(id);
            q.ratLot=sewer.quote(id,3);q.inventory.setItem(25,icon(q.ratLot==null?Material.BARRIER:Material.RABBIT,"Vender tres cuerpos de rata",q.ratLot==null?"Comerciante R4 · Gestión de lotes":q.ratLot.total()+" cr"));
            q.freshOrder=utility.freshOrder(id,clock.tick(),day());q.inventory.setItem(40,icon(q.freshOrder==null?Material.BARRIER:Material.BEETROOT,"Preparar plato fresco","Cocinero R4 · Cocina de turno","2 cr · un cupo ordinario"));
            q.inventory.setItem(38,icon(Material.PHANTOM_MEMBRANE,"Fauna de U01","Mercado y preparación de murciélago"));
            q.inventory.setItem(39,icon(Material.COOKED_CHICKEN,"Brocheta de murciélago","42 cr · existencias "+biology.meals(),"Consumir aquí"));
            var batMeal=biology.quote(id,BiologicalCommerce.Deal.MEAL);if(batMeal!=null)q.bioQuotes.put(39,batMeal);
            var ratIcon=icon(q.ratSale==null?Material.BARRIER:Material.RABBIT,"Vender cuerpo de rata · 4 cr","Despensa "+sewer.pantry()+" · carne cruda "+sewer.raw());
            q.inventory.setItem(23,q.ratSale==null?ratIcon:DistrictArt.apply(ratIcon,DistrictArt.CUTTING_BOARD));
            q.kitchenOffer=canteen.offer(id,day(),clock.tick());
            var kitchenIcon=icon(q.kitchen!=null||q.kitchenOffer?Material.FURNACE:Material.BARRIER,q.kitchen==null?"Preparar dos raciones":"Finalizar pedido","2 proteínas del comedor · 4 cr","Un cupo ordinario",
                "Lotes de este medio turno "+canteen.batches(clock.tick())+"/"+Canteen.MAX_BATCHES,
                canteen.rations()<=Canteen.CRITICAL_RATIONS?"Escasez: lotes adicionales para cocineros · descanso 30 s":"Turno normal · 1 lote");
            q.inventory.setItem(30,q.kitchen!=null||q.kitchenOffer?DistrictArt.apply(kitchenIcon,DistrictArt.COOKING_POT):kitchenIcon);
            if(q.kitchen!=null)q.inventory.setItem(31,icon(Material.BARRIER,"Cancelar pedido"));
            q.nightOffer=nightSupply.quote(id,clock.tick(),day());q.nightLot=nightSupply.custody(id);
            q.inventory.setItem(43,icon(q.nightOffer==null?Material.BARRIER:Material.CHEST,"Reparto a La Fosa",nightSupply.status(clock.tick()),q.nightOffer==null?"Repartidor · 6 cr":q.nightOffer.rations()+" raciones + "+q.nightOffer.water()+" aguas · 6 cr","Recogida 12–18 · depósito 12–23 tras 45 s · Lio cubre urgencias desde 16:48"));
            if(q.nightLot!=null)q.inventory.setItem(44,icon(Material.BARRIER,"Devolver custodia al depósito","No paga · conserva mercancía sellada"));
        }else if(kind.equals("annexfood")){
            q.privatePrep=canteen.annexQuote(id,clock.tick());q.privateMixed=canteen.annexMixedQuote(id,clock.tick());
            q.inventory.setItem(4,icon(Material.SMOKER,"La Fosa · Cooperativa de producción",canteen.annexStatus(clock.tick()),"Bancos independientes · productos propios"));
            q.inventory.setItem(13,materialOffer(Canteen.PACKED_KEY,q.privatePrep!=null,"Preparar 2 raciones","2 cuerpos de rata + 2 cr · cocinero","30 s de limpieza · sin XP ni cupo"));
            q.inventory.setItem(14,materialOffer(Canteen.PACKED_KEY,q.privateMixed!=null,"Preparar 4 raciones mixtas","2 cuerpos de rata + 2 remolachas de igual calidad + 2 cr",q.privateMixed==null?"Faltan ingredientes o mesa":"Consume calidad G"+q.privateMixed.grade()));
            var dispatch=canteen.dispatch();q.fosaProducer=dispatch.producer(id,clock.tick());q.fosaOffer=dispatch.quote(id,clock.tick());q.fosaLot=dispatch.custody(id);
            q.inventory.setItem(22,materialOffer(Canteen.PACKED_KEY,q.fosaProducer!=null,"Consignar 4 raciones · 17 cr","Cocinero · demanda crítica de Ivo",dispatch.status(clock.tick()),"6 cr de transporte reservados"));
            q.inventory.setItem(31,icon(q.fosaOffer!=null?Material.CHEST:Material.BARRIER,"Recoger lote sellado · 6 cr","Repartidor · destino Ivo · un lote/día","Recogida 06–16:48 · entrega antes de 18"));
            if(q.fosaLot!=null)q.inventory.setItem(32,icon(Material.BARRIER,"Devolver lote","Sin pago · conserva alimento y salario reservado"));
        }else if(kind.equals("nightlocker")){
            var locker=canteen.locker();q.lockerDeposit=locker.deposit(id,clock.tick());q.lockerReturn=locker.reclaim(id,clock.tick());q.lockerSale=locker.quote(id,clock.tick());q.lockerBroker=locker.brokerQuote(id,clock.tick());
            q.inventory.setItem(4,icon(Material.DISPENSER,"Mercado · raciones nocturnas",locker.status(clock.tick()),"Existencias de comerciantes · sin reposición gratuita"));
            q.inventory.setItem(13,materialOffer(Canteen.PACKED_KEY,q.lockerSale!=null,"Comprar ración sellada · "+NightLocker.PRICE+" cr","Venta 23–06 · "+NightLocker.SELLER_PAY+" cr al propietario · 1 cr al comerciante gestor o mantenimiento"));
            if(economy.career(id)==ResidentEconomy.Career.TRADER||economy.career(id)==ResidentEconomy.Career.COOK)q.inventory.setItem(22,materialOffer(Canteen.PACKED_KEY,q.lockerDeposit!=null,"Depositar 2 raciones propias","06–18 · cobras solo si se venden · máximo un lote por día",economy.career(id)==ResidentEconomy.Career.COOK?"Necesita revisión de comerciante":"Venta propia directa"));
            if(economy.career(id)==ResidentEconomy.Career.TRADER)q.inventory.setItem(23,icon(q.lockerBroker!=null?Material.BOOK:Material.BARRIER,"Revisar lote de cocinero · 1 cr por venta","Sin adelantar dinero · valida 2 raciones propias de otro jugador","Una revisión diaria · solo cobras al vender"));
            if(locker.lot(id)>0)q.inventory.setItem(31,icon(q.lockerReturn!=null?Material.CHEST:Material.BARRIER,"Retirar tu lote restante · "+locker.lot(id),"06–18 · sin cobro ni comisión · requiere espacio"));
        }else if(kind.equals("southintake")){
            var south=utility.south();q.southScreen=south.screenQuote(id,clock.tick());q.southService=south.serviceQuote(id,clock.tick());
            q.inventory.setItem(4,icon(Material.WATER_BUCKET,"Captación pluvial · Drenaje Sur",south.status(clock.tick()),"Balsa independiente · agua sin tratar"));
            q.inventory.setItem(13,icon(south.left(clock.day())>0?Material.GLASS_BOTTLE:Material.BARRIER,"Recoger agua estancada","1 botella vacía · "+south.left(clock.day())+" disponibles","Tratar en U02 antes de consumir"));
            q.inventory.setItem(22,icon(q.southScreen!=null?Material.IRON_BARS:Material.BARRIER,"Suministrar rejilla · "+SouthIntake.SCREEN_PAY+" cr","2 CH originales · recolector/comerciante","Caja de filtración · solo demanda real"));
            q.inventory.setItem(31,icon(q.southService!=null?Material.PISTON:Material.BARRIER,"Abrir balsa · "+SouthIntake.LABOR+" cr","Mecánico · rejilla preparada durante 30 s","32 extracciones sin tratar · sin XP ni cupo"));
        }else if(kind.equals("water")){
            q.inventory.setItem(13,icon(Material.GLASS_BOTTLE,"Recoger agua estancada","1 botella vacía","Extracciones restantes "+utility.left(clock.day())+"/"+utility.drawCapacity(clock.day()),utility.pumpStatus(clock.tick())));
        }else if(kind.equals("filter")){
            q.filterFee=utility.fee();q.filterOperator=utility.currentOperator();
            q.inventory.setItem(13,icon(Material.POTION,"Tratar agua · "+q.filterFee+" cr","1 agua estancada → 1 potable",presentFilterOperator()==null?"Autoservicio":"Alquimista de turno · misma tarifa"));
            q.inventory.setItem(38,icon(utility.operatorEligible(id,clock.tick())||q.filterOperator!=null&&q.filterOperator.player().equals(id)?Material.BREWING_STAND:Material.BARRIER,"Turno de filtración","Alquimista formado · 1 cr por servicio de otro residente","Máximo 12 servicios remunerados · 5 min · presencia física","No se paga autoservicio, trueque ni falta de reserva pública",q.filterOperator==null?"Puesto libre":q.filterOperator.player().equals(id)?"Terminar mi turno":"Puesto ocupado"));
            q.filterBarter=utility.barterQuote(id,clock.day());
            q.inventory.setItem(37,icon(q.filterBarter==null?Material.BARRIER:Material.IRON_NUGGET,"Tratar agua mediante trueque","1 chatarra original + 1 agua estancada","Solo cuando no puedes pagar la tarifa · máximo 2 por jornada","Mismo desgaste del filtro · sin créditos ni XP"));
            q.inventory.setItem(32,icon(Material.WATER_BUCKET,"Proyecto del biofiltro",waterProject.status(clock.tick())));
            q.bottle=utility.bottleQuote(id);q.wasteOffer=utility.waste().quote(id,clock.tick());q.wasteClaim=utility.waste().claim(id);
            q.inventory.setItem(33,materialOffer("bottle",q.bottle!=null,"Recuperar recipiente reutilizable","1 chatarra original · sin coste monetario","Solo sin recipiente ni agua en mochila"));
            q.inventory.setItem(34,icon(q.wasteOffer!=null||q.wasteClaim!=null?Material.CHEST:Material.BARRIER,"Retirar residuo sellado · "+(q.wasteClaim!=null?q.wasteClaim.pay():utility.waste().wage())+" cr",utility.waste().status(id,clock.tick()),"Entrega en contenedor municipal · mínimo 30 s de tránsito","Una entrega por jornada · caja de filtración · sin XP ni cupo"));
            if(q.wasteClaim!=null)q.inventory.setItem(35,icon(Material.BARRIER,"Devolver lote de residuo","Conserva el residuo y reintegra salario reservado"));
            q.pumpFreightLot=utility.freight().custody(id);
            if(q.pumpFreightLot!=null)q.inventory.setItem(39,icon(Material.CHEST,"Entregar kit hidráulico · "+PumpFreight.COURIER+" cr",utility.freight().status(clock.tick()),"Recepción U02 · espera hueco de kit público"));
            q.pumpParts=utility.partsQuote(id,clock.tick());q.inventory.setItem(36,icon(q.pumpParts==null?Material.BARRIER:Material.CHEST,"Suministrar kit de bomba · 30 cr","Recolector o comerciante · 2 CH + 1 EL originales","Siguiente compra desde "+utility.partsTrigger(clock.day())+" extracciones · "+(utility.pumpKit()?"Kit sellado":"Sin kit público"),"10 cr de mano de obra quedan reservados"));
            q.pump=utility.pumpQuote(id,clock.tick(),day());
            q.inventory.setItem(31,icon(q.pump==null?Material.BARRIER:Material.PISTON,"Recambio hidráulico · reserva adicional",utility.pumpStatus(clock.tick()),utility.pumpKit()?"Mecánico · kit público sellado":"Mecánico · 2 CH + 1 EL originales",q.pump==null?"40 cr con piezas propias y cupo · kit público: 10 cr":q.pump.pay()+" cr · "+(q.pump.paidJob()?"1 cupo · XP":q.pump.publicKit()?"mano de obra · sin XP ni cupo":"solo materiales · sin XP ni cupo"),"+24 extracciones de agua estancada · máximo 4 ciclos/día"));
            q.inventory.setItem(4,icon(Material.BREWING_STAND,"Biofiltro","Cargas "+store.global("filter_charges")+"/24 · demanda "+store.global("filter_demand")+"/12","Presupuesto "+store.global("utility_cash")+" cr","Repuesto instalado: "+(utility.queuedGrade()==0?"ninguno":"G"+utility.queuedGrade()+" · cambio al agotar cargas")));
            int slot=20;for(int grade=1;grade<=3;grade++)for(boolean retail:new boolean[]{false,true}){
                var quote=utility.mediaQuote(id,grade,retail);
                q.inventory.setItem(slot,icon(quote==null?Material.BARRIER:Material.BROWN_MUSHROOM,"Suministrar sustrato "+grade+(retail?" comprado":" original"),dev.cyberspace.workshop.PaperDomainAccess.filterPrice(grade)+" cr · "+dev.cyberspace.workshop.PaperDomainAccess.filterCharges(grade)+" cargas"));
                if(quote!=null)q.mediaQuotes.put(slot,quote);slot++;
            }
        }else if(kind.equals("lab")){
            q.inventory.setItem(13,icon(Material.BREWING_STAND,"Formular suero T1","1 agua potable + 1 heces","Alquimista con práctica de filtración"));
            q.inventory.setItem(14,icon(Material.BREWING_STAND,"Formular 4 sueros T2","1 guano limpio + 1 agua tratada + 3 botellas","Alquimista formado · N6/R2"));
            for(int grade=1;grade<=3;grade++)q.inventory.setItem(14+grade,icon(Material.BREWING_STAND,"Formular "+(6+2*grade)+" sueros T3","1 sustrato calidad "+grade+" + 2 aguas tratadas + "+(4+2*grade)+" botellas","Alquimista formado · N15/R3"));
            q.inventory.setItem(22,icon(Material.BOOK,"Formación",Integer.bitCount(utility.training(id))+"/2"));
        }else if(kind.equals("grainfood")){
            q.inventory.setItem(4,icon(Material.BREAD,"Ivo · grano y harina","Harina "+pizza.flour()+"/12 · pizza "+pizza.stock()+"/4","Caja "+canteen.cash()+" cr"));
            int slot=10;for(int grade=1;grade<=3;grade++)for(int qty:new int[]{1,3}){
                var quote=utility.flourQuote(id,grade,qty);q.inventory.setItem(slot,icon(quote==null?Material.BARRIER:Material.WHEAT,"Vender "+qty+" harina · calidad "+grade,quote==null?"Sin demanda o requisitos":quote.total()+" cr"));if(quote!=null)q.flourQuotes.put(slot,quote);slot++;
            }
            q.pizzaJob=pizza.job(id);q.pizzaOffer=pizza.offer(id,clock.tick(),day());
            q.inventory.setItem(22,icon(q.pizzaOffer||q.pizzaJob!=null?Material.FURNACE:Material.BARRIER,q.pizzaJob==null?"Preparar pizza":"Completar pizza","2 proteínas + 1 harina · 3 cr","Ingredientes y salario reservados","Cocinero R2 · Selección de proteína"));
            if(q.pizzaJob!=null)q.inventory.setItem(23,icon(Material.BARRIER,"Cancelar pizza"));
            q.pizzaMeal=pizza.quote(id);q.inventory.setItem(24,icon(q.pizzaMeal==null?Material.BARRIER:Material.BREAD,"Consumir pizza · 15 cr","+7 hambre"));
            q.inventory.setItem(49,icon(Material.PAPER,"Volver a Ivo"));
        }else if(kind.equals("mill")){
            q.inventory.setItem(4,icon(Material.STONECUTTER,"Molino U02","2 granos → 1 harina · 1 grano reforzado → 2","Conserva calidad"));
            int slot=10;for(int grade=1;grade<=3;grade++)for(boolean fortified:new boolean[]{false,true})q.inventory.setItem(slot++,icon(Material.WHEAT,(fortified?"Moler reforzado":"Moler grano")+" · calidad "+grade));
        }else if(kind.startsWith("plot")){
            q.plotIndex=Integer.parseInt(kind.substring(4));q.plot=utility.plot(q.plotIndex);
            q.inventory.setItem(4,icon(Material.COMPOSTER,UtilityService.annex(q.plotIndex)?"Cultivo cooperativo · La Fosa":UtilityService.secure(q.plotIndex)?"Cultivo protegido · U02":"Cultivo expuesto · U02",UtilityService.annex(q.plotIndex)?"Cocinero/alquimista · invernadero cerrado":UtilityService.secure(q.plotIndex)?"Alquimista formado R2 · suero obligatorio":"Cosecha expuesta a fauna",utility.authorized(id,q.plotIndex)?"Acceso autorizado":"Sin acreditación"));
            if(q.plot==null){
                for(int nutrient=0;nutrient<=5;nutrient++){
                    String label=switch(nutrient){case 0->"Sin nutriente";case 1->"Suero T1";case 2->"Suero T2 · N6";case 3->"Suero T3 · N15";case 4->"Guano contaminado";default->"Guano limpio · N6";};
                    q.inventory.setItem(13+nutrient,icon(Material.BEETROOT_SEEDS,"Remolacha · "+label,"1 semilla + 1 agua tratada"));
                    q.inventory.setItem(22+nutrient,icon(Material.WHEAT_SEEDS,"Grano · "+label,"1 semilla de grano + 1 agua tratada"));
                }
            }else q.inventory.setItem(13,icon(q.plot.grain()?Material.WHEAT:Material.BEETROOT,"Cosechar "+q.plot.yield()+" · calidad "+q.plot.grade(),utility.owns(id,q.plotIndex,q.plot)?"Tu parcela":clock.tick()>=(long)q.plot.ready()+24000?"Cosecha abandonada":"Reserva del cultivador","Restan "+Math.max(0,(q.plot.ready()-clock.tick()+19)/20)+" s",q.plot.raided()?"Fauna consumió una unidad":"Sin daño de fauna"));
        }else if(kind.equals("salvage")||kind.equals("chemical")||kind.startsWith("guard:")){
            q.side=kind.equals("salvage")?Factions.Side.CHATARREROS:kind.equals("chemical")?Factions.Side.QUIMIOBARONES:Factions.Side.MILITECH;
            q.recruiter=q.side==Factions.Side.MILITECH?ResidentRoutine.Role.valueOf(kind.substring(6)):ResidentRoutine.service(kind);
            q.inventory.setItem(4,icon(Material.SHIELD,q.side.label,factions.standing(id,q.side)+" · "+factions.score(id,q.side), "Afiliación N8 + 60 puntos · una organización"));
            q.inventory.setItem(31,icon(factions.canJoin(id,q.side,clock.tick())?Material.EMERALD:Material.BARRIER,"Afiliarse"));
            q.inventory.setItem(32,icon(Material.PAPER,"Abandonar organización","Espera de 2 días activos"));
            if(q.side==Factions.Side.QUIMIOBARONES){q.inventory.setItem(23,icon(Material.ROTTEN_FLESH,"Materia biológica T3","Comercialización de muestras"));q.chemicalJob=chemistry.job(id);q.chemicalOffer=chemistry.offer(id,clock.tick(),day());q.chemicalQuantity=chemistry.batch(id,clock.tick());q.inventory.setItem(21,icon(q.chemicalJob!=null||q.chemicalOffer?Material.BREWING_STAND:Material.BARRIER,q.chemicalJob==null?"Preparar celda de esfuerzo":"Finalizar preparación",(q.chemicalJob==null?q.chemicalQuantity:q.chemicalJob.quantity())+" celdas · 3 cr/unidad","Materia prima "+chemistry.raw()+" · calibración "+chemistry.calibration()));if(q.chemicalJob!=null)q.inventory.setItem(22,icon(Material.BARRIER,"Cancelar encargo químico"));}
            int i=10;for(var deal:Factions.Deal.values())if(deal.side==q.side){
                var quote=factions.quote(id,deal,clock.tick());q.inventory.setItem(i,icon(quote==null?Material.BARRIER:Material.IRON_INGOT,deal.label,deal.quantity+" unidades · "+deal.pay+" cr","Stock "+factions.stock(deal)+" · caja "+factions.funds(q.side)));
                if(quote!=null)q.factionQuotes.put(i,quote);i++;
            }
        }else if(kind.startsWith("event:")){
            q.eventKind=UrbanServices.Kind.valueOf(kind.substring(6));var k=q.eventKind;
            q.eventOffer=urbanIntake(k)?urban.quote(id,k,clock.tick(),day()):null;
            q.priorityOrder=priorities.order(id);
            if(q.priorityOrder!=null&&q.priorityOrder.kind().site==k){var order=q.priorityOrder;q.inventory.setItem(22,icon(Material.GOLD_NUGGET,"Liquidar emergencia · "+order.kind().pay+" cr",order.kind().inputs(),"Cupo extraordinario · solo titular · demanda vigente"));}
            q.inventory.setItem(4,icon(Material.LODESTONE,k.label,k.area,urban.status(k,clock.tick()),ResidentRoutine.operator(k).label+" · "+(urbanStaff(k)?"En puesto":urban.emergency(k)?"Buzón de urgencia":"Fuera del puesto")));
            q.inventory.setItem(13,icon(q.eventOffer==null?Material.BARRIER:Material.PAPER,"Entregar suministro · "+k.pay+" cr",k.input,"Un cupo ordinario · una entrega mundial por día"));
            if(k==UrbanServices.Kind.INDUSTRY){q.cooperationQuote=urbanStaff(k)?cooperation.quote(id,IndustrialCooperation.Step.SUPPLY,clock.tick(),day()):null;q.inventory.setItem(31,icon(q.cooperationQuote==null?Material.BARRIER:Material.CHEST,"Proyecto industrial · aportar lote",cooperation.status(clock.tick()),"2 CH + 1 EL originales · 30 cr","Recolector o comerciante · un cupo · compra definitiva"));}
            if(k==UrbanServices.Kind.FOOD){
                flushNeeds(id);if(!bound)return;
                q.inventory.setItem(27,icon(Material.COOKED_BEEF,"The Night Kitchen · 18–23","Despensa local · "+canteen.nightRations()+" raciones · "+canteen.nightWater()+" aguas","Proteína "+canteen.nightProtein()+" · servicio básico nocturno"));
                boolean staffed=urbanStaff(k)&&Canteen.nightShift(clock.tick());
                int i=28;for(var type:List.of(Canteen.Purchase.RATION,Canteen.Purchase.WATER,Canteen.Purchase.RELIEF)){
                    var quote=staffed?canteen.nightQuote(id,type,clock.tick()):null;
                    q.inventory.setItem(i,icon(quote==null?Material.BARRIER:type==Canteen.Purchase.WATER?Material.POTION:Material.COOKED_BEEF,
                        switch(type){case RATION->"Ración · 5 cr · +4 hambre";case WATER->"Agua · 7 cr";case RELIEF->"Asistencia básica · 0 cr";default->throw new IllegalStateException();},
                        quote==null?"Sin servicio, stock o requisitos":(quote.food()?"Comida ":"")+(quote.drink()?"Agua":"")));
                    if(quote!=null)q.meals.put(i,quote);i++;
                }
                q.packed=staffed?canteen.packedQuote(id,clock.tick(),true):null;
                q.inventory.setItem(34,materialOffer(Canteen.PACKED_KEY,q.packed!=null,"Ración sellada · 6 cr","Despensa nocturna · para llevar · +4 hambre","Hasta 2 en mochila al comprar · 2 reservas para comer aquí"));
                q.privatePrep=staffed?canteen.privateQuote(id,clock.tick(),true):null;
                q.inventory.setItem(35,materialOffer(Canteen.PACKED_KEY,q.privatePrep!=null,"Preparación privada · 2 raciones","Cocinero · 2 cuerpos de rata + 2 cr",canteen.privateStatus(clock.tick(),true),"Producto propio · sin XP ni cupo"));
                q.privateMixed=staffed?canteen.mixedQuote(id,clock.tick(),true):null;
                q.inventory.setItem(36,materialOffer(Canteen.PACKED_KEY,q.privateMixed!=null,"Preparación mixta · 4 raciones","2 cuerpos de rata + 2 remolachas de igual calidad + 2 cr",canteen.privateStatus(clock.tick(),true),q.privateMixed==null?"Sin ingredientes o mesa":"Consume calidad G"+q.privateMixed.grade()));
                q.rationSupply=staffed?canteen.rationSupply(id,clock.tick(),true):null;q.mealBarter=staffed?canteen.mealBarter(id,clock.tick(),true):null;
                q.inventory.setItem(37,materialOffer(Canteen.PACKED_KEY,q.rationSupply!=null,"Abastecer despensa · 10 cr","2 raciones propias · cocinero/comerciante · solo bajo stock"));
                q.inventory.setItem(38,icon(q.mealBarter==null?Material.BARRIER:Material.IRON_NUGGET,"Comer mediante trueque","1 chatarra original · 1 ración real · máximo 2 por jornada"));
                q.kitchenOffer=staffed&&canteen.offer(id,day(),clock.tick());
                boolean nightJob=q.kitchen!=null&&Canteen.nightShift(q.kitchen.ready());
                q.inventory.setItem(31,icon(nightJob||q.kitchenOffer?Material.FURNACE:Material.BARRIER,nightJob?"Finalizar lote nocturno":"Preparar lote nocturno de emergencia","Cocinero · 2 proteínas · 4 cr · 1 cupo","Lotes "+canteen.batches(clock.tick())+"/"+Canteen.MAX_BATCHES));
                if(nightJob)q.inventory.setItem(32,icon(Material.BARRIER,"Cancelar lote nocturno"));
                q.nightLot=nightSupply.custody(id);
                q.inventory.setItem(33,icon(q.nightLot==null?Material.BARRIER:Material.CHEST,"Entregar lote municipal",nightSupply.status(clock.tick()),"6 cr · XP solo con cupo · solo titular"));
            }
        }else if(kind.equals("housing")){
            int home=housing.home(id),now=Housing.now();q.leaseDue=housing.due(id);
            q.inventory.setItem(4,icon(Material.CYAN_BED,"Vera · Los bloques",home==0?"Sin vivienda":Housing.unit(home).label(),"Entrada "+housing.entry(id)+" cr · renta "+housing.renewal()+" cr","Gracia: 3 días reales"));
            for(int unit=Housing.FIRST;unit<=Housing.LAST;unit++){
                int slot=9+unit-Housing.FIRST;var u=Housing.unit(unit);
                boolean vacant=builtHomes.contains(unit)&&housing.occupant(unit)==null;
                var offer=vacant?housing.quote(id,unit):null;
                q.inventory.setItem(slot,icon(offer==null?Material.GRAY_BED:Material.CYAN_BED,u.label(),unit==home?"Tu vivienda":vacant?"Libre":builtHomes.contains(unit)?"Ocupada":"Sin verificar",
                    "Entrada "+u.entrance().x()+", "+u.entrance().y()+", "+u.entrance().z(),offer==null?"No disponible":offer.price()+" cr"));
                if(offer!=null)q.leases.put(slot,offer);
            }
            q.inventory.setItem(31,icon(housing.canRenew(id,now)?Material.GOLD_NUGGET:Material.BARRIER,"Renovar · "+housing.renewal()+" cr",q.leaseDue==0?"Subsidio hasta N5 o sin vivienda":"Vencimiento en "+Math.max(0,(q.leaseDue-now+1439)/1440)+" días","15 días reales adicionales"));
        }else if(kind.startsWith("stash")){
            q.stashUnit=housing.home(id);
            if(!homeStorage(p,q.stashUnit))return;
            int i=0;var keys=Housing.resources();int offset=kind.equals("stash")?0:24*(Integer.parseInt(kind.substring(5))-1);
            for(String k:keys.subList(offset,Math.min(keys.size(),offset+24))){
                int a=i*2,b=a+1;
                q.inventory.setItem(a,materialIcon(k,"Guardar · "+resourceLabel(k),"Mochila "+housing.carried(id,k),"Hasta 64 unidades"));
                q.inventory.setItem(b,materialIcon(k,"Retirar · "+resourceLabel(k),"Stash "+housing.stored(id,k),"Hasta 64 unidades"));
                var deposit=housing.transferQuote(id,q.stashUnit,k,true,Housing.now());
                var withdraw=housing.transferQuote(id,q.stashUnit,k,false,Housing.now());
                if(deposit!=null)q.stashTransfers.put(a,deposit);if(withdraw!=null)q.stashTransfers.put(b,withdraw);i++;
            }
            if(offset>0)q.inventory.setItem(48,icon(Material.PAPER,"Página anterior"));
            if(offset+24<keys.size())q.inventory.setItem(50,icon(Material.PAPER,"Página siguiente"));
            q.inventory.setItem(49,icon(Material.CYAN_BED,"Stash "+Housing.unit(q.stashUnit).label(),housing.used(id)+"/27 espacios","Mochila "+economy.used(id)+"/"+economy.capacity(id)));
        }else if(kind.startsWith("clinicconsent:")){
            if(!clinicalPresence(p))return;
            String[] parts=kind.split(":");String part=parts[1];int page=Integer.parseInt(parts[2]),offset=page*36;
            var preview=clinic.quote(id,part,false,clock.tick());q.clinicalPreview=preview;
            if(preview==null){q.inventory.setItem(4,icon(Material.BARRIER,"Operación no disponible","Stock, saldo, capacidad o recarga insuficiente"));}
            else{
                var operators=qualifiedOperators(p,part);
                q.inventory.setItem(4,modelIcon(ImplantArt.model(part),Cyberware.find(part).orElseThrow().label(),preview.cost()+" cr · "+(preview.replace()?"Sustitución":"Instalación"),"Clic en matasanos: autorizar durante 30 s"));
                for(int j=offset;j<Math.min(offset+36,operators.size());j++){
                    Player operator=operators.get(j);int slot=9+j-offset;q.clinicalOperators.put(slot,operator.getUniqueId());
                    q.inventory.setItem(slot,icon(Material.PLAYER_HEAD,operator.getName(),"Acreditado · R"+economy.rank(operator.getUniqueId()),"Autorizar operación · "+preview.cost()+" cr"));
                }
                if(operators.isEmpty())q.inventory.setItem(22,icon(Material.BARRIER,"Sin matasanos cualificado presente","La intervención requiere cooperación real"));
                if(page>0)q.inventory.setItem(48,icon(Material.PAPER,"Anterior"));
                if(offset+36<operators.size())q.inventory.setItem(50,icon(Material.PAPER,"Siguiente"));
            }
            q.inventory.setItem(49,icon(Material.PAPER,"Cancelar · volver a clínica"));
        }else if(kind.equals("clinic")||kind.equals("profile")){
            var profile=clinic.profile(id);
            q.inventory.setItem(4,icon(Material.AMETHYST_SHARD,"Capacidad cyberware",profile.used()+"/"+Cyberware.CAPACITY,"Instalados "+profile.installed().size()));
            int i=10;
            for(String partId:Clinic.AVAILABLE){
                var part=Cyberware.find(partId).orElseThrow();
                boolean installed=profile.installed().containsValue(partId);
                var quote=clinic.quote(id,partId,installed,clock.tick());
                q.inventory.setItem(i,modelIcon(ImplantArt.model(partId),part.label(),installed?"Instalado":"Stock "+clinic.stock(partId),"Capacidad "+part.capacity(),part.tradeoff(),"ID "+partId,kind.equals("profile")?(installed&&partId.equals("eye_scrap")?"/cyberware scan":installed&&Clinic.advancedPart(partId)&&part.ability()!=Cyberware.Ability.NONE?"/cyberware pulse "+partId:"Operación en clínica"):quote==null?"Sin requisitos":(installed?"Retirar ":quote.replace()?"Sustituir ":"Instalar ")+quote.cost()+" cr",Clinic.advancedPart(partId)&&!installed?"Clic: elegir matasanos R4 especializado":clinic.neuralPart(partId)&&!installed?"Clic: elegir matasanos N"+(partId.equals("os_deck")?12:6)+"/R"+Clinic.activityTier(partId):""));
                if(quote!=null&&kind.equals("clinic")){
                    if(!installed&&clinic.needsOperator(partId))q.cooperativeImplants.put(i,quote);
                    else q.implants.put(i,quote);
                }i++;
            }
            if(kind.equals("clinic")){
                q.clinicalTraining=clinic.training(id);
                q.inventory.setItem(22,icon(Material.BOOK,"Matasanos · acreditación",Integer.bitCount(q.clinicalTraining)+"/2","Paciente: /cyberware consent <matasanos> <implante>","IDs en cada ficha · sustitución atómica"));
                if(economy.career(id)==Career.RIPPERDOC){
                    int j=24;for(String partId:List.of("arm_r1","eye_scrap")){
                        q.inventory.setItem(j,icon(Material.CRAFTING_TABLE,"Práctica "+partId,"2 CH originales + 1 EL original","Stock "+clinic.stock(partId)));
                        q.clinicalPractice.put(j,partId+":"+clinic.stock(partId));j++;
                    }
                    if(clinic.qualified(id)){
                        int ps=26;for(var perk:ClinicalSpecialization.Node.values()){q.clinicalPerks.put(ps,perk);q.inventory.setItem(ps++,icon(clinicalSpecialization.has(id,perk)?Material.ENCHANTED_BOOK:clinicalSpecialization.canUnlock(id,perk)?Material.BOOK:Material.BARRIER,perk.label,perk.description,"R"+perk.rank+" · puntos "+clinicalSpecialization.points(id)));}
                        int k=36;for(String partId:Clinic.AVAILABLE){
                            var recipe=clinic.advancedRecipe(partId);
                            q.inventory.setItem(k,icon(Material.CRAFTING_TABLE,"Abastecer "+partId,recipe!=null?"2 CH + 1 EL · T2+ "+recipe.advancedCH()+" CH / "+recipe.advancedEL()+" EL · R4 precisión":clinic.neuralPart(partId)?(partId.equals("os_deck")?"2 CH T2+ + 1 EL T2+ · N12/R3":"2 CH + 1 EL T2+ · N6/R2"):"2 CH + 1 EL originales",recipe!=null?recipe.pay()+" cr de caja clínica":clinic.procurementPay(partId)+" cr de caja clínica","XP profesional nominal "+Clinic.supplyXp(partId)+" · T"+Clinic.activityTier(partId)+" · stock "+clinic.stock(partId)+"/2"));
                            q.clinicalSupply.put(k,partId+":"+clinic.stock(partId));k++;
                        }
                    }
                }
            }
            if(kind.equals("clinic")&&p.hasPermission("district.admin")){
                q.workEl=economy.workshopComponents();q.workCash=economy.workshopStock();
                int j=30;for(String partId:Clinic.AVAILABLE){if(clinic.neuralPart(partId)||Clinic.advancedPart(partId))continue;
                    q.inventory.setItem(j,icon(Material.CRAFTING_TABLE,"Preparar "+Cyberware.find(partId).orElseThrow().label(),"2 CH + 1 EL del taller","Stock "+clinic.stock(partId)+"/2"));
                    // stock captured separately from player-facing text
                    q.fabrication.put(j,partId+":"+clinic.stock(partId));j++;
                }
            }
        }
        q.storyStage=campaign.stage();
        if(kind.equals("market")||kind.equals("workshop")||kind.equals("filter")||kind.equals("mara")){
            q.inventory.setItem(50,icon(Material.WRITABLE_BOOK,campaign.title(),campaign.progress()));
            if(q.storyStage==DistrictCampaign.Stage.SURVEY&&!kind.equals("mara"))q.inventory.setItem(51,icon(Material.PAPER,"Registrar informe"));
            if(q.storyStage==DistrictCampaign.Stage.NETWORK&&kind.equals("mara"))q.inventory.setItem(51,icon(Material.BOOK,"Registrar servicio profesional realizado"));
            if(q.storyStage==DistrictCampaign.Stage.RELAY){
                if(kind.equals("market")){q.inventory.setItem(51,icon(Material.CHEST,"Depositar lote · 2 CH + 1 EL originales"));q.inventory.setItem(52,icon(Material.PAPER,"Recoger custodia del lote","3 minutos activos"));q.storyCustody=campaign.custody(id);if(q.storyCustody>0)q.inventory.setItem(53,icon(Material.BARRIER,"Devolver lote sellado","Libera custodia sin perder materiales"));}
                if(kind.equals("workshop"))q.inventory.setItem(51,icon(Material.CHEST,"Entregar lote de calibración"));
                if(kind.equals("filter"))q.inventory.setItem(51,icon(Material.REDSTONE,"Instalar reserva de calibración"));
            }
            if(q.storyStage==DistrictCampaign.Stage.PACT&&kind.equals("mara")){q.inventory.setItem(51,icon(Material.PAPER,"Votar pacto vecinal"));q.inventory.setItem(52,icon(Material.PAPER,"Votar custodia comercial"));}
        }
        p.openInventory(q.inventory);
    }
    @EventHandler public void heldChange(PlayerItemHeldEvent e){if(e.getPlayer().getWorld()==world&&e.getNewSlot()!=e.getPreviousSlot())release(e.getPlayer().getUniqueId());}
    @EventHandler public void interact(PlayerInteractEvent e){
        if(e.getPlayer().getWorld()==world&&e.getHand()==EquipmentSlot.HAND&&e.getAction()==org.bukkit.event.block.Action.RIGHT_CLICK_AIR&&admitted(e.getPlayer())&&presentation.visibleWeapon(e.getPlayer())){
            e.setCancelled(true);Player p=e.getPlayer();UUID id=p.getUniqueId();var w=equipment.equipped(id);
            if(w!=null&&!w.melee()&&combatArea(p)&&!recovery.containsKey(id)&&!advancedJobs.containsKey(id)&&!wildlifeActors.busy(id))combatCommand(p,p.isSneaking()?"reload":"fire");return;
        }
        if(e.getPlayer().getWorld()!=world||e.getAction()!=org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK)return;
        if(e.getHand()!=EquipmentSlot.HAND){e.setCancelled(true);return;}
        Block b=e.getClickedBlock();if(b==null)return;e.setCancelled(true);
        Player p=e.getPlayer();if(!admitted(p))return;
        int[] pos={b.getX(),b.getY(),b.getZ()};
        if(!visible(p,pos))return;
        for(var site:RelayCommons.Site.values())if(Arrays.equals(pos,site.pos())&&b.getType()==(site==RelayCommons.Site.BOARD?Material.LECTERN:Material.LODESTONE)){open(p,"relaycommons:"+site.name());return;}
        if(b.getType()==Material.LECTERN&&Arrays.equals(pos,new int[]{46,70,25})){open(p,"waterarchive");return;}
        if(b.getType()==Material.LECTERN&&Arrays.equals(pos,new int[]{46,75,25})){open(p,"watercontrol");return;}
        if(b.getType()==Material.LODESTONE&&(Arrays.equals(pos,BlackwaterBoss.NORTH)||Arrays.equals(pos,BlackwaterBoss.SOUTH))){if(containment.permitted(p.getUniqueId()))open(p,Arrays.equals(pos,BlackwaterBoss.NORTH)?"bwvalve:NORTH":"bwvalve:SOUTH");return;}
        if(b.getType()==Material.LODESTONE&&(Arrays.equals(pos,ContainmentOperation.START)||Arrays.equals(pos,ContainmentOperation.CONTROL))){
            if(containment.permitted(p.getUniqueId()))open(p,Arrays.equals(pos,ContainmentOperation.START)?"containment:start":"containment:control");return;
        }
        if(Arrays.equals(pos,WaterCooperation.DEPOT)&&b.getType()==Material.LODESTONE){open(p,"waterproject:depot");return;}
        if(Arrays.equals(pos,WaterCooperation.INSPECTION)&&p.isSneaking()&&b.getType()==Material.LODESTONE){open(p,"waterproject:inspection");return;}
        for(var k:Sanitation.Kind.values())if(Arrays.equals(pos,k.pos())&&b.getType()==Material.COMPOSTER){
            if(!p.getInventory().getItemInMainHand().getType().isAir()||recovery.containsKey(p.getUniqueId())||advancedJobs.containsKey(p.getUniqueId())||wildlifeActors.busy(p.getUniqueId())){msg(p,"Necesitas mano vacía y no estar extrayendo");return;}
            if(p.isSneaking()){open(p,"disposal:"+k.name()+":0");return;}
            try{clock.flush();var waste=utility.waste().claim(p.getUniqueId());if(k==Sanitation.Kind.INCIDENT&&waste!=null){boolean ok=utility.waste().deliver(p.getUniqueId(),waste,clock.tick());msg(p,ok?"Residuo del biofiltro entregado · "+waste.pay()+" cr":"Custodia aún no entregable");return;}boolean ok=sanitation.collect(p.getUniqueId(),k,clock.tick(),day());msg(p,ok?"Residuo retirado · +"+k.pay+" cr · quedan "+sanitation.job(k).left():"Sin encargo válido o espacio");}catch(IOException ex){bound=false;getLogger().severe("ND_PAPER_CLEANUP_HALTED");}return;
        }
        if(b.getType()==Material.LODESTONE){
            UrbanServices.Kind old=Arrays.equals(pos,new int[]{50,65,16})?UrbanServices.Kind.WATER:Arrays.equals(pos,new int[]{50,65,184})?UrbanServices.Kind.INDUSTRY:Arrays.equals(pos,new int[]{-28,65,96})?UrbanServices.Kind.FOOD:null;
            if(old!=null){wayfinding.select(p,switch(old){case WATER->DistrictWayfinding.Destination.WATER;case INDUSTRY->DistrictWayfinding.Destination.INDUSTRY;case FOOD->DistrictWayfinding.Destination.FOOD;});msg(p,"Servicio trasladado · "+old.area+" · seguimiento activado");return;}
        }
        for(var k:UrbanServices.Kind.values())if(Arrays.equals(pos,k.pos())&&b.getType()==Material.LODESTONE){open(p,"event:"+k.name());return;}
        if(Arrays.equals(pos,MARKET)){service(p,"market");return;}
        if(Arrays.equals(pos,TRAUMA)&&b.getType()==Material.LECTERN){open(p,"trauma");return;}
        if(Arrays.equals(pos,CLINIC)&&b.getType()==Material.SMITHING_TABLE){service(p,"clinic");return;}
        if(Arrays.equals(pos,FOOD)&&b.getType()==Material.HAY_BLOCK){service(p,"food");return;}
        if(Arrays.equals(pos,Canteen.ANNEX_BENCH)&&b.getType()==Material.SMOKER){open(p,"annexfood");return;}
        if(Arrays.equals(pos,NightSupply.RECEIVER)&&b.getType()==Material.BARREL){
            try{clock.flush();var lot=nightSupply.custody(p.getUniqueId());boolean ok=nightSupply.deliver(p.getUniqueId(),lot,clock.tick(),day());msg(p,ok?"Lote recibido en depósito · +6 cr":"Depósito municipal · recoge en Ivo 12–18, entrega 12–23 tras 45 s de tránsito");}catch(IOException ex){bound=false;getLogger().severe("ND_PAPER_NIGHT_RECEIPT_HALTED");}return;
        }
        if(Arrays.equals(pos,NightLocker.TERMINAL)&&b.getType()==Material.DISPENSER){open(p,"nightlocker");return;}
        if(Arrays.equals(pos,SouthIntake.TERMINAL)&&b.getType()==Material.WATER_CAULDRON){open(p,"southintake");return;}
        if(Arrays.equals(pos,WATER)&&b.getType()==Material.WATER_CAULDRON){open(p,"water");return;}
        if(Arrays.equals(pos,FILTER)&&b.getType()==Material.BLAST_FURNACE){open(p,"filter");return;}
        if(Arrays.equals(pos,LAB)&&b.getType()==Material.BREWING_STAND){open(p,"lab");return;}
        if(pos[0]==CivicGarden.PLOT.x()&&pos[1]==CivicGarden.PLOT.y()&&pos[2]==CivicGarden.PLOT.z()&&b.getType()==Material.COMPOSTER){var crop=civic.crop();msg(p,"Huerto vecinal · "+(crop==null?"Sin cultivo":"Cosecha "+crop.yield()+" · "+Math.max(0,(crop.ready()-clock.tick()+19)/20)+" s")+" · Ada gestiona el suministro");return;}
        if(Arrays.equals(pos,MILL)&&b.getType()==Material.STONECUTTER){open(p,"mill");return;}
        for(int i=0;i<PLOTS.length;i++)if(Arrays.equals(pos,PLOTS[i])&&b.getType()==Material.COMPOSTER){open(p,"plot"+i);return;}
        if(Arrays.equals(pos,WORKSHOP)&&b.getType()==Material.OAK_SIGN){service(p,"workshop");return;}
        if(Arrays.equals(pos,MARA)){service(p,"mara");return;}
        if(Arrays.equals(pos,VERA)&&b.getType()==Material.LODESTONE){service(p,"housing");return;}
        for(int unit=Housing.FIRST;unit<=Housing.LAST;unit++)if(Arrays.equals(pos,Housing.unit(unit).storage().coords())){if(homeStorage(p,unit))open(p,"stash");else msg(p,"Almacenamiento privado");return;}
        for(var d:AdvancedRecovery.Deposit.values())if(Arrays.equals(pos,d.pos())&&b.getType()==advancedMarker(d)){beginAdvanced(p,d);return;}
        for(Node n:NODES)if(Arrays.equals(pos,n.pos)&&b.getType()==n.marker){begin(p,n);return;}
    }
    private void precisionFeedback(){
        long now=world.getGameTime();for(var row:advancedJobs.entrySet()){
            Player p=Bukkit.getPlayer(row.getKey());AdvancedJob j=row.getValue();
            if(admitted(p)&&now<j.deadline&&visible(p,j.deposit.pos())&&p.getInventory().getHeldItemSlot()==j.slot&&presentation.hand(p,PresentationPolicy.ADVANCED))
                msg(p,j.deposit.label+" · "+((j.deadline-now+19)/20)+" s · "+j.timing.hint(now));
        }
    }
    private void beginAdvanced(Player p,AdvancedRecovery.Deposit d){
        UUID id=p.getUniqueId();String key="advanced."+d.name();
        AdvancedJob existing=advancedJobs.get(id);
        if(existing!=null&&existing.deposit==d){if(admitted(p)&&presentation.hand(p,PresentationPolicy.ADVANCED)&&p.getInventory().getHeldItemSlot()==existing.slot&&advanced.canHarvest(id,d,System.currentTimeMillis())&&id.equals(reserved.get(key))&&world.getGameTime()<existing.deadline){var attempt=existing.timing.attempt(world.getGameTime());if(attempt!=ExtractionTiming.Attempt.IGNORED){p.swingMainHand();msg(p,attempt==ExtractionTiming.Attempt.HIT?"Corte preciso · "+existing.timing.hits()+"/3":"Corte fuera de tiempo · oportunidad consumida");}}return;}
        if(recovery.containsKey(id)||advancedJobs.containsKey(id)||wildlifeActors.busy(id)||reserved.containsKey(key)||!presentation.hand(p,PresentationPolicy.ADVANCED)||!advanced.canHarvest(id,d,System.currentTimeMillis())){msg(p,"Requiere depósito disponible, nivel/rango, herramienta exacta y permiso territorial");return;}
        int duration=Math.max((d.ticks+1)/2,(int)Math.ceil(d.ticks*(100-d.tool.tier*10)/100.0/(1+clinic.profile(id).stat(Cyberware.Stat.WORK_SPEED))));
        duration=professions.recoveryTicks(id,talents.extraction(id,duration,d.family.equals("component")));
        duration=Math.max(80,duration);long start=world.getGameTime();
        reserved.put(key,id);advancedJobs.put(id,new AdvancedJob(d,start+duration,p.getInventory().getHeldItemSlot(),new ExtractionTiming(start,duration,java.util.concurrent.ThreadLocalRandom.current().nextInt(),d.tier)));msg(p,"Extrayendo "+d.label+" · pulsa al ver ¡AHORA!");
    }
    private void begin(Player p,Node n){
        UUID id=p.getUniqueId();
        if(recovery.containsKey(id)||advancedJobs.containsKey(id)||wildlifeActors.busy(id)||reserved.containsKey(n.id)){msg(p,"Extracción ocupada");return;}
        long now=System.currentTimeMillis();
        if(economy.due(n.id)>now){msg(p,"Depósito en recuperación");return;}
        if(!presentation.hand(p,PresentationPolicy.BASIC)){msg(p,"Selecciona la llave de desmontaje o la mano vacía");return;}
        boolean tool=economy.wrenchEquipped(id);
        if(n.material.electronic&&!tool){msg(p,"Necesitas una llave de desmontaje equipada. Taro: 37 / 107");return;}
        int duration=tool?(n.duration*90+99)/100:n.duration;
        duration=Math.max((n.duration+1)/2,(int)Math.ceil(duration/(1+clinic.profile(id).stat(Cyberware.Stat.WORK_SPEED))));
        duration=professions.recoveryTicks(id,talents.extraction(id,duration,n.material.electronic));
        reserved.put(n.id,id);recovery.put(id,new Recovery(n,world.getGameTime()+duration,p.getInventory().getHeldItemSlot(),tool));
        msg(p,"Recuperando "+n.material.label+"…");
    }
    private void release(UUID p){focusStates.remove(p);neuralLocks.remove(p);if(wildlifeActors!=null)wildlifeActors.release(p);Recovery r=recovery.remove(p);if(r!=null)reserved.remove(r.node.id,p);AdvancedJob a=advancedJobs.remove(p);if(a!=null)reserved.remove("advanced."+a.deposit.name(),p);}
    private void flushNeeds(UUID id){
        int[] batch=needsBatch.get(id);
        if(batch!=null&&batch[0]>0)try{canteen.advance(id,batch[0],batch[1]);needsBatch.remove(id);}
        catch(IOException ex){bound=false;getLogger().severe("ND_PAPER_NEEDS_HALTED");}
    }
    private void flushNeedsGroup(Collection<UUID> ids)throws IOException{
        Map<UUID,Canteen.Elapsed> group=new LinkedHashMap<>();
        for(UUID id:ids){
            int[] batch=needsBatch.get(id);if(batch==null||batch[0]<=0)continue;
            group.put(id,new Canteen.Elapsed(batch[0],batch[1]));
            if(group.size()==400){canteen.advanceAll(group);group.keySet().forEach(needsBatch::remove);group.clear();}
        }
        if(!group.isEmpty()){canteen.advanceAll(group);group.keySet().forEach(needsBatch::remove);}
    }
    private double maxHealth(Player p){var a=p.getAttribute(org.bukkit.attribute.Attribute.GENERIC_MAX_HEALTH);return a==null?20:a.getValue();}
    private void applyNeeds(Player p){
        var state=canteen.needs(p.getUniqueId());
        p.setFoodLevel(state.hunger());p.setSaturation(0);
        if(state.thirst()<=3)p.setSprinting(false);
        UUID id=p.getUniqueId();var cargo=economy.delivery(id);
        double speed=clinic.profile(id).stat(Cyberware.Stat.MOVE_SPEED)+talents.mobility(id,cargo!=null&&cargo.phase()==2,p.isSprinting())+(clinic.active(id,Cyberware.Ability.RUSH,clock.tick())?.20:0);
        p.setWalkSpeed((float)(.2*(1+speed)*(state.thirst()<=3?.75:1)*(trauma.injured(id,clock.tick())?.85:1)));
    }
    private void depositVisuals(List<Player> present){
        long now=System.currentTimeMillis();List<DepositDisplays.Entry> entries=new ArrayList<>();
        for(Node node:NODES)if(loaded(node.pos)&&block(node.pos).getType()==node.marker){
            entries.add(new DepositDisplays.Entry(node.id,location(node.pos),node.material.label,node.material.electronic?DepositDisplays.EL1:DepositDisplays.SCRAP1,
                DepositState.view(1,reserved.containsKey(node.id),economy.due(node.id),now),-1));
        }
        for(var d:AdvancedRecovery.Deposit.values())if(loaded(d.pos())&&block(d.pos()).getType()==advancedMarker(d)){
            String key="advanced."+d.name();int stock=advanced.stock(d),model=switch(d){case CH2->DepositDisplays.SCRAP2;case CH3->DepositDisplays.SCRAP3;case EL2->DepositDisplays.EL2;case EL3->DepositDisplays.EL3;case SUB3->DepositDisplays.SUB3;};
            entries.add(new DepositDisplays.Entry(key,location(d.pos()),d.label,model,DepositState.view(stock,reserved.containsKey(key),advanced.due(d),now),stock));
        }
        depositDisplays.sync(entries,present);
    }
    private boolean cleanupPhysical(Sanitation.Kind k){return loaded(k.pos())&&block(k.pos()).getType()==Material.COMPOSTER;}
    private void cleanupTick()throws IOException{
        sanitation.monitor(clock.tick(),clock.workHours()&&residents.staffed(ResidentRoutine.Role.NELA),cleanupPhysical(Sanitation.Kind.MARKET),cleanupPhysical(Sanitation.Kind.INCIDENT));
        for(var k:Sanitation.Kind.values())if(cleanupPhysical(k)){Block b=block(k.pos());if(b.getBlockData() instanceof org.bukkit.block.data.Levelled fill){int left=sanitation.job(k).left();if(fill.getLevel()!=left){fill.setLevel(left);b.setBlockData(fill,false);}}}
    }
    private void discoveryTick(List<Player> present)throws IOException{
        Set<UUID> eligible=new HashSet<>();
        for(Player p:present){
            UUID id=p.getUniqueId();eligible.add(id);var pos=p.getLocation();DistrictDiscovery.Landmark found=null;
            for(var l:DistrictDiscovery.Landmark.values())if(l.near(pos.getX(),pos.getY(),pos.getZ())&&!discovery.known(id,l)&&discovery.permitted(id,l)&&walkable(l.pos())&&visible(p,l.pos())){found=l;break;}
            if(found!=null)clock.flush();
            var result=discovery.observe(id,found,clock.tick());
            if(result!=null)p.showTitle(net.kyori.adventure.title.Title.title(Component.text(result.landmark().label),Component.text("Lugar descubierto · +"+result.xp()+" XP"),net.kyori.adventure.title.Title.Times.times(java.time.Duration.ofMillis(200),java.time.Duration.ofSeconds(3),java.time.Duration.ofMillis(500))));
        }
        discovery.retain(eligible);
    }
    private void relayLights(){
        boolean lit=relayCommons.powered(clock.tick());
        for(int[] p:new int[][]{{103,69,36},{104,69,36},{119,69,44},{93,90,55}})if(loaded(p)){
            Block b=block(p);if(b.getType()==Material.REDSTONE_LAMP&&b.getBlockData() instanceof org.bukkit.block.data.Lightable lamp&&lamp.isLit()!=lit){lamp.setLit(lit);b.setBlockData(lamp,false);}
        }
    }
    private void tick(){
        wayfinding.tick(this::admitted);
        if(presentation!=null)for(Player p:Bukkit.getOnlinePlayers())presentation.sync(p);
        if(!Bukkit.getServer().hasWhitelist()){
            bound=false;if(physicalAudit!=null)physicalAudit.invalidate();
        }
        packTimeouts();
        if(!active||!bound){
            // Release transient claims immediately and prevent vanilla play while the ledger is suspended.
            for(Player p:List.copyOf(Bukkit.getOnlinePlayers()))if(!p.hasPermission("district.admin")){
                release(p.getUniqueId());p.kick(Component.text("Distrito en mantenimiento · vuelve después de la auditoría."));
            }
            recovery.clear();advancedJobs.clear();reserved.clear();
            if(clinic!=null)clinic.expire(0,id->false);
            if(discovery!=null)discovery.clear();focusStates.clear();neuralLocks.clear();if(equipmentExchange!=null)equipmentExchange.clear();if(materialExchange!=null)materialExchange.clear();if(residents!=null)residents.close();if(crops!=null)crops.close();if(depositDisplays!=null)depositDisplays.close();if(implantDisplays!=null)implantDisplays.close();if(sewerActors!=null)sewerActors.close();if(wildlifeActors!=null)wildlifeActors.close();if(blackwaterActor!=null)blackwaterActor.close();if(interventionActors!=null)interventionActors.close();return;}
        try{
            for(Player p:Bukkit.getOnlinePlayers())if(!arriveTrauma(p)&&!securityReturn(p)&&!housingReturn(p))territorialReturn(p);
            if(!bound)return;
            clinic.expire(clock.tick(),id->clinicalPresence(Bukkit.getPlayer(id)));
            equipmentExchange.expire(clock.tick(),id->workshopPresence(Bukkit.getPlayer(id)));
            materialExchange.expire(clock.tick(),id->marketPresence(Bukkit.getPlayer(id)));
            housingTicks+=10;if(housingTicks>=100){housingTicks=0;housingSweep();}
            var present=world.getPlayers().stream().filter(this::admitted).toList();
            if(clock.tick()%20==0||present.isEmpty())depositVisuals(present);
            if(present.isEmpty()){discovery.clear();focusStates.clear();neuralLocks.clear();residents.close();sewerActors.close();wildlifeActors.close();blackwaterActor.close();interventionActors.close();crops.close();}
            if(!present.isEmpty()){
                clock.advance(10);
                for(Player player:present){trackNeural(player);trackFocus(player);}
                Set<UUID> presentIds=new HashSet<>();for(Player p:present)presentIds.add(p.getUniqueId());
                focusStates.keySet().retainAll(presentIds);
                neuralLocks.keySet().retainAll(presentIds);
                if(clock.tick()%20==0){discoveryTick(present);relayLights();residents.tick(clock,present);crops.tick(clock.tick(),present);}
                if(clock.tick()%100==0){if(campaign.stage()==DistrictCampaign.Stage.RELAY){clock.flush();campaign.expire(clock.tick());}if(residents.staffed(ResidentRoutine.Role.BRONCE)){clock.flush();factions.processSalvage(clock.tick());}economy.expire(clock.tick());economy.surplus().expire(clock.tick());utility.freight().expire(clock.tick());utility.waste().expire(clock.tick());utility.expireOperator(clock.tick());var operator=utility.currentOperator();if(operator!=null&&presentFilterOperator()==null){clock.flush();utility.releaseOperator(operator.player(),operator);}priorities.monitor(clock.tick());interventions.monitor(clock.tick());cleanupTick();waterProject.expire(clock.tick());nightSupply.expire(clock.tick());canteen.dispatch().expire(clock.tick());containment.expire(clock.tick());canteen.expire(clock.tick());pizza.expire(clock.tick());chemistry.expire(clock.tick());equipment.expire(clock.tick());if(residents.staffed(ResidentRoutine.Role.SELENE)&&clock.hour()>=9&&clock.hour()<12){clock.flush();chemistry.prepare(clock.tick());}if(clock.workHours()&&residents.staffed(ResidentRoutine.Role.IVO)){if(!biology.process(clock.tick()))sewer.process(clock.tick());if(clock.hour()>=15)utility.prepareFresh(clock.tick());if(canteen.civilianCookDue(clock.tick())){clock.flush();canteen.civilianCook(clock.tick());}}
                    else if(Canteen.nightShift(clock.tick())&&residents.staffed(ResidentRoutine.Role.NIGHT_COOK)){clock.flush();sewer.processNight(clock.tick());canteen.civilianCook(clock.tick());}}
                interventionActors.tick(clock.tick(),present);blackwaterActor.tick(clock.tick(),present,p->!trauma.grace(p.getUniqueId(),clock.tick()));
                if(clock.tick()%20==0){sewerActors.tick(clock.tick(),this::admitted);for(int i=0;i<2;i++)if(sewerActors.nearPlot(location(PLOTS[i])))utility.raid(i,clock.tick());wildlifeActors.tick(clock.tick(),day(),this::admitted,a->presentation.hand(a,PresentationPolicy.ADVANCED),a->admitted(a)&&!trauma.grace(a.getUniqueId(),clock.tick()));}
                if(clock.hour()>=20&&store.global("trauma_import_day")<=clock.day()){clock.flush();trauma.restock(clock.day());}
                if(clock.hour()>=20&&canteen.restockDue(clock.day())){clock.flush();canteen.restock(clock.day());}
                if(clock.hour()>=20&&store.global("sample_export_day")<=clock.day()){clock.flush();biology.exportSamples(clock.day());}
                if(clock.hour()>=20&&store.global("chemical_import_day")<=clock.day()){clock.flush();chemistry.night(clock.day());}
                if(clock.hour()>=20&&store.global("salvage_export_day")<=clock.day()){clock.flush();factions.exportSalvage(clock.day());}
                if(clock.hour()>=20&&utility.restockDue(clock.day())){clock.flush();utility.restock(clock.day());}
                // Night exports use the same bounded treasury and actual stock, once per active district day.
                if(clock.hour()>=20&&store.global("advanced_export_day")<=clock.day()){clock.flush();advancedMarket.export(clock.day());}
                if(clock.hour()>=20&&economy.nightDue(clock.day())){clock.flush();economy.export(clock.day());}

            }
            survivalTicks+=10;
            if(survivalTicks>=20){survivalTicks=0;
                List<Player> survival=world.getPlayers().stream().filter(this::admitted).toList();
                List<UUID> dueNeeds=new ArrayList<>();
                for(Player p:survival){
                    UUID id=p.getUniqueId();int[] batch=needsBatch.computeIfAbsent(id,k->new int[2]);
                    batch[0]++;if(p.isSprinting())batch[1]++;
                    if(batch[0]>=10)dueNeeds.add(id);
                }
                flushNeedsGroup(dueNeeds);
                for(Player p:survival)if(admitted(p)){
                UUID id=p.getUniqueId();if(equipment.reloading(id)&&clock.tick()>=equipment.ready(id)){clock.flush();equipment.finishReload(id,clock.tick());}
                if(!bound)return;applyNeeds(p);
                if(clock.tick()%200==0&&!trauma.grace(id,clock.tick())){var needs=canteen.needs(id);if(needs.thirst()==0)p.damage(1);else if(!trauma.injured(id,clock.tick())&&needs.thirst()>=8&&needs.hunger()>=12&&!combatArea(p)&&clock.tick()-lastInjury.getOrDefault(id,0)>=200&&p.getHealth()<maxHealth(p))p.setHealth(Math.min(maxHealth(p),p.getHealth()+1));}
                if(p.isDead())continue;
                if(!combatHud(p)&&clock.tick()%200==0&&!recovery.containsKey(id)&&!advancedJobs.containsKey(id)&&!wildlifeActors.busy(id))msg(p,"SED "+canteen.needs(id).thirst()+"/20 · HAMBRE "+canteen.needs(id).hunger()+"/20"+(trauma.injured(id,clock.tick())?" · LESIÓN":""));
            }}
            for(UUID id:List.copyOf(advancedJobs.keySet())){
                var job=advancedJobs.get(id);var d=job.deposit;Player p=Bukkit.getPlayer(id);
                if(!admitted(p)||!visible(p,d.pos())||block(d.pos()).getType()!=advancedMarker(d)||!advanced.canHarvest(id,d,System.currentTimeMillis())||
                    p.getInventory().getHeldItemSlot()!=job.slot||!presentation.hand(p,PresentationPolicy.ADVANCED)){release(id);if(p!=null)msg(p,"Extracción avanzada cancelada");continue;}
                long left=job.deadline-world.getGameTime();if(left>0)continue;
                release(id);var rng=java.util.concurrent.ThreadLocalRandom.current();var result=advanced.harvest(id,d,System.currentTimeMillis(),rng.nextInt(100),job.timing.gradeRoll(rng.nextInt(100)),day());
                msg(p,result==null?"Sin espacio o stock":d.label+" ×"+result.quantity()+" · calidad "+result.grade());
            }
            for(UUID id:List.copyOf(recovery.keySet())){
                Recovery r=recovery.get(id);Player p=Bukkit.getPlayer(id);
                if(!admitted(p)||!visible(p,r.node.pos)||block(r.node.pos).getType()!=r.node.marker||
                   economy.wrenchEquipped(id)!=r.tool||p.getInventory().getHeldItemSlot()!=r.heldSlot||!presentation.hand(p,PresentationPolicy.BASIC)){
                    release(id);if(p!=null)msg(p,"Extracción cancelada");continue;
                }
                long left=r.deadline-world.getGameTime();
                if(left>0){msg(p,"Recuperando · "+((left+19)/20)+" s");continue;}
                release(id);
                int n=economy.recover(id,r.node.material,r.node.id,System.currentTimeMillis(),java.util.concurrent.ThreadLocalRandom.current().nextInt(100),day());
                msg(p,n>0?"Recuperado "+r.node.material.label+" ×"+n:"Sin capacidad o depósito agotado");
            }
        }catch(IOException|ArithmeticException ex){bound=false;recovery.clear();advancedJobs.clear();reserved.clear();getLogger().severe("ND_PAPER_LEDGER_HALTED: "+ex.getClass().getSimpleName());}
    }
    @EventHandler public void click(InventoryClickEvent e){
        if(!(e.getWhoClicked() instanceof Player p)||p.getWorld()!=world)return;
        e.setCancelled(true);
        if(!(e.getView().getTopInventory().getHolder() instanceof Page q)||!admitted(p)||!q.player.equals(p.getUniqueId())||
           q.spent||System.nanoTime()>q.expiry||e.getClick()!=ClickType.LEFT)return;
        int slot=e.getRawSlot();UUID id=p.getUniqueId();
        if(q.kind.equals("link")&&slot==32||q.kind.equals("onboarding")&&slot==49){
            q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,q.kind.equals("link")?"onboarding":"link");});return;
        }
        if(q.kind.equals("onboarding")){
            var dest=q.destinations.get(slot);if(dest==null)return;
            if(slot==22&&Onboarding.next(economy,id,day(),clock.hour()).destination()!=dest)return;
            q.spent=true;wayfinding.select(p,dest);Bukkit.getScheduler().runTask(this,()->{if(p.getOpenInventory().getTopInventory()==q.inventory)p.closeInventory();});return;
        }
        if(q.kind.equals("mara")&&q.careers.containsKey(slot)){
            if(!clock.workHours()||!residents.accessible(p,"mara")||economy.intro(id)!=ResidentEconomy.CLAIMED||economy.career(id)!=null)return;
            q.spent=true;Career selected=q.careers.get(slot);
            Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&residents.accessible(p,"mara")&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,"careerconfirm:"+selected.name());});return;
        }
        if(q.kind.startsWith("careerconfirm:")){
            if(!clock.workHours()||!residents.accessible(p,"mara")||slot!=22&&slot!=49)return;
            q.spent=true;
            if(slot==22)try{msg(p,economy.choose(id,Career.valueOf(q.kind.substring(14)))?"Oficio registrado · /district start":"Elección no disponible");}
            catch(IOException ex){bound=false;getLogger().severe("ND_PAPER_CAREER_HALTED");}
            Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&residents.accessible(p,"mara")&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,"mara");});return;
        }
        if(q.kind.equals("link")&&slot==14){q.spent=true;wayfinding.select(p,DistrictWayfinding.Destination.RELAY_EXCHANGE);Bukkit.getScheduler().runTask(this,()->{if(p.getOpenInventory().getTopInventory()==q.inventory)p.closeInventory();});return;}
        if(q.kind.startsWith("relaycommons:")){
            var site=RelayCommons.Site.valueOf(q.kind.substring(13));int[] pos=site.pos();
            if(!visible(p,pos)||block(pos).getType()!=(site==RelayCommons.Site.BOARD?Material.LECTERN:Material.LODESTONE))return;
            if(site==RelayCommons.Site.BOARD&&q.destinations.containsKey(slot)&&relayCommons.powered(clock.tick())){q.spent=true;wayfinding.select(p,q.destinations.get(slot));Bukkit.getScheduler().runTask(this,()->{if(p.getOpenInventory().getTopInventory()==q.inventory)p.closeInventory();});return;}
            if(slot!=49&&(slot!=31||site==RelayCommons.Site.BOARD))return;
            q.spent=true;release(id);
            if(slot==31)try{clock.flush();boolean ok=site==RelayCommons.Site.EXCHANGE?relayCommons.supply(id,q.relayState,clock.tick(),day()):relayCommons.test(id,site,q.relayState,clock.tick(),day());msg(p,ok?"Relay Commons · progreso registrado":"Requisitos, fondos o estado pendiente");}catch(IOException ex){bound=false;getLogger().severe("ND_PAPER_RELAY_HALTED");}
            Bukkit.getScheduler().runTask(this,()->{if(p.getOpenInventory().getTopInventory()==q.inventory)p.closeInventory();});return;
        }
        if(q.kind.equals("link")&&slot==28){if(containment.permitted(id))wayfinding.select(p,DistrictWayfinding.Destination.BLACKWATER);msg(p,"Q03 · Blackwater Works · "+containment.status(clock.tick())+" · acceso autorizado por U01");return;}
        if(q.kind.equals("link")&&slot==29){msg(p,waterProject.status(clock.tick())+" · Aduana 139/128 · Blue Line 50/26 (agachado) · U02");return;}
        if(q.kind.equals("filter")&&slot==32&&visible(p,FILTER)){q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,"waterproject:filter");});return;}
        if(q.kind.equals("waterarchive")||q.kind.equals("watercontrol")){
            if(slot==49){q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(p.getOpenInventory().getTopInventory()==q.inventory)p.closeInventory();});}return;
        }
        if(q.kind.startsWith("bwvalve:")){
            var valve=BlackwaterBoss.Valve.valueOf(q.kind.substring(8));int[] pos=valve==BlackwaterBoss.Valve.NORTH?BlackwaterBoss.NORTH:BlackwaterBoss.SOUTH;
            if(!containment.permitted(id)||!visible(p,pos)||block(pos).getType()!=Material.LODESTONE||slot!=31&&slot!=49)return;
            q.spent=true;if(slot==31)try{clock.flush();msg(p,blackwater.valve(id,valve,q.bossState,clock.tick())?"Derivación activada · coordina la otra válvula":"Blindaje inactivo, válvula repetida o estado modificado");}catch(IOException ex){bound=false;}
            Bukkit.getScheduler().runTask(this,()->{if(p.getOpenInventory().getTopInventory()==q.inventory)p.closeInventory();});return;
        }
        if(q.kind.startsWith("containment:")){
            boolean start=q.kind.equals("containment:start");int[] pos=start?ContainmentOperation.START:ContainmentOperation.CONTROL;
            if(!containment.permitted(id)||!visible(p,pos)||block(pos).getType()!=Material.LODESTONE||slot!=31&&slot!=49)return;
            q.spent=true;release(id);
            if(slot==31)try{clock.flush();boolean ok=start?containment.start(id,q.containmentState,clock.tick()):(q.bossState.equals(blackwater.state())&&(q.bossState.serial()==q.containmentState.serial()&&q.bossState.hp()==0&&q.bossState.unlock()==2?containment.finish(id,q.containmentState,clock.tick(),day()):blackwater.activate(id,q.containmentState,clock.tick())));msg(p,ok?"Operación actualizada":"Faltan requisitos, presupuesto o estado actualizado");}catch(IOException ex){bound=false;getLogger().severe("ND_PAPER_CONTAINMENT_HALTED");}
            Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory){if(slot==49)p.closeInventory();else open(p,q.kind);}});return;
        }
        if(q.kind.startsWith("waterproject:")){
            String site=q.kind.substring(13);int[] pos=site.equals("depot")?WaterCooperation.DEPOT:site.equals("inspection")?WaterCooperation.INSPECTION:FILTER;
            if(!visible(p,pos)||block(pos).getType()!=(site.equals("filter")?Material.BLAST_FURNACE:Material.LODESTONE))return;
            q.spent=true;release(id);
            if(slot!=49)try{clock.flush();boolean ok=(!site.equals("depot")||residents.staffed(ResidentRoutine.Role.CUSTOMS_CLERK))&&(site.equals("depot")&&slot==33?economy.surplus().deliver(id,q.surplusLot,clock.tick()):waterProject.settle(id,q.waterQuotes.get(slot),clock.tick(),day()));msg(p,ok?(site.equals("depot")&&slot==33?"Flete liquidado · +"+q.surplusLot.wage()+" cr":"Proyecto actualizado"): "Oferta modificada o requisitos pendientes");}catch(IOException ex){bound=false;getLogger().severe("ND_PAPER_WATER_PROJECT_HALTED");}
            Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,slot==49?(site.equals("filter")?"filter":"link"):q.kind);});return;
        }
        if(q.kind.equals("link")&&slot==30){
            q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,"workboard");});return;
        }
        if(q.kind.equals("workboard")||q.kind.startsWith("workboard:")){
            if(directoryClick(p,q,slot,"workboard"))return;
            if(slot==47||slot==49||slot==50){q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,slot==47?"missions":slot==49?"link":"workboard");});return;}
            var dest=q.destinations.get(slot);if(dest==null)return;
            var point=dest.point;if(!routePolicy(p).allowed(new WalkGraph.Point(point.x(),point.y(),point.z())))return;
            q.spent=true;wayfinding.select(p,dest);Bukkit.getScheduler().runTask(this,()->{if(p.getOpenInventory().getTopInventory()==q.inventory)p.closeInventory();});return;
        }
        if(q.kind.equals("mara")&&slot==43&&residents.accessible(p,"mara")||q.kind.equals("market")&&slot==46&&residents.accessible(p,"market")){
            q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,"missions");});return;
        }
        if(q.kind.equals("missions")){
            if(slot!=49&&slot!=32&&!q.cleanupQuotes.containsKey(slot))return;
            if(slot!=49)try{
                var job=q.cleanupQuotes.get(slot);var claim=q.cleanupClaim;var k=slot==32&&claim!=null?claim.kind():job==null?null:job.kind();
                if(k==null||!clock.workHours()||!residents.accessible(p,k.issuer)||!cleanupPhysical(k)){msg(p,"Visita al emisor durante su turno");return;}
                clock.flush();boolean ok=slot==32?sanitation.release(id,claim):sanitation.accept(id,job,clock.tick());msg(p,ok?"Encargo actualizado":"Ocupado o requisitos pendientes");
            }catch(IOException ex){bound=false;getLogger().severe("ND_PAPER_CLEANUP_HALTED");}
            q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,slot==49?"link":"missions");});return;
        }
        if(q.kind.equals("manualrecipe")){
            if(!workshopPresence(p)||q.gearOrder==null||!q.gearOrder.equals(equipment.order(id))||economy.career(id)!=Career.MECHANIC)return;
            Map<String,Integer> draft=new HashMap<>(q.materialDraft);String family=q.materialFamily;var w=q.gearOrder.weapon();
            if(q.materialPlus.containsKey(slot)){
                String key=q.materialPlus.get(slot);int selected=draft.getOrDefault(key,0);
                int total=draft.entrySet().stream().filter(r->r.getKey().startsWith(q.materialFamily)).mapToInt(Map.Entry::getValue).sum();
                int limit=family.equals("scrap")?dev.cyberspace.core.WeaponProgression.fabricationScrap(w):dev.cyberspace.core.WeaponProgression.fabricationElectronics(w);
                if(selected>=store.get(id,key)||total>=limit){msg(p,"Sin unidades libres · retira otra unidad primero");return;}draft.put(key,selected+1);
            }else if(q.materialMinus.containsKey(slot)){
                String key=q.materialMinus.get(slot);int selected=draft.getOrDefault(key,0);if(selected<=0)return;
                if(selected==1)draft.remove(key);else draft.put(key,selected-1);
            }else if(slot==48)family=family.equals("scrap")?"component":"scrap";
            else if(slot==51){var auto=equipment.recipe(id,w);draft.clear();if(auto!=null)draft.putAll(auto.inputs());}
            else if(slot==52)for(String key:IndustrialMaterials.keys(family))draft.remove(key);
            else if(slot==49){q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,"workshop");});return;}
            else if(slot==50){
                q.spent=true;release(id);boolean ok=false;
                try{clock.flush();ok=equipment.complete(id,q.gearOrder,clock.tick(),q.manualRecipe,day());msg(p,ok?"Equipo fabricado con lote elegido":"Lote modificado, incompleto o en preparación");}catch(IOException ex){bound=false;getLogger().severe("ND_PAPER_MANUAL_RECIPE_HALTED");}
                if(ok){Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,"workshop");});return;}
            }else return;
            q.spent=true;String target=family;Map<String,Integer> next=Map.copyOf(draft);
            Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)openManualRecipe(p,q.gearOrder,next,target);});return;
        }
        if((q.kind.equals("workshop")||q.kind.equals("techworkshop"))&&slot==48&&q.gearOrder!=null&&workshopPresence(p)&&economy.career(id)==Career.MECHANIC){
            var auto=equipment.recipe(id,q.gearOrder.weapon());Map<String,Integer> draft=auto==null?Map.of():auto.inputs();q.spent=true;
            Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)openManualRecipe(p,q.gearOrder,draft,"scrap");});return;
        }
        if(q.kind.equals("link")&&slot==34||q.kind.equals("campaignguide")&&slot==49){
            q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,q.kind.equals("link")?"campaignguide":"link");});return;
        }
        if(q.kind.equals("campaignguide")){
            var dest=q.destinations.get(slot);if(dest==null||campaign.guide(id,clock.tick()).stream().noneMatch(o->o.available()&&o.destination()==dest))return;
            var point=dest.point;if(!routePolicy(p).allowed(new WalkGraph.Point(point.x(),point.y(),point.z())))return;
            q.spent=true;wayfinding.select(p,dest);Bukkit.getScheduler().runTask(this,()->{if(p.getOpenInventory().getTopInventory()==q.inventory)p.closeInventory();});return;
        }
        if(q.kind.equals("link")&&slot==13||q.kind.equals("journal")&&(slot==49||slot==50)){
            q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,q.kind.equals("journal")&&slot==49?"link":"journal");});return;
        }
        if(q.kind.equals("journal")&&slot==42||q.kind.equals("fieldguide")&&slot==49){
            q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,q.kind.equals("journal")?"fieldguide":"journal");});return;
        }
        if(q.kind.equals("journal")&&slot==41||q.kind.equals("discoveries")&&slot==49){
            q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,q.kind.equals("journal")?"discoveries":"journal");});return;
        }
        if(q.kind.equals("journal")||q.kind.equals("discoveries")||q.kind.equals("fieldguide")){
            var dest=q.destinations.get(slot);if(dest==null)return;
            var point=dest.point;if(!routePolicy(p).allowed(new WalkGraph.Point(point.x(),point.y(),point.z()))){msg(p,"Acceso restringido");return;}
            q.spent=true;wayfinding.select(p,dest);Bukkit.getScheduler().runTask(this,()->{if(p.getOpenInventory().getTopInventory()==q.inventory)p.closeInventory();});return;
        }
        if(q.kind.equals("route")||q.kind.startsWith("route:")){
            if(directoryClick(p,q,slot,"route"))return;
            if(slot==48){wayfinding.clear(id);q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(p.getOpenInventory().getTopInventory()==q.inventory)p.closeInventory();});return;}
            if(slot==49){q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,"link");});return;}
            var dest=q.destinations.get(slot);if(dest!=null){var point=dest.point;if(!routePolicy(p).allowed(new WalkGraph.Point(point.x(),point.y(),point.z())))return;q.spent=true;wayfinding.select(p,dest);Bukkit.getScheduler().runTask(this,()->{if(p.getOpenInventory().getTopInventory()==q.inventory)p.closeInventory();});}return;
        }
        if(q.kind.equals("link")&&slot==39){q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,"route");});return;}
        if(q.kind.equals("link")&&slot==37){msg(p,"Trauma Team · terminal C02, 53 / 84 · servicio permanente");return;}
        if(q.kind.equals("trauma")){
            if(!visible(p,TRAUMA))return;
            q.spent=true;
            if(slot!=49)try{clock.flush();var quote=q.traumaQuotes.get(slot);boolean ok=trauma.settle(id,quote,clock.tick(),p.getHealth()<maxHealth(p));
                if(ok&&quote.deal()==TraumaService.Deal.CARE){p.setHealth(Math.min(maxHealth(p),p.getHealth()+8));applyNeeds(p);}msg(p,ok?"Servicio registrado":"Oferta modificada o requisitos insuficientes");
            }catch(IOException ex){bound=false;getLogger().severe("ND_PAPER_TRAUMA_HALTED");}
            Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,slot==49?"link":"trauma");});return;
        }
        if(q.kind.equals("link")&&slot==33){q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,"profession");});return;}
        if(q.kind.equals("profession")){
            q.spent=true;
            if(slot!=49)try{boolean ok=q.professionPerks.containsKey(slot)?professions.unlock(id,q.professionPerks.get(slot)):q.clinicalPerks.containsKey(slot)&&clinicalSpecialization.unlock(id,q.clinicalPerks.get(slot));msg(p,ok?"Talento profesional registrado":"No disponible");}catch(IOException ex){bound=false;}
            Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,slot==49?"link":"profession");});return;
        }
        if(q.kind.equals("link")&&slot==36){q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,"talents");});return;}
        if(q.kind.equals("talents")||q.kind.startsWith("talents:")){
            q.spent=true;String dest=q.kind;
            try{if(slot==49)dest=q.kind.equals("talents")?"link":"talents";
                else if(q.kind.equals("talents")&&q.attributes.containsKey(slot))dest="talents:"+q.attributes.get(slot).name();
                else if(q.attributes.containsKey(slot)||q.perks.containsKey(slot)){release(id);var result=q.attributes.containsKey(slot)?talents.raise(id,q.attributes.get(slot)):talents.unlock(id,q.perks.get(slot));msg(p,result==ResidentTalents.Result.OK?"Especialización registrada":result.name());}
            }catch(IOException ex){bound=false;getLogger().severe("ND_PAPER_TALENT_HALTED");}
            String target=dest;Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,target);});return;
        }
        if(q.kind.equals("link")&&slot==35){q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,"gear");});return;}
        if(q.kind.equals("bag")&&slot==40){q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,"resources:0");});return;}
        if(q.kind.equals("market")&&slot==47&&marketPresence(p)){
            q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(marketPresence(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,"peertrade");});return;
        }
        if(q.kind.startsWith("peerbuyers:")||q.kind.startsWith("peerlots:")||q.kind.startsWith("peerdraft:")){
            if(!marketPresence(p)||economy.intro(id)!=ResidentEconomy.CLAIMED)return;
            String dest;String[] parts=q.kind.split(":");
            if(q.kind.startsWith("peerbuyers:")){
                int page=Integer.parseInt(parts[1]);
                if(slot==49)dest="peertrade";
                else if(slot==48||slot==50){int next=page+(slot==48?-1:1);if(next<0||next*36>=marketBuyers(p).size())return;dest="peerbuyers:"+next;}
                else if(q.tradeBuyers.containsKey(slot)){
                    UUID buyer=q.tradeBuyers.get(slot);if(!marketPresence(Bukkit.getPlayer(buyer)))return;dest="peerlots:"+buyer+":0";
                }else return;
            }else if(q.kind.startsWith("peerlots:")){
                UUID buyer=UUID.fromString(parts[1]);int page=Integer.parseInt(parts[2]);
                if(slot==49)dest="peerbuyers:0";
                else if(!marketPresence(Bukkit.getPlayer(buyer)))return;
                else if(slot==48||slot==50){int next=page+(slot==48?-1:1);if(next<0||next*36>=Housing.resources().size())return;dest="peerlots:"+buyer+":"+next;}
                else if(q.tradeLots.containsKey(slot))dest=new MaterialExchange.Draft(buyer,q.tradeLots.get(slot),1,1,page).view();
                else return;
            }else{
                var draft=q.tradeDraft;if(draft==null)return;
                Player buyer=Bukkit.getPlayer(draft.buyer());
                if(slot==49)dest="peerlots:"+draft.buyer()+":"+draft.page();
                else if(!marketPresence(buyer))return;
                else if(TRADE_QTY.containsKey(slot)||TRADE_PRICE.containsKey(slot))dest=draft.adjust(TRADE_QTY.getOrDefault(slot,0),TRADE_PRICE.getOrDefault(slot,0),store.get(id,draft.key())).view();
                else if(slot==40){
                    var offer=materialExchange.offerExact(q.tradePreview,clock.tick());
                    if(offer==null){msg(p,"Oferta modificada o no disponible · revisa las condiciones");dest=draft.view();}
                    else{notifyMaterialOffer(p,buyer,offer);dest="peertrade";}
                }else return;
            }
            q.spent=true;String target=dest;Bukkit.getScheduler().runTask(this,()->{if(marketPresence(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,target);});return;
        }
        if(q.kind.equals("clinic")&&q.cooperativeImplants.containsKey(slot)){
            if(!clinicalPresence(p))return;
            var quote=q.cooperativeImplants.get(slot);
            if(!quote.equals(clinic.quote(id,quote.id(),false,clock.tick()))){msg(p,"Oferta clínica modificada");return;}
            q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(clinicalPresence(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,"clinicconsent:"+quote.id()+":0");});return;
        }
        if(q.kind.startsWith("clinicconsent:")){
            if(!clinicalPresence(p))return;
            String[] parts=q.kind.split(":");String part=parts[1];int page=Integer.parseInt(parts[2]);String target;
            if(slot==49)target="clinic";
            else if(slot==48||slot==50){int next=page+(slot==48?-1:1);if(next<0||next*36>=qualifiedOperators(p,part).size())return;target="clinicconsent:"+part+":"+next;}
            else if(q.clinicalOperators.containsKey(slot)){
                Player operator=Bukkit.getPlayer(q.clinicalOperators.get(slot));
                if(!clinicalPresence(operator)){msg(p,"Matasanos no presente");return;}
                var consent=clinic.consentExact(id,operator.getUniqueId(),q.clinicalPreview,clock.tick());
                if(consent==null){msg(p,"Oferta clínica modificada o acreditación insuficiente");target=q.kind;}
                else{notifyClinicalConsent(p,operator,consent);target="clinic";}
            }else return;
            q.spent=true;String dest=target;Bukkit.getScheduler().runTask(this,()->{if(clinicalPresence(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,dest);});return;
        }
        if(q.kind.equals("peertrade")){
            if(!marketPresence(p))return;
            if(slot==38){
                if(economy.intro(id)!=ResidentEconomy.CLAIMED){msg(p,"Completa primero la introducción de Mara");return;}
                q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(marketPresence(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,"peerbuyers:0");});return;
            }
            if(slot==49){q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(p.getOpenInventory().getTopInventory()==q.inventory)p.closeInventory();});return;}
            if(q.tradeAccept.containsKey(slot)){
                var offer=q.tradeAccept.get(slot);Player seller=Bukkit.getPlayer(offer.quote().seller());
                if(!marketPresence(seller)){msg(p,"El vendedor ya no está presente");return;}
                q.spent=true;
                try{clock.flush();boolean ok=materialExchange.accept(id,offer,clock.tick());msg(p,ok?"Compra registrada":"Oferta vencida o modificada");if(ok)msg(seller,"Material entregado · +"+offer.quote().price()+" cr");}
                catch(IOException ex){bound=false;getLogger().severe("ND_PAPER_MATERIAL_EXCHANGE_HALTED");}
            }else if(q.tradeDecline.containsKey(slot))materialExchange.decline(id,q.tradeDecline.get(slot));
            else if(slot==32)materialExchange.cancelOutgoing(id);
            else if(slot!=50)return;
            q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(marketPresence(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,"peertrade");});return;
        }
        if(q.kind.startsWith("disposal:")||q.kind.startsWith("discard:")){
            String[] parts=q.kind.split(":");var site=Sanitation.Kind.valueOf(parts[1]);int page=Integer.parseInt(parts[2]);
            if(!cleanupPhysical(site)||!visible(p,site.pos())||!p.getInventory().getItemInMainHand().getType().isAir())return;
            String target="disposal:"+site.name()+":"+page;
            if(q.kind.startsWith("disposal:")){
                if(slot==49){q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(p.getOpenInventory().getTopInventory()==q.inventory)p.closeInventory();});return;}
                if(slot==48||slot==50){int next=page+(slot==48?-1:1);if(next<0||next*36>=Housing.resources().size())return;target="disposal:"+site.name()+":"+next;}
                else if(q.disposalKeys.containsKey(slot))target="discard:"+site.name()+":"+page+":"+q.disposalKeys.get(slot);
                else return;
            }else if(slot!=49){
                var offer=q.disposalQuotes.get(slot);if(offer==null)return;
                q.spent=true;release(id);
                try{msg(p,disposal.settle(id,offer)?"Material desechado · "+offer.amount()+" unidades":"Cantidad modificada · revisa de nuevo");}
                catch(IOException ex){bound=false;getLogger().severe("ND_PAPER_DISPOSAL_HALTED");}
            }
            q.spent=true;String next=target;Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&visible(p,site.pos())&&cleanupPhysical(site)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,next);});return;
        }
        if(q.kind.startsWith("resources:")){
            if(slot==46){q.spent=true;wayfinding.select(p,DistrictWayfinding.Destination.MARKET_WASTE);Bukkit.getScheduler().runTask(this,()->{if(p.getOpenInventory().getTopInventory()==q.inventory)p.closeInventory();});return;}
            if(slot!=48&&slot!=49&&slot!=50)return;
            int page=Integer.parseInt(q.kind.substring(10)),next=page+(slot==48?-1:1);
            if(slot!=49&&(next<0||next*36>=Housing.resources().size()))return;
            q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,slot==49?"bag":"resources:"+next);});return;
        }
        if(q.kind.equals("bag")&&slot==23){q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,"advanced");});return;}
        if(q.kind.equals("advanced")||q.kind.equals("advancedworkshop")){
            if(q.advancedWorkshop&&(!clock.workHours()||!residents.accessible(p,"workshop")))return;
            q.spent=true;release(id);
            try{var t=q.advancedTools.get(slot);boolean ok=q.advancedWorkshop?t!=null&&(advanced.owns(id,t)?advanced.repair(id,t):advanced.fabricate(id,t)):t!=null?advanced.equip(id,t):slot==22&&advanced.equip(id,null);msg(p,ok?"Herramienta actualizada":"Requisitos no satisfechos");}
            catch(IOException ex){bound=false;getLogger().severe("ND_PAPER_LEDGER_HALTED");}
            Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,q.kind);});return;
        }
        if(q.kind.equals("gear")){
            q.spent=true;
            try{clock.flush();boolean ok=false;if(q.gearOffers.containsKey(slot))ok=equipment.equip(id,q.gearOffers.get(slot),clock.tick());
                else if(slot==22)ok=equipment.equip(id,null,clock.tick());else if(slot==23)ok=equipment.useCell(id,clock.tick());else if(slot==24)ok=equipment.finishReload(id,clock.tick())||equipment.startReload(id,clock.tick());else if(slot==25)ok=equipment.unload(id,clock.tick());
                if(ok)release(id);msg(p,ok?"Equipo actualizado":"Acción no disponible");
            }catch(IOException ex){bound=false;getLogger().severe("ND_PAPER_COMBAT_HALTED");}
            Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,"gear");});return;
        }
        if(q.kind.equals("link")&&slot==31){q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,"bag");});return;}
        if(q.kind.equals("bag")&&slot==22){
            q.spent=true;release(id);
            try{if(q.toolDur==economy.wrenchDurability(id))economy.toggleWrench(id);}catch(IOException ex){bound=false;getLogger().severe("ND_PAPER_LEDGER_HALTED");}
            Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,"bag");});return;
        }
        if(q.kind.equals("bag")&&slot==27){
            q.spent=true;flushNeeds(id);if(!bound)return;
            try{boolean ok=canteen.eatPacked(id);if(ok)applyNeeds(p);msg(p,ok?"Ración sellada consumida · +4 hambre":"Sin ración o hambre completa");}
            catch(IOException ex){bound=false;getLogger().severe("ND_PAPER_LEDGER_HALTED");}
            Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,"bag");});return;
        }
        if(q.kind.equals("bag")&&slot>=37&&slot<=39){
            q.spent=true;flushNeeds(id);if(!bound)return;
            try{
                boolean ok=canteen.eatProduce(id,slot-36);if(ok)applyNeeds(p);
                msg(p,ok?"Remolacha consumida · +2 hambre":"Sin cosecha de esta calidad o hambre completa");
            }catch(IOException ex){bound=false;getLogger().severe("ND_PAPER_LEDGER_HALTED");}
            Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,"bag");});return;
        }
        if(q.kind.equals("bag")&&(slot==25||slot==26)){
            q.spent=true;flushNeeds(id);if(!bound)return;
            try{
                var rng=java.util.concurrent.ThreadLocalRandom.current();
                var result=canteen.drinkBottle(id,slot==25,rng.nextInt(100),rng.nextInt(100));
                if(result.consumed()){
                    applyNeeds(p);
                    if(result.sick())p.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.NAUSEA,200,0));
                    if(result.poison())p.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.POISON,120,0));
                }
                msg(p,result.consumed()?"Agua consumida":"Sin agua o hidratación completa");
            }catch(IOException ex){bound=false;getLogger().severe("ND_PAPER_LEDGER_HALTED");}
            Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,"bag");});return;
        }
        if(q.kind.startsWith("stash")){
            if(slot==48||slot==50){int page=q.kind.equals("stash")?1:Integer.parseInt(q.kind.substring(5));int next=page+(slot==48?-1:1);if(next<1||(next-1)*24>=Housing.resources().size())return;q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&homeStorage(p,q.stashUnit)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,next==1?"stash":"stash"+next);});return;}
            q.spent=true;
            try{if(homeStorage(p,q.stashUnit)&&housing.transfer(id,q.stashTransfers.get(slot),Housing.now()))msg(p,"Stash actualizado");}
            catch(IOException ex){bound=false;getLogger().severe("ND_PAPER_HOUSING_HALTED");}
            Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&homeStorage(p,q.stashUnit)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,q.kind);});return;
        }
        if(q.kind.equals("workshop")&&slot==46){if(!workshopPresence(p)||q.mechanic==null||economy.career(id)!=Career.MECHANIC)return;q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,"inspection");});return;}
        if(q.kind.equals("inspection")){
            if(!workshopPresence(p))return;
            if(slot!=49&&(q.inspection==null||slot<20||slot>=20+q.inspection.options().size()))return;
            q.spent=true;release(id);
            if(slot!=49)try{clock.flush();var action=q.inspection.options().get(slot-20);boolean ok=economy.inspect(id,q.inspection,action,clock.tick());msg(p,!ok?"Diagnóstico actualizado o vencido":action==q.inspection.fault().correct?"Verificación correcta":"Verificación incorrecta · no repetible");}catch(IOException ex){bound=false;getLogger().severe("ND_PAPER_INSPECTION_HALTED");}
            Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,slot==49?"workshop":"inspection");});return;
        }
        if(q.kind.equals("workshop")&&slot==45){if(!workshopPresence(p))return;q.spent=true;release(id);try{clock.flush();msg(p,cooperation.settle(id,q.cooperationQuote,clock.tick(),day())?"Kit colectivo fabricado":"Oferta modificada o sin requisitos");}catch(IOException ex){bound=false;getLogger().severe("ND_PAPER_COOP_HALTED");}Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,"workshop");});return;}
        if(q.kind.equals("workshop")&&slot==44&&workshopPresence(p)){q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,"tuning");});return;}
        if(q.kind.equals("tuning")||q.kind.startsWith("tuning:")){
            if(!workshopPresence(p))return;
            q.spent=true;String dest=q.kind;
            if(slot==49)dest=q.kind.equals("tuning")?"workshop":"tuning";
            else if(q.kind.equals("tuning")&&q.gearOffers.containsKey(slot))dest="tuning:"+q.gearOffers.get(slot).id;
            else if(q.upgrade!=null&&slot==13||q.modules.containsKey(slot))try{clock.flush();boolean ok=slot==13?tuning.upgrade(id,q.upgrade,clock.tick()):tuning.install(id,q.modules.get(slot),clock.tick());if(ok)equipmentExchange.revoke(id);msg(p,ok?"Calibración registrada":"Oferta modificada o requisitos insuficientes");}catch(IOException ex){bound=false;getLogger().severe("ND_PAPER_TUNING_HALTED");}
            String target=dest;Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,target);});return;
        }
        if(q.kind.equals("workshop")&&slot==43&&clock.workHours()&&residents.accessible(p,"workshop")){q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,"techworkshop");});return;}
        if(q.kind.equals("techworkshop")){
            if(!clock.workHours()||!residents.accessible(p,"workshop"))return;
            q.spent=true;release(id);
            if(slot!=49)try{clock.flush();boolean ok=q.gearOffers.containsKey(slot)?equipment.commission(id,q.gearOffers.get(slot),clock.tick()):slot==37?equipment.fabricateAmmo(id,true):slot==38||slot==47?equipment.complete(id,q.gearOrder,clock.tick(),slot==47?q.premiumRecipe:q.gearRecipe,day()):slot==39&&equipment.cancel(id,q.gearOrder);msg(p,ok?"Operación registrada":"Requisitos no satisfechos");}catch(IOException ex){bound=false;getLogger().severe("ND_PAPER_COMBAT_HALTED");}
            Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,slot==49?"workshop":q.kind);});return;
        }
        if(q.kind.equals("workshop")&&slot==42&&clock.workHours()&&residents.accessible(p,"workshop")){q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,"advancedworkshop");});return;}
        if(q.kind.equals("biofood")||q.kind.equals("biochemical")){
            String service=q.kind.equals("biofood")?"food":"chemical";
            if(!clock.workHours()||!residents.accessible(p,service)||service.equals("chemical")&&clock.hour()>=12)return;
            q.spent=true;release(id);
            try{flushNeeds(id);boolean ok=biology.settle(id,q.bioQuotes.get(slot),clock.tick(),day());if(ok)applyNeeds(p);msg(p,ok?"Intercambio biológico completado":"Sin demanda o requisitos");}catch(IOException ex){bound=false;}
            Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,q.kind);});return;
        }
        if(q.kind.equals("food")&&slot==41&&clock.workHours()&&residents.accessible(p,"food")){q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,"grainfood");});return;}
        if(q.kind.equals("grainfood")){
            if(!clock.workHours()||!residents.accessible(p,"food"))return;
            q.spent=true;release(id);
            if(slot!=49)try{clock.flush();boolean ok=false;if(q.flourQuotes.containsKey(slot))ok=utility.sellFlour(id,q.flourQuotes.get(slot),day());
                else if(slot==22)ok=q.pizzaJob==null?q.pizzaOffer&&pizza.reserve(id,clock.tick(),day()):pizza.finish(id,q.pizzaJob,clock.tick(),day());
                else if(slot==23)ok=pizza.cancel(id,q.pizzaJob);else if(slot==24){flushNeeds(id);if(!bound)return;ok=pizza.eat(id,q.pizzaMeal);if(ok)applyNeeds(p);}msg(p,ok?"Operación registrada":"Oferta modificada o sin requisitos");
            }catch(IOException ex){bound=false;}
            Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,slot==49?"food":"grainfood");});return;
        }
        if((q.kind.equals("food")&&slot==38||q.kind.equals("chemical")&&slot==23)&&clock.workHours()&&residents.accessible(p,q.kind)){
            q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,q.kind.equals("food")?"biofood":"biochemical");});return;
        }
        if(q.kind.equals("mara")&&slot==42&&clock.workHours()&&residents.accessible(p,"mara")){
            q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,"mediations");});return;
        }
        if(q.kind.equals("mediations")){
            if(!clock.workHours()||!residents.accessible(p,"mara"))return;
            q.spent=true;release(id);
            if(slot!=49)try{clock.flush();boolean ok=factions.mediate(id,q.mediations.get(slot),clock.day());msg(p,ok?"Restitución registrada":"Sin requisitos o límite diario");}catch(IOException ex){bound=false;getLogger().severe("ND_PAPER_MEDIATION_HALTED");}
            Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,slot==49?"mara":q.kind);});return;
        }
        if(q.kind.equals("mara")&&slot==41&&clock.workHours()&&residents.accessible(p,"mara")){
            q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,"interventions");});return;
        }
        if(q.kind.equals("interventions")){
            if(!clock.workHours()||!residents.accessible(p,"mara"))return;
            q.spent=true;release(id);
            if(slot!=49)try{clock.flush();boolean ok=slot==13?interventions.accept(id,q.interventionOffer,clock.tick(),day()):slot==22&&interventions.cancel(id,q.interventionOrder,clock.tick(),false);msg(p,ok?"Intervención actualizada":"Oferta modificada o requisitos no satisfechos");}catch(IOException ex){bound=false;getLogger().severe("ND_PAPER_INTERVENTION_HALTED");}
            Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,slot==49?"mara":q.kind);});return;
        }
        if(q.kind.equals("mara")&&slot==40&&clock.workHours()&&residents.accessible(p,"mara")){
            q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,"priorities");});return;
        }
        if(q.kind.equals("priorities")){
            if(!clock.workHours()||!residents.accessible(p,"mara"))return;
            q.spent=true;release(id);
            if(slot!=49)try{clock.flush();boolean ok=slot==22?priorities.cancel(id,q.priorityOrder):priorities.reserve(id,q.priorityQuotes.get(slot),clock.tick(),day());msg(p,ok?"Encargo actualizado":"Oferta modificada o sin requisitos");}catch(IOException ex){bound=false;getLogger().severe("ND_PAPER_PRIORITY_HALTED");}
            Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,slot==49?"mara":"priorities");});return;
        }
        if(q.kind.equals("market")&&(slot==43||slot==44)&&clock.workHours()&&residents.accessible(p,"market")){
            q.spent=true;Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,slot==43?"advancedmarket2":"advancedmarket3");});return;
        }
        if(q.kind.startsWith("advancedmarket")){
            if(!clock.workHours()||!residents.accessible(p,"market"))return;
            q.spent=true;release(id);
            if(slot!=49)try{boolean ok=advancedMarket.settle(id,q.advancedQuotes.get(slot),day());msg(p,ok?"Intercambio registrado":"Oferta modificada o sin requisitos");}catch(IOException ex){bound=false;getLogger().severe("ND_PAPER_MARKET_HALTED");}
            Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,slot==49?"market":q.kind);});return;
        }
        boolean utilityPage=q.kind.equals("nightlocker")&&visible(p,NightLocker.TERMINAL)&&block(NightLocker.TERMINAL).getType()==Material.DISPENSER||q.kind.equals("annexfood")&&visible(p,Canteen.ANNEX_BENCH)&&block(Canteen.ANNEX_BENCH).getType()==Material.SMOKER||q.kind.equals("southintake")&&visible(p,SouthIntake.TERMINAL)&&block(SouthIntake.TERMINAL).getType()==Material.WATER_CAULDRON||q.kind.equals("mill")&&visible(p,MILL)||q.kind.equals("water")&&visible(p,WATER)||q.kind.equals("filter")&&visible(p,FILTER)||q.kind.equals("lab")&&visible(p,LAB)||q.plotIndex>=0&&visible(p,PLOTS[q.plotIndex]);
        boolean eventPage=q.eventKind!=null&&visible(p,q.eventKind.pos())&&block(q.eventKind.pos()).getType()==Material.LODESTONE;
        boolean factionPage=q.side!=null&&q.recruiter!=null&&(q.recruiter.guard()?residents.nearby(p,q.recruiter):residents.accessible(p,q.kind));
        if(!(utilityPage||eventPage||factionPage||residents.accessible(p,q.kind)))return;
        if(!utilityPage&&!eventPage&&!factionPage&&!clock.workHours()){msg(p,"Servicio cerrado · 06–18");return;}
        boolean success=false;
        try{
            if(slot==53&&q.storyStage==DistrictCampaign.Stage.RELAY&&q.kind.equals("market")&&q.storyCustody>0){clock.flush();success=campaign.surrender(id,q.storyCustody);}
            else if((slot==51||slot==52)&&q.storyStage==campaign.stage()&&Set.of("market","workshop","filter","mara").contains(q.kind)){
                clock.flush();success=switch(q.storyStage){
                    case SURVEY->slot==51&&!q.kind.equals("mara")&&campaign.report(id,q.kind.equals("market")?DistrictCampaign.Site.MARKET:q.kind.equals("workshop")?DistrictCampaign.Site.WORKSHOP:DistrictCampaign.Site.FILTER);
                    case NETWORK->slot==51&&q.kind.equals("mara")&&campaign.registerWork(id);
                    case RELAY->q.kind.equals("market")?(slot==51?campaign.deposit(id):campaign.pickup(id,clock.tick())):slot==51&&(q.kind.equals("workshop")?campaign.deliver(id,clock.tick()):q.kind.equals("filter")&&campaign.calibrate(id));
                    case PACT->q.kind.equals("mara")&&campaign.vote(id,slot==51?DistrictCampaign.Route.CIVIC:DistrictCampaign.Route.COMMERCIAL);
                    case OPEN->false;
                };
            }else if(factionPage){clock.flush();if(slot==31)success=factions.join(id,q.side,clock.tick());else if(slot==32)success=factions.leave(id,q.side,clock.tick());else if(q.factionQuotes.containsKey(slot))success=factions.settle(id,q.factionQuotes.get(slot),clock.tick(),day());else if(q.side==Factions.Side.QUIMIOBARONES&&slot==21)success=q.chemicalJob==null?q.chemicalOffer&&chemistry.reserve(id,clock.tick(),day(),q.chemicalQuantity):chemistry.finish(id,q.chemicalJob,clock.tick(),day());else if(q.side==Factions.Side.QUIMIOBARONES&&slot==22)success=chemistry.cancel(id,q.chemicalJob);}
            else if(eventPage&&q.eventKind==UrbanServices.Kind.FOOD&&slot>=28&&slot<=38&&urbanStaff(q.eventKind)&&Canteen.nightShift(clock.tick())){
                clock.flush();
                if(q.meals.containsKey(slot)){flushNeeds(id);if(!bound)return;success=canteen.consumeNight(id,q.meals.get(slot),clock.tick());if(success)applyNeeds(p);}
                else if(slot==31)success=q.kitchen==null?q.kitchenOffer&&canteen.reserve(id,day(),clock.tick()):Canteen.nightShift(q.kitchen.ready())&&canteen.finish(id,q.kitchen,day(),clock.tick());
                else if(slot==32&&q.kitchen!=null&&Canteen.nightShift(q.kitchen.ready()))success=canteen.cancel(id,q.kitchen);
                else if(slot==33)success=nightSupply.deliver(id,q.nightLot,clock.tick(),day());
                else if(slot==34)success=canteen.pack(id,q.packed,clock.tick(),true);
                else if(slot==35||slot==36)success=canteen.preparePrivate(id,slot==35?q.privatePrep:q.privateMixed,clock.tick(),true);
                else if(slot==37)success=canteen.supplyRations(id,q.rationSupply,clock.tick(),true);
                else if(slot==38){flushNeeds(id);if(!bound)return;success=canteen.barterMeal(id,q.mealBarter,clock.tick(),true);if(success)applyNeeds(p);}
            }
            else if(eventPage&&slot==31&&q.eventKind==UrbanServices.Kind.INDUSTRY&&urbanStaff(q.eventKind)){clock.flush();success=cooperation.settle(id,q.cooperationQuote,clock.tick(),day());}
            else if(eventPage&&slot==22){clock.flush();success=priorities.settle(id,q.priorityOrder,PriorityContracts.Kind.valueOf(q.eventKind.name()),clock.tick(),day());}
            else if(eventPage&&slot==13&&urbanIntake(q.eventKind)){clock.flush();success=urban.settle(id,q.eventOffer,clock.tick(),day());}
            else if(q.kind.equals("housing")){
                if(q.leases.containsKey(slot)){var offer=q.leases.get(slot);success=builtHomes.contains(offer.unit())&&homeReady(Housing.unit(offer.unit()))&&housing.rent(id,offer,Housing.now());}
                else if(slot==31)success=housing.renew(id,q.leaseDue,Housing.now());
            }else if(q.kind.equals("mara")){
                int stage=economy.intro(id);
                // The displayed stage and choice must still match the quote.
                if(slot==13&&stage==q.introStage){
                    if(stage==ResidentEconomy.NEW)success=economy.start(id);
                    if(stage==ResidentEconomy.ACTIVE)success=economy.favor(id,day());
                    if(stage==ResidentEconomy.READY)success=economy.claim(id);
                }
            }else if(q.quotes.containsKey(slot))success=economy.trade(id,q.quotes.get(slot));
            else if(q.procurements.containsKey(slot)){clock.flush();success=economy.procure(id,q.procurements.get(slot),day(),clock.day());}
            else if(q.kind.equals("market")&&slot==45){clock.flush();success=civic.procure(id,q.civicSupply,clock.tick(),day());}
            else if(q.kind.equals("market")&&slot==28){clock.flush();success=marketPresence(p)&&utility.freight().procure(id,q.pumpOrder,clock.tick());}
            else if(q.kind.equals("market")&&slot==29){clock.flush();success=marketPresence(p)&&(q.pumpFreightLot==null?utility.freight().pickup(id,q.pumpFreightOffer,clock.tick()):q.pumpFreightLot.equals(utility.freight().custody(id)));if(success){wayfinding.select(p,DistrictWayfinding.Destination.FILTER);msg(p,"Kit hidráulico sellado · entrega física en U02");}}
            else if(q.kind.equals("market")&&slot==30){clock.flush();success=marketPresence(p)&&utility.freight().release(id,q.pumpFreightLot);}
            else if(q.kind.equals("market")&&slot==42){clock.flush();success=q.surplusLot==null?economy.surplus().pickup(id,q.surplusOffer,clock.tick()):q.surplusLot.equals(economy.surplus().custody(id));if(success){wayfinding.select(p,DistrictWayfinding.Destination.WATER_DEPOT);msg(p,"Flete sellado · recepción de Aduana Este");}}
            else if(q.kind.equals("market")&&slot==39){clock.flush();success=economy.surplus().release(id,q.surplusLot);}
            else if(q.kind.equals("market")&&slot==40){clock.flush();
                success=q.cargo==null?economy.reserveDelivery(id,q.deliveryQty,day(),clock.tick()):economy.pickup(id,q.cargo,clock.tick());
            }else if(q.kind.equals("market")&&slot==41&&q.cargo!=null){clock.flush();success=economy.cancelDelivery(id,q.cargo);}
            else if(q.kind.equals("workshop")&&slot==13&&q.toolOwned==economy.wrenchOwned(id)&&q.toolDur==economy.wrenchDurability(id)){
                release(id);success=q.toolOwned?economy.repairWrench(id):economy.craftWrench(id);
            }else if(q.kind.equals("workshop")&&slot==40&&q.cargo!=null){clock.flush();success=economy.deliver(id,q.cargo,day(),clock.tick());}
            else if(q.kind.equals("workshop")&&slot==21){clock.flush();
                success=q.mechanic==null?q.mechanicOffer&&economy.reserveMechanic(id,day(),clock.tick()):economy.completeMechanic(id,q.mechanic,day(),clock.tick());
            }else if(q.kind.equals("workshop")&&slot==22&&q.mechanic!=null){clock.flush();success=economy.cancelMechanic(id,q.mechanic);}
            else if(q.kind.equals("workshop")&&q.gearOffers.containsKey(slot)){clock.flush();success=equipment.commission(id,q.gearOffers.get(slot),clock.tick());}
            else if(q.kind.equals("workshop")&&slot==37)success=equipment.fabricateAmmo(id);
            else if(q.kind.equals("workshop")&&(slot==38||slot==47)){clock.flush();success=equipment.complete(id,q.gearOrder,clock.tick(),slot==47?q.premiumRecipe:q.gearRecipe,day());}
            else if(q.kind.equals("workshop")&&slot==39)success=equipment.cancel(id,q.gearOrder);
            else if(q.kind.equals("workshop")&&slot==31)success=economy.sellWorkshopComponent(id,q.workEl,q.workCash,q.heldEl);
            else if(q.kind.equals("food")){
                if(q.meals.containsKey(slot)){flushNeeds(id);if(!bound)return;clock.flush();success=canteen.consume(id,q.meals.get(slot),clock.day());if(success)applyNeeds(p);}
                else if(slot==20){clock.flush();success=canteen.pack(id,q.packed,clock.tick(),false);}
                else if(slot==21||slot==22){clock.flush();success=canteen.preparePrivate(id,slot==21?q.privatePrep:q.privateMixed,clock.tick(),false);}
                else if(slot==27){clock.flush();success=canteen.supplyRations(id,q.rationSupply,clock.tick(),false);}
                else if(slot==29){clock.flush();success=canteen.dispatch().deliver(id,q.fosaLot,clock.tick());}
                else if(slot==28){flushNeeds(id);if(!bound)return;clock.flush();success=canteen.barterMeal(id,q.mealBarter,clock.tick(),false);if(success)applyNeeds(p);}
                else if(slot==30){clock.flush();success=q.kitchen==null?q.kitchenOffer&&canteen.reserve(id,day(),clock.tick()):!Canteen.nightShift(q.kitchen.ready())&&canteen.finish(id,q.kitchen,day(),clock.tick());}
                else if(slot==31&&q.kitchen!=null)success=canteen.cancel(id,q.kitchen);
                else if(slot==23)success=sewer.sell(id,q.ratSale,day());
                else if(slot==25)success=sewer.sell(id,q.ratLot,day());
                else if(slot==40){clock.flush();success=utility.finishFresh(id,q.freshOrder,clock.tick(),day());}
                else if(slot==43){clock.flush();success=nightSupply.pickup(id,q.nightOffer,clock.tick(),day());if(success){wayfinding.select(p,DistrictWayfinding.Destination.NIGHT_RECEIVER);msg(p,"Custodia municipal · depósito 12–23 tras 45 s");}}
                else if(slot==44){clock.flush();success=nightSupply.release(id,q.nightLot);}
                else if(slot==42){flushNeeds(id);if(!bound)return;clock.flush();success=civic.serve(id,q.civicRelief,clock.tick());if(success)applyNeeds(p);}
                else if(slot==39){flushNeeds(id);if(!bound)return;success=biology.settle(id,q.bioQuotes.get(slot),clock.tick(),day());if(success)applyNeeds(p);}
                else if(slot==24||slot==26)success=utility.buyKit(id,q.kitStock,q.kitBalance,slot==26);
                else if(q.freshSales.containsKey(slot))success=utility.sellFresh(id,q.freshSales.get(slot));
            }else if(utilityPage){
                clock.flush();
                if(q.kind.equals("nightlocker")&&slot==13)success=canteen.locker().buy(id,q.lockerSale,clock.tick());
                else if(q.kind.equals("nightlocker")&&slot==22)success=canteen.locker().load(id,q.lockerDeposit,clock.tick());
                else if(q.kind.equals("nightlocker")&&slot==23)success=canteen.locker().broker(id,q.lockerBroker,clock.tick());
                else if(q.kind.equals("nightlocker")&&slot==31)success=canteen.locker().withdraw(id,q.lockerReturn,clock.tick());
                else if(q.kind.equals("annexfood")&&(slot==13||slot==14))success=canteen.prepareAnnex(id,slot==13?q.privatePrep:q.privateMixed,clock.tick());
                else if(q.kind.equals("annexfood")&&slot==22)success=canteen.dispatch().consign(id,q.fosaProducer,clock.tick());
                else if(q.kind.equals("annexfood")&&slot==31){success=canteen.dispatch().pickup(id,q.fosaOffer,clock.tick());if(success){wayfinding.select(p,DistrictWayfinding.Destination.IVO);msg(p,"Lote cooperativo · entrega física a Ivo");}}
                else if(q.kind.equals("annexfood")&&slot==32)success=canteen.dispatch().release(id,q.fosaLot);
                else if(q.kind.equals("southintake")&&slot==13)success=utility.south().draw(id,clock.tick());
                else if(q.kind.equals("southintake")&&slot==22)success=utility.south().supply(id,q.southScreen,clock.tick());
                else if(q.kind.equals("southintake")&&slot==31)success=utility.south().service(id,q.southService,clock.tick());
                else if(q.kind.equals("water")&&slot==13)success=utility.draw(id,clock.day());
                else if(q.kind.equals("filter")&&slot==13)success=utility.filterWithOperator(id,q.filterFee,presentFilterOperator(),clock.tick());
                else if(q.kind.equals("filter")&&slot==38)success=q.filterOperator==null?utility.takeOperator(id,clock.tick()):utility.releaseOperator(id,q.filterOperator);
                else if(q.kind.equals("filter")&&slot==37)success=utility.filterBarter(id,q.filterBarter,clock.day());
                else if(q.kind.equals("filter")&&slot==31)success=utility.servicePump(id,q.pump,clock.tick(),day());
                else if(q.kind.equals("filter")&&slot==39)success=block(FILTER).getType()==Material.BLAST_FURNACE&&utility.freight().deliver(id,q.pumpFreightLot,clock.tick());
                else if(q.kind.equals("filter")&&slot==36)success=utility.supplyParts(id,q.pumpParts,clock.tick());
                else if(q.kind.equals("filter")&&slot==33)success=utility.recycleBottle(id,q.bottle);
                else if(q.kind.equals("filter")&&slot==34){success=q.wasteClaim==null?utility.waste().pickup(id,q.wasteOffer,clock.tick()):q.wasteClaim.equals(utility.waste().claim(id));if(success){wayfinding.select(p,DistrictWayfinding.Destination.INCIDENT_WASTE);msg(p,"Custodia de residuo · contenedor municipal 33 / 102");}}
                else if(q.kind.equals("filter")&&slot==35)success=utility.waste().release(id,q.wasteClaim);
                else if(q.kind.equals("filter")&&q.mediaQuotes.containsKey(slot))success=utility.supplyMedia(id,q.mediaQuotes.get(slot),day());
                else if(q.kind.equals("lab")&&slot==13)success=utility.serum(id,day());
                else if(q.kind.equals("lab")&&slot>=14&&slot<=17)success=utility.serumBatch(id,slot==14?2:3,slot==14?1:slot-14,day());
                else if(q.kind.equals("mill")&&slot>=10&&slot<=15)success=utility.mill(id,1+(slot-10)/2,(slot-10)%2==1);
                else if(q.plotIndex>=0&&(slot>=13&&slot<=18||slot>=22&&slot<=27))success=q.plot==null?utility.plant(id,q.plotIndex,clock.tick(),slot>=22?slot-22:slot-13,java.util.concurrent.ThreadLocalRandom.current().nextInt(100),slot>=22):slot==13&&utility.harvest(id,q.plotIndex,q.plot,clock.tick(),day());
            }else if(q.kind.equals("clinic")){
                if(q.implants.containsKey(slot)){release(id);clock.flush();success=clinic.operate(id,q.implants.get(slot),clock.tick());if(success)applyNeeds(p);}
                else if(q.clinicalPractice.containsKey(slot)){String[] offer=q.clinicalPractice.get(slot).split(":");success=clinic.practice(id,offer[0],q.clinicalTraining,Integer.parseInt(offer[1]),day());}
                else if(q.clinicalPerks.containsKey(slot))success=clinicalSpecialization.unlock(id,q.clinicalPerks.get(slot));
                else if(q.clinicalSupply.containsKey(slot)){String[] offer=q.clinicalSupply.get(slot).split(":");success=clinic.supply(id,offer[0],Integer.parseInt(offer[1]),day());}
                else if(p.hasPermission("district.admin")&&q.fabrication.containsKey(slot)){String[] offer=q.fabrication.get(slot).split(":");success=clinic.fabricate(offer[0],Integer.parseInt(offer[1]),q.workCash,q.workEl);}
            }
        }catch(IOException ex){bound=false;getLogger().severe("ND_PAPER_LEDGER_HALTED");}
        q.spent=true;msg(p,success?"Operación registrada":"Oferta modificada o requisitos no satisfechos");
        Bukkit.getScheduler().runTask(this,()->{if(admitted(p)&&p.getOpenInventory().getTopInventory()==q.inventory)open(p,q.kind);});
    }
    @EventHandler public void portal(PlayerPortalEvent e){if(active&&bound&&e.getPlayer().getWorld()==world&&e.getPlayer().getGameMode()==GameMode.SURVIVAL)e.setCancelled(true);}
    @EventHandler public void hunger(FoodLevelChangeEvent e){if(e.getEntity() instanceof Player p&&admitted(p))e.setCancelled(true);}
    @EventHandler public void drag(InventoryDragEvent e){if(e.getWhoClicked().getWorld()==world)e.setCancelled(true);}
    @EventHandler public void drop(PlayerDropItemEvent e){if(e.getPlayer().getWorld()==world)e.setCancelled(true);}
    @EventHandler public void damage(EntityDamageByEntityEvent e){
        if(e.getEntity().getWorld()!=world)return;
        if(e.getEntity() instanceof Player victim&&admitted(victim)&&!trauma.grace(victim.getUniqueId(),clock.tick())&&wildlifeActors!=null&&(wildlifeActors.hostile(e.getDamager(),victim)||blackwaterActor.hostile(e.getDamager(),victim,clock.tick())||interventionActors.hostile(e.getDamager(),victim,clock.tick()))){double damage=blackwaterActor.hostile(e.getDamager(),victim,clock.tick())?blackwaterActor.damage():interventionActors.hostile(e.getDamager(),victim,clock.tick())?interventionActors.damage():wildlifeActors.damage();if(focused(victim))damage*=talents.has(victim.getUniqueId(),ResidentTalents.Talent.RECOVERY_NERVE)?.85:.9;
            var profile=clinic.profile(victim.getUniqueId());damage*=1-Math.min(.3,profile.stat(Cyberware.Stat.ARMOR)*.04);
            if(clinic.active(victim.getUniqueId(),Cyberware.Ability.BRACE,clock.tick()))damage*=.8;
            e.setDamage(damage);release(victim.getUniqueId());return;}
        e.setCancelled(true);
        if(!active||!bound||sewerActors==null||!(e.getDamager() instanceof Player p)||!(sewerActors.tagged(e.getEntity())||wildlifeActors.tagged(e.getEntity())||blackwaterActor.tagged(e.getEntity())||interventionActors.tagged(e.getEntity())))return;
        try{
            if(!admitted(p)||!presentation.hand(p,PresentationPolicy.WEAPON)||!huntTarget(p,e.getEntity(),3))return;
            clock.flush();UUID id=p.getUniqueId();double distance=p.getEyeLocation().distance(e.getEntity().getLocation().add(0,.3,0));
            var attack=equipment.attack(id,false,distance,clock.tick());
            if(attack!=null){release(id);applyHunt(p,e.getEntity(),attack.damage(),3,clock.tick());}
        }
        catch(IOException ex){bound=false;getLogger().severe("ND_PAPER_SEWER_HALTED");}
    }
    @EventHandler public void environmentDamage(EntityDamageEvent e){
        if(e.getEntity() instanceof Player p&&admitted(p)&&e.getCause()==EntityDamageEvent.DamageCause.FALL){UUID id=p.getUniqueId();var cargo=economy.delivery(id);var profile=clinic.profile(id);double safe=profile.stat(Cyberware.Stat.SAFE_FALL)+(cargo!=null&&cargo.phase()==2&&talents.has(id,ResidentTalents.Talent.CARGO_BALANCE)?2:0);e.setDamage(Math.max(0,e.getDamage()-safe)*(1-Math.min(.5,profile.stat(Cyberware.Stat.FALL_REDUCTION))));}
        if((sewerActors!=null&&sewerActors.tagged(e.getEntity()))||(residents!=null&&residents.tagged(e.getEntity()))||(wildlifeActors!=null&&wildlifeActors.tagged(e.getEntity()))||(blackwaterActor!=null&&blackwaterActor.tagged(e.getEntity()))||(interventionActors!=null&&interventionActors.tagged(e.getEntity())))e.setCancelled(true);}
    @EventHandler public void interventionTarget(EntityTargetLivingEntityEvent e){if(interventionActors!=null&&interventionActors.tagged(e.getEntity())&&e.getTarget()!=null&&(!(e.getTarget() instanceof Player p)||!admitted(p)||!interventionActors.allowed(p,clock.tick())||!interventions.mayFight(p.getUniqueId(),clock.tick())))e.setCancelled(true);}
    private void cancelCustody(UUID id)throws IOException{
        var pumpFreight=utility.freight().custody(id);if(pumpFreight!=null&&!utility.freight().release(id,pumpFreight))throw new IOException("Pump freight custody");
        var freight=economy.surplus().custody(id);if(freight!=null&&!economy.surplus().release(id,freight))throw new IOException("Surplus freight custody");
        var waste=utility.waste().claim(id);if(waste!=null&&!utility.waste().release(id,waste))throw new IOException("Utility waste custody");
        var nightLot=nightSupply.custody(id);if(nightLot!=null&&!nightSupply.release(id,nightLot))throw new IOException("Night food custody");
        var fosaLot=canteen.dispatch().custody(id);if(fosaLot!=null&&!canteen.dispatch().release(id,fosaLot))throw new IOException("Cooperative food custody");
        var delivery=economy.delivery(id);if(delivery!=null&&!economy.cancelDelivery(id,delivery))throw new IOException("Cargo custody");
        var mechanic=economy.mechanic(id);if(mechanic!=null&&!economy.cancelMechanic(id,mechanic))throw new IOException("Kit custody");
        var kitchen=canteen.job(id);if(kitchen!=null&&!canteen.cancel(id,kitchen))throw new IOException("Kitchen custody");
        var meal=pizza.job(id);if(meal!=null&&!pizza.cancel(id,meal))throw new IOException("Pizza custody");
        var chemical=chemistry.job(id);if(chemical!=null&&!chemistry.cancel(id,chemical))throw new IOException("Chemical custody");
        var gear=equipment.order(id);if(gear!=null&&!equipment.cancel(id,gear))throw new IOException("Gear custody");
        var urgent=priorities.order(id);if(urgent!=null&&!priorities.cancel(id,urgent))throw new IOException("Priority custody");
        var intervention=interventions.contract(id);if(intervention!=null&&!interventions.cancel(id,intervention,clock.tick(),true))throw new IOException("Intervention custody");
    }
    private boolean managed(Player p){return active&&bound&&p!=null&&p.getGameMode()==GameMode.SURVIVAL&&ready.contains(p.getUniqueId());}
    @EventHandler(priority=EventPriority.HIGH) public void residentDeath(PlayerDeathEvent e){
        Player p=e.getEntity();if(!managed(p)||p.getWorld()!=world)return;
        UUID id=p.getUniqueId();release(id);clinic.revokeParticipant(id);equipmentExchange.revoke(id);materialExchange.revoke(id);lastInjury.remove(id);
        e.setKeepInventory(true);e.getDrops().clear();e.setKeepLevel(true);e.setDroppedExp(0);
        flushNeeds(id);if(!bound)return;
        try{clock.flush();if(trauma.pending(id)==0&&!trauma.death(id,clock.tick()))throw new IOException("Death commit");cancelCustody(id);}
        catch(IOException ex){bound=false;getLogger().severe("ND_PAPER_TRAUMA_HALTED");}
    }
    @EventHandler public void residentRespawn(PlayerRespawnEvent e){
        Player p=e.getPlayer();if(!managed(p)||trauma.pending(p.getUniqueId())==0)return;
        if(walkable(TRAUMA_BAY))e.setRespawnLocation(new Location(world,TRAUMA_BAY[0]+.5,TRAUMA_BAY[1],TRAUMA_BAY[2]+.5));
    }
    private boolean arriveTrauma(Player p)throws IOException{
        if(!managed(p)||p.isDead()||trauma.pending(p.getUniqueId())==0)return false;
        UUID id=p.getUniqueId();int serial=trauma.pending(id);
        if(!walkable(TRAUMA_BAY)){p.kick(Component.text("C02 · punto de recuperación no disponible"));return true;}
        release(id);p.closeInventory();p.leaveVehicle();clock.flush();cancelCustody(id);
        Location destination=new Location(world,TRAUMA_BAY[0]+.5,TRAUMA_BAY[1],TRAUMA_BAY[2]+.5);
        if(p.getWorld()!=world||p.getLocation().distanceSquared(destination)>4)if(!p.teleport(destination)){p.kick(Component.text("C02 · retorno no disponible"));return true;}
        p.setFallDistance(0);p.setFireTicks(0);p.setNoDamageTicks(0);p.setHealth(Math.min(maxHealth(p),Math.max(1,trauma.arrivalHealth(id))));
        if(!trauma.arrive(id,serial,clock.tick()))throw new IOException("Arrival commit");
        lastInjury.put(id,clock.tick());applyNeeds(p);msg(p,"C02 · Recuperación · deuda "+trauma.debt(id)+" cr · hambre y sed conservadas");return true;
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true) public void residentInjury(EntityDamageEvent e){
        if(e.getEntity() instanceof Player pending&&pending.getWorld()==world&&
            (!pending.hasPermission("district.admin")&&!admitted(pending)||managed(pending)&&trauma.pending(pending.getUniqueId())!=0)){
            e.setCancelled(true);return;
        }
        if(e.getEntity() instanceof Player p&&admitted(p)){
            if(trauma.grace(p.getUniqueId(),clock.tick())){e.setCancelled(true);return;}
            if(e.getFinalDamage()>0){lastInjury.put(p.getUniqueId(),clock.tick());release(p.getUniqueId());}
        }
    }
    @EventHandler public void regeneration(EntityRegainHealthEvent e){if(e.getEntity() instanceof Player p&&admitted(p))e.setCancelled(true);}
    private void revokeSessionActions(Player p){
        UUID id=p.getUniqueId();release(id);clinic.revokeParticipant(id);equipmentExchange.revoke(id);materialExchange.revoke(id);
        lastInjury.remove(id);wayfinding.clear(id);flushNeeds(id);p.closeInventory();p.setWalkSpeed(.2f);
    }
    @EventHandler public void worldChanged(PlayerChangedWorldEvent e){
        Player p=e.getPlayer();if(e.getFrom()!=world&&p.getWorld()!=world)return;
        revokeSessionActions(p);
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void modeChanged(PlayerGameModeChangeEvent e){
        if(e.getPlayer().getWorld()==world)revokeSessionActions(e.getPlayer());
    }

    @EventHandler public void actorInteract(PlayerInteractEntityEvent e){
        if(blackwaterActor!=null&&blackwaterActor.tagged(e.getRightClicked())){e.setCancelled(true);return;}
        if(interventionActors!=null&&interventionActors.tagged(e.getRightClicked())){e.setCancelled(true);return;}
        if(residents!=null&&residents.tagged(e.getRightClicked())){
            e.setCancelled(true);
            if(!admitted(e.getPlayer())||e.getHand()!=EquipmentSlot.HAND)return;
            var role=residents.role(e.getRightClicked());
            if(role==null)return;
            if(role.guard()&&residents.nearby(e.getPlayer(),role))open(e.getPlayer(),"guard:"+role.name());
            else if(role.page.isEmpty()||!residents.accessible(e.getPlayer(),role.page))msg(e.getPlayer(),role.label+" · "+residents.activity(role));
            else service(e.getPlayer(),role.page);
            return;
        }
        if(wildlifeActors!=null&&wildlifeActors.tagged(e.getRightClicked())){
            e.setCancelled(true);Player p=e.getPlayer();if(!admitted(p)||e.getHand()!=EquipmentSlot.HAND||recovery.containsKey(p.getUniqueId())||advancedJobs.containsKey(p.getUniqueId()))return;
            try{clock.flush();wildlifeActors.interact(p,e.getRightClicked(),clock.tick(),a->presentation.hand(a,PresentationPolicy.ADVANCED));}catch(IOException ex){bound=false;}return;
        }
        if(sewerActors==null||!sewerActors.tagged(e.getRightClicked()))return;e.setCancelled(true);
        if(!active||!bound||e.getHand()!=EquipmentSlot.HAND)return;
        try{clock.flush();sewerActors.interact(e.getPlayer(),e.getRightClicked(),clock.tick(),day(),this::admitted);}
        catch(IOException ex){bound=false;getLogger().severe("ND_PAPER_SEWER_HALTED");}
    }
    @EventHandler public void actorInteractAt(PlayerInteractAtEntityEvent e){actorInteract(e);}
    @EventHandler public void actorDeath(EntityDeathEvent e){if((sewerActors!=null&&sewerActors.tagged(e.getEntity()))||(residents!=null&&residents.tagged(e.getEntity()))||(wildlifeActors!=null&&wildlifeActors.tagged(e.getEntity()))||(blackwaterActor!=null&&blackwaterActor.tagged(e.getEntity()))||(interventionActors!=null&&interventionActors.tagged(e.getEntity()))){e.getDrops().clear();e.setDroppedExp(0);}}
    @EventHandler public void actorBreed(EntityBreedEvent e){if((sewerActors!=null&&(sewerActors.tagged(e.getMother())||sewerActors.tagged(e.getFather())))||(residents!=null&&(residents.tagged(e.getMother())||residents.tagged(e.getFather()))))e.setCancelled(true);}
    @EventHandler public void wildlifeBlock(EntityChangeBlockEvent e){if(wildlifeActors!=null&&wildlifeActors.tagged(e.getEntity()))e.setCancelled(true);}
    @EventHandler public void breakBlock(BlockBreakEvent e){if(e.getBlock().getWorld()==world){if(!e.getPlayer().hasPermission("district.admin"))e.setCancelled(true);else {bound=false;if(physicalAudit!=null)physicalAudit.invalidate();}}}
    @EventHandler public void placeBlock(BlockPlaceEvent e){if(e.getBlock().getWorld()==world){if(!e.getPlayer().hasPermission("district.admin"))e.setCancelled(true);else {bound=false;if(physicalAudit!=null)physicalAudit.invalidate();}}}
}
