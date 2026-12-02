package dev.cyberspace.client;
import dev.cyberspace.Cyberspace;
import dev.cyberspace.workshop.DistrictHydration;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

@EventBusSubscriber(modid=Cyberspace.ID,value=Dist.CLIENT)
public final class HydrationClient {
    private static int water=-1;
    private static final ResourceLocation ICONS=ResourceLocation.fromNamespaceAndPath("cyberspace","textures/gui/thirst_icons.png");
    private HydrationClient(){}
    public static void receive(DistrictHydration.Snapshot p){water=p.water()>=0&&p.water()<=20?p.water():-1;}
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e){water=-1;}
    @SubscribeEvent public static void render(RenderGuiEvent.Post e){
        var mc=Minecraft.getInstance();var p=mc.player;
        if(water<0||p==null||!p.isAlive()||mc.options.hideGui||p.isCreative()||p.isSpectator()||p.getVehicle()!=null)return;
        var g=e.getGuiGraphics();int left=g.guiWidth()/2+91,top=g.guiHeight()-(p.isEyeInFluid(net.minecraft.tags.FluidTags.WATER)?60:49);
        for(int i=0;i<10;i++){int x=left-i*8-9,level=water-i*2;g.blit(ICONS,x,top,0,0,9,9,36,25);if(level>0)g.blit(ICONS,x,top,level>=2?18:9,0,9,9,36,25);}
    }
}
