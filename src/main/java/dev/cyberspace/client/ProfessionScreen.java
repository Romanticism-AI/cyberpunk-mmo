package dev.cyberspace.client;
import dev.cyberspace.workshop.ProfessionCatalog;
import dev.cyberspace.workshop.ContactStanding;
import dev.cyberspace.workshop.ProfessionCatalog.Job;
import dev.cyberspace.workshop.ProfessionProfile;
import dev.cyberspace.workshop.ProfessionNet;
import dev.cyberspace.workshop.MissionNet;
import dev.cyberspace.cyberware.Cyberware;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Career dossier: real rank and allowances, not a second XP ledger. */
final class ProfessionScreen extends Screen{
    private static final int BACK=0xff10191e,PANEL=0xff19272e,LINE=0xff31535c,TEXT=0xffe0e8e8,DIM=0xff9badb3,ACCENT=0xff62d8c7,WARN=0xffe2b46c;
    private static final List<Job> JOBS=Arrays.stream(Job.values()).sorted(Comparator.comparing(Job::live).reversed()).toList();
    private ProfessionProfile data;
    private int selected,left,top,w,h,poll,scroll,contentHeight;
    private Button claim,previous,next,contactsButton;
    private boolean contacts;
    ProfessionScreen(ProfessionProfile data){super(Component.literal("DISTRICT LINK / PROFESIONES"));this.data=data;}
    private Job job(){return JOBS.get(selected);}
    private ProfessionProfile.Entry entry(){return data.find(job()).orElse(null);}
    void update(ProfessionProfile next){data=next;refresh();}
    @Override protected void init(){
        w=Math.min(420,width-12);h=Math.min(260,height-12);left=(width-w)/2;top=(height-h)/2;
        previous=addRenderableWidget(Button.builder(Component.literal("<"),b->select(-1)).bounds(left+8,top+29,18,18).build());
        next=addRenderableWidget(Button.builder(Component.literal(">"),b->select(1)).bounds(left+w-26,top+29,18,18).build());
        claim=addRenderableWidget(Button.builder(Component.literal("Uniforme"),b->{var e=entry();if(e!=null&&e.canClaim()&&data.reception())PacketDistributor.sendToServer(new ProfessionNet.Request("claim:"+job().name()));}).bounds(left+w-122,top+h-24,114,18).build());
        addRenderableWidget(Button.builder(Component.literal("Encargos"),b->PacketDistributor.sendToServer(new MissionNet.Request("open"))).bounds(left+8,top+h-24,78,18).build());
        contactsButton=addRenderableWidget(Button.builder(Component.literal("Contactos"),b->{contacts=!contacts;scroll=0;refresh();}).bounds(left+w-94,top+4,86,18).build());
        refresh();
    }
    private void select(int delta){selected=Math.floorMod(selected+delta,JOBS.size());scroll=0;refresh();}
    private void refresh(){
        if(claim==null)return;var e=entry();
        claim.visible=e!=null&&!contacts;claim.active=claim.visible&&e.canClaim()&&data.reception();
        previous.visible=next.visible=!contacts;contactsButton.setMessage(Component.literal(contacts?"Profesiones":"Contactos"));
        claim.setMessage(Component.literal(e==null?"Uniforme":e.uniform()?"Uniforme obtenido":e.level()<2?"Requiere nivel 2":data.reception()?"Reclamar uniforme":"Visita a Mara"));
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick(){if(++poll%40==0)PacketDistributor.sendToServer(new ProfessionNet.Request("refresh"));}
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){scroll=Math.max(0,Math.min(Math.max(0,contentHeight-(h-84)),scroll-(int)(dy*18)));return true;}
    private int text(GuiGraphics g,String value,int x,int y,int color){
        for(var l:font.split(Component.literal(value),Math.max(20,w-28))){g.drawString(font,l,x,y,color,false);y+=10;}return y+3;
    }
    private int bar(GuiGraphics g,int x,int y,float value){int bw=w-28;g.fill(x,y,x+bw,y+6,LINE);g.fill(x,y,x+(int)(bw*Math.max(0,Math.min(1,value))),y+6,ACCENT);return y+10;}
    private String skill(Job j,int rank){return switch(j){
        case RECOVERY -> rank>=3?"Limpieza tras incidentes; extracción "+(rank-1)+" ticks más rápida (mín. 20).":"Limpieza comercial y extracción de materiales.";
        case LOGISTICS -> "Carga máxima "+ProfessionCatalog.cargoLimit(rank)+" unidades por pedido, según demanda.";
        case MECHANIC -> rank>=3?"Hasta 2 kits por pedido, según demanda.":"Hasta 1 kit por pedido.";
        default -> "Todavía no disponible.";
    };}
    private int milestone(GuiGraphics g,String line,int required,int current,int x,int y){return text(g,(current>=required?"✓ ":"· ")+"N"+required+"  "+line,x,y,current>=required?ACCENT:DIM);}
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        g.fill(0,0,width,height,0xe5091014);g.fill(left,top,left+w,top+h,BACK);g.renderOutline(left,top,w,h,LINE);
        g.drawString(font,"DISTRICT LINK // PROFESIONES",left+8,top+6,ACCENT,false);
        g.drawString(font,data.bound()?"Día activo "+data.day()+" · "+(data.reception()?"Mara disponible":"Consulta remota"):"Distrito no vinculado",left+8,top+17,DIM,false);
        var job=job();var e=entry();
        g.drawCenteredString(font,font.plainSubstrByWidth(contacts?"RED DE CONTACTOS":job.label()+"   "+(selected+1)+"/"+JOBS.size(),w-66),left+w/2,top+34,TEXT);
        int x=left+14,start=top+52,end=top+h-29;
        g.fill(left+7,start-2,left+w-7,end,PANEL);g.enableScissor(left+8,start,left+w-8,end);
        int y=start+3-scroll;
        if(!data.bound())y=text(g,"El perfil se activa en el distrito vinculado, en modo supervivencia o aventura.",x,y,DIM);
        else if(contacts){
            for(var c:data.contacts()){
                y=text(g,c.who().label()+" / "+c.who().role()+" · "+c.rank(),x,y,ACCENT);
                y=text(g,c.points()+" / 100 confianza · "+c.completed()+" trabajos registrados · hoy "+c.daily()+"/12",x,y,DIM);y=bar(g,x,y,c.points()/100f);
            }
            y=text(g,"ABASTECIMIENTO PRIORITARIO",x,y,ACCENT);
            y=text(g,data.preferredSupplier()?(data.priority()?"Solicitud disponible: consulta el diario de encargos.":"Autorizado. Se activa cuando el taller necesita kits e insumos."):"Requiere Repartidor N3, Mara 10 y Taro 25 de confianza.",x,y,TEXT);
            y=text(g,"La confianza se gana completando trabajos, no por comprar objetos o aceptar encargos.",x,y,DIM);
        }
        else if(e==null){y=text(g,"EN DESARROLLO",x,y,WARN);y=text(g,job.activity(),x,y,TEXT);y=text(g,"Sin XP, recompensas ni servicios disponibles todavía.",x,y,DIM);}
        else{
            y=text(g,"Nivel "+e.level()+" / 5 · "+ProfessionCatalog.rank(e.level()),x,y,ACCENT);
            y=text(g,e.xp()+" / "+e.upper()+" XP"+(e.level()==5?" · rango máximo":""),x,y,TEXT);y=bar(g,x,y,e.progress());
            y=text(g,"Práctica diaria: "+e.daily()+" / 60 XP · disponibles "+e.availableXp(),x,y,DIM);y=bar(g,x,y,e.daily()/60f);
            y=text(g,skill(job,e.level()),x,y,TEXT);
            y=milestone(g,"Actividades básicas",1,e.level(),x,y);
            y=milestone(g,e.uniform()?"Uniforme recibido":"Uniforme profesional",2,e.level(),x,y);
            y=milestone(g,switch(job){case RECOVERY->"Encargos tras incidentes";case LOGISTICS->"Hasta 5 unidades";case MECHANIC->"Hasta 2 kits";default->"Especialización";},3,e.level(),x,y);
            String part=Cyberware.find(job.implant()).map(p->p.label()+" · "+p.price()+" cr").orElse(job.implant());
            y=milestone(g,"Licencia clínica: "+part,4,e.level(),x,y);
            y=milestone(g,job==Job.LOGISTICS?"Hasta 6 unidades":job==Job.RECOVERY?"Extracción -4 ticks":"Rango máximo",5,e.level(),x,y);
            y=text(g,"La licencia no entrega el implante: requiere clínica, existencias, pago y capacidad.",x,y,DIM);
        }
        g.disableScissor();contentHeight=y-start+scroll;
        if(contentHeight>end-start){int range=Math.max(1,contentHeight-(end-start));int track=end-start;int thumb=Math.max(10,track*track/contentHeight);int py=start+(track-thumb)*Math.min(scroll,range)/range;g.fill(left+w-10,py,left+w-8,py+thumb,ACCENT);}
        super.render(g,mx,my,partial);
    }
}
