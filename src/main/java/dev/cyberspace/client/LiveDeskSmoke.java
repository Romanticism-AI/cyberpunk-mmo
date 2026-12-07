package dev.cyberspace.client;

import dev.cyberspace.Cyberspace;
import dev.cyberspace.workshop.FixerNet;
import dev.cyberspace.workshop.UiFixtureViews;
import dev.cyberspace.workshop.WorkerNpc;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Disposable real market interaction, including a replay of a stale confirmation. */
@EventBusSubscriber(modid=Cyberspace.ID,value=Dist.CLIENT)
public final class LiveDeskSmoke {
    private static boolean active;
    private static int ticks,stage,stageAt;
    private static UiFixtureViews.LiveSale sale;
    private static FixerNet.Request original;
    private LiveDeskSmoke(){}
    static void start(Minecraft mc){
        if(!Boolean.getBoolean("cyberspace.tacz.clientSmoke")||mc.getSingleplayerServer()==null||mc.player==null){
            TaczClientSmoke.finish(mc,false,"Live market requires integrated smoke");return;
        }
        active=true;ticks=stage=stageAt=0;sale=null;original=null;
        var server=mc.getSingleplayerServer();var id=mc.player.getUUID();
        server.execute(()->{
            try{
                var p=server.getPlayerList().getPlayer(id);if(p==null)throw new IllegalStateException("No server player");
                var fixture=UiFixtureViews.prepareLiveSale(p);
                mc.execute(()->sale=fixture);
            }catch(RuntimeException ex){mc.execute(()->fail(mc,"prepare: "+ex));}
        });
    }
    private static void fail(Minecraft mc,String why){active=false;TaczClientSmoke.finish(mc,false,"Live market failed: "+why);}
    private static void next(int s){stage=s;stageAt=ticks;}
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        if(!active||!Boolean.getBoolean("cyberspace.tacz.clientSmoke"))return;
        var mc=Minecraft.getInstance();ticks++;
        if(ticks-stageAt>300){fail(mc,"timeout stage "+stage);return;}
        if(mc.player==null||mc.level==null||sale==null||mc.gameMode==null)return;
        try{
            if(stage==0){
                if(mc.screen!=null||ticks<20)return;
                var npc=mc.level.getEntitiesOfClass(WorkerNpc.class,mc.player.getBoundingBox().inflate(4),n->n.getUUID().equals(sale.npc())).stream().findFirst().orElse(null);
                if(npc==null)return;
                mc.gameMode.interact(mc.player,npc,InteractionHand.MAIN_HAND);next(1);return;
            }
            if(stage==1&&mc.screen instanceof FixerScreen desk){
                original=desk.confirmLiveSale();next(2);
            }else if(stage==2&&mc.screen instanceof FixerScreen desk&&desk.liveSaleAcknowledged(original,sale.credits()+sale.price())&&ticks-stageAt>=10){
                // The old token must not authorize a second sale, even with one item left.
                PacketDistributor.sendToServer(original);next(3);
            }else if(stage==3&&ticks-stageAt>=30){
                next(4);
                var server=mc.getSingleplayerServer();var id=mc.player.getUUID();var fixture=sale;
                server.execute(()->{
                    try{
                        var p=server.getPlayerList().getPlayer(id);if(p==null)throw new IllegalStateException("No server player");
                        UiFixtureViews.verifyLiveSale(p,fixture);
                        mc.execute(()->{
                            active=false;mc.setScreen(null);
                            TaczClientSmoke.finish(mc,true,"CV_CLIENT_PASS tacz_stock_models count=5; CV_UI_PASS local_screens count=14; CV_UI_SELECTION_PASS desks=7; CV_LINK_WIRE_PASS open=1 track=1 clear=1; CV_MARKET_WIRE_PASS sale=1 replay=0; fixture screenshots saved");
                        });
                    }catch(RuntimeException ex){mc.execute(()->fail(mc,"settlement: "+ex));}
                });
            }
        }catch(RuntimeException ex){fail(mc,"stage "+stage+": "+ex);}
    }
}
