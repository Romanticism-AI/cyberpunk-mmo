package dev.cyberspace.client;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.cyberspace.cyberware.*;
import java.util.*;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Reuse original animated limb meshes for NPC visual profiles. */
final class NpcFittings {
    private final Map<String,ModelPart> cache=new HashMap<>();
    void render(HumanoidModel<?> m,String encoded,PoseStack stack,MultiBufferSource buffers,int light){
        Map<Cyberware.Slot,String> parts;
        try{parts=CyberwareNet.decode(encoded);}catch(RuntimeException invalid){return;}
        for(var e:parts.entrySet()){
            var p=Cyberware.find(e.getValue()).orElse(null);if(p==null)continue;
            var bone=switch(e.getKey()){
                case ARM_LEFT->m.leftArm;case ARM_RIGHT,HANDS->m.rightArm;case LEG_LEFT->m.leftLeg;case LEG_RIGHT->m.rightLeg;
                case EYES->m.head;case SKIN->m.body;default->null;
            };
            // Occupational chestwear covers internal torso fittings; arms remain open.
            if(bone==null||!bone.visible||e.getKey()==Cyberware.Slot.SKIN)continue;
            var part=cache.computeIfAbsent(p.id(),id->CyberwareLayer.model(p,false));
            var tex=ResourceLocation.fromNamespaceAndPath("cyberspace","textures/cyberware/"+p.maker().name().toLowerCase(Locale.ROOT)+".png");
            stack.pushPose();bone.translateAndRotate(stack);
            part.render(stack,buffers.getBuffer(RenderType.entityCutoutNoCull(tex)),light,OverlayTexture.NO_OVERLAY);stack.popPose();
        }
    }
}
