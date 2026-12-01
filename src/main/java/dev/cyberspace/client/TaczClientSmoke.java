package dev.cyberspace.client;

import dev.cyberspace.Cyberspace;
import dev.cyberspace.core.CombatRules.Weapon;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/** Disposable integrated-client resource probe. Never runs unless the isolated CI flag is set. */
@EventBusSubscriber(modid=Cyberspace.ID,value=Dist.CLIENT)
public final class TaczClientSmoke {
    private static int ticks,readyTicks;
    private static boolean done;
    private TaczClientSmoke(){}
    @SubscribeEvent public static void tick(ClientTickEvent.Post e){
        if(done||!Boolean.getBoolean("cyberspace.tacz.clientSmoke"))return;
        var mc=Minecraft.getInstance();
        if(++ticks>2400){finish(mc,false,"Client resource probe timed out");return;}
        if(mc.getSingleplayerServer()==null||mc.player==null||mc.level==null||mc.screen!=null)return;
        if(++readyTicks<100)return;
        try{
            var api=Class.forName("com.tacz.guns.api.TimelessAPI");
            var getIndex=api.getMethod("getClientGunIndex",ResourceLocation.class);
            var displayType=Class.forName("com.tacz.guns.client.resource.GunDisplayInstance");
            var state=Class.forName("com.tacz.guns.api.client.animation.statemachine.AnimationStateMachine");
            int count=0;
            for(var w:Weapon.values()){
                if(w.melee())continue;
                var id=ResourceLocation.fromNamespaceAndPath("nd_arsenal",w.id);
                var index=(Optional<?>)getIndex.invoke(null,id);
                if(index.isEmpty()){if(readyTicks<400)return;throw new IllegalStateException("Missing synchronized client index "+id);}
                Object display=index.get().getClass().getMethod("getDefaultDisplay").invoke(index.get());
                if(display==null)throw new IllegalStateException("Missing client display "+id);
                Object model=displayType.getMethod("getGunModel").invoke(display);
                Object machine=displayType.getMethod("getAnimationStateMachine").invoke(display);
                if(model==null||machine==null)throw new IllegalStateException("Missing real model/animation runtime "+id);
                Object controller=state.getMethod("getAnimationController").invoke(machine);
                var contains=controller.getClass().getMethod("containPrototype",String.class);
                for(String animation:new String[]{"shoot","reload_empty","reload_tactical","static_idle"})
                    if(!(Boolean)contains.invoke(controller,animation))throw new IllegalStateException("Missing animation "+id+" / "+animation);
                var texture=(ResourceLocation)displayType.getMethod("getModelTexture").invoke(display);
                if(!texture.getNamespace().equals("nd_arsenal"))throw new IllegalStateException("Unexpected model texture "+id+" "+texture);
                count++;
            }
            if(count!=8)throw new IllegalStateException("Incomplete client catalogue "+count);
            finish(mc,true,"CV_CLIENT_PASS tacz_models_and_animations count="+count);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){
            finish(mc,false,"Client resource probe failed: "+ex);
        }
    }
    private static void finish(Minecraft mc,boolean success,String message){
        done=true;
        try{Files.writeString(Path.of("nd-tacz-client-result.txt"),(success?"PASS ":"FAIL ")+message+"\n");}
        catch(java.io.IOException ex){com.mojang.logging.LogUtils.getLogger().error("Could not write client evidence",ex);}
        com.mojang.logging.LogUtils.getLogger().info(message);
        mc.stop();
    }
}
