package dev.cyberspace.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.cyberspace.Cyberspace;
import dev.cyberspace.workshop.LinkPhoneNet;
import dev.cyberspace.workshop.LinkPhoneView;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid=Cyberspace.ID,value=Dist.CLIENT)
public final class LinkPhoneClient {
    private static final KeyMapping KEY=new KeyMapping("key.cyberspace.district_link",InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_J,"key.categories.cyberspace");
    @SubscribeEvent public static void keys(RegisterKeyMappingsEvent e){e.register(KEY);}
    @SubscribeEvent public static void tick(ClientTickEvent.Post e){
        while(KEY.consumeClick())if(Minecraft.getInstance().player!=null&&Minecraft.getInstance().screen==null)PacketDistributor.sendToServer(LinkPhoneNet.Request.open());
    }
    public static void receive(LinkPhoneNet.Snapshot packet){
        var mc=Minecraft.getInstance();if(mc.player==null)return;
        try{
            var view=LinkPhoneView.decode(packet.view());
            if(mc.screen instanceof LinkPhoneScreen screen)screen.update(view);
            else if(packet.open()&&mc.screen==null)mc.setScreen(new LinkPhoneScreen(view));
        }catch(RuntimeException invalid){/* reject malformed snapshot */}
    }
}
