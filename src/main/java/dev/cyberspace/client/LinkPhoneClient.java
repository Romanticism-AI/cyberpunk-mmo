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
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid=Cyberspace.ID,value=Dist.CLIENT)
public final class LinkPhoneClient {
    private static String alertTitle="",alertBody="",trackTitle="",trackBody="",bulletinTitle="",bulletinBody="";
    private static int alertTicks,trackTicks,bulletinTicks;
    @SubscribeEvent public static void disconnect(ClientPlayerNetworkEvent.LoggingOut e){
        alertTitle=alertBody=trackTitle=trackBody=bulletinTitle=bulletinBody="";alertTicks=trackTicks=bulletinTicks=0;
    }
    public static void hud(LinkPhoneNet.Hud packet){
        var mc=Minecraft.getInstance();
        if(mc.player==null||packet.title().length()>96||packet.body().length()>256)return;
        switch(packet.kind()){
            case "alert"->{
                alertTitle=packet.title();alertBody=packet.body();alertTicks=100;
                mc.player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP,.35f,1.5f);
            }
            case "bulletin"->{bulletinTitle=packet.title();bulletinBody=packet.body();bulletinTicks=160;
                mc.player.playSound(SoundEvents.NOTE_BLOCK_PLING.value(),.35f,.8f);}
            case "track"->{trackTitle=packet.title();trackBody=packet.body();trackTicks=60;}
            case "clear"->{trackTicks=0;trackTitle=trackBody="";}
            default->{}
        }
    }
    @SubscribeEvent public static void renderHud(RenderGuiEvent.Post e){
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.screen!=null||mc.options.hideGui)return;
        var g=e.getGuiGraphics();int right=g.guiWidth()-7;
        int w=Math.min(180,Math.max(90,g.guiWidth()/3));int left=right-w;
        int y=9;
        if(bulletinTicks>0){panel(g,mc,left,y,w,bulletinTitle,bulletinBody,0xffee9877);y+=53;}
        else if(alertTicks>0){panel(g,mc,left,y,w,"MENSAJE // "+alertTitle,alertBody,0xff62d8c7);y+=53;}
        if(trackTicks>0)panel(g,mc,left,y,w,"OBJETIVO // "+trackTitle,trackBody,0xffe7bd6c);
    }
    private static void panel(net.minecraft.client.gui.GuiGraphics g,Minecraft mc,int x,int y,int w,String title,String body,int accent){
        var lines=mc.font.split(net.minecraft.network.chat.Component.literal(body),w-12);
        int count=Math.min(3,lines.size());int h=18+count*10;
        g.fill(x,y,x+w,y+h,0xd910191e);g.fill(x,y,x+2,y+h,accent);
        g.drawString(mc.font,mc.font.plainSubstrByWidth(title,w-12),x+6,y+5,accent,false);
        for(int i=0;i<count;i++)g.drawString(mc.font,lines.get(i),x+6,y+16+i*10,0xffe4f0f0,false);
    }
    private static final KeyMapping KEY=new KeyMapping("key.cyberspace.district_link",InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_J,"key.categories.cyberspace");
    private static final KeyMapping BAG=new KeyMapping("key.cyberspace.backpack",InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_K,"key.categories.cyberspace");
    @SubscribeEvent public static void keys(RegisterKeyMappingsEvent e){e.register(KEY);e.register(BAG);}
    @SubscribeEvent public static void tick(ClientTickEvent.Post e){
        if(alertTicks>0&&bulletinTicks==0)alertTicks--;if(trackTicks>0)trackTicks--;if(bulletinTicks>0)bulletinTicks--;
        while(KEY.consumeClick())if(Minecraft.getInstance().player!=null&&Minecraft.getInstance().screen==null)PacketDistributor.sendToServer(LinkPhoneNet.Request.open());
        while(BAG.consumeClick())if(Minecraft.getInstance().player!=null&&Minecraft.getInstance().screen==null)Minecraft.getInstance().player.connection.sendCommand("district backpack");
    }
    public static void receive(LinkPhoneNet.Snapshot packet){
        var mc=Minecraft.getInstance();if(mc.player==null)return;
        try{
            var view=LinkPhoneView.decode(packet.view());
            if(mc.screen instanceof LinkPhoneScreen screen)screen.update(view);
            else if(mc.screen instanceof ProfessionalTreeScreen tree)tree.update(view);
            else if(packet.open()&&mc.screen==null)mc.setScreen(new LinkPhoneScreen(view));
        }catch(RuntimeException invalid){/* reject malformed snapshot */}
    }
}
