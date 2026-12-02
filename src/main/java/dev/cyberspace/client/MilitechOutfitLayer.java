package dev.cyberspace.client;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.cyberspace.workshop.MilitechGuard;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
final class MilitechOutfitLayer extends RenderLayer<MilitechGuard,HumanoidModel<MilitechGuard>>{
    private final HumanoidModel<MilitechGuard> model=DistrictGearModels.build("militech");
    MilitechOutfitLayer(RenderLayerParent<MilitechGuard,HumanoidModel<MilitechGuard>> p){super(p);}
    @Override public void render(PoseStack stack,MultiBufferSource buffers,int light,MilitechGuard n,float a,float b,float partial,float age,float yaw,float pitch){
        if(n.isInvisible())return;getParentModel().copyPropertiesTo(model);model.setAllVisible(false);model.body.visible=true;model.rightArm.visible=true;model.leftArm.visible=true;
        model.renderToBuffer(stack,buffers.getBuffer(RenderType.entityCutoutNoCull(ResourceLocation.fromNamespaceAndPath("cyberspace","textures/models/armor/militech_layer_1.png"))),light,OverlayTexture.NO_OVERLAY);
    }
}
