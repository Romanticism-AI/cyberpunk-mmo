package dev.cyberspace.client;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.cyberspace.game.StreetNpc;
import dev.cyberspace.cyberware.NpcCyberware;
import java.util.*;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

final class StreetOutfitLayer extends RenderLayer<StreetNpc,HumanoidModel<StreetNpc>>{
    private final Map<String,HumanoidModel<StreetNpc>> models=new HashMap<>();
    private final NpcFittings fittings=new NpcFittings();
    StreetOutfitLayer(RenderLayerParent<StreetNpc,HumanoidModel<StreetNpc>> parent){super(parent);}
    @Override public void render(PoseStack stack,MultiBufferSource buffers,int light,StreetNpc npc,float a,float b,float partial,float age,float yaw,float pitch){
        String id=npc.visualIdentity();if(id.isEmpty()||npc.isInvisible())return;
        String kind=id.startsWith("RES-")?"courier":id.startsWith("A")||id.startsWith("S03-")?"scrapper":"chem";
        var m=models.computeIfAbsent(kind,DistrictGearModels::build);getParentModel().copyPropertiesTo(m);
        m.setAllVisible(false);m.body.visible=true;m.rightArm.visible=true;m.leftArm.visible=true;
        var tex=ResourceLocation.fromNamespaceAndPath("cyberspace","textures/models/armor/"+kind+"_layer_1.png");
        m.renderToBuffer(stack,buffers.getBuffer(RenderType.entityCutoutNoCull(tex)),light,OverlayTexture.NO_OVERLAY);
        if(!id.startsWith("RES-"))fittings.render(getParentModel(),NpcCyberware.visual(NpcCyberware.organization(id)),stack,buffers,light);
    }
}
