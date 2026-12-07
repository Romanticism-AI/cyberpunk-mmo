package dev.cyberspace.client;

import dev.cyberspace.Cyberspace;
import dev.cyberspace.workshop.LinkPhoneNet;
import dev.cyberspace.workshop.LinkPhoneView;
import dev.cyberspace.workshop.UiFixtureViews;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Actual C2S/S2C transport over an isolated integrated server, after render fixtures. */
@EventBusSubscriber(modid=Cyberspace.ID,value=Dist.CLIENT)
public final class LiveLinkSmoke {
    private static final String DESTINATION="directory:MARA";
    private static boolean active,prepared;
    private static int ticks,stage,stageAt;
    private LiveLinkSmoke(){}
    static void start(Minecraft mc){
        if(!Boolean.getBoolean("cyberspace.tacz.clientSmoke")||mc.getSingleplayerServer()==null||mc.player==null){
            TaczClientSmoke.finish(mc,false,"Live Link requires integrated smoke");return;
        }
        active=true;prepared=false;ticks=stage=stageAt=0;
        var server=mc.getSingleplayerServer();var id=mc.player.getUUID();
        server.execute(()->{
            try{
                var player=server.getPlayerList().getPlayer(id);
                if(player==null)throw new IllegalStateException("Missing integrated server player");
                UiFixtureViews.prepareLiveLink(player);
                mc.execute(()->prepared=true);
            }catch(RuntimeException ex){mc.execute(()->fail(mc,"fixture preparation: "+ex));}
        });
    }
    private static void fail(Minecraft mc,String reason){
        active=false;TaczClientSmoke.finish(mc,false,"Live Link probe failed: "+reason);
    }
    private static void request(String action,String id){
        PacketDistributor.sendToServer(new LinkPhoneNet.Request(action,id,"",""));
    }
    private static void advance(int next){stage=next;stageAt=ticks;}
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        if(!active||!Boolean.getBoolean("cyberspace.tacz.clientSmoke"))return;
        var mc=Minecraft.getInstance();ticks++;
        if(ticks-stageAt>300){fail(mc,"timeout at stage "+stage);return;}
        if(mc.player==null||mc.level==null||!prepared)return;
        if(stage==0){
            // Wait for the actual teleport and capability sync, not just the server task.
            if(ticks<30||Math.abs(mc.player.getX()-48.5)>3||Math.abs(mc.player.getZ()-96.5)>3||mc.screen!=null)return;
            PacketDistributor.sendToServer(LinkPhoneNet.Request.open());advance(1);return;
        }
        if(!(mc.screen instanceof LinkPhoneScreen phone)){
            if(stage==1&&ticks-stageAt>30&&ticks%30==0)PacketDistributor.sendToServer(LinkPhoneNet.Request.open());
            return;
        }
        LinkPhoneView view=phone.smokeView();
        if(!view.signal()){
            if(stage==1&&ticks%20==0)PacketDistributor.sendToServer(LinkPhoneNet.Request.refresh());
            return;
        }
        var row=view.district().stream().filter(r->DESTINATION.equals(r.id())).findFirst().orElse(null);
        if(row==null){fail(mc,"public address missing");return;}
        if(stage==1&&ticks-stageAt>=10){
            if(!view.careers().stream().anyMatch(r->r.key().equals("career"))){fail(mc,"career rows missing");return;}
            if(row.choice().equals("TRACKED")){request("untrack","");return;}
            request("directory",DESTINATION);advance(2);
        }else if(stage==2&&row.choice().equals("TRACKED")&&ticks-stageAt>=10){
            request("untrack","");advance(3);
        }else if(stage==3&&!row.choice().equals("TRACKED")){
            active=false;mc.setScreen(null);
            TaczClientSmoke.finish(mc,true,"CV_CLIENT_PASS tacz_stock_models count=5; CV_UI_PASS local_screens count=14; CV_UI_SELECTION_PASS desks=7; CV_LINK_WIRE_PASS open=1 track=1 clear=1; fixture screenshots saved");
        }
    }
}
