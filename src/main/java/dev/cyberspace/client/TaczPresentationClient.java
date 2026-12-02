package dev.cyberspace.client;

import dev.cyberspace.workshop.CombatNet;
import dev.cyberspace.workshop.TaczCompatibility;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.Optional;

/** Visual-only adapter. Does not instantiate or execute TaCZ's attack/reload engine. */
public final class TaczPresentationClient {
    private static boolean warned;
    private TaczPresentationClient(){}
    public static boolean relay(Entity actor,ItemStack stack,String event){
        var mc=Minecraft.getInstance();
        if(mc.player==null||actor!=mc.player||stack!=mc.player.getMainHandItem()||!TaczCompatibility.isPresentationItem(stack))return false;
        // Preview is never interactive. For managed weapons, route intent instead of predicting an external action.
        if(mc.screen==null&&TaczCompatibility.matchesManaged(stack,null)){
            if(event.equals("GunShootEvent"))PacketDistributor.sendToServer(new CombatNet.Use(true));
            else if(event.equals("GunReloadEvent"))PacketDistributor.sendToServer(new CombatNet.Reload(true));
        }
        return true;
    }
    public static void receive(CombatNet.Visual packet){
        if(!packet.valid())return;
        var mc=Minecraft.getInstance();
        mc.execute(()->{
            if(mc.player==null||!TaczCompatibility.matchesManaged(mc.player.getMainHandItem(),packet.weapon()))return;
            try{
                // Exact public client interface on the researched 1.21.1 branch.
                var api=Class.forName("com.tacz.guns.api.TimelessAPI");
                var display=(Optional<?>)api.getMethod("getGunDisplay",ItemStack.class).invoke(null,mc.player.getMainHandItem());
                if(display.isEmpty())return;
                Object machine=display.get().getClass().getMethod("getAnimationStateMachine").invoke(display.get());
                if(machine==null)return; // Lazy client resource loading; native swing/HUD remains the fallback.
                var state=Class.forName("com.tacz.guns.api.client.animation.statemachine.AnimationStateMachine");
                if(state.isInstance(machine)&&(Boolean)state.getMethod("isInitialized").invoke(machine))
                    state.getMethod("trigger",String.class).invoke(machine,packet.action());
            }catch(ReflectiveOperationException|LinkageError|RuntimeException ex){
                if(!warned){warned=true;com.mojang.logging.LogUtils.getLogger().warn("TaCZ visual adapter unavailable; native combat unaffected",ex);}
            }
        });
    }
}
