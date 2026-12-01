package dev.cyberspace.client;

import dev.cyberspace.cyberware.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;

/** Body-centred inspection interface; installation remains a server-authorized clinic operation. */
final class CyberwareScreen extends Screen {
    private static final int BACK=0xff10191e,PANEL=0xff19272e,LINE=0xff2d555d,TEXT=0xffd8e7e7,DIM=0xff96aeb4,ACCENT=0xff62d8c7;
    private static final List<Cyberware.Slot> LEFT=List.of(Cyberware.Slot.CORTEX,Cyberware.Slot.ARM_RIGHT,Cyberware.Slot.NERVOUS,Cyberware.Slot.SKELETON,Cyberware.Slot.SKIN,Cyberware.Slot.LEG_RIGHT);
    private static final List<Cyberware.Slot> RIGHT=List.of(Cyberware.Slot.OS,Cyberware.Slot.EYES,Cyberware.Slot.ARM_LEFT,Cyberware.Slot.HANDS,Cyberware.Slot.CIRCULATORY,Cyberware.Slot.LEG_LEFT);
    private final EnumMap<Cyberware.Slot,Button> slotButtons=new EnumMap<>(Cyberware.Slot.class);
    private Cyberware.Profile profile;
    private long ready;
    private Cyberware.Slot selected=Cyberware.Slot.EYES;
    private int variant,scroll,maxScroll;
    private int left,top,panelW,panelH,bankW,bodyTop,detailTop,detailBottom;
    private Button activate,previous,next,surgery,collaborate,practice;
    private ClinicView clinic=ClinicView.absent();
    private String armed="";
    private long armedUntil;
    private int pollTicks;
    CyberwareScreen(Cyberware.Profile p,long ticks,ClinicView view){super(Component.literal("BODY LINK / CYBERWARE"));update(p,ticks,view);}
    static CyberwareScreen clinicFixture(){
        var p=Cyberware.Profile.empty().install("arm_r1").profile();
        var screen=new CyberwareScreen(p,0,new ClinicView(true,true,180,Map.of("arm_r1",1,"arm_r2",2),Set.of("arm_r2")));
        screen.select(Cyberware.Slot.ARM_RIGHT);
        var list=screen.variants();for(int i=0;i<list.size();i++)if(list.get(i).id().equals("arm_r2"))screen.variant=i;
        return screen;
    }
    void update(Cyberware.Profile p,long ticks,ClinicView view){if(profile==null||profile.revision()!=p.revision()||!clinic.equals(view))armed="";profile=p;clinic=view;ready=System.currentTimeMillis()+Math.max(0,ticks)*50L;refreshButtons();}
    private List<Cyberware.Part> variants(){return Cyberware.CATALOG.stream().filter(p->p.slot()==selected).toList();}
    private Cyberware.Part chosen(){var list=variants();return list.isEmpty()?null:list.get(Math.floorMod(variant,list.size()));}
    private void select(Cyberware.Slot slot){
        selected=slot;variant=0;scroll=0;armed="";
        var l=variants();for(int i=0;i<l.size();i++)if(l.get(i).id().equals(profile.installed().get(slot)))variant=i;
        refreshButtons();
    }
    private void cycle(int delta){variant+=delta;scroll=0;armed="";refreshButtons();}
    @Override protected void init(){
        panelW=Math.min(560,width-10);panelH=Math.min(330,height-10);left=(width-panelW)/2;top=(height-panelH)/2;
        bankW=Math.min(118,Math.max(62,(panelW-82)/3));
        bodyTop=top+49;detailTop=top+Math.max(118,panelH*57/100);
        detailBottom=top+panelH-29;
        int step=Math.max(11,(detailTop-bodyTop-5)/6);
        slotButtons.clear();
        for(int i=0;i<6;i++){
            addSlot(LEFT.get(i),left+7,bodyTop+i*step,step);
            addSlot(RIGHT.get(i),left+panelW-bankW-7,bodyTop+i*step,step);
        }
        int footer=top+panelH-23;
        previous=addRenderableWidget(Button.builder(Component.literal("<"),b->cycle(-1)).bounds(left+7,footer,19,17).build());
        next=addRenderableWidget(Button.builder(Component.literal(">"),b->cycle(1)).bounds(left+29,footer,19,17).build());
        int actionW=Math.min(98,Math.max(58,(panelW-92)/2));
        activate=addRenderableWidget(Button.builder(Component.literal("Activar"),b->{var p=chosen();if(p!=null&&!LocalUiSmoke.active())PacketDistributor.sendToServer(new CyberwareNet.Request("activate:"+p.id()));}).bounds(left+panelW-actionW-7,footer,actionW,17).build());
        surgery=addRenderableWidget(Button.builder(Component.literal("Instalar"),b->surgery()).bounds(left+panelW-2*actionW-10,footer,actionW,17).build());
        collaborate=addRenderableWidget(Button.builder(Component.literal("Atención a terceros"),b->{var p=chosen();if(p!=null&&!LocalUiSmoke.active())PacketDistributor.sendToServer(new dev.cyberspace.workshop.ClinicalCollaborationNet.Request("open","",p.id(),""));}).bounds(left+panelW-119,top+2,112,15).build());
        practice=addRenderableWidget(Button.builder(Component.literal("Práctica C01 · 2 CH + 1 EL"),b->{var p=chosen();if(p!=null&&!LocalUiSmoke.active())PacketDistributor.sendToServer(new CyberwareNet.Request("practice:"+p.id()));}).bounds(left+7,top+28,panelW-14,16).build());
        refreshButtons();
    }
    private String request(Cyberware.Part p){
        return p.id().equals(profile.installed().get(p.slot()))?"remove:"+p.slot().name()+":"+profile.revision():"install:"+p.id()+":"+profile.revision();
    }
    private void surgery(){
        var p=chosen();if(LocalUiSmoke.active()||p==null||!clinic.allowed(profile,p)||System.currentTimeMillis()<ready)return;
        String command=request(p);
        if(!armed.equals(command)||System.currentTimeMillis()>armedUntil){armed=command;armedUntil=System.currentTimeMillis()+8000;return;}
        armed="";PacketDistributor.sendToServer(new CyberwareNet.Request(command));
    }
    @Override public void tick(){
        if(!LocalUiSmoke.active()&&++pollTicks%20==0&&clinic.present())PacketDistributor.sendToServer(new CyberwareNet.Request("clinic_refresh"));
    }
    private void addSlot(Cyberware.Slot slot,int x,int y,int step){
        var button=addRenderableWidget(Button.builder(Component.literal(shortName(slot)),b->select(slot)).bounds(x,y,bankW,step-1).build());
        slotButtons.put(slot,button);
    }
    private void refreshButtons(){
        for(var entry:slotButtons.entrySet()){
            String name=shortName(entry.getKey());String prefix=profile.installed().containsKey(entry.getKey())?"◆ ":"· ";
            entry.getValue().setMessage(Component.literal(prefix+name));
        }
    }
    private static String shortName(Cyberware.Slot s){return switch(s){
        case ARM_LEFT->"Brazo I";case ARM_RIGHT->"Brazo D";case LEG_LEFT->"Pierna I";case LEG_RIGHT->"Pierna D";
        case EYES->"Óptica";case NERVOUS->"Nervioso";case CIRCULATORY->"Circulatorio";case SKELETON->"Esqueleto";
        case SKIN->"Piel";case OS->"Sistema";case CORTEX->"Córtex";case HANDS->"Manos";
    };}
    private static String statLabel(Cyberware.Stat s){return switch(s){
        case WORK_SPEED->"Extracción";case MOVE_SPEED->"Movilidad";case ARMOR->"Armadura";case SAFE_FALL->"Caída segura";case KNOCKBACK->"Estabilidad";case JUMP->"Impulso";case ATTACK_SPEED->"Respuesta";case COOLDOWN->"Recarga";case SCAN_RANGE->"Escáner";case FALL_REDUCTION->"Amortiguación";
    };}
    private static String statValue(Cyberware.Stat s,double v){
        boolean pct=s!=Cyberware.Stat.ARMOR&&s!=Cyberware.Stat.SAFE_FALL&&s!=Cyberware.Stat.SCAN_RANGE&&s!=Cyberware.Stat.JUMP;
        if(s==Cyberware.Stat.COOLDOWN)v=-v;
        return (v>=0?"+":"")+(pct?Math.round(v*100)+"%":String.format(Locale.ROOT,"%.1f",v));
    }
    private static String reason(ClinicView.BlockReason r){return switch(r){
        case OK->"Disponible";case OUTSIDE->"Acércate a la clínica";case CLOSED->"Fuera del horario de atención";
        case NOT_OFFERED->"No forma parte del catálogo clínico";case RANK->"Requiere rango profesional Experto";
        case OUT_OF_STOCK->"Sin existencias";case FUNDS->"Saldo insuficiente";case CAPACITY->"Capacidad insuficiente";
    };}
    private int line(GuiGraphics g,String value,int x,int y,int w,int color){
        var lines=font.split(Component.literal(value),Math.max(20,w));
        for(var seq:lines){g.drawString(font,seq,x,y,color,false);y+=10;}
        return y+3;
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        g.fill(0,0,width,height,0xe5091014);g.fill(left,top,left+panelW,top+panelH,BACK);
        g.renderOutline(left,top,panelW,panelH,LINE);
        g.drawString(font,clinic.present()?"BODY LINK // CLÍNICA":"BODY LINK // CYBERWARE",left+8,top+6,ACCENT,false);
        g.drawString(font,"CAPACIDAD "+profile.used()+"/"+Cyberware.CAPACITY,left+8,top+18,TEXT,false);
        int barX=left+Math.min(137,panelW/2),barW=Math.max(20,left+panelW-8-barX);
        g.fill(barX,top+19,barX+barW,top+25,LINE);
        g.fill(barX,top+19,barX+barW*profile.used()/Cyberware.CAPACITY,top+25,ACCENT);
        int cx1=left+bankW+12,cx2=left+panelW-bankW-12;
        int cy=bodyTop+(detailTop-bodyTop)/2;
        for(var e:slotButtons.entrySet()){
            var b=e.getValue();int y=b.getY()+b.getHeight()/2;
            boolean onLeft=LEFT.contains(e.getKey()),on=e.getKey()==selected;
            int x1=onLeft?b.getX()+b.getWidth():cx2-7,x2=onLeft?cx1+7:b.getX();
            g.fill(x1,y,x2,y+1,on?ACCENT:LINE);
        }
        if(minecraft!=null&&minecraft.player!=null&&cx2>cx1+16&&detailTop-bodyTop>40){
            int scale=Math.max(10,Math.min((detailTop-bodyTop-8)/2,Math.min(48,(cx2-cx1)*2/3)));
            InventoryScreen.renderEntityInInventoryFollowsMouse(g,cx1,bodyTop,cx2,detailTop-4,scale,.06f,mx,my,minecraft.player);
        }
        g.fill(left+6,detailTop,left+panelW-6,detailBottom,PANEL);
        g.renderOutline(left+6,detailTop,panelW-12,detailBottom-detailTop,LINE);
        var p=chosen();
        activate.active=p!=null&&p.id().equals(profile.installed().get(p.slot()))&&p.ability()!=Cyberware.Ability.NONE&&System.currentTimeMillis()>=ready;
        activate.setMessage(Component.literal(System.currentTimeMillis()<ready?"Recargando":"Activar"));
        previous.active=next.active=variants().size()>1;
        collaborate.visible=clinic.present();collaborate.active=clinic.open()&&p!=null;
        practice.visible=clinic.present();practice.active=clinic.open()&&p!=null&&Set.of("arm_r1","eye_scrap").contains(p.id())&&clinic.stock().getOrDefault(p.id(),2)<2;
        surgery.visible=clinic.present();
        surgery.active=p!=null&&clinic.allowed(profile,p)&&System.currentTimeMillis()>=ready;
        if(p!=null&&clinic.present()){
            boolean remove=p.id().equals(profile.installed().get(p.slot()));
            boolean confirm=armed.equals(request(p))&&System.currentTimeMillis()<=armedUntil;
            String verb=remove?"Retirar":profile.installed().containsKey(p.slot())?"Sustituir":"Instalar";
            surgery.setMessage(Component.literal(confirm?"Confirmar":verb));
        }
        int dx=left+12,dw=panelW-28,dy=detailTop+5-scroll;
        g.enableScissor(left+7,detailTop+2,left+panelW-7,detailBottom-2);
        if(p!=null){
            String installed=profile.installed().get(selected);
            boolean active=p.id().equals(installed);
            dy=line(g,p.label()+"  /  "+p.maker().label,dx,dy,dw,p.maker().color);
            int resulting=profile.used()-Cyberware.find(installed==null?"":installed).map(Cyberware.Part::capacity).orElse(0)+p.capacity();
            dy=line(g,(active?"INSTALADO":installed==null?"RANURA LIBRE":"COMPARACIÓN")+"  ·  "+p.capacity()+" CAP  ·  "+p.price()+" cr (ref.)",dx,dy,dw,TEXT);
            if(!active)dy=line(g,"Capacidad estimada: "+resulting+"/"+Cyberware.CAPACITY+(resulting>Cyberware.CAPACITY?" · EXCEDE LÍMITE":""),dx,dy,dw,resulting>Cyberware.CAPACITY?0xffe19182:DIM);
            var stats=p.stats().entrySet().stream().sorted(Map.Entry.comparingByKey()).map(e->statLabel(e.getKey())+" "+statValue(e.getKey(),e.getValue())).toList();
            dy=line(g,stats.isEmpty()?"Sin bonificaciones pasivas":String.join(" · ",stats),dx,dy,dw,ACCENT);
            if(!active&&installed!=null){
                var old=Cyberware.find(installed).orElseThrow();
                var delta=new ArrayList<String>();
                for(var stat:Cyberware.Stat.values()){double d=p.stat(stat)-old.stat(stat);if(Math.abs(d)>1e-8)delta.add(statLabel(stat)+" "+statValue(stat,d));}
                dy=line(g,"Frente a "+old.label()+": "+(delta.isEmpty()?"sin variación pasiva":String.join(" · ",delta)),dx,dy,dw,ACCENT);
            }
            if(clinic.present()){
                boolean remove=p.id().equals(profile.installed().get(p.slot()));
                dy=line(g,(clinic.open()?"CLÍNICA ABIERTA":"CLÍNICA CERRADA")+" · saldo "+clinic.credits()+" cr · "+(remove?"Retirada":"Cirugía")+" "+clinic.price(profile,p)+" cr"+(remove?"":" · stock "+clinic.stock().getOrDefault(p.id(),0)),dx,dy,dw,clinic.allowed(profile,p)?ACCENT:DIM);
                dy=line(g,reason(clinic.reason(profile,p))+(System.currentTimeMillis()<ready?" · Implantes en recarga":""),dx,dy,dw,clinic.allowed(profile,p)?ACCENT:0xffe19182);
                if(armed.equals(request(p))&&System.currentTimeMillis()<=armedUntil)dy=line(g,"Confirma el cargo de "+clinic.price(profile,p)+" cr antes de 8 s.",dx,dy,dw,0xffe5c06c);
                if(!remove&&profile.installed().containsKey(p.slot()))dy=line(g,"La pieza anterior se descarta; sin devolución.",dx,dy,dw,DIM);
                if(remove)dy=line(g,"Retirada irreversible; sin devolución de la pieza.",dx,dy,dw,DIM);
            }
            if(p.ability()!=Cyberware.Ability.NONE){
                var candidate=profile;if(!active&&resulting<=Cyberware.CAPACITY){if(installed!=null)candidate=candidate.remove(p.slot()).profile();candidate=candidate.install(p.id()).profile();}
                dy=line(g,"Capacidad activa: "+p.ability().name()+" · Recarga "+candidate.cooldown(p)/20.0+" s"+(resulting>Cyberware.CAPACITY?" (orientativa)":"")+(p.pulse().duration()>0?" · Duración "+p.pulse().duration()/20.0+" s":""),dx,dy,dw,ACCENT);
            }
            dy=line(g,p.origin(),dx,dy,dw,TEXT);
            dy=line(g,p.tradeoff(),dx,dy,dw,DIM);
        }else dy=line(g,"No hay variantes en esta región.",dx,dy,dw,DIM);
        g.disableScissor();
        maxScroll=Math.max(0,dy+scroll-detailBottom+3);scroll=Math.min(scroll,maxScroll);
        if(maxScroll>0){int h=detailBottom-detailTop-5;int thumb=Math.max(5,h*h/(h+maxScroll));int yy=detailTop+2+(h-thumb)*scroll/maxScroll;g.fill(left+panelW-10,yy,left+panelW-8,yy+thumb,ACCENT);}
        g.drawString(font,variants().isEmpty()?"0 / 0":(Math.floorMod(variant,variants().size())+1)+" / "+variants().size(),left+54,top+panelH-18,DIM,false);
        super.render(g,mx,my,partial);
        var b=slotButtons.get(selected);if(b!=null)g.renderOutline(b.getX()-1,b.getY()-1,b.getWidth()+2,b.getHeight()+2,ACCENT);
    }
    @Override public boolean mouseScrolled(double mx,double my,double sx,double sy){
        if(mx>=left+6&&mx<left+panelW-6&&my>=detailTop&&my<detailBottom){scroll=Math.max(0,Math.min(maxScroll,scroll-(int)Math.round(sy*20)));return true;}
        return super.mouseScrolled(mx,my,sx,sy);
    }
    @Override public boolean isPauseScreen(){return false;}
}
