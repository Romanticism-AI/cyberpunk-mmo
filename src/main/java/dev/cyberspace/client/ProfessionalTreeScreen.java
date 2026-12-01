package dev.cyberspace.client;

import dev.cyberspace.workshop.LinkPhoneNet;
import dev.cyberspace.workshop.LinkPhoneView;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Actual two-root, convergence, mastery graph; only server snapshot supplies availability. */
final class ProfessionalTreeScreen extends Screen {
    private static final int BG=0xff10191e,PANEL=0xff1c292f,LINE=0xff456269,ACCENT=0xff62d8c7,LOCK=0xff718088,READY=0xffe8bf70,TEXT=0xffe4f0f0;
    private LinkPhoneView view;
    private final String profession;
    private final LinkPhoneScreen parent;
    private int x,y,w,h,selected=0,poll,detailY;
    private final Button[] nodes=new Button[4];
    private final int[] nx=new int[4],ny=new int[4];
    private int nw,nh;
    private Button learn;
    ProfessionalTreeScreen(LinkPhoneView view,String profession,LinkPhoneScreen parent){
        super(Component.literal("PROFESIONES // TALENTOS"));this.view=view;this.profession=profession;this.parent=parent;
    }
    private List<LinkPhoneView.Row> rows(){return view.careers().stream().filter(r->r.key().equals("talent:"+profession)).toList();}
    private LinkPhoneView.Row summary(){return view.careers().stream().filter(r->r.key().equals("career")&&r.id().equals(profession)).findFirst().orElse(null);}
    void update(LinkPhoneView next){view=next;if(parent!=null)parent.update(next);refresh();}
    private LinkPhoneView.Row selected(){var r=rows();return selected>=0&&selected<r.size()?r.get(selected):null;}
    @Override protected void init(){
        w=Math.min(440,width-8);h=Math.min(286,height-8);x=(width-w)/2;y=(height-h)/2;
        nw=Math.min(158,(w-30)/2);nh=20;int cx=x+w/2;
        int step=Math.max(25,Math.min(42,(h-142)/3));
        nx[0]=cx-nw-8;nx[1]=cx+8;nx[2]=nx[3]=cx-nw/2;
        ny[0]=ny[1]=y+44;ny[2]=ny[0]+step;ny[3]=ny[2]+step;detailY=ny[3]+nh+6;
        for(int i=0;i<4;i++){final int n=i;nodes[i]=addRenderableWidget(Button.builder(Component.empty(),b->{selected=n;refresh();}).bounds(nx[i],ny[i],nw,nh).build());}
        learn=addRenderableWidget(Button.builder(Component.literal("Aprender · 1 punto"),b->{var r=selected();if(r!=null&&r.choice().equals("UNLOCK")&&!LocalUiSmoke.active())PacketDistributor.sendToServer(new LinkPhoneNet.Request("prof_unlock",r.id(),r.key(),""));}).bounds(x+8,y+h-25,Math.min(145,w/2-12),18).build());
        addRenderableWidget(Button.builder(Component.literal("Volver"),b->onClose()).bounds(x+w-68,y+h-25,60,18).build());refresh();
    }
    private void refresh(){
        if(learn==null)return;var r=rows();
        for(int i=0;i<4;i++){var n=nodes[i];n.visible=i<r.size();n.active=n.visible;if(n.visible){var v=r.get(i);n.setMessage(Component.literal(font.plainSubstrByWidth(v.title(),nw-8)));}}
        var s=selected();learn.active=view.signal()&&s!=null&&s.choice().equals("UNLOCK");
    }
    private int color(LinkPhoneView.Row r){return switch(r.choice()){case "OWNED"->ACCENT;case "UNLOCK"->READY;default->LOCK;};}
    private void connect(GuiGraphics g,int from,int to,int col){
        int sx=nx[from]+nw/2,sy=ny[from]+nh,tx=nx[to]+nw/2,ty=ny[to],mid=(sy+ty)/2;
        g.fill(sx,sy,sx+1,mid+1,col);g.fill(Math.min(sx,tx),mid,Math.max(sx,tx)+1,mid+1,col);g.fill(tx,mid,tx+1,ty,col);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float delta){
        g.fill(0,0,width,height,0xe5091014);g.fill(x,y,x+w,y+h,BG);g.renderOutline(x,y,w,h,LINE);
        var summary=summary();g.drawString(font,"PROFESIONES // "+(summary==null?profession:summary.title()),x+8,y+7,ACCENT,false);
        g.drawString(font,summary==null?"Sin datos":font.plainSubstrByWidth(summary.subtitle(),w-16),x+8,y+20,TEXT,false);
        var r=rows();if(r.size()==4){
            connect(g,0,2,r.get(0).choice().equals("OWNED")?ACCENT:LINE);
            connect(g,1,2,r.get(1).choice().equals("OWNED")?ACCENT:LINE);
            connect(g,2,3,r.get(2).choice().equals("OWNED")?ACCENT:LINE);
        }
        g.fill(x+7,detailY,x+w-7,y+h-30,PANEL);
        var current=selected();if(current!=null){
            g.enableScissor(x+8,detailY,x+w-8,y+h-30);int yy=detailY+4;
            g.drawString(font,font.plainSubstrByWidth(current.subtitle(),w-24),x+12,yy,color(current),false);yy+=12;
            for(var line:font.split(Component.literal(current.body()),w-24)){g.drawString(font,line,x+12,yy,TEXT,false);yy+=11;}
            g.disableScissor();
        }
        super.render(g,mx,my,delta);
        for(int i=0;i<Math.min(4,r.size());i++){g.renderOutline(nx[i]-1,ny[i]-1,nw+2,nh+2,color(r.get(i)));if(i==selected)g.renderOutline(nx[i]-3,ny[i]-3,nw+6,nh+6,TEXT);}
    }
    @Override public void tick(){if(!LocalUiSmoke.active()&&++poll%40==0)PacketDistributor.sendToServer(LinkPhoneNet.Request.refresh());}
    @Override public void onClose(){if(minecraft!=null)minecraft.setScreen(parent);}
    @Override public boolean isPauseScreen(){return false;}
}
