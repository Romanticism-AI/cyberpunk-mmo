package dev.cyberspace.client;
import dev.cyberspace.Cyberspace;
import dev.cyberspace.gear.DistrictGear;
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

@EventBusSubscriber(modid=Cyberspace.ID,value=Dist.CLIENT)
public final class DistrictGearModels {
    @SubscribeEvent public static void register(RegisterClientExtensionsEvent e){
        e.registerItem(new Vest("scrapper"),DistrictGear.SCRAPPER_VEST);
        e.registerItem(new Vest("militech"),DistrictGear.MILITECH_VEST);
        e.registerItem(new Vest("courier"),DistrictGear.COURIER_COAT);
        e.registerItem(new Vest("reclaimer"),DistrictGear.RECLAIMER);
        e.registerItem(new Vest("mechanic"),DistrictGear.MECHANIC);
        e.registerItem(new Vest("vendor"),DistrictGear.VENDOR);
        e.registerItem(new Vest("cook"),DistrictGear.COOK);
        e.registerItem(new Vest("fixer"),DistrictGear.FIXER);
        e.registerItem(new Vest("caretaker"),DistrictGear.CARETAKER);
        e.registerItem(new Vest("trauma"),DistrictGear.TRAUMA);
        e.registerItem(new Vest("chem"),DistrictGear.CHEM);
    }
    private static final class Vest implements IClientItemExtensions {
        private final String kind;private HumanoidModel<LivingEntity> model;
        Vest(String kind){this.kind=kind;}
        @Override public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity,ItemStack stack,EquipmentSlot slot,HumanoidModel<?> original){
            if(model==null)model=build(kind);return model;
        }
    }
    static <T extends LivingEntity> HumanoidModel<T> build(String kind){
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
            case "reclaimer" -> {
                body.texOffs(0,24).addBox(-4.3f,2,-3.1f,2.6f,9,1);
                body.texOffs(25,24).addBox(1.6f,2,-3.1f,2.6f,9,1);
                body.texOffs(36,0).addBox(-3.8f,8,-3.7f,7.6f,3,1.7f);
                body.texOffs(0,42).addBox(-3.6f,2,2.3f,3,5.5f,2.3f);
            }
            case "mechanic" -> {
                body.texOffs(0,24).addBox(-3.5f,1,-2.9f,7,11,.8f);
                body.texOffs(30,24).addBox(-3.3f,8,-3.4f,6.6f,2.5f,1);
                body.texOffs(36,0).addBox(-3.3f,4,-3.4f,2.4f,3,1);
                right.texOffs(0,42).addBox(-3.4f,-2.3f,-2.4f,4.6f,4.5f,4.8f);
            }
            case "vendor" -> {
                body.texOffs(0,24).addBox(-4.4f,2,-2.9f,3.5f,9,.8f);
                body.texOffs(20,24).addBox(.9f,2,-2.9f,3.5f,9,.8f);
                body.texOffs(36,0).addBox(-3.6f,7,-3.5f,3,2.8f,1);
                body.texOffs(36,12).addBox(1.2f,7,-3.5f,2.4f,2.8f,1);
            }
            case "cook" -> {
                body.texOffs(0,24).addBox(-3.3f,3,-3.05f,6.6f,11,.65f);
                body.texOffs(25,24).addBox(-4.5f,6,-2.7f,9,1.1f,5.4f);
                body.texOffs(36,0).addBox(-1.8f,8,-3.5f,3.6f,2.8f,.85f);
            }
            case "fixer" -> {
                body.texOffs(0,24).addBox(-4.4f,8,-2.6f,8.8f,6.7f,5.2f);
                body.texOffs(24,24).addBox(-4.3f,-.3f,-3.15f,2.6f,5.4f,.8f);
                body.texOffs(34,24).addBox(1.7f,-.3f,-3.15f,2.6f,5.4f,.8f);
                right.texOffs(0,42).addBox(-3.4f,-2.3f,-2.2f,4.7f,6,4.4f);
                left.texOffs(20,42).addBox(-1.3f,-2.3f,-2.2f,4.7f,6,4.4f);
            }
            case "caretaker" -> {
                body.texOffs(0,24).addBox(-4.4f,3,-2.7f,8.8f,1.3f,5.4f);
                body.texOffs(25,24).addBox(-4.4f,8,-2.7f,8.8f,1.3f,5.4f);
                body.texOffs(36,0).addBox(1,5,-3.4f,2.8f,2.2f,1);
                right.texOffs(0,42).addBox(-3.3f,-2.2f,-2.2f,4.5f,5.3f,4.4f);
                left.texOffs(20,42).addBox(-1.2f,-2.2f,-2.2f,4.5f,5.3f,4.4f);
            }
            case "trauma" -> {
                body.texOffs(0,24).addBox(-3.9f,1,-3.4f,7.8f,5.6f,1.5f);
                body.texOffs(24,24).addBox(-3.7f,7,-3.4f,3.3f,4,1.4f);
                body.texOffs(36,0).addBox(.6f,7,-3.4f,3.1f,4,1.4f);
                body.texOffs(0,42).addBox(-3.5f,1,2.4f,7,8,2.4f);
                right.texOffs(0,42).addBox(-3.8f,-2.6f,-2.5f,5,4,5);
                left.texOffs(20,42).addBox(-1.2f,-2.6f,-2.5f,5,4,5);
            }
            case "chem" -> {
                body.texOffs(0,24).addBox(-4.5f,8,-2.6f,9,6.8f,5.2f);
                body.texOffs(24,24).addBox(-3.7f,2,-3.15f,1.1f,6,1);
                body.texOffs(36,0).addBox(1.4f,5,-3.45f,2.5f,4,1.4f);
                body.texOffs(0,42).addBox(-3.4f,2,2.4f,2.2f,6,2.3f);
                right.texOffs(0,42).addBox(-3.3f,-2.4f,-2.4f,4.6f,6,4.8f);
                left.texOffs(20,42).addBox(-1.3f,-2.4f,-2.4f,4.6f,6,4.8f);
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
