package dev.cyberspace.client;

import dev.cyberspace.Cyberspace;
import dev.cyberspace.workshop.UiFixtureViews;
import dev.cyberspace.workshop.FixerNet;
import dev.cyberspace.workshop.EquipmentNet;
import dev.cyberspace.workshop.LinkPhoneView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import java.nio.file.Files;

/** Captures actual rendered native screens using detached, read-only fixtures. */
@EventBusSubscriber(modid=Cyberspace.ID,value=Dist.CLIENT)
public final class LocalUiSmoke {
    private LocalUiSmoke(){}
    private static final String[] FILES={"nd-ui-mara.png","nd-ui-nela.png","nd-ui-taro.png","nd-ui-ivo.png","nd-ui-vera.png","nd-ui-supplies.png","nd-ui-directory.png","nd-ui-careers.png","nd-ui-clinic.png","nd-ui-rpg.png","nd-ui-clinical-team.png","nd-ui-salvage.png","nd-ui-chemical.png","nd-ui-profession-tree.png","nd-ui-lonja-deposit.png","nd-ui-lonja-pickup.png"};
    private static boolean active,capturing;
    private static int index,frames;
    private static Screen expected;
    static boolean active(){return active&&Boolean.getBoolean("cyberspace.tacz.clientSmoke");}
    static void start(Minecraft mc){
        if(!Boolean.getBoolean("cyberspace.tacz.clientSmoke")||mc.getSingleplayerServer()==null){TaczClientSmoke.finish(mc,false,"UI probe requires disposable integrated world");return;}
        active=true;index=0;open(mc);
    }
    private static void open(Minecraft mc){
        try{
            frames=0;capturing=false;
            com.mojang.logging.LogUtils.getLogger().info("ND_UI_STAGE index={} file={}",index,FILES[index]);
            var gson=new com.google.gson.Gson();
            expected=switch(index){
                case 0,1,2,3,4->FixerScreen.fixture(FixerNet.View.decode(UiFixtureViews.desk(new String[]{"MARA","NELA","TARO","IVO","VERA"}[index]).encode()));
                case 5->EquipmentScreen.fixture(EquipmentNet.View.decode(gson.toJson(UiFixtureViews.equipment())));
                case 6->new LinkPhoneScreen(LinkPhoneView.decode(UiFixtureViews.phone().encode()));
                case 7->LinkPhoneScreen.careerFixture(LinkPhoneView.decode(UiFixtureViews.careers().encode()));
                case 8->CyberwareScreen.clinicFixture();
                case 9->new RpgScreen(UiFixtureViews.rpg());
                case 10->ClinicCollaborationScreen.fixture();
                case 11->FixerScreen.fixture(FixerNet.View.decode(UiFixtureViews.desk("S02").encode()));
                case 12->FixerScreen.fixture(FixerNet.View.decode(UiFixtureViews.desk("Q01").encode()));
                case 13->new ProfessionalTreeScreen(LinkPhoneView.decode(UiFixtureViews.cookTree().encode()),"COOK",null);
                case 14,15->FixerScreen.fixture(FixerNet.View.decode(UiFixtureViews.playerMarket(index==14,mc.getSingleplayerServer().registryAccess()).encode()));
                default->throw new IllegalStateException("Unexpected UI stage");
            };
            mc.setScreen(expected);
            if(expected instanceof FixerScreen desk){
                switch(index){
                    case 0->desk.exerciseFixture("combat","intervention_a");
                    case 1->desk.exerciseFixture("sell","sell_scrap");
                    case 2->desk.exerciseFixture("mechanic","tool_wrench");
                    case 3->desk.exerciseFixture("cook","rat_butcher");
                    case 4->desk.exerciseFixture("all","rent_5");
                    case 11->desk.exerciseFixture("all","salvage_sell_1");
                    case 12->desk.exerciseFixture("all","chemical_supply_board");
                    case 14->desk.exerciseFixture("pm_fill","pm_fill_1");
                    case 15->desk.exerciseFixture("pm_purchases","pm_buy_1");
                    default->throw new IllegalStateException("Unexpected desk fixture "+index);
                }
                com.mojang.logging.LogUtils.getLogger().info("ND_UI_SELECTION_PASS index={}",index);
            }
        }catch(RuntimeException ex){active=false;TaczClientSmoke.finish(mc,false,"UI fixture failed at "+FILES[index]+": "+ex);}
    }
    @SubscribeEvent public static void render(ScreenEvent.Render.Post event){
        if(!active()||capturing||event.getScreen()!=expected||++frames<3)return;
        var mc=Minecraft.getInstance();capturing=true;String file=FILES[index];
        try{
            event.getGuiGraphics().flush();
            Files.deleteIfExists(mc.gameDirectory.toPath().resolve("screenshots/"+file));
            Screenshot.grab(mc.gameDirectory,file,mc.getMainRenderTarget(),message->mc.execute(()->{
                try{
                    var path=mc.gameDirectory.toPath().resolve("screenshots/"+file);
                    if(!Files.isRegularFile(path)||Files.size(path)<=1024)throw new java.io.IOException("Missing "+file);
                    if(++index==FILES.length){
                        active=false;mc.setScreen(null);
                        LiveLinkSmoke.start(mc);
                    }else open(mc);
                }catch(java.io.IOException|RuntimeException ex){active=false;TaczClientSmoke.finish(mc,false,"UI screenshot failed at "+file+": "+ex);}
            }));
        }catch(java.io.IOException|RuntimeException ex){active=false;TaczClientSmoke.finish(mc,false,"UI render capture failed: "+ex);}
    }
}
