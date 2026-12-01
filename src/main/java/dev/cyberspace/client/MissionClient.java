package dev.cyberspace.client;

import dev.cyberspace.Cyberspace;
import dev.cyberspace.workshop.MissionJournal;
import dev.cyberspace.workshop.MissionNet;
import dev.cyberspace.workshop.MissionTracking;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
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
    private static MissionTracking.Pin pin;
    private static MissionJournal.Entry tracked;
    private static int clientTicks,lastReceived,poll;
    static boolean pinned(MissionJournal.Entry e){return pin!=null&&MissionTracking.pin(e).map(pin::equals).orElse(false);}
    static void toggle(MissionJournal.Entry e){
        if(pinned(e)){clear();return;}
        MissionTracking.pin(e).ifPresent(next->{pin=next;tracked=e;lastReceived=clientTicks;poll=0;});
    }
    private static void clear(){pin=null;tracked=null;poll=0;}
    @SubscribeEvent public static void keys(RegisterKeyMappingsEvent e){e.register(KEY);}
    @SubscribeEvent public static void tick(ClientTickEvent.Post e){
        var mc=Minecraft.getInstance();clientTicks++;
        while(KEY.consumeClick())if(mc.player!=null&&mc.screen==null)PacketDistributor.sendToServer(new MissionNet.Request("open"));
        if(mc.player==null||mc.level==null||!mc.level.dimension().equals(Level.OVERWORLD)||!mc.player.isAlive()||mc.player.isSpectator()){clear();return;}
        if(pin==null)return;
        if(mc.screen instanceof MissionScreen){poll=0;return;}
        if(++poll>=40){poll=0;PacketDistributor.sendToServer(new MissionNet.Request("refresh"));}
    }
    @SubscribeEvent public static void disconnect(ClientPlayerNetworkEvent.LoggingOut e){
        clear();clientTicks=lastReceived=0;
        if(Minecraft.getInstance().screen instanceof MissionScreen)Minecraft.getInstance().setScreen(null);
    }
    public static void receive(MissionNet.Snapshot packet){
        var mc=Minecraft.getInstance();if(mc.player==null)return;
        try{
            var data=MissionJournal.decode(packet.data());
            if(pin!=null){tracked=pin.resolve(data).orElse(null);lastReceived=clientTicks;if(tracked==null)clear();}
            if(mc.screen instanceof MissionScreen screen)screen.update(data);
            else if(packet.open())mc.setScreen(new MissionScreen(data));
        }catch(RuntimeException ignored){/* Malformed/version mismatched snapshots cannot execute an action. */}
    }

    @SubscribeEvent public static void hud(RenderGuiEvent.Post e){
        var mc=Minecraft.getInstance();var player=mc.player;
        if(pin==null||tracked==null||player==null||mc.screen!=null||mc.options.hideGui||mc.level==null||!mc.level.dimension().equals(Level.OVERWORLD)||!player.isAlive()||player.isSpectator())return;
        var g=e.getGuiGraphics();int sw=g.guiWidth();
        if(sw<160||g.guiHeight()<100)return;
        var row=tracked;
        var b=MissionTracking.bearing(row,player.getX(),player.getY(),player.getZ(),player.getYRot());
        int w=Math.min(210,sw-16),x=(sw-w)/2,y=8;
        boolean stale=clientTicks-lastReceived>100;
        int accent=stale?0xffe2b46c:0xff62d8c7;
        g.fill(x,y,x+w,y+43,0xdd10191e);g.renderOutline(x,y,w,43,0xff31535c);
        g.fill(x,y,x+2,y+43,accent);
        g.drawString(mc.font,mc.font.plainSubstrByWidth(MissionScreen.title(row.kind()),w-14),x+7,y+5,accent,false);
        if(stale){g.drawString(mc.font,"Sin datos recientes · J",x+7,y+17,accent,false);return;}
        String direction=b.near()?"Cerca":switch(b.direction()){
            case AHEAD->"Frente";case AHEAD_RIGHT->"Frente / der.";case RIGHT->"Derecha";case BEHIND_RIGHT->"Atrás / der.";
            case BEHIND->"Atrás";case BEHIND_LEFT->"Atrás / izq.";case LEFT->"Izquierda";case AHEAD_LEFT->"Frente / izq.";
        };
        String where=MissionScreen.target(row.target())+" · "+b.blocks()+" m";
        g.drawString(mc.font,mc.font.plainSubstrByWidth(where,w-14),x+7,y+17,0xffe0e8e8,false);
        String vertical=Math.abs(b.vertical())>=2?" · "+(b.vertical()>0?"Sube ":"Baja ")+Math.abs(b.vertical())+" m":"";
        String state=row.state()==MissionJournal.State.COLLECTING?" · "+(row.total()-row.remaining())+"/"+row.total():row.state()==MissionJournal.State.READY?" · Cobrar":"";
        g.drawString(mc.font,mc.font.plainSubstrByWidth(direction+vertical+state,w-14),x+7,y+29,0xff9badb3,false);
    }
}
