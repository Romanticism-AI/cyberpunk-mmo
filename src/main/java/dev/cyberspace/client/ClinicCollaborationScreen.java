package dev.cyberspace.client;

import dev.cyberspace.workshop.ClinicalCollaborationNet;
import dev.cyberspace.cyberware.CyberwareNet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.List;

/** Two-party treatment desk. Only the selected implant quote or explicit incoming consent is displayed. */
public final class ClinicCollaborationScreen extends Screen {
    private static final int BG=0xff10191e,ACCENT=0xff62d8c7,DIM=0xff96aeb4,LINE=0xff2d555d;
    private ClinicalCollaborationNet.View view;private int left,top,w,h,page,poll,count;private String selection="";private boolean incoming;
    private Button perform,revoke;
    private ClinicCollaborationScreen(ClinicalCollaborationNet.View view){super(Component.literal("BODY LINK // ATENCIÓN A TERCEROS"));this.view=view;}
    static ClinicCollaborationScreen fixture(){
        var rows=List.of(new ClinicalCollaborationNet.Row("grant","00000000-0000-0000-0000-000000000001","Operador_C01","arm_r1","Implante de brazo",90,"0",30,true,"Autorizar durante 30 s"));
        return new ClinicCollaborationScreen(new ClinicalCollaborationNet.View(true,true,"arm_r1","Implante de brazo",180,"","",rows));
    }
    public static void receive(ClinicalCollaborationNet.Snapshot packet){
        var mc=Minecraft.getInstance();if(mc.player==null)return;
        try{var v=ClinicalCollaborationNet.View.decode(packet.json());
            if(mc.screen instanceof ClinicCollaborationScreen s){s.view=v;s.rebuild();}
            else if(packet.open()&&v.present()&&mc.screen instanceof CyberwareScreen)mc.setScreen(new ClinicCollaborationScreen(v));
        }catch(RuntimeException ignored){}
    }
    private void send(String action,String peer,String part,String key){if(!LocalUiSmoke.active())PacketDistributor.sendToServer(new ClinicalCollaborationNet.Request(action,peer,part,key));}
    private List<ClinicalCollaborationNet.Row> rows(){return view.rows().stream().filter(r->r.action().equals(incoming?"treat":"grant")).toList();}
    private String identity(ClinicalCollaborationNet.Row r){return r.peer()+":"+r.part()+":"+r.key();}
    private ClinicalCollaborationNet.Row selected(){return rows().stream().filter(r->identity(r).equals(selection)).findFirst().orElse(null);}
    @Override protected void init(){rebuild();}
    private void rebuild(){
        clearWidgets();w=Math.min(460,width-10);h=Math.min(290,height-10);left=(width-w)/2;top=(height-h)/2;
        int tabs=(w-20)/2;
        addRenderableWidget(Button.builder(Component.literal("Paciente"),b->{incoming=false;page=0;selection="";rebuild();}).bounds(left+8,top+42,tabs,18).build()).active=incoming;
        addRenderableWidget(Button.builder(Component.literal("Operador autorizado"),b->{incoming=true;page=0;selection="";rebuild();}).bounds(left+12+tabs,top+42,tabs,18).build()).active=!incoming;
        var rows=rows();count=Math.max(1,Math.min(5,(h-167)/21));int pages=Math.max(1,(rows.size()+count-1)/count);page=Math.max(0,Math.min(page,pages-1));
        var current=rows.subList(page*count,Math.min(rows.size(),(page+1)*count));
        if(current.stream().noneMatch(r->identity(r).equals(selection)))selection=current.isEmpty()?"":identity(current.getFirst());
        for(int i=0;i<current.size();i++){
            var r=current.get(i);String title=r.name()+" · "+r.label()+" · "+r.price()+" cr";
            addRenderableWidget(Button.builder(Component.literal(font.plainSubstrByWidth((r.enabled()?"+ ":"· ")+title,w-23)),b->{selection=identity(r);rebuild();}).bounds(left+8,top+65+i*21,w-16,19).build()).active=!identity(r).equals(selection);
        }
        int pager=top+65+count*21;
        addRenderableWidget(Button.builder(Component.literal("<"),b->{page--;rebuild();}).bounds(left+8,pager,22,17).build()).active=page>0;
        addRenderableWidget(Button.builder(Component.literal(">"),b->{page++;rebuild();}).bounds(left+34,pager,22,17).build()).active=page+1<pages;
        int footer=top+h-24;int bw=(w-24)/3;
        perform=addRenderableWidget(Button.builder(Component.literal(incoming?"Operar":"Autorizar"),b->{var r=selected();if(r!=null&&r.enabled()){send(r.action(),r.peer(),r.part(),r.key());perform.active=false;}}).bounds(left+8,footer,bw,18).build());
        perform.active=selected()!=null&&selected().enabled()&&view.open();
        revoke=addRenderableWidget(Button.builder(Component.literal("Revocar"),b->send("revoke","",view.selected(),view.revokeKey())).bounds(left+12+bw,footer,bw,18).build());revoke.active=!view.revokeKey().isEmpty();
        addRenderableWidget(Button.builder(Component.literal("Volver"),b->{if(!LocalUiSmoke.active())PacketDistributor.sendToServer(new CyberwareNet.Request("open"));}).bounds(left+16+bw*2,footer,bw,18).build());
    }
    @Override public void tick(){if(++poll%20==0)send("refresh","",view.selected(),"");}
    @Override public void render(GuiGraphics g,int mx,int my,float delta){
        g.fill(0,0,width,height,0xe510151a);g.fill(left,top,left+w,top+h,BG);g.renderOutline(left,top,w,h,LINE);
        g.drawString(font,"CLÍNICA C01 // COLABORACIÓN",left+8,top+7,ACCENT,false);
        String status=!view.present()?"Fuera de la clínica":view.open()?"Abierta · saldo "+view.credits()+" cr":"Fuera de horario";
        g.drawString(font,font.plainSubstrByWidth(status,w-16),left+8,top+19,DIM,false);
        g.drawString(font,font.plainSubstrByWidth(view.consent().isEmpty()?"Sin autorización propia":view.consent(),w-16),left+8,top+30,DIM,false);
        int y=top+65+count*21+20;var r=selected();
        g.enableScissor(left+7,y,left+w-7,top+h-27);
        String detail=r==null?(incoming?"No hay tratamientos consentidos para ti.":"No hay operadores autorizados presentes."):(incoming?"Paciente paga "+r.price()+" cr; comisión según talentos del operador. Vigencia "+r.seconds()+" s. ":"Autoriza "+r.name()+" a instalar "+r.label()+" por "+r.price()+" cr. Si sustituye una pieza, se descarta. ")+r.status();
        for(var line:font.split(Component.literal(detail),w-20)){g.drawString(font,line,left+10,y,0xffd8e7e7,false);y+=11;}
        g.disableScissor();super.render(g,mx,my,delta);
    }
    @Override public boolean isPauseScreen(){return false;}
}
