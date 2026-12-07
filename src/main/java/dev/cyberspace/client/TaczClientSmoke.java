package dev.cyberspace.client;

import dev.cyberspace.Cyberspace;
import dev.cyberspace.core.CombatRules.Weapon;
import dev.cyberspace.core.WeaponProgression;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.minecraft.client.Screenshot;
import dev.cyberspace.workshop.TaczCompatibility;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/** Disposable integrated-client resource probe. Never runs unless the isolated CI flag is set. */
@EventBusSubscriber(modid=Cyberspace.ID,value=Dist.CLIENT)
public final class TaczClientSmoke {
    private static int ticks,readyTicks;
    private static boolean done,validated,equipping,capturing,openRequested,firstSaved;
    private static int heldTicks;
    private TaczClientSmoke(){}
    @SubscribeEvent public static void tick(ClientTickEvent.Post e){
        if(done||!Boolean.getBoolean("cyberspace.tacz.clientSmoke"))return;
        var mc=Minecraft.getInstance();
        if(++ticks%200==0)com.mojang.logging.LogUtils.getLogger().info("TaCZ client stage tick={} world={} screen={} indexReady={} equippedTicks={}",ticks,mc.getSingleplayerServer()!=null,mc.screen==null?"none":mc.screen.getClass().getName(),validated,heldTicks);
        if(ticks>2400){finish(mc,false,"Client probe timed out: world="+(mc.getSingleplayerServer()!=null)+" screen="+(mc.screen==null?"none":mc.screen.getClass().getName())+" validated="+validated+" heldTicks="+heldTicks);return;}
        if(!openRequested&&mc.getSingleplayerServer()==null&&mc.screen instanceof net.minecraft.client.gui.screens.TitleScreen&&ticks>100){
            openRequested=true;mc.createWorldOpenFlows().openWorld("nd-tacz-smoke",()->{});return;
        }
        if(mc.getSingleplayerServer()==null||mc.player==null||mc.level==null||mc.screen!=null)return;
        if(++readyTicks<100)return;
        if(validated){if(TaczCompatibility.matchesManaged(mc.player.getMainHandItem(),"sidearm"))heldTicks++;return;}
        try{
            var api=Class.forName("com.tacz.guns.api.TimelessAPI");
            var getIndex=api.getMethod("getClientGunIndex",ResourceLocation.class);
            var displayType=Class.forName("com.tacz.guns.client.resource.GunDisplayInstance");
            var state=Class.forName("com.tacz.guns.api.client.animation.statemachine.AnimationStateMachine");
            int count=0;
            for(var w:Weapon.values()){
                String asset=WeaponProgression.stockAsset(w);if(asset==null)continue;
                var id=ResourceLocation.parse(asset);
                var index=(Optional<?>)getIndex.invoke(null,id);
                if(index.isEmpty()){if(readyTicks<400)return;throw new IllegalStateException("Missing synchronized client index "+id);}
                Object display=index.get().getClass().getMethod("getDefaultDisplay").invoke(index.get());
                if(display==null)throw new IllegalStateException("Missing client display "+id);
                Object model=displayType.getMethod("getGunModel").invoke(display);
                Object machine=displayType.getMethod("getAnimationStateMachine").invoke(display);
                if(model==null||machine==null)throw new IllegalStateException("Missing real model/animation runtime "+id);
                Object controller=state.getMethod("getAnimationController").invoke(machine);
                var contains=controller.getClass().getMethod("containPrototype",String.class);
                String[] required=w==Weapon.SCATTER?new String[]{"shoot","reload_intro_empty","reload_intro","reload_loop","reload_end","static_idle"}:new String[]{"shoot","reload_empty","reload_tactical","static_idle"};
                for(String animation:required)
                    if(!(Boolean)contains.invoke(controller,animation))throw new IllegalStateException("Missing animation "+id+" / "+animation);
                var texture=(ResourceLocation)displayType.getMethod("getModelTexture").invoke(display);
                if(!texture.getNamespace().equals("tacz"))throw new IllegalStateException("Unexpected model texture "+id+" "+texture);
                count++;
            }
            if(count!=5)throw new IllegalStateException("Incomplete client catalogue "+count);
            validated=true;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            // Equip one real item on the integrated server, then wait for the rendered client.
            var server=mc.getSingleplayerServer();var id=mc.player.getUUID();equipping=true;
            server.execute(()->{
                var p=server.getPlayerList().getPlayer(id);if(p==null)return;
                var item=TaczCompatibility.createManaged(Weapon.SIDEARM);
                if(!item.isEmpty())p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,item);
            });
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ex){
            finish(mc,false,"Client resource probe failed: "+ex);
        }
    }
    @SubscribeEvent public static void render(RenderGuiEvent.Post event){
        if(done||!validated||!equipping||capturing||heldTicks<40)return;
        var mc=Minecraft.getInstance();if(mc.player==null||mc.screen!=null||!TaczCompatibility.matchesManaged(mc.player.getMainHandItem(),"sidearm"))return;
        if(mc.options.getCameraType()!=(firstSaved?CameraType.THIRD_PERSON_BACK:CameraType.FIRST_PERSON))return;
        try{
            var api=Class.forName("com.tacz.guns.api.TimelessAPI");
            var display=(Optional<?>)api.getMethod("getGunDisplay",net.minecraft.world.item.ItemStack.class).invoke(null,mc.player.getMainHandItem());
            if(display.isEmpty())return;
            var machine=display.get().getClass().getMethod("getAnimationStateMachine").invoke(display.get());
            if(!firstSaved&&(machine==null||!(Boolean)machine.getClass().getMethod("isInitialized").invoke(machine)))return;
            capturing=true;
            String filename=firstSaved?"nd-tacz-stock-third.png":"nd-tacz-stock-first.png";
            // Never accept a screenshot left by a previous disposable client run.
            Files.deleteIfExists(mc.gameDirectory.toPath().resolve("screenshots/"+filename));
            Screenshot.grab(mc.gameDirectory,filename,mc.getMainRenderTarget(),message->mc.execute(()->{
                try{
                    var path=mc.gameDirectory.toPath().resolve("screenshots/"+filename);
                    boolean ok=Files.isRegularFile(path)&&Files.size(path)>1024;
                    if(!ok){finish(mc,false,"Client screenshot was not written");return;}
                    if(!firstSaved){firstSaved=true;capturing=false;heldTicks=0;mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);return;}
                    equipping=false;LocalUiSmoke.start(mc);
                }catch(java.io.IOException ex){finish(mc,false,"Screenshot verification failed: "+ex);}
            }));
        }catch(ReflectiveOperationException|java.io.IOException|RuntimeException|LinkageError ex){finish(mc,false,"Held model probe failed: "+ex);}
    }
    static void finish(Minecraft mc,boolean success,String message){
        done=true;
        try{Files.writeString(mc.gameDirectory.toPath().resolve("nd-tacz-client-result.txt"),(success?"PASS ":"FAIL ")+message+"\n");}
        catch(java.io.IOException ex){com.mojang.logging.LogUtils.getLogger().error("Could not write client evidence",ex);}
        com.mojang.logging.LogUtils.getLogger().info(message);
        mc.stop();
    }
}
