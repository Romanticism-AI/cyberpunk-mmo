package dev.calleviva.client;
import dev.calleviva.CalleViva;
import dev.calleviva.gear.DistrictGear;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

@EventBusSubscriber(modid=CalleViva.ID,value=Dist.CLIENT)
public final class DistrictGearModels {
    @SubscribeEvent public static void register(RegisterClientExtensionsEvent e){
        e.registerItem(new Vest("scrapper"),DistrictGear.SCRAPPER_VEST);
        e.registerItem(new Vest("militech"),DistrictGear.MILITECH_VEST);
        e.registerItem(new Vest("courier"),DistrictGear.COURIER_COAT);
    }
    private static final class Vest implements IClientItemExtensions {
        private final String kind;private HumanoidModel<LivingEntity> model;
        Vest(String kind){this.kind=kind;}
        @Override public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity,ItemStack stack,EquipmentSlot slot,HumanoidModel<?> original){
            if(model==null)model=build(kind);return model;
        }
    }
    private static HumanoidModel<LivingEntity> build(String kind){
        var mesh=HumanoidModel.createMesh(new CubeDeformation(.25f),0);var root=mesh.getRoot();
        var body=CubeListBuilder.create().texOffs(0,0).addBox(-4.4f,-.25f,-2.4f,8.8f,12.5f,4.8f);
        var right=CubeListBuilder.create();var left=CubeListBuilder.create();
        switch(kind){
            case "militech" -> {
                body.texOffs(0,24).addBox(-3.8f,1,-3.3f,7.6f,5,1.25f);
                body.texOffs(30,24).addBox(-3.5f,6,-3,7,3,1);
                body.texOffs(36,0).addBox(-3.7f,9,-3,2.7f,2.4f,1.1f);
                body.texOffs(36,12).addBox(1,9,-3,2.7f,2.4f,1.1f);
                right.texOffs(0,42).addBox(-3.7f,-2.6f,-2.5f,5,3.8f,5);
                left.texOffs(20,42).addBox(-1.3f,-2.6f,-2.5f,5,3.8f,5);
            }
            case "scrapper" -> {
                body.texOffs(0,24).addBox(-3.9f,1.2f,-3.4f,4.2f,6.5f,1.4f);
                body.texOffs(24,24).addBox(.8f,3,-2.95f,2.8f,4.3f,.85f);
                body.texOffs(36,0).addBox(-3.7f,9,-3.5f,3.2f,2.7f,1.5f);
                right.texOffs(0,42).addBox(-3.8f,-2.3f,-2.6f,4.8f,3,5.2f);
                left.texOffs(20,42).addBox(-1,-1.8f,-2.2f,4,2,4.4f);
            }
            default -> {
                body.texOffs(0,24).addBox(-4.3f,10,-2.55f,8.6f,3.5f,5.1f);
                body.texOffs(36,0).addBox(1,6,-3,2.5f,2.7f,.85f);
                right.texOffs(0,42).addBox(-3.25f,-2.1f,-2.2f,4.4f,4.7f,4.4f);
                left.texOffs(20,42).addBox(-1.15f,-2.1f,-2.2f,4.4f,4.7f,4.4f);
            }
        }
        root.addOrReplaceChild("body",body,PartPose.ZERO);
        root.addOrReplaceChild("right_arm",right,PartPose.offset(-5,2,0));
        root.addOrReplaceChild("left_arm",left,PartPose.offset(5,2,0));
        return new HumanoidModel<>(LayerDefinition.create(mesh,64,64).bakeRoot());
    }
}
