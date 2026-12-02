package dev.cyberspace.client;

import dev.cyberspace.Cyberspace;
import dev.cyberspace.game.StreetNpc;
import dev.cyberspace.workshop.WorkerNpc;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid=Cyberspace.ID,value=Dist.CLIENT)
public final class ClientEvents {
    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers e){e.registerEntityRenderer(Cyberspace.NPC.get(),Renderer::new);e.registerEntityRenderer(Cyberspace.WORKER.get(),WorkerRenderer::new);e.registerEntityRenderer(Cyberspace.MILITECH_GUARD.get(),GuardRenderer::new);e.registerEntityRenderer(Cyberspace.SEWER_RAT.get(),SewerRatRenderer::new);}
    @SubscribeEvent public static void cyberwareLayers(EntityRenderersEvent.AddLayers e){
        for(var skin:e.getSkins()){
            net.minecraft.client.renderer.entity.player.PlayerRenderer renderer=e.getSkin(skin);
            if(renderer!=null)renderer.addLayer(new CyberwareLayer(renderer,skin==net.minecraft.client.resources.PlayerSkin.Model.SLIM));
        }
    }
    static final class GuardRenderer extends MobRenderer<dev.cyberspace.workshop.MilitechGuard,HumanoidModel<dev.cyberspace.workshop.MilitechGuard>> {
        GuardRenderer(EntityRendererProvider.Context c){super(c,new HumanoidModel<>(c.bakeLayer(ModelLayers.PLAYER)),.35f);addLayer(new MilitechOutfitLayer(this));}
        @Override public ResourceLocation getTextureLocation(dev.cyberspace.workshop.MilitechGuard n){return ResourceLocation.withDefaultNamespace("textures/entity/player/wide/steve.png");}
    }
    static final class WorkerRenderer extends MobRenderer<WorkerNpc,HumanoidModel<WorkerNpc>> {
        WorkerRenderer(EntityRendererProvider.Context c){super(c,new HumanoidModel<>(c.bakeLayer(ModelLayers.PLAYER)),.35f);addLayer(new WorkerOutfitLayer(this));}
        @Override public ResourceLocation getTextureLocation(WorkerNpc npc){return ResourceLocation.withDefaultNamespace("textures/entity/player/wide/steve.png");}
    }
    static final class Renderer extends MobRenderer<StreetNpc,HumanoidModel<StreetNpc>> {
        Renderer(EntityRendererProvider.Context c){super(c,new HumanoidModel<>(c.bakeLayer(ModelLayers.PLAYER)),.35f);addLayer(new StreetOutfitLayer(this));addLayer(new net.minecraft.client.renderer.entity.layers.ItemInHandLayer<>(this,c.getItemInHandRenderer()));}
        @Override public ResourceLocation getTextureLocation(StreetNpc npc){return ResourceLocation.withDefaultNamespace("textures/entity/player/wide/steve.png");}
    }
}
