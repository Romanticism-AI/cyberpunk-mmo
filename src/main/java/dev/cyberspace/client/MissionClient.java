package dev.cyberspace.client;

import dev.cyberspace.Cyberspace;
import dev.cyberspace.workshop.MissionJournal;
import dev.cyberspace.workshop.MissionNet;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid=Cyberspace.ID,value=Dist.CLIENT)
public final class MissionClient {
    private static final KeyMapping KEY=new KeyMapping("key.cyberspace.missions",InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_J,"key.categories.cyberspace");
    @SubscribeEvent public static void keys(RegisterKeyMappingsEvent e){e.register(KEY);}
    @SubscribeEvent public static void tick(ClientTickEvent.Post e){
        while(KEY.consumeClick())if(Minecraft.getInstance().player!=null&&Minecraft.getInstance().screen==null)PacketDistributor.sendToServer(new MissionNet.Request("open"));
    }
    @SubscribeEvent public static void disconnect(ClientPlayerNetworkEvent.LoggingOut e){
        if(Minecraft.getInstance().screen instanceof MissionScreen)Minecraft.getInstance().setScreen(null);
    }
    public static void receive(MissionNet.Snapshot packet){
        var mc=Minecraft.getInstance();if(mc.player==null)return;
        try{
            var data=MissionJournal.decode(packet.data());
            if(mc.screen instanceof MissionScreen screen)screen.update(data);
            else if(packet.open())mc.setScreen(new MissionScreen(data));
        }catch(RuntimeException ignored){/* Malformed/version mismatched snapshots cannot execute an action. */}
    }
}
