package dev.cyberspace.lab;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A deliberately bounded fixture, not the district runtime. No production save or mod APIs. */
public final class VanillaLab extends JavaPlugin implements Listener {
    private NamespacedKey itemKey, ownerKey, stageKey, fixtureKey;
    private World world;
    private UUID packId;
    private String packUrl, packHash;
    private boolean enabled;
    private final Set<UUID> ready = new HashSet<>();
    private final Map<UUID, Long> lastPulse = new HashMap<>();
    private final List<Entity> fixtures = new ArrayList<>();
    private Location creatureHome;
    private Slime creature;
    private ItemDisplay model;
    private int phase, respawn;
    private boolean live;

    @Override public void onEnable() {
        saveDefaultConfig();
        itemKey=new NamespacedKey(this,"item");
        ownerKey=new NamespacedKey(this,"owner");
        stageKey=new NamespacedKey(this,"stage");
        fixtureKey=new NamespacedKey(this,"fixture");
        enabled=getConfig().getBoolean("enabled");
        if (!enabled) { getLogger().info("ND_VANILLA_DISABLED (explicit opt-in required)"); return; }
        world=Bukkit.getWorld(getConfig().getString("world","nd_vanilla_lab"));
        packUrl=getConfig().getString("pack-url","");
        packHash=getConfig().getString("pack-sha1","").toLowerCase(Locale.ROOT);
        try {
            URI uri=URI.create(packUrl);
            if(world==null || !world.getName().equals("nd_vanilla_lab") ||
                !Bukkit.getOnlineMode() || !Bukkit.getMinecraftVersion().equals("1.21.1") ||
                !packHash.matches("[0-9a-f]{40}") || uri.getHost()==null ||
                !Set.of("http","https").contains(uri.getScheme()))
                throw new IllegalArgumentException("wrong version/world, online-mode or pack configuration");
        } catch(RuntimeException ex) { enabled=false; getLogger().severe("ND_VANILLA_CONFIG_REJECTED"); return; }
        packId=UUID.nameUUIDFromBytes(("nd-vanilla:"+packHash).getBytes(StandardCharsets.UTF_8));
        Bukkit.getPluginManager().registerEvents(this,this);
        Bukkit.getScheduler().runTaskTimer(this,this::animate,5L,5L);
        Bukkit.getOnlinePlayers().forEach(this::request);
        getLogger().info("ND_VANILLA_ENABLED version=1.21.1");
    }
    @Override public void onDisable(){ clearFixtures(); ready.clear(); lastPulse.clear(); }
    private void request(Player p) {
        ready.remove(p.getUniqueId());
        p.setResourcePack(packId,packUrl,packHash,Component.text("NEON DISTRICT — laboratorio visual"),true);
    }
    @EventHandler public void join(PlayerJoinEvent e){request(e.getPlayer());}
    @EventHandler public void quit(PlayerQuitEvent e){ready.remove(e.getPlayer().getUniqueId());lastPulse.remove(e.getPlayer().getUniqueId());}
    @EventHandler public void pack(PlayerResourcePackStatusEvent e){
        if(!packId.equals(e.getID()))return;
        if(e.getStatus()==PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED)ready.add(e.getPlayer().getUniqueId());
        else ready.remove(e.getPlayer().getUniqueId());
    }
    private boolean admitted(Player p) {
        return enabled && live && p.getWorld()==world && p.getGameMode()==GameMode.SURVIVAL && ready.contains(p.getUniqueId());
    }
    private int stage(Player p){return p.getPersistentDataContainer().getOrDefault(stageKey,PersistentDataType.INTEGER,0);}
    private void stage(Player p,int value){p.getPersistentDataContainer().set(stageKey,PersistentDataType.INTEGER,value);p.saveData();}
    private String role(Entity e){return e.getPersistentDataContainer().getOrDefault(fixtureKey,PersistentDataType.STRING,"");}
    private void tag(Entity e,String name){e.getPersistentDataContainer().set(fixtureKey,PersistentDataType.STRING,name);e.setPersistent(false);fixtures.add(e);}
    private ItemStack item(LabRules.Item kind,Player owner){
        ItemStack stack=new ItemStack(Material.PAPER);
        ItemMeta meta=stack.getItemMeta();
        meta.displayName(Component.text(kind.title));
        meta.setCustomModelData(kind.model);
        meta.getPersistentDataContainer().set(itemKey,PersistentDataType.STRING,kind.name());
        if(owner!=null)meta.getPersistentDataContainer().set(ownerKey,PersistentDataType.STRING,owner.getUniqueId().toString());
        stack.setItemMeta(meta);return stack;
    }
    private boolean isLab(ItemStack stack){return stack!=null && stack.hasItemMeta() &&
        stack.getItemMeta().getPersistentDataContainer().has(itemKey,PersistentDataType.STRING);}
    private boolean owned(ItemStack stack,LabRules.Item kind,Player p){
        if(stack==null || stack.getType()!=Material.PAPER || stack.getAmount()!=1 || !stack.hasItemMeta())return false;
        ItemMeta m=stack.getItemMeta();
        return kind.name().equals(m.getPersistentDataContainer().get(itemKey,PersistentDataType.STRING)) &&
            p.getUniqueId().toString().equals(m.getPersistentDataContainer().get(ownerKey,PersistentDataType.STRING)) &&
            m.hasCustomModelData() && m.getCustomModelData()==kind.model;
    }
    private int slot(Player p,LabRules.Item kind){
        for(int i=0;i<36;i++)if(owned(p.getInventory().getItem(i),kind,p))return i;
        return -1;
    }
    private int empty(Player p){for(int i=0;i<36;i++){ItemStack s=p.getInventory().getItem(i);if(s==null || s.getType().isAir())return i;}return -1;}
    private boolean near(Player p,Entity e){return admitted(p) && e!=null && e.isValid() && e.getWorld()==world &&
        p.getLocation().distanceSquared(e.getLocation())<=25 && p.hasLineOfSight(e);}
    private void message(Player p,String text){p.sendActionBar(Component.text(text));}
    private void clearFixtures(){
        live=false;
        for(Entity e:fixtures)if(e.isValid())e.remove();
        fixtures.clear();creature=null;model=null;creatureHome=null;
    }
    @Override public boolean onCommand(CommandSender sender,Command cmd,String label,String[] args){
        if(!sender.hasPermission("ndlab.admin"))return true;
        if(args.length==1 && args[0].equals("status")){
            sender.sendMessage("ND lab: enabled="+enabled+" live="+live+" packReady="+ready.size()+" tracked="+fixtures.size());return true;
        }
        if(!enabled || args.length!=1 || !args[0].equals("setup"))return false;
        // All four stations are inside one loaded spawn chunk; never modify blocks or production worlds.
        Location s=world.getSpawnLocation();
        int x=(s.getBlockX()>>4)*16+8,z=(s.getBlockZ()>>4)*16+8,y=s.getBlockY();
        Location origin=new Location(world,x+.5,y,z+.5);
        Location[] points={origin.clone().add(-5,0,-3),origin.clone().add(-1,0,-3),
            origin.clone().add(3,0,-3),origin.clone().add(0,0,4)};
        if(!world.isChunkLoaded(x>>4,z>>4)){sender.sendMessage("Load the spawn chunk first.");return true;}
        for(Location at:points)if(!at.getBlock().isEmpty() || !at.clone().add(0,1,0).getBlock().isEmpty() ||
            !at.clone().add(0,-1,0).getBlock().getType().isSolid()){
            sender.sendMessage("Fixture needs flat solid ground and two air blocks at spawn.");return true;
        }
        clearFixtures();
        // Remove previously unloaded fixture remnants only in this disposable chunk.
        for(Entity e:origin.getChunk().getEntities())if(!role(e).isEmpty())e.remove();
        try {
            Interaction node=world.spawn(points[0],Interaction.class,e->{e.setInteractionWidth(1.2f);e.setInteractionHeight(1.3f);e.setResponsive(true);tag(e,"resource");});
            display(node.getLocation().add(0,.65,0),LabRules.Item.RESOURCE,"resource_visual",.9f);
            npc(points[1],"vendor","Taro / intercambio");
            npc(points[2],"clinic","Clínica / óptica");
            creatureHome=points[3];
            live=true;respawn=0;spawnCreature();
        }catch(RuntimeException ex){clearFixtures();getLogger().warning("ND_VANILLA_SETUP_FAILED "+ex.getClass().getSimpleName());sender.sendMessage("Setup failed; fixture removed.");return true;}
        sender.sendMessage("ND_VANILLA_SETUP_PASS (fixture spawned; not a client test)");return true;
    }
    private void npc(Location at,String role,String name){
        world.spawn(at,Villager.class,e->{e.setAI(false);e.setInvulnerable(true);e.setSilent(true);e.setCollidable(false);
            e.customName(Component.text(name));e.setCustomNameVisible(true);tag(e,role);});
    }
    private ItemDisplay display(Location at,LabRules.Item kind,String name,float scale){
        return world.spawn(at,ItemDisplay.class,e->{e.setItemStack(item(kind,null));
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            e.setTransformation(new Transformation(new Vector3f(),new Quaternionf(),new Vector3f(scale),new Quaternionf()));
            e.setInterpolationDuration(5);e.setInvulnerable(true);tag(e,name);});
    }
    private void spawnCreature(){
        creature=world.spawn(creatureHome,Slime.class,e->{e.setSize(2);e.setAI(false);e.setInvisible(true);e.setSilent(true);
            e.setCollidable(false);e.setRemoveWhenFarAway(false);e.setGravity(false);e.setHealth(e.getMaxHealth());tag(e,"creature");});
        model=display(creatureHome.clone().add(0,.55,0),LabRules.Item.CREATURE,"creature_visual",1.5f);
    }
    private void animate(){
        if(!live || creatureHome==null)return;
        if(!creatureHome.isChunkLoaded()){clearFixtures();return;}
        // All references must remain valid while the fixture is active.
        if(fixtures.stream().anyMatch(e->e!=creature && e!=model && !e.isValid())){clearFixtures();return;}
        if(creature==null || model==null || !creature.isValid() || !model.isValid()){
            if(creature!=null || model!=null){removeCreature();respawn=12;}
            if(respawn>0){respawn--;return;}
            spawnCreature();return;
        }
        phase=(phase+1)%40;
        float bob=(float)(.10*Math.sin(phase*Math.PI/5));
        model.setInterpolationDelay(0);
        model.setTransformation(new Transformation(new Vector3f(0,bob,0),
            new Quaternionf().rotateY((float)(.15*Math.sin(phase*Math.PI/10))),new Vector3f(1.5f),new Quaternionf()));
    }
    private void removeCreature(){
        if(creature!=null){creature.remove();fixtures.remove(creature);}
        if(model!=null){model.remove();fixtures.remove(model);}
        creature=null;model=null;
    }
    @EventHandler public void interactEntity(PlayerInteractEntityEvent e){
        Entity target=e.getRightClicked();String r=role(target);
        if(r.isEmpty())return;
        e.setCancelled(true);
        if(e.getHand()!=EquipmentSlot.HAND || !near(e.getPlayer(),target))return;
        Player p=e.getPlayer();
        switch(r){
            case "resource" -> {
                int index=empty(p);
                if(LabRules.next(stage(p),LabRules.Action.RECOVER,true,true,index>=0)==1 && stage(p)==0){
                    p.getInventory().setItem(index,item(LabRules.Item.RESOURCE,p));stage(p,1);message(p,"Condensado recuperado");
                }else message(p,"Recurso ya recuperado o inventario lleno");
            }
            case "vendor","clinic" -> open(p,target,r);
            case "creature" -> pulse(p,p.getInventory().getItemInMainHand());
            default -> {}
        }
    }
    @EventHandler public void interactAt(PlayerInteractAtEntityEvent e){interactEntity(e);}
    private static final class Quote implements InventoryHolder {
        final UUID player, npc;final int stage;final String role;final long expiry;
        Inventory inventory;boolean consumed;
        Quote(Player p,Entity e,int stage,String role){player=p.getUniqueId();npc=e.getUniqueId();this.stage=stage;this.role=role;expiry=System.nanoTime()+20_000_000_000L;}
        @Override public Inventory getInventory(){return inventory;}
    }
    private void open(Player p,Entity npc,String role){
        int s=stage(p);Quote q=new Quote(p,npc,s,role);
        q.inventory=Bukkit.createInventory(q,27,Component.text(role.equals("clinic")?"ND // Clínica":"ND // Taller"));
        if(role.equals("vendor") && s==1)q.inventory.setItem(13,item(LabRules.Item.IMPLANT,null));
        if(role.equals("clinic") && s==2)q.inventory.setItem(13,item(LabRules.Item.IMPLANT,null));
        if(role.equals("vendor") && s==3)q.inventory.setItem(13,item(LabRules.Item.PULSE,null));
        if(q.inventory.getItem(13)==null){message(p,"No hay servicio disponible en esta etapa");return;}
        p.openInventory(q.inventory);
        message(p,s==1?"Intercambiar 1 condensado":s==2?"Instalar implante":"Retirar pulso de prueba");
    }
    @EventHandler public void click(InventoryClickEvent e){
        if(!(e.getWhoClicked() instanceof Player p) || p.getWorld()!=world)return;
        Inventory top=e.getView().getTopInventory();
        if(!(top.getHolder() instanceof Quote q)){
            // Fixture server is not a general Minecraft economy. Only personal inventory rearrangement.
            if(top.getType()!=InventoryType.CRAFTING || e.getRawSlot()<top.getSize() || e.isShiftClick() ||
                e.getClick()==ClickType.DOUBLE_CLICK || e.getClick()==ClickType.DROP || e.getClick()==ClickType.CONTROL_DROP)e.setCancelled(true);
            return;
        }
        e.setCancelled(true);
        if(e.getRawSlot()!=13 || e.getClick()!=ClickType.LEFT || q.consumed || !q.player.equals(p.getUniqueId()) ||
            q.stage!=stage(p) || System.nanoTime()>q.expiry || !near(p,Bukkit.getEntity(q.npc)) ||
            !q.role.equals(role(Bukkit.getEntity(q.npc))))return;
        q.consumed=true;
        int index=-1,next=q.stage;
        if(q.role.equals("vendor") && q.stage==1){
            index=slot(p,LabRules.Item.RESOURCE);next=LabRules.next(q.stage,LabRules.Action.EXCHANGE,true,index>=0,true);
            if(next==2)p.getInventory().setItem(index,item(LabRules.Item.IMPLANT,p));
        }else if(q.role.equals("clinic") && q.stage==2){
            index=slot(p,LabRules.Item.IMPLANT);next=LabRules.next(q.stage,LabRules.Action.INSTALL,true,index>=0,true);
            if(next==3)p.getInventory().setItem(index,null);
        }else if(q.role.equals("vendor") && q.stage==3){
            index=empty(p);next=LabRules.next(q.stage,LabRules.Action.ARM,true,true,index>=0);
            if(next==4)p.getInventory().setItem(index,item(LabRules.Item.PULSE,p));
        }
        if(next!=q.stage)stage(p,next);
        message(p,next==q.stage?"Requisitos no satisfechos":next==3?"Implante instalado":next==4?"Pulso listo":"Intercambio completado");
        Bukkit.getScheduler().runTask(this,()->{if(p.getOpenInventory().getTopInventory()==q.inventory)p.closeInventory();});
    }
    @EventHandler public void drag(InventoryDragEvent e){if(e.getWhoClicked().getWorld()==world)e.setCancelled(true);}
    @EventHandler public void drop(PlayerDropItemEvent e){if(isLab(e.getItemDrop().getItemStack()))e.setCancelled(true);}
    @EventHandler public void death(PlayerDeathEvent e){if(e.getEntity().getWorld()==world){e.setKeepInventory(true);e.getDrops().clear();}}
    @EventHandler public void protect(EntityDamageEvent e){if(!role(e.getEntity()).isEmpty())e.setCancelled(true);}
    @EventHandler public void use(PlayerInteractEvent e){
        if(e.getHand()!=EquipmentSlot.HAND || (e.getAction()!=Action.RIGHT_CLICK_AIR && e.getAction()!=Action.RIGHT_CLICK_BLOCK))return;
        Player p=e.getPlayer();ItemStack held=e.getItem();
        if(!isLab(held))return;
        e.setCancelled(true);
        pulse(p,held);
    }
    private void pulse(Player p,ItemStack held){
        if(!admitted(p)||stage(p)!=4||!owned(held,LabRules.Item.PULSE,p)||creature==null||!creature.isValid())return;
        long now=System.nanoTime(),last=lastPulse.getOrDefault(p.getUniqueId(),now-1_000_000_000L);
        if(now-last<650_000_000L)return;
        lastPulse.put(p.getUniqueId(),now);
        RayTraceResult hit=world.rayTrace(p.getEyeLocation(),p.getEyeLocation().getDirection(),8,
            FluidCollisionMode.NEVER,false,0.0,target->target==creature);
        p.swingMainHand();
        if(hit==null || hit.getHitEntity()!=creature){message(p,"Pulso sin objetivo");return;}
        if(creature.getHealth()>2){creature.setHealth(creature.getHealth()-2);message(p,"Constructo dañado");return;}
        int free=empty(p);
        if(LabRules.next(stage(p),LabRules.Action.FINISH,true,true,free>=0)!=5){message(p,"Libera una ranura");return;}
        p.getInventory().setItem(free,item(LabRules.Item.LOOT,p));
        stage(p,5);removeCreature();respawn=12;message(p,"Núcleo recuperado");
    }
}
