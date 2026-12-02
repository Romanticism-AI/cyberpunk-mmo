package dev.cyberspace.client;

import dev.cyberspace.workshop.EquipmentNet;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Taro's local catalogue, not a remote shop. All costs and availability originate on the server. */
public final class EquipmentScreen extends Screen {
    private static final int BACK=0xff10191e,PANEL=0xff1c2c32,LINE=0xff38535a,ACCENT=0xff68d8c7,TEXT=0xffe2eeee,DIM=0xffa1b9bf,WARN=0xffe4b66a;
    private EquipmentNet.View view;
    private String token;
    private String selected="";
    private int page,poll,x,y,w,h,listW,rows,body,footer;
    private Button previous,next,order,cancel;
    private final java.util.ArrayList<Button> entries=new java.util.ArrayList<>();
    private boolean all=false,refit=false,supply=false;
    private EquipmentScreen(EquipmentNet.View view,String token){super(Component.literal("TARO // TALLER"));this.view=view;this.token=token;}
    static EquipmentScreen fixture(EquipmentNet.View view){var screen=new EquipmentScreen(view,"fixture");screen.supply=true;return screen;}
    public static void receive(EquipmentNet.Snapshot packet){
        var mc=Minecraft.getInstance();mc.execute(()->{
            if(mc.player==null)return;
            try{
                var next=EquipmentNet.View.decode(packet.json());
                if(mc.screen instanceof EquipmentScreen current){
                    if(!next.accessible()){current.onClose();return;}
                    current.update(next,packet.token());
                }else if(packet.open()&&next.accessible()&&mc.screen==null)mc.setScreen(new EquipmentScreen(next,packet.token()));
            }catch(RuntimeException ex){if(mc.screen instanceof EquipmentScreen current)current.onClose();}
        });
    }
    private List<EquipmentNet.Offer> offers(){
        if(supply)return view.supplies().stream().map(q->new EquipmentNet.Offer(q.id(),q.label()+" x"+q.count(),"SUMINISTRO",1,1,1,0,0,q.scrap(),q.electronics(),0,true,q.blocked())).toList();
        if(refit)return view.refits().stream().map(q->new EquipmentNet.Offer(q.id(),q.label(),"SERVICIO",q.tier(),q.level(),1,q.jobs(),q.fee(),q.scrap(),q.electronics(),q.seconds(),true,q.blocked())).toList();
        return all?view.offers():view.offers().stream().filter(o->o.asset()).toList();
    }
    private EquipmentNet.Offer chosen(){return offers().stream().filter(o->o.id().equals(selected)).findFirst().orElse(null);}
    private void send(String action,String id){if(!LocalUiSmoke.active()&&minecraft!=null&&minecraft.player!=null)PacketDistributor.sendToServer(new EquipmentNet.Request(action,id,token));}
    @Override protected void init(){
        w=Math.min(456,width-8);h=Math.min(252,height-8);x=(width-w)/2;y=(height-h)/2;
        listW=Math.max(92,(w-20)*43/100);body=y+72;footer=y+h-24;
        int tab=(w-24)/3;
        addRenderableWidget(Button.builder(Component.literal("Fabricación"),b->{refit=false;supply=false;page=0;selected="";buttons();}).bounds(x+8,y+46,tab,18).build());
        addRenderableWidget(Button.builder(Component.literal("Mejoras"),b->{refit=true;supply=false;page=0;selected="";buttons();}).bounds(x+12+tab,y+46,tab,18).build());
        addRenderableWidget(Button.builder(Component.literal("Suministros"),b->{refit=false;supply=true;page=0;selected="";buttons();}).bounds(x+16+2*tab,y+46,tab,18).build());
        rows=Math.max(1,(footer-body-22)/20);entries.clear();
        for(int i=0;i<rows;i++){
            final int index=i;
            entries.add(addRenderableWidget(Button.builder(Component.empty(),b->{
                int at=page*rows+index;var list=offers();if(at<list.size()){selected=list.get(at).id();buttons();}
            }).bounds(x+8,body+i*20,listW,18).build()));
        }
        previous=addRenderableWidget(Button.builder(Component.literal("<"),b->{page--;selected="";buttons();}).bounds(x+8,footer,22,18).build());
        next=addRenderableWidget(Button.builder(Component.literal(">"),b->{page++;selected="";buttons();}).bounds(x+33,footer,22,18).build());
        addRenderableWidget(Button.builder(Component.literal("Catálogo"),b->{all=!all;page=0;selected="";buttons();}).bounds(x+58,footer,listW-50,18).build());
        int dx=x+listW+16,dw=x+w-8-dx;
        order=addRenderableWidget(Button.builder(Component.literal("Encargar"),b->{var offer=chosen();if(offer!=null&&offer.blocked().isEmpty()&&!view.busy())send(supply?"supply":refit?"refit":"start",offer.id());}).bounds(dx,footer,dw,18).build());
        cancel=addRenderableWidget(Button.builder(Component.literal("Cancelar servicio"),b->send("cancel","")).bounds(dx,footer,dw,18).build());
        buttons();
    }
    private void update(EquipmentNet.View next,String nextToken){view=next;token=nextToken;buttons();}
    private void buttons(){
        if(order==null)return;var list=offers();
        page=Math.clamp(page,0,Math.max(0,(list.size()-1)/rows));
        if(chosen()==null&&!list.isEmpty())selected=list.get(page*rows).id();
        for(int i=0;i<entries.size();i++){
            int at=page*rows+i;var button=entries.get(i);button.visible=at<list.size();button.active=button.visible;
            if(button.visible){var o=list.get(at);button.setMessage(Component.literal(font.plainSubstrByWidth((selected.equals(o.id())?"› ":"")+(supply?"":"T"+o.tier()+" ")+o.label(),listW-8)));}
        }
        previous.active=page>0;next.active=(page+1)*rows<list.size();
        var o=chosen();boolean own=!view.active().isEmpty();order.setMessage(Component.literal(supply?"Fabricar lote":refit?"Solicitar mejora":"Encargar"));order.visible=!own;order.active=!own&&!view.busy()&&o!=null&&o.blocked().isEmpty();cancel.visible=own;cancel.active=own;
    }
    private void line(GuiGraphics g,String text,int xx,int yy,int max,int color){
        if(max>0&&yy+8<footer)g.drawString(font,font.plainSubstrByWidth(text,max),xx,yy,color,false);
    }
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partial){
        g.fill(0,0,width,height,0x99061015);g.fill(x,y,x+w,y+h,BACK);g.renderOutline(x,y,w,h,LINE);
        g.drawString(font,"TARO // EQUIPAMIENTO",x+8,y+8,ACCENT,false);
        g.drawString(font,font.plainSubstrByWidth("Saldo "+view.credits()+" cr  |  Nivel "+view.level()+"  |  Trabajos "+view.jobs(),w-16),x+8,y+21,TEXT,false);
        g.drawString(font,font.plainSubstrByWidth("Materiales: "+view.scrap()+" CH · "+view.electronics()+" EL  |  "+(all?"Todo":"Con recurso"),w-16),x+8,y+34,DIM,false);
        int dx=x+listW+16,dw=x+w-8-dx;
        g.fill(dx-4,body-4,x+w-6,footer-4,PANEL);
        var o=chosen();
        if(o!=null&&supply){
            var q=view.supplies().stream().filter(v->v.id().equals(o.id())).findFirst().orElse(null);
            if(q!=null){
                line(g,q.label(),dx,body,dw,ACCENT);
                line(g,"Entrega: "+q.count()+" unidades",dx,body+14,dw,TEXT);
                line(g,"En inventario: "+q.owned(),dx,body+28,dw,DIM);
                line(g,"Coste: "+q.scrap()+" CH + "+q.electronics()+" EL",dx,body+44,dw,TEXT);
                line(g,"Sin tarifa ni XP",dx,body+58,dw,DIM);
                line(g,view.busy()?"Banco ocupado":q.blocked().isEmpty()?"Fabricación inmediata":q.blocked(),dx,body+75,dw,q.blocked().isEmpty()&&!view.busy()?ACCENT:WARN);
            }
        }else if(o!=null){
            line(g,o.label(),dx,body,dw,ACCENT);
            line(g,refit?view.heldLabel()+" → T"+o.tier():o.technology()+" · T"+o.tier(),dx,body+12,dw,TEXT);
            line(g,"Nivel "+o.level()+" · "+o.jobs()+" trabajos",dx,body+25,dw,DIM);
            line(g,refit?"Conserva el mismo equipo en mano":"Mecánica "+o.rank()+" (fabricación propia)",dx,body+37,dw,DIM);
            line(g,o.blocked().equals("Sólo fabricación especializada")?"No se ofrece este servicio":"Servicio: "+o.fee()+" cr · "+o.seconds()+" s",dx,body+51,dw,TEXT);
            line(g,o.scrap()+" CH + "+o.electronics()+" EL",dx,body+63,dw,TEXT);
            if(!view.active().isEmpty()){
                var activeLabel=view.activeLabel();
                line(g,activeLabel+" · "+view.percent()+"%",dx,body+77,dw,ACCENT);
                if(body+95<footer){g.fill(dx,body+89,dx+dw,body+94,LINE);g.fill(dx,body+89,dx+dw*view.percent()/100,body+94,ACCENT);}
            }else{
                int at=body+77;
                for(var l:font.split(Component.literal(o.blocked().isEmpty()?"Disponible. Pago al entregar.":o.blocked()),dw)){if(at+8>=footer)break;g.drawString(font,l,dx,at,o.blocked().isEmpty()?ACCENT:WARN,false);at+=10;}
            }
        }else line(g,refit?"Equipa un objeto compatible.":"Sin equipo disponible.",dx,body,dw,WARN);
        super.render(g,mouseX,mouseY,partial);
    }
    @Override public void tick(){super.tick();if(++poll>=20){poll=0;send("refresh","");}}
    @Override public void onClose(){send("close","");super.onClose();}
    @Override public boolean isPauseScreen(){return false;}
}
