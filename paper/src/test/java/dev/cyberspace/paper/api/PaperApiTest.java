package dev.cyberspace.paper;
import java.net.InetAddress;
import java.util.UUID;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;
import org.bukkit.event.inventory.*;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.io.TempDir;
import org.bukkit.*;
import org.bukkit.block.BlockFace;
import org.bukkit.event.block.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import static org.junit.jupiter.api.Assertions.*;

/** Bukkit API integration, not a running Minecraft server or client. */
class PaperApiTest {
    private ServerMock server;
    private NeonDistrict plugin;
    @BeforeEach void setup(){server=MockBukkit.mock();plugin=MockBukkit.load(NeonDistrict.class);}
    @AfterEach void teardown(){MockBukkit.unmock();}
    @Test void disabledConstructionDeniesResidentsButPreservesUpstreamRejections()throws Exception{
        assertTrue(plugin.isEnabled());
        assertFalse(plugin.getConfig().getBoolean("enabled"));
        assertTrue(server.dispatchCommand(server.getConsoleSender(),"district status"));
        var p=new PlayerMock(server,"ResidentTest",UUID.randomUUID());
        var permissions=p.addAttachment(plugin,"district.admin",false);
        var ip=InetAddress.getLoopbackAddress();
        var event=new PlayerLoginEvent(p,"localhost",ip);
        server.getPluginManager().callEvent(event);
        assertEquals(PlayerLoginEvent.Result.KICK_OTHER,event.getResult());
        var upstream=new PlayerLoginEvent(p,"localhost",ip);
        upstream.disallow(PlayerLoginEvent.Result.KICK_WHITELIST,"Not whitelisted");
        server.getPluginManager().callEvent(upstream);
        assertEquals(PlayerLoginEvent.Result.KICK_WHITELIST,upstream.getResult());
        permissions.setPermission("district.admin",true);
        assertTrue(p.hasPermission("district.admin"));
        var admin=new PlayerLoginEvent(p,"localhost",ip);
        server.getPluginManager().callEvent(admin);
        assertEquals(PlayerLoginEvent.Result.ALLOWED,admin.getResult());
    }
    @Test void projectedToolIsBoundToLedgerOwnerAndNeverOverwritesOrdinaryItems(@TempDir Path dir)throws Exception{
        var ledger=new ResidentStore(dir.resolve("residents.properties"));
        var economy=new ResidentEconomy(ledger);
        var campaign=new DistrictCampaign(ledger,economy);
        var equipment=new StreetEquipment(ledger,economy);
        var advanced=new AdvancedRecovery(ledger,economy,campaign);
        var active=new AtomicBoolean(true);
        var presentation=new EquipmentPresentation(plugin,p->active.get(),economy,equipment,advanced);
        server.getPluginManager().registerEvents(presentation,plugin);
        var p=new PlayerMock(server,"OwnerTest",UUID.randomUUID());
        var other=new PlayerMock(server,"OtherTest",UUID.randomUUID());
        UUID id=p.getUniqueId();
        assertTrue(economy.start(id));
        assertTrue(ledger.transact(id,java.util.Map.of(),java.util.Map.of("scrap",2),java.util.Map.of(),java.util.Map.of()));
        assertTrue(economy.craftWrench(id));
        var ordinary=new ItemStack(Material.STONE,3);
        p.getInventory().setItem(PresentationPolicy.BASIC,ordinary);
        presentation.sync(p);
        assertEquals(ordinary,p.getInventory().getItem(PresentationPolicy.BASIC));
        p.getInventory().setItem(PresentationPolicy.BASIC,null);
        presentation.sync(p);
        var carrier=p.getInventory().getItem(PresentationPolicy.BASIC);
        assertNotNull(carrier);assertEquals(Material.PAPER,carrier.getType());
        assertEquals(DistrictArt.wrench(),carrier.getItemMeta().getCustomModelData());
        assertTrue(carrier.getItemMeta().getPersistentDataContainer().has(new NamespacedKey(plugin,"equipment_projection"),PersistentDataType.STRING));
        p.getInventory().setHeldItemSlot(PresentationPolicy.BASIC);
        assertTrue(presentation.hand(p,PresentationPolicy.BASIC));
        var swap=new PlayerSwapHandItemsEvent(p,new ItemStack(Material.AIR),carrier.clone());
        server.getPluginManager().callEvent(swap);assertTrue(swap.isCancelled());
        other.getInventory().setItem(PresentationPolicy.BASIC,carrier.clone());
        other.getInventory().setHeldItemSlot(PresentationPolicy.BASIC);
        assertFalse(presentation.hand(other,PresentationPolicy.BASIC));
        presentation.sync(other);
        assertTrue(other.getInventory().getItem(PresentationPolicy.BASIC)==null||other.getInventory().getItem(PresentationPolicy.BASIC).getType().isAir());
        p.getInventory().setItem(8,carrier.clone());
        presentation.sync(p);
        assertTrue(p.getInventory().getItem(8)==null||p.getInventory().getItem(8).getType().isAir());
        active.set(false);presentation.sync(p);
        assertTrue(p.getInventory().getItem(PresentationPolicy.BASIC)==null||p.getInventory().getItem(PresentationPolicy.BASIC).getType().isAir());
        assertTrue(economy.wrenchOwned(id));assertEquals(80,economy.wrenchDurability(id));
    }
    @Test void nativeActionsAreBlockedRegardlessOfResidentGameMode(){
        var p=new PlayerMock(server,"NativeTest",UUID.randomUUID());
        var district=p.getWorld();
        var permission=p.addAttachment(plugin,"district.admin",false);
        server.getPluginManager().registerEvents(new WorldProtection(district),plugin);
        for(var mode:GameMode.values()){
            p.setGameMode(mode);
            var xp=new PlayerExpChangeEvent(p,10);
            server.getPluginManager().callEvent(xp);assertEquals(0,xp.getAmount());
            var eat=new PlayerItemConsumeEvent(p,new ItemStack(Material.BREAD));
            server.getPluginManager().callEvent(eat);assertTrue(eat.isCancelled());
        }
        permission.setPermission("district.admin",true);
        var admin=new PlayerExpChangeEvent(p,10);
        server.getPluginManager().callEvent(admin);assertEquals(10,admin.getAmount());
    }
    @Test void protectedMapCancelsPhysicalChangesOnlyInDistrict(){
        var district=server.addSimpleWorld("nd_paper");
        var other=server.addSimpleWorld("unrelated");
        server.getPluginManager().registerEvents(new WorldProtection(district),plugin);
        var a=district.getBlockAt(5,65,5);var b=other.getBlockAt(5,65,5);
        var local=new BlockBurnEvent(a,a.getRelative(BlockFace.UP));
        var external=new BlockBurnEvent(b,b.getRelative(BlockFace.UP));
        server.getPluginManager().callEvent(local);server.getPluginManager().callEvent(external);
        assertTrue(local.isCancelled());assertFalse(external.isCancelled());
        var liquid=new BlockFromToEvent(a,BlockFace.EAST);
        var unrelated=new BlockFromToEvent(b,BlockFace.EAST);
        server.getPluginManager().callEvent(liquid);server.getPluginManager().callEvent(unrelated);
        assertTrue(liquid.isCancelled());assertFalse(unrelated.isCancelled());
    }
}
