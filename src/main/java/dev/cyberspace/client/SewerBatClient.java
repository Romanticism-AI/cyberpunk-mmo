package dev.cyberspace.client;
import dev.cyberspace.Cyberspace;
import net.minecraft.client.renderer.entity.BatRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid=Cyberspace.ID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class SewerBatClient {
    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event){event.registerEntityRenderer(Cyberspace.SEWER_BAT.get(),BatRenderer::new);}
}
