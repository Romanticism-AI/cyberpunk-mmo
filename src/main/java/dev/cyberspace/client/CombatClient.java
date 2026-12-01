package dev.cyberspace.client;
import com.mojang.blaze3d.platform.InputConstants;
import dev.cyberspace.Cyberspace;
import dev.cyberspace.workshop.CombatNet;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid=Cyberspace.ID,value=Dist.CLIENT)
public final class CombatClient {
    private static final KeyMapping RELOAD=new KeyMapping("key.cyberspace.combat_reload",InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_R,"key.categories.cyberspace");
    private static final KeyMapping USE=new KeyMapping("key.cyberspace.combat_use",InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_H,"key.categories.cyberspace");
    private static CombatNet.View view;
    @SubscribeEvent public static void keys(RegisterKeyMappingsEvent e){e.register(RELOAD);e.register(USE);}
    @SubscribeEvent public static void tick(ClientTickEvent.Post e){
        var mc=Minecraft.getInstance();while(USE.consumeClick())if(mc.player!=null&&mc.screen==null)PacketDistributor.sendToServer(new CombatNet.Use(true));
        while(RELOAD.consumeClick())if(mc.player!=null&&mc.screen==null)PacketDistributor.sendToServer(new CombatNet.Reload(true));
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e){view=null;}
    public static void receive(CombatNet.Snapshot p){try{view=CombatNet.View.decode(p.json());}catch(RuntimeException ignored){view=null;}}
    @SubscribeEvent public static void render(RenderGuiEvent.Post e){
        var mc=Minecraft.getInstance();if(view==null||!view.visible()||mc.player==null||mc.options.hideGui||mc.screen!=null)return;
        var g=e.getGuiGraphics();int x=8,y=g.guiHeight()-80,w=126;
        g.fill(x,y,x+w,y+46,0xde111e26);g.renderOutline(x,y,w,46,0xff49636c);
        g.drawString(mc.font,mc.font.plainSubstrByWidth(view.weapon().isEmpty()?"INTERVENCIÓN":view.weapon(),w-8),x+4,y+4,0xff69d8c6,false);
        g.fill(x+4,y+16,x+w-4,y+22,0xff33464d);g.fill(x+4,y+16,x+4+(w-8)*view.stamina()/100,y+22,0xffe5c06c);
        String ammo=view.capacity()==0?"ENERGÍA "+view.stamina():"CARGAS "+view.ammo()+"/"+view.capacity()+" ["+RELOAD.getTranslatedKeyMessage().getString()+"]";
        g.drawString(mc.font,mc.font.plainSubstrByWidth(ammo,w-8),x+4,y+25,0xffd6e9e9,false);
        String state=!view.state().isEmpty()?view.state():!view.street()?"ZONA PROTEGIDA":view.sponsor().isEmpty()?"SIN CONTRATO":view.target().isEmpty()?view.sponsor():view.target()+" · "+view.seconds()+" s";
        g.drawString(mc.font,mc.font.plainSubstrByWidth(state,w-8),x+4,y+35,0xffa2b8bd,false);
    }
}
