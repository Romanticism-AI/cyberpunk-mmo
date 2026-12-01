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
    private static RpgNet.Slot[] bar=new RpgNet.Slot[0];private static int ram,capacity;
    @SubscribeEvent public static void keys(RegisterKeyMappingsEvent e){e.register(OPEN);for(var key:CAST)e.register(key);}
    @SubscribeEvent public static void tick(ClientTickEvent.Post e){
        var mc=Minecraft.getInstance();
        while(OPEN.consumeClick())if(mc.player!=null&&mc.screen==null)request("open","");
        for(int i=0;i<CAST.length;i++)while(CAST[i].consumeClick())if(mc.player!=null&&mc.screen==null)request("slot",""+i);
    }
    @SubscribeEvent public static void disconnect(ClientPlayerNetworkEvent.LoggingOut e){bar=new RpgNet.Slot[0];ram=capacity=0;}
    public static void quickbar(RpgNet.Quickbar packet){
        if(packet.json().length()>1024)return;
        try{
            var data=new com.google.gson.Gson().fromJson(packet.json(),RpgNet.Bar.class);var next=data.slots();
            if(next!=null&&next.length==3&&java.util.Arrays.stream(next).allMatch(s->s!=null&&s.name()!=null&&s.name().length()<=96&&s.remaining()>=0&&s.requirement()!=null&&s.requirement().length()<=96)&&data.ram()>=0&&data.capacity()>=data.ram()&&data.capacity()<=10){bar=next;ram=data.ram();capacity=data.capacity();}
        }catch(RuntimeException ignored){}
    }
    public static void circuit(RpgNet.CircuitPacket packet){
        if(packet.json().length()>2048)return;
        try{
            var data=new com.google.gson.Gson().fromJson(packet.json(),RpgNet.CircuitView.class);var mc=Minecraft.getInstance();
            if(mc.player==null||data==null||data.message()==null||data.message().length()>128)return;
            if(!data.open()){
                if(mc.screen instanceof RpgCircuitScreen)mc.setScreen(null);
                mc.player.displayClientMessage(net.minecraft.network.chat.Component.literal(data.message()),true);return;
            }
            if(data.cells().length!=16||data.target().length!=3||data.chosen().length!=3||data.progress()<0||data.progress()>3)return;
            if(mc.screen instanceof RpgCircuitScreen screen)screen.update(data);
            else if(mc.screen==null)mc.setScreen(new RpgCircuitScreen(data));
        }catch(RuntimeException ignored){}
    }
    static String key(int i){return CAST[i].getTranslatedKeyMessage().getString();}
    @SubscribeEvent public static void render(RenderGuiEvent.Post e){
        var mc=Minecraft.getInstance();if(mc.player==null||mc.screen!=null||mc.options.hideGui||bar.length!=3)return;
        var g=e.getGuiGraphics();int y=g.guiHeight()-83,w=75;
        if(capacity>0){int x=g.guiWidth()/2-115;g.drawString(mc.font,"RAM "+ram+"/"+capacity,x,y-12,0xff69d8c6,false);for(int i=0;i<capacity;i++)g.fill(x+68+i*12,y-12,x+78+i*12,y-5,i<ram?0xff69d8c6:0xff3f5d66);}
        for(int i=0;i<3;i++){
            var slot=bar[i];if(slot.name().isEmpty())continue;
            int x=g.guiWidth()/2-115+i*77;
            g.fill(x,y,x+w,y+22,0xd9101a20);g.renderOutline(x,y,w,22,slot.remaining()==0&&slot.requirement().isEmpty()?0xff69d8c6:0xff52616a);
            g.drawString(mc.font,mc.font.plainSubstrByWidth(slot.name(),w-6),x+3,y+3,0xffe4f0f0,false);
            String status="["+key(i)+"] "+(slot.remaining()>0?slot.remaining()+" s":slot.requirement().isEmpty()?"LISTA":slot.requirement());
            g.drawString(mc.font,mc.font.plainSubstrByWidth(status,w-6),x+3,y+13,slot.remaining()==0&&slot.requirement().isEmpty()?0xff69d8c6:0xffe5c06c,false);
        }
    }
    static void request(String action,String value){if(!LocalUiSmoke.active())PacketDistributor.sendToServer(new RpgNet.Request(action,value));}
    public static void receive(RpgNet.Snapshot packet){
        var mc=Minecraft.getInstance();if(mc.player==null)return;
        try{
            var view=RpgView.decode(packet.json());
            if(mc.screen instanceof RpgScreen screen)screen.update(view);
            else if(packet.open()&&mc.screen==null)mc.setScreen(new RpgScreen(view));
        }catch(RuntimeException invalid){/* Reject malformed catalogue. */}
    }
}
