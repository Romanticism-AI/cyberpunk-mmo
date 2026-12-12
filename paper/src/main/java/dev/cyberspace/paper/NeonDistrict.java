package dev.cyberspace.paper;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import dev.cyberspace.cyberware.Cyberware;

/** First canonical Paper increment: physical map binding, account ledger and private Link. */
public final class NeonDistrict extends JavaPlugin implements Listener {
    private World world;
    private ResidentStore store;
    private UUID packId;
    private String url,hash;
    private boolean bound,active;
    private final Set<UUID> ready=new HashSet<>();
    // Exact authored geometry locations: original T1 nodes + V6 ring.
    private static final int[][] NODES={{74,65,114},{74,65,118},{-36,65,96},{-15,65,143},{37,65,183},{143,65,143}};
    private static final int[][] COMPONENT_NODES={{78,65,114},{42,65,176},{166,65,116}};
    private static final int[][] LANDMARKS={{-30,65,96},{48,65,16},{48,65,184},{156,65,144}};
    private static final int[] MARA={48,65,70};
    private static final int[] MARKET={42,65,75};
    private static final int[] CLINIC={40,65,83};
    @Override public void onEnable(){
        saveDefaultConfig();
        if(!getConfig().getBoolean("enabled")){getLogger().info("ND_PAPER_DISABLED");return;}
        world=Bukkit.getWorld(getConfig().getString("world","nd_paper"));
        url=getConfig().getString("pack-url","");hash=getConfig().getString("pack-sha1","").toLowerCase(Locale.ROOT);
        try{
            URI uri=URI.create(url);
            if(world==null||!world.getName().equals("nd_paper")||!Bukkit.getOnlineMode()||!Bukkit.getMinecraftVersion().equals("1.21.1")||
                !hash.matches("[0-9a-f]{40}")||uri.getHost()==null||!Set.of("http","https").contains(uri.getScheme()))throw new IllegalArgumentException("Configuration");
            store=new ResidentStore(getDataFolder().toPath().resolve("residents.properties"));
        }catch(Exception e){getLogger().severe("ND_PAPER_CONFIG_REJECTED: "+e.getClass().getSimpleName());return;}
        packId=UUID.nameUUIDFromBytes(("neon-district:"+hash).getBytes(StandardCharsets.UTF_8));
        active=true;
        Bukkit.getPluginManager().registerEvents(this,this);
        Bukkit.getOnlinePlayers().forEach(this::request);
        getLogger().info("ND_PAPER_ACTIVE (migration, not release)");
    }
    private void request(Player p){ready.remove(p.getUniqueId());p.setResourcePack(packId,url,hash,Component.text("NEON DISTRICT"),true);}
    @EventHandler public void join(PlayerJoinEvent e){request(e.getPlayer());}
    @EventHandler public void quit(PlayerQuitEvent e){ready.remove(e.getPlayer().getUniqueId());}
    @EventHandler public void pack(PlayerResourcePackStatusEvent e){
        if(!packId.equals(e.getID()))return;
        if(e.getStatus()==PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED)ready.add(e.getPlayer().getUniqueId());else ready.remove(e.getPlayer().getUniqueId());
    }
    private boolean admitted(Player p){return active&&bound&&p.getWorld()==world&&p.getGameMode()==GameMode.SURVIVAL&&ready.contains(p.getUniqueId());}
    private boolean at(Player p,int[] pos){return p.getWorld()==world&&p.getLocation().distanceSquared(new Location(world,pos[0]+.5,pos[1]+.5,pos[2]+.5))<=25;}
    private Block block(int[] pos){return world.getBlockAt(pos[0],pos[1],pos[2]);}
    private boolean loaded(int[] pos){return world.isChunkLoaded(pos[0]>>4,pos[2]>>4);}
    private boolean bind(){
        if(!active)return false;
        if(!loaded(new int[]{48,65,69})||block(new int[]{48,65,69}).getType()!=Material.LODESTONE)return false;
        for(int[] p:LANDMARKS)if(!loaded(p)||!block(p).isEmpty()||!block(new int[]{p[0],p[1]-1,p[2]}).getType().isSolid())return false;
        for(int[] p:NODES)if(!loaded(p)||block(p).getType()!=Material.RAW_IRON_BLOCK)return false;
        for(int[] p:COMPONENT_NODES)if(!loaded(p)||block(p).getType()!=Material.REDSTONE_BLOCK)return false;
        bound=true;return true;
    }
    @Override public boolean onCommand(CommandSender s,Command c,String label,String[] args){
        if(c.getName().equals("district")&&args.length==1&&args[0].equals("status")){
            s.sendMessage("Paper migration: active="+active+" bound="+bound+" packReady="+ready.size());return true;
        }
        if(c.getName().equals("district")&&args.length==1&&args[0].equals("bind")){
            if(s.hasPermission("district.admin"))s.sendMessage(bind()?"ND_PAPER_BIND_PASS (partial physical check)":"Bind refused: configuration, chunks or geometry missing");return true;
        }
        if(!(s instanceof Player p)||!admitted(p))return true;
        if(c.getName().equals("cyberware")){open(p,"clinic");return true;}
        open(p,"link");return true;
    }
    private void msg(Player p,String text){p.sendActionBar(Component.text(text));}
    private ItemStack icon(Material material,String name,String... lore){
        ItemStack item=new ItemStack(material);ItemMeta meta=item.getItemMeta();meta.displayName(Component.text(name));
        meta.lore(Arrays.stream(lore).map(Component::text).toList());item.setItemMeta(meta);return item;
    }
    private static final class Page implements InventoryHolder {
        final UUID player;final String kind;final long expiry=System.nanoTime()+30_000_000_000L;
        Inventory inventory;boolean spent;
        Page(UUID p,String kind){player=p;this.kind=kind;}
        @Override public Inventory getInventory(){return inventory;}
    }
    private void open(Player p,String kind){
        UUID id=p.getUniqueId();Page q=new Page(id,kind);
        q.inventory=Bukkit.createInventory(q,54,Component.text("ND // "+kind.toUpperCase(Locale.ROOT)));
        if(kind.equals("link")){
            q.inventory.setItem(4,icon(Material.COMPASS,"District Link","Nivel "+RulesBridge.level(store.get(id,"xp")),"Créditos "+store.get(id,"credits"),"CH T1 "+store.get(id,"scrap")));
            q.inventory.setItem(20,icon(Material.MAP,"La Fosa","-30 / 96"));
            q.inventory.setItem(21,icon(Material.MAP,"Las Agujas","48 / 16"));
            q.inventory.setItem(22,icon(Material.MAP,"Drenaje Sur","48 / 184"));
            q.inventory.setItem(23,icon(Material.MAP,"Aduana Este","156 / 144"));
            q.inventory.setItem(31,icon(Material.CHEST,"Introducción","Visita a Mara: 48 / 70","Estado "+store.get(id,"welcome")));
        }else if(kind.equals("mara")){
            q.inventory.setItem(13,icon(Material.PAPER,"Una mano en el distrito","Entrega 2 CH T1 originales","Sin créditos; favor único"));
        }else if(kind.equals("market")){
            q.inventory.setItem(13,icon(Material.RAW_IRON,"Existencias","CH T1: "+store.global("market_scrap"),"Cotización y mercado pendientes de equivalencia"));
        }else if(kind.equals("clinic")){
            int i=0;for(Cyberware.Part part:Cyberware.CATALOG){
                if(i>=54)break;
                q.inventory.setItem(i++,icon(Material.AMETHYST_SHARD,part.label(),part.slot().name(),"Capacidad "+part.capacity(),"Precio "+part.price(),"Instalación aún no migrada"));
            }
        }
        p.openInventory(q.inventory);
    }
    @EventHandler public void interact(PlayerInteractEvent e){
        if(e.getPlayer().getWorld()!=world||e.getHand()!=EquipmentSlot.HAND||e.getAction()!=org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK)return;
        Block b=e.getClickedBlock();if(b==null)return;e.setCancelled(true);
        Player p=e.getPlayer();if(!admitted(p))return;
        int[] pos={b.getX(),b.getY(),b.getZ()};
        if(!at(p,pos))return;
        if(Arrays.equals(pos,MARKET)){open(p,"market");return;}
        if(Arrays.equals(pos,CLINIC)){open(p,"clinic");return;}
        if(Arrays.equals(pos,new int[]{48,65,69})||Arrays.equals(pos,MARA)){open(p,"mara");return;}
        for(int[] component:COMPONENT_NODES)if(Arrays.equals(pos,component)){msg(p,"Componentes: extracción pendiente de migración");return;}
        for(int i=0;i<NODES.length;i++)if(Arrays.equals(pos,NODES[i])){
            if(b.getType()!=Material.RAW_IRON_BLOCK)return;
            UUID id=p.getUniqueId();int xp=store.get(id,"xp");
            try{
                int amount=RulesBridge.recoveryYield(java.util.concurrent.ThreadLocalRandom.current().nextInt(100));
                if(store.recover(id,Integer.toString(i),System.currentTimeMillis(),90_000L,amount,9,xp))
                    msg(p,"Recuperado CH T1 x"+amount+" | bolsa "+store.get(id,"scrap")+"/9");
                else msg(p,"Depósito agotado o bolsa llena");
            }catch(IOException ex){getLogger().severe("Ledger write failed");msg(p,"Servicio detenido; no se guardó la operación");}
            return;
        }
    }
    @EventHandler public void click(InventoryClickEvent e){
        if(!(e.getWhoClicked() instanceof Player p)||p.getWorld()!=world)return;
        e.setCancelled(true);
        if(!(e.getView().getTopInventory().getHolder() instanceof Page q)||!admitted(p)||!q.player.equals(p.getUniqueId())||
           q.spent||System.nanoTime()>q.expiry||e.getRawSlot()!=13||e.getClick()!=ClickType.LEFT||!q.kind.equals("mara")||!at(p,MARA))return;
        UUID id=p.getUniqueId();int old=store.get(id,"welcome"),scrap=store.get(id,"scrap"),stock=store.global("market_scrap"),xp=store.get(id,"xp");
        if(old!=0||scrap<2||stock>98){msg(p,"Favor ya completado, faltan recursos o no hay capacidad");return;}
        q.spent=true;
        try{
            if(store.transact(id,Map.of("welcome",0,"scrap",scrap,"xp",xp),
                Map.of("welcome",1,"scrap",scrap-2,"xp",RulesBridge.welcomeXp(xp)),Map.of("market_scrap",stock),Map.of("market_scrap",stock+2)))
                msg(p,"Favor registrado. Reclamación de mochila pendiente de migración.");
        }catch(IOException ex){msg(p,"No se guardó la operación");}
        Bukkit.getScheduler().runTask(this,()->{if(p.getOpenInventory().getTopInventory()==q.inventory)p.closeInventory();});
    }
    @EventHandler public void drag(InventoryDragEvent e){if(e.getWhoClicked().getWorld()==world)e.setCancelled(true);}
    @EventHandler public void damage(EntityDamageByEntityEvent e){if(e.getEntity().getWorld()==world)e.setCancelled(true);}
    @EventHandler public void breakBlock(BlockBreakEvent e){if(e.getBlock().getWorld()==world){if(!e.getPlayer().hasPermission("district.admin"))e.setCancelled(true);else bound=false;}}
    @EventHandler public void placeBlock(BlockPlaceEvent e){if(e.getBlock().getWorld()==world&&!e.getPlayer().hasPermission("district.admin"))e.setCancelled(true);}
}
