package dev.cyberspace.client;
import com.mojang.blaze3d.platform.InputConstants;
import dev.cyberspace.Cyberspace;
import dev.cyberspace.cyberware.*;
import java.util.*;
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
public final class CyberwareClient {
    private static final KeyMapping KEY=new KeyMapping("key.cyberspace.cyberware",InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_K,"key.categories.cyberspace");
    private static final KeyMapping QUICK=new KeyMapping("key.cyberspace.cyberware_quick",InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_G,"key.categories.cyberspace");
    private static final Map<UUID,Map<Cyberware.Slot,String>> APPEARANCE=new HashMap<>();
    @SubscribeEvent public static void keys(RegisterKeyMappingsEvent e){e.register(KEY);e.register(QUICK);}
    @SubscribeEvent public static void tick(ClientTickEvent.Post e){
        while(KEY.consumeClick())if(Minecraft.getInstance().player!=null&&Minecraft.getInstance().screen==null)PacketDistributor.sendToServer(new CyberwareNet.Request("open"));
        while(QUICK.consumeClick())if(Minecraft.getInstance().player!=null&&Minecraft.getInstance().screen==null)PacketDistributor.sendToServer(new CyberwareNet.Request("activate_default"));
    }
    @SubscribeEvent public static void disconnect(ClientPlayerNetworkEvent.LoggingOut e){APPEARANCE.clear();}
    public static void receive(CyberwareNet.Snapshot data){
        var mc=Minecraft.getInstance();if(mc.player==null)return;
        try{
            var profile=new Cyberware.Profile(CyberwareNet.decode(data.ids()),0,data.revision());
            if(mc.screen instanceof CyberwareScreen screen)screen.update(profile,data.remaining(),ClinicView.decode(data.clinic()));
            else if(data.open())mc.setScreen(new CyberwareScreen(profile,data.remaining(),ClinicView.decode(data.clinic())));
        }catch(RuntimeException invalid){/* Reject unknown catalogue/version, no client mutation. */}
    }
    public static void appearance(CyberwareNet.Appearance data){
        try{var id=UUID.fromString(data.uuid());var parts=CyberwareNet.decode(data.ids());if(parts.isEmpty())APPEARANCE.remove(id);else APPEARANCE.put(id,parts);}
        catch(RuntimeException invalid){/* Ignore malformed visual data. */}
    }
    static Map<Cyberware.Slot,String> parts(UUID id){return APPEARANCE.getOrDefault(id,Map.of());}
}
