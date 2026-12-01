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
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid=Cyberspace.ID,value=Dist.CLIENT)
public final class RpgClient {
    private static final KeyMapping OPEN=new KeyMapping("key.cyberspace.rpg",InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_P,"key.categories.cyberspace");
    private static final KeyMapping[] CAST={
        new KeyMapping("key.cyberspace.rpg_cast",InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_V,"key.categories.cyberspace"),
        new KeyMapping("key.cyberspace.rpg_cast_2",InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_B,"key.categories.cyberspace"),
        new KeyMapping("key.cyberspace.rpg_cast_3",InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_N,"key.categories.cyberspace")};
    private static RpgNet.Slot[] bar=new RpgNet.Slot[0];
    @SubscribeEvent public static void keys(RegisterKeyMappingsEvent e){e.register(OPEN);for(var key:CAST)e.register(key);}
    @SubscribeEvent public static void tick(ClientTickEvent.Post e){
        var mc=Minecraft.getInstance();
        while(OPEN.consumeClick())if(mc.player!=null&&mc.screen==null)request("open","");
        for(int i=0;i<CAST.length;i++)while(CAST[i].consumeClick())if(mc.player!=null&&mc.screen==null)request("slot",""+i);
    }
    @SubscribeEvent public static void disconnect(ClientPlayerNetworkEvent.LoggingOut e){bar=new RpgNet.Slot[0];}
    public static void quickbar(RpgNet.Quickbar packet){
        if(packet.json().length()>1024)return;
        try{
            var next=new com.google.gson.Gson().fromJson(packet.json(),RpgNet.Slot[].class);
            if(next!=null&&next.length==3&&java.util.Arrays.stream(next).allMatch(s->s!=null&&s.name()!=null&&s.name().length()<=96&&s.remaining()>=0))bar=next;
        }catch(RuntimeException ignored){}
    }
    static String key(int i){return CAST[i].getTranslatedKeyMessage().getString();}
    @SubscribeEvent public static void render(RenderGuiEvent.Post e){
        var mc=Minecraft.getInstance();if(mc.player==null||mc.screen!=null||mc.options.hideGui||bar.length!=3)return;
        var g=e.getGuiGraphics();int y=g.guiHeight()-83,w=75;
        for(int i=0;i<3;i++){
            var slot=bar[i];if(slot.name().isEmpty())continue;
            int x=g.guiWidth()/2-115+i*77;
            g.fill(x,y,x+w,y+22,0xd9101a20);g.renderOutline(x,y,w,22,slot.remaining()==0?0xff69d8c6:0xff52616a);
            g.drawString(mc.font,mc.font.plainSubstrByWidth(slot.name(),w-6),x+3,y+3,0xffe4f0f0,false);
            g.drawString(mc.font,"["+key(i)+"] "+(slot.remaining()==0?"LISTA":slot.remaining()+" s"),x+3,y+13,slot.remaining()==0?0xff69d8c6:0xffe5c06c,false);
        }
    }
    static void request(String action,String value){PacketDistributor.sendToServer(new RpgNet.Request(action,value));}
    public static void receive(RpgNet.Snapshot packet){
        var mc=Minecraft.getInstance();if(mc.player==null)return;
        try{
            var view=RpgView.decode(packet.json());
            if(mc.screen instanceof RpgScreen screen)screen.update(view);
            else if(packet.open()&&mc.screen==null)mc.setScreen(new RpgScreen(view));
        }catch(RuntimeException invalid){/* Reject malformed catalogue. */}
    }
}
