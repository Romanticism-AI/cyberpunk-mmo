package dev.cyberspace.client;
import dev.cyberspace.Cyberspace;
import dev.cyberspace.workshop.SewerRat;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

/** Native articulated model; appearance remains subject to client review. */
final class SewerRatRenderer extends MobRenderer<SewerRat,SewerRatRenderer.RatModel> {
    private static final ResourceLocation TEXTURE=ResourceLocation.fromNamespaceAndPath(Cyberspace.ID,"textures/entity/sewer_rat.png");
    SewerRatRenderer(EntityRendererProvider.Context c){super(c,new RatModel(),.2f);}
    @Override public ResourceLocation getTextureLocation(SewerRat rat){return TEXTURE;}
    static final class RatModel extends HierarchicalModel<SewerRat>{
        private final ModelPart root,body,head,tail,tip;
        private final ModelPart[] paws=new ModelPart[4];
        RatModel(){
            var mesh=new MeshDefinition();var r=mesh.getRoot();
            var b=r.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-2.5f,-3,-4,5,4,8),PartPose.offset(0,21,0));
            var h=b.addOrReplaceChild("head",CubeListBuilder.create().texOffs(0,16).addBox(-2,-2.3f,-3.5f,4,3,4).texOffs(24,16).addBox(-1.2f,-.9f,-5.1f,2.4f,1.8f,2).texOffs(48,8).addBox(-.55f,-.6f,-5.5f,1.1f,1,1),PartPose.offset(0,-.4f,-3.8f));
            h.addOrReplaceChild("ear_left",CubeListBuilder.create().texOffs(36,0).addBox(-1,-2,0,2,2.5f,1),PartPose.offsetAndRotation(-1.7f,-1.4f,-.5f,0,0,-.3f));
            h.addOrReplaceChild("ear_right",CubeListBuilder.create().texOffs(36,0).addBox(-1,-2,0,2,2.5f,1),PartPose.offsetAndRotation(1.7f,-1.4f,-.5f,0,0,.3f));
            h.addOrReplaceChild("eyes",CubeListBuilder.create().texOffs(48,0).addBox(-2.05f,-1.35f,-2.8f,.5f,.8f,.8f).texOffs(48,0).addBox(1.55f,-1.35f,-2.8f,.5f,.8f,.8f),PartPose.ZERO);
            for(int i=0;i<4;i++)b.addOrReplaceChild("paw"+i,CubeListBuilder.create().texOffs(36,9).addBox(-.65f,0,-1.2f,1.3f,2,2.2f),PartPose.offset(i%2==0?-1.8f:1.8f,1,i<2?-2.7f:2.7f));
            var t=b.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(0,32).addBox(-.65f,-.6f,0,1.3f,1.2f,5),PartPose.offsetAndRotation(0,-1,3.8f,.18f,0,0));
            t.addOrReplaceChild("tip",CubeListBuilder.create().texOffs(15,32).addBox(-.4f,-.4f,0,.8f,.8f,4.5f),PartPose.offsetAndRotation(0,0,5,-.2f,0,0));
            root=LayerDefinition.create(mesh,64,64).bakeRoot();body=root.getChild("body");head=body.getChild("head");tail=body.getChild("tail");tip=tail.getChild("tip");
            for(int i=0;i<4;i++)paws[i]=body.getChild("paw"+i);
        }
        @Override public ModelPart root(){return root;}
        @Override public void setupAnim(SewerRat rat,float limbSwing,float limbAmount,float age,float yaw,float pitch){
            float scale=rat.mutant()?1.45f:1f;body.xScale=scale;body.yScale=scale;body.zScale=scale;
            head.yRot=Math.max(-.55f,Math.min(.55f,yaw*.0174533f));head.xRot=Math.max(-.25f,Math.min(.35f,pitch*.0174533f));
            float stride=(float)Math.cos(limbSwing*1.4)*Math.min(1,limbAmount)*.7f;
            for(int i=0;i<4;i++)paws[i].xRot=(i==0||i==3?stride:-stride);
            tail.yRot=(float)Math.sin(age*.15)*.16f+stride*.22f;tip.yRot=(float)Math.sin(age*.15-.7)*.22f;
            body.y=21-(float)Math.abs(Math.sin(limbSwing*1.4))*Math.min(1,limbAmount)*.45f;
        }
    }
}
