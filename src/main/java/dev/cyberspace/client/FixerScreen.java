package dev.cyberspace.client;

import dev.cyberspace.workshop.FixerNet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** In-person Fixer desk. No action is performed merely by opening it. */
public final class FixerScreen extends Screen {
    private FixerNet.View view;private String token,selected="";
    private int x,y,w,h,page,rows,poll,body,footer,listW;
    private Button prev,next,confirm;
    private final java.util.ArrayList<Button> entries=new java.util.ArrayList<>();
    private FixerScreen(FixerNet.View view,String token){super(Component.literal("MARA // FIXER"));this.view=view;this.token=token;}
    static FixerScreen fixture(FixerNet.View view){return new FixerScreen(view,"fixture");}
    public static void receive(FixerNet.Snapshot packet){
        var mc=Minecraft.getInstance();mc.execute(()->{
            if(mc.player==null)return;
            try{
                var v=FixerNet.View.decode(packet.json());
                if(mc.screen instanceof FixerScreen current){
                    if(!v.accessible()){current.onClose();return;}
                    current.view=v;current.token=packet.token();current.buttons();
                }else if(packet.open()&&v.accessible()&&mc.screen==null)mc.setScreen(new FixerScreen(v,packet.token()));
            }catch(RuntimeException invalid){if(mc.screen instanceof FixerScreen current)current.onClose();}
        });
    }
    private void send(String id,String key){if(!LocalUiSmoke.active()&&minecraft!=null&&minecraft.player!=null)PacketDistributor.sendToServer(new FixerNet.Request(id,key,token));}
    private FixerNet.Row chosen(){return view.rows().stream().filter(r->r.id().equals(selected)).findFirst().orElse(null);}
    @Override protected void init(){
        w=Math.min(448,width-8);h=Math.min(246,height-8);x=(width-w)/2;y=(height-h)/2;
        listW=Math.max(86,(w-20)*46/100);body=y+44;footer=y+h-25;rows=Math.max(1,(footer-body-4)/20);
        entries.clear();
        for(int i=0;i<rows;i++){int n=i;entries.add(addRenderableWidget(Button.builder(Component.empty(),b->{int at=page*rows+n;if(at<view.rows().size()){selected=view.rows().get(at).id();buttons();}}).bounds(x+8,body+i*20,listW,18).build()));}
        prev=addRenderableWidget(Button.builder(Component.literal("<"),b->{page--;selected="";buttons();}).bounds(x+8,footer,28,18).build());
        next=addRenderableWidget(Button.builder(Component.literal(">"),b->{page++;selected="";buttons();}).bounds(x+40,footer,28,18).build());
        int dx=x+listW+16;
        confirm=addRenderableWidget(Button.builder(Component.literal("Confirmar"),b->{var r=chosen();if(r!=null&&r.enabled())send(r.id(),r.key());}).bounds(dx,footer,x+w-8-dx,18).build());
        buttons();
    }
    private void buttons(){
        if(confirm==null)return;
        page=Math.clamp(page,0,Math.max(0,(view.rows().size()-1)/rows));
        int selectedIndex=-1;for(int i=0;i<view.rows().size();i++)if(view.rows().get(i).id().equals(selected)){selectedIndex=i;break;}
        if(selectedIndex>=0)page=selectedIndex/rows;else if(!view.rows().isEmpty())selected=view.rows().get(page*rows).id();
        for(int i=0;i<entries.size();i++){int at=page*rows+i;var b=entries.get(i);b.visible=at<view.rows().size();b.active=b.visible;if(b.visible){var r=view.rows().get(at);b.setMessage(Component.literal(font.plainSubstrByWidth((r.id().equals(selected)?"› ":"")+r.title(),listW-8)));}}
        prev.active=page>0;next.active=(page+1)*rows<view.rows().size();
        var r=chosen();confirm.active=r!=null&&r.enabled();confirm.setMessage(Component.literal(r==null?"Sin oferta":r.button()));
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        g.fill(0,0,width,height,0xaa071014);g.fill(x,y,x+w,y+h,0xff10191e);g.renderOutline(x,y,x+w,y+h,0xff38535a);
        g.drawString(font,switch(view.desk()){case "NELA"->"NELA // MERCADO Y LOGÍSTICA";case "TARO"->"TARO // TALLER Y ENTREGAS";case "IVO"->"IVO // COMEDOR";case "VERA"->"VERA // RECEPCIÓN";default->"MARA // MESA DE ENCARGOS";},x+8,y+8,0xff68d8c7,false);
        g.drawString(font,"Saldo "+view.credits()+" cr · Selección voluntaria",x+8,y+22,0xffd3e7e6,false);
        int dx=x+listW+16,dw=x+w-8-dx;
        g.fill(dx-4,body-4,x+w-6,footer-4,0xff1c2c32);
        var r=chosen();
        if(r!=null){
            int yy=body;for(var line:font.split(Component.literal(r.title()),dw)){if(yy+8>=footer)break;g.drawString(font,line,dx,yy,0xff68d8c7,false);yy+=11;}
            yy+=6;for(var line:font.split(Component.literal(r.detail()),dw)){if(yy+8>=footer)break;g.drawString(font,line,dx,yy,0xffd3e7e6,false);yy+=11;}
            if(yy+20<footer)g.drawString(font,r.enabled()?"Disponible":"No disponible",dx,yy+8,r.enabled()?0xff68d8c7:0xffe4b66a,false);
        }
        super.render(g,mx,my,partial);
    }
    @Override public void tick(){super.tick();if(++poll>=20){poll=0;send("refresh","");}}
    @Override public void onClose(){send("close","");super.onClose();}
    @Override public boolean isPauseScreen(){return false;}
}
