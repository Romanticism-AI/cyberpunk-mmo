package dev.cyberspace.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.cyberspace.Cyberspace;
import dev.cyberspace.workshop.RpgNet;
import dev.cyberspace.workshop.RpgView;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid=Cyberspace.ID,value=Dist.CLIENT)
public final class RpgClient {
    private static final KeyMapping OPEN=new KeyMapping("key.cyberspace.rpg",InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_P,"key.categories.cyberspace");
    private static final KeyMapping CAST=new KeyMapping("key.cyberspace.rpg_cast",InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_V,"key.categories.cyberspace");
    private static String bound="";
    @SubscribeEvent public static void keys(RegisterKeyMappingsEvent e){e.register(OPEN);e.register(CAST);}
    @SubscribeEvent public static void tick(ClientTickEvent.Post e){
        var mc=Minecraft.getInstance();
        while(OPEN.consumeClick())if(mc.player!=null&&mc.screen==null)request("open","");
        while(CAST.consumeClick())if(mc.player!=null&&mc.screen==null&&!bound.isEmpty())request("cast",bound);
    }
    @SubscribeEvent public static void disconnect(ClientPlayerNetworkEvent.LoggingOut e){bound="";}
    static String bound(){return bound;}
    static void bind(String ability){bound=ability;}
    static void request(String action,String value){PacketDistributor.sendToServer(new RpgNet.Request(action,value));}
    public static void receive(RpgNet.Snapshot packet){
        var mc=Minecraft.getInstance();if(mc.player==null)return;
        try{
            var view=RpgView.decode(packet.json());
            if(!bound.isEmpty()&&view.nodes().stream().noneMatch(n->n.state().equals("OWNED")&&n.ability().equals(bound)))bound="";
            if(mc.screen instanceof RpgScreen screen)screen.update(view);
            else if(packet.open()&&mc.screen==null)mc.setScreen(new RpgScreen(view));
        }catch(RuntimeException invalid){/* Reject malformed catalogue. */}
    }
}
