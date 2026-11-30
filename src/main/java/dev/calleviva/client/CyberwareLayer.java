package dev.calleviva.client;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.calleviva.cyberware.Cyberware;
import java.util.*;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;

/** Original fittings, aligned to vanilla animated bones, without replacing the skin. */
final class CyberwareLayer extends RenderLayer<AbstractClientPlayer,PlayerModel<AbstractClientPlayer>> {
    private final Map<String,ModelPart> models=new HashMap<>();
    private final boolean slim;
    CyberwareLayer(RenderLayerParent<AbstractClientPlayer,PlayerModel<AbstractClientPlayer>> parent,boolean slim){super(parent);this.slim=slim;}
    @Override public void render(PoseStack stack,MultiBufferSource buffers,int light,AbstractClientPlayer player,float limbSwing,float limbAmount,float partialTick,float age,float headYaw,float headPitch){
        if(player.isInvisible()||player.isSpectator())return;
        for(var e:CyberwareClient.parts(player.getUUID()).entrySet()){
            var p=Cyberware.find(e.getValue()).orElse(null);if(p==null||p.appearance().isEmpty())continue;
            var bone=switch(e.getKey()){
                case ARM_LEFT -> getParentModel().leftArm;case ARM_RIGHT -> getParentModel().rightArm;
                case LEG_LEFT -> getParentModel().leftLeg;case LEG_RIGHT -> getParentModel().rightLeg;
                case EYES -> getParentModel().head;case HANDS -> getParentModel().rightArm;case SKIN -> getParentModel().body;default -> null;
            };
            if(bone==null||!bone.visible||covered(player,e.getKey()))continue;
            var part=models.computeIfAbsent(p.appearance(),id->model(p,slim));
            stack.pushPose();bone.translateAndRotate(stack);
            var texture=ResourceLocation.fromNamespaceAndPath("calleviva","textures/cyberware/"+p.maker().name().toLowerCase(Locale.ROOT)+".png");
            part.render(stack,buffers.getBuffer(RenderType.entityCutoutNoCull(texture)),light,OverlayTexture.NO_OVERLAY);
            stack.popPose();
        }
    }
    private static boolean covered(AbstractClientPlayer p,Cyberware.Slot slot){
        return switch(slot){
            case EYES -> !p.getItemBySlot(EquipmentSlot.HEAD).isEmpty();
            case ARM_LEFT,ARM_RIGHT,HANDS -> !p.getItemBySlot(EquipmentSlot.CHEST).isEmpty()&&!dev.calleviva.gear.DistrictGear.openForearm(p.getItemBySlot(EquipmentSlot.CHEST));
            case SKIN -> !p.getItemBySlot(EquipmentSlot.CHEST).isEmpty();
            case LEG_LEFT,LEG_RIGHT -> !p.getItemBySlot(EquipmentSlot.LEGS).isEmpty()||!p.getItemBySlot(EquipmentSlot.FEET).isEmpty();
            default -> true;
        };
    }
    private static ModelPart model(Cyberware.Part p,boolean slim){
        var mesh=new MeshDefinition();var cubes=CubeListBuilder.create();
        switch(p.slot()){
            case ARM_LEFT,ARM_RIGHT -> {
                float x=p.slot()==Cyberware.Slot.ARM_RIGHT?(slim?-2.2f:-3.2f):-1.2f,w=slim?3.4f:4.4f;
                cubes.texOffs(0,0).addBox(x,3,-2.2f,w,6,4.4f);
                cubes.texOffs(24,0).addBox(x-.7f,3.4f,-1.6f,1,4.7f,2);
                cubes.texOffs(32,12).addBox(x-.25f,8.1f,-2.5f,w+.5f,1.4f,5);
                cubes.texOffs(0,24).addBox(x+.6f,4,-2.8f,w-1.2f,3,.7f);
                if(p.id().endsWith("2")){
                    cubes.texOffs(24,0).addBox(x+w-.1f,2.5f,-2.8f,1.5f,6.5f,2.3f);
                    cubes.texOffs(32,12).addBox(x-.6f,7,-3.25f,w+1.2f,1.6f,1);
                }else if(p.id().endsWith("3")){
                    cubes.texOffs(24,0).addBox(x+.6f,2,-3.15f,1,7,.65f);
                    cubes.texOffs(32,12).addBox(x+2,4,-3.15f,1,4,.65f);
                }
            }
            case LEG_LEFT,LEG_RIGHT -> {
                cubes.texOffs(0,0).addBox(-2.2f,3,-2.2f,4.4f,6,4.4f);
                cubes.texOffs(24,0).addBox(-2.65f,4,-1.5f,.8f,4,3);
                cubes.texOffs(32,12).addBox(-1.7f,7,-2.85f,3.4f,3,1);
                cubes.texOffs(0,24).addBox(-2.45f,2.6f,-2.45f,4.9f,1.5f,4.9f);
                if(p.id().endsWith("2"))for(int i=0;i<4;i++)cubes.texOffs(24,0).addBox(-2.9f,3+i*1.6f,-1.7f,1.2f,.7f,3.4f);
                else if(p.id().endsWith("3"))cubes.texOffs(32,12).addBox(-2.7f,7.5f,-2.7f,5.4f,3.5f,5.4f);
            }
            case EYES -> {
                if(p.id().equals("eye_scrap")){
                    cubes.texOffs(0,0).addBox(-3.8f,-5.2f,-4.65f,3.5f,2.6f,1.1f);
                    cubes.texOffs(24,0).addBox(-3.1f,-4.7f,-5.4f,2,1.6f,1);
                    cubes.texOffs(32,12).addBox(-4.35f,-5,-3.8f,.7f,2.1f,3);
                    // Multi-lens scrap aesthetic.
                    cubes.texOffs(24,0).addBox(-1,-5.5f,-5.1f,1.2f,1.2f,.7f);
                    cubes.texOffs(24,0).addBox(-3.7f,-3.2f,-5.1f,1.2f,1.1f,.7f);
                }else if(p.id().equals("eye_trauma")){
                    cubes.texOffs(0,0).addBox(-3.6f,-5.4f,-4.7f,7.2f,1.8f,.7f);
                    cubes.texOffs(24,0).addBox(1,-5.3f,-5.3f,2,1.6f,.7f);
                }else if(p.id().equals("eye_mil")){
                    cubes.texOffs(0,0).addBox(-3.9f,-5,-4.65f,7.8f,2.1f,.85f);
                    cubes.texOffs(24,0).addBox(-2.9f,-4.65f,-5.2f,2.2f,1.3f,.7f);
                    cubes.texOffs(32,12).addBox(1,-4.65f,-5.2f,2.2f,1.3f,.7f);
                }else{
                    cubes.texOffs(0,0).addBox(-3.25f,-4.8f,-4.4f,2.7f,1.85f,.7f);
                    cubes.texOffs(24,0).addBox(-2.65f,-4.4f,-4.9f,1.4f,1.1f,.6f);
                }
            }
            case HANDS -> {
                float x=slim?-2.3f:-3.3f,w=slim?3.6f:4.6f;
                cubes.texOffs(32,12).addBox(x,9,-2.3f,w,3.2f,4.6f);
                if(p.maker()==Cyberware.Maker.CHATARREROS)for(int i=0;i<3;i++)cubes.texOffs(24,0).addBox(x+i*1.1f,11.5f,-2.9f,.7f,1.1f,.9f);
            }
            case SKIN -> {
                cubes.texOffs(0,0).addBox(-4.3f,2,-2.5f,3.2f,5,.7f);
                cubes.texOffs(24,0).addBox(1.1f,5,-2.5f,3.2f,5,.7f);
            }
            default -> {}
        }
        mesh.getRoot().addOrReplaceChild("fitting",cubes,PartPose.ZERO);
        return LayerDefinition.create(mesh,64,64).bakeRoot().getChild("fitting");
    }
}
