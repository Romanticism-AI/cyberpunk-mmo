package dev.cyberspace.paper;
import java.net.InetAddress;
import java.util.UUID;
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
