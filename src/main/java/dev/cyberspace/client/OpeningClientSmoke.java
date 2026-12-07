package dev.cyberspace.client;

import dev.cyberspace.Cyberspace;
import dev.cyberspace.workshop.DistrictInventory;
import dev.cyberspace.workshop.LinkPhoneNet;
import dev.cyberspace.workshop.LinkPhoneView;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Join the actual copied closed dedicated world with no injected items, funds, NPCs or teleport. */
@EventBusSubscriber(modid=Cyberspace.ID,value=Dist.CLIENT)
public final class OpeningClientSmoke {
    private static final String GUIDE="starter:guide";
    private static boolean done,openRequested,ticketCheckRequested,ticketCheckDone;
    private static int ticks,stage,stageAt;
    private OpeningClientSmoke(){}
    private static void next(int s){stage=s;stageAt=ticks;}
    private static void request(String action,String id){PacketDistributor.sendToServer(new LinkPhoneNet.Request(action,id,"",""));}
    private static void finish(Minecraft mc,boolean ok,String message){
        done=true;
        try{Files.writeString(mc.gameDirectory.toPath().resolve("nd-alpha-opening-result.txt"),(ok?"PASS ":"FAIL ")+message+"\n");}
        catch(java.io.IOException ex){com.mojang.logging.LogUtils.getLogger().error("Could not write opening evidence",ex);}
        com.mojang.logging.LogUtils.getLogger().info(message);mc.stop();
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        if(done||!Boolean.getBoolean("cyberspace.alpha.openingSmoke"))return;
        var mc=Minecraft.getInstance();ticks++;
        if(ticks>2400||stage>0&&ticks-stageAt>400){finish(mc,false,"Opening smoke timeout stage="+stage);return;}
        if(!openRequested&&mc.getSingleplayerServer()==null&&mc.screen instanceof net.minecraft.client.gui.screens.TitleScreen&&ticks>100){
            openRequested=true;mc.createWorldOpenFlows().openWorld("nd-alpha-opening",()->{});return;
        }
        if(mc.getSingleplayerServer()==null||mc.player==null||mc.level==null||mc.gameMode==null)return;
        try{
            if(stage==0){
                if(mc.screen!=null||DistrictInventory.capacity(mc.player.getInventory())!=9||ticks<60)return;
                if(mc.player.isCreative()||mc.player.isSpectator()||!mc.player.getInventory().isEmpty()||Math.abs(mc.player.getX()-48.5)>2||Math.abs(mc.player.getY()-65)>2||Math.abs(mc.player.getZ()-96.5)>2)
                    throw new IllegalStateException("Unexpected first spawn, game mode or initial inventory");
                if(!ticketCheckRequested){
                    ticketCheckRequested=true;
                    var server=mc.getSingleplayerServer();
                    // Read-only world check on the actual server thread. No fixture state changes.
                    server.execute(()->{
                        boolean empty=server.overworld().getForcedChunks().isEmpty();
                        mc.execute(()->{if(!empty)finish(mc,false,"Opening save retains installation chunk tickets");else ticketCheckDone=true;});
                    });
                    return;
                }
                if(!ticketCheckDone)return;
                PacketDistributor.sendToServer(LinkPhoneNet.Request.open());next(1);return;
            }
            if(!(mc.screen instanceof LinkPhoneScreen phone)){
                if(stage==1&&ticks%30==0)PacketDistributor.sendToServer(LinkPhoneNet.Request.open());
                return;
            }
            LinkPhoneView v=phone.smokeView();
            var guide=v.district().stream().filter(r->GUIDE.equals(r.id())).findFirst().orElse(null);
            boolean home=v.district().stream().anyMatch(r->"home:own".equals(r.id()));
            if(stage==1){
                if(!v.signal()||guide==null||!home){
                    if(ticks%20==0)PacketDistributor.sendToServer(LinkPhoneNet.Request.refresh());
                    return;
                }
                if(v.credits()!=0||v.renown()!=0||!v.receipts().isEmpty()||!v.jobs().isEmpty()||!guide.title().contains("Ivo"))
                    throw new IllegalStateException("Fresh player has grants, work or incorrect first guidance");
                if(v.careers().stream().filter(r->r.key().equals("milestone")).count()!=7||v.careers().stream().noneMatch(r->r.id().equals("MILESTONE_WELCOME")&&r.subtitle().equals("Por aceptar")))
                    throw new IllegalStateException("Missing introductory commission or progression milestones");
                if(ticks-stageAt>=10){request("directory",GUIDE);next(2);}
            }else if(stage==2&&guide!=null&&guide.choice().equals("TRACKED")&&ticks-stageAt>=10){
                request("untrack","");next(3);
            }else if(stage==3&&guide!=null&&!guide.choice().equals("TRACKED")){
                mc.setScreen(null);
                finish(mc,true,"CV_ALPHA_OPENING_PASS spawn=1 inventory=9 credits=0 items=0 home=1 guide=1 track=1 clear=1 forcedChunks=0 campaign=1");
            }
        }catch(RuntimeException ex){finish(mc,false,"Opening smoke failed: "+ex);}
    }
}
