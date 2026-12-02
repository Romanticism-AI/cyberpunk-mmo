package dev.cyberspace.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.cyberspace.workshop.WorkerNpc;
import java.util.*;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Render-only occupational clothing on synchronized NPCs. No gear loot or armor balance change. */
final class WorkerOutfitLayer extends RenderLayer<WorkerNpc,HumanoidModel<WorkerNpc>>{
    private final NpcFittings fittings=new NpcFittings();
    private final Map<String,HumanoidModel<WorkerNpc>> models=new HashMap<>();
    private static final Set<String> KNOWN=Set.of("reclaimer","courier","mechanic","vendor","cook","fixer","caretaker");
    WorkerOutfitLayer(RenderLayerParent<WorkerNpc,HumanoidModel<WorkerNpc>> parent){super(parent);}
    @Override public void render(PoseStack stack,MultiBufferSource buffers,int light,WorkerNpc npc,float a,float b,float partial,float age,float yaw,float pitch){
        if(npc.isInvisible())return;
        String kind=npc.outfit();if(!KNOWN.contains(kind))kind="courier";
        var model=models.computeIfAbsent(kind,DistrictGearModels::build);
        getParentModel().copyPropertiesTo(model);
        model.setAllVisible(false);model.body.visible=true;model.rightArm.visible=true;model.leftArm.visible=true;
        var tex=ResourceLocation.fromNamespaceAndPath("cyberspace","textures/models/armor/"+kind+"_layer_1.png");
        model.renderToBuffer(stack,buffers.getBuffer(RenderType.entityCutoutNoCull(tex)),light,OverlayTexture.NO_OVERLAY);
        fittings.render(getParentModel(),npc.implants(),stack,buffers,light);
    }
}
