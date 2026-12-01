package dev.cyberspace.client;
import dev.cyberspace.Cyberspace;
import dev.cyberspace.workshop.ProfessionNet;
import dev.cyberspace.workshop.ProfessionProfile;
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
public final class ProfessionClient{
    private static final KeyMapping KEY=new KeyMapping("key.cyberspace.professions",InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_P,"key.categories.cyberspace");
    @SubscribeEvent public static void keys(RegisterKeyMappingsEvent e){e.register(KEY);}
    @SubscribeEvent public static void tick(ClientTickEvent.Post e){while(KEY.consumeClick())if(Minecraft.getInstance().player!=null&&Minecraft.getInstance().screen==null)open();}
    static void open(){PacketDistributor.sendToServer(new ProfessionNet.Request("open"));}
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e){if(Minecraft.getInstance().screen instanceof ProfessionScreen)Minecraft.getInstance().setScreen(null);}
    public static void receive(ProfessionNet.Snapshot packet){
        var mc=Minecraft.getInstance();if(mc.player==null)return;
        try{var data=ProfessionProfile.decode(packet.data());if(mc.screen instanceof ProfessionScreen s)s.update(data);else if(packet.open())mc.setScreen(new ProfessionScreen(data));}catch(IllegalArgumentException ignored){}
    }
}
