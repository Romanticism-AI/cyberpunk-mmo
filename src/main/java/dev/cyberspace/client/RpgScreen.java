package dev.cyberspace.client;

import dev.cyberspace.workshop.RpgView;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class RpgScreen extends Screen {
    private static final int BG=0xff101a20,PANEL=0xff1e2e35,LINE=0xff3f5d66,ACTIVE=0xff69d8c6,LOCKED=0xff89979f,AVAILABLE=0xffe5c06c;
    private RpgView view;private String attribute="BODY",selected="BRUTE_FORCE";
    private int left,top,w,h,nodeW,rowStep,firstY,poll,detailY;
    private Button raise,unlock,refund;
    private int slot=0;private Button bind,selectSlot;private int detailScroll=0,maxScroll=0;
    private boolean listMode;private int page,listCount;private int filter;
    private boolean compact(){return listMode||w<420||h<280;}
    private java.util.List<RpgView.Node> visibleNodes(){return view.nodes().stream().filter(n->n.attribute().equals(attribute)).filter(n->filter==0||filter==1&&n.state().equals("OK")||filter==2&&n.state().equals("OWNED")).sorted(java.util.Comparator.comparingInt(RpgView.Node::tier).thenComparingInt(RpgView.Node::branch)).toList();}
    RpgScreen(RpgView view){super(Component.literal("NEON DISTRICT // PERSONAJE"));this.view=view;}
    private RpgView.Node node(){return view.nodes().stream().filter(n->n.id().equals(selected)).findFirst().orElse(null);}
    private RpgView.Attribute attr(){return view.attributes().stream().filter(a->a.id().equals(attribute)).findFirst().orElse(null);}
    void update(RpgView next){if(view.equals(next))return;view=next;refreshWidgets();}
    private void choose(String id){detailScroll=0;page=0;filter=0;attribute=id;selected=view.nodes().stream().filter(n->n.attribute().equals(id)).findFirst().map(RpgView.Node::id).orElse("");refreshWidgets();}
    private int x(int branch){return left+36+branch*(nodeW+12);}
    private int y(int tier){return firstY+(tier==4?0:tier==9?1:tier==15?2:3)*rowStep;}
    @Override protected void init(){refreshWidgets();}
    private void refreshWidgets(){
        clearWidgets();
        w=Math.min(490,width-10);h=Math.min(330,height-10);left=(width-w)/2;top=(height-h)/2;
        int columns=attribute.equals("BODY")||attribute.equals("REFLEXES")?3:attribute.equals("TECHNICAL")||attribute.equals("INTELLIGENCE")?5:4;
        nodeW=Math.max(32,(w-48-(columns-1)*12)/columns);rowStep=Math.max(22,Math.min(34,(h-166)/4));firstY=top+83;detailY=firstY+rowStep*4;
        int tabW=(w-12)/5;
        String[] ids={"BODY","REFLEXES","TECHNICAL","INTELLIGENCE","COOL"};
        String[] labels={"Constitución","Reflejos","Técnica","Inteligencia","Temple"};
        for(int i=0;i<5;i++){
            String id=ids[i];var a=view.attributes().stream().filter(v->v.id().equals(id)).findFirst().orElse(null);
            String label=labels[i]+(a==null?"":" "+a.rank());
            addRenderableWidget(Button.builder(Component.literal(font.plainSubstrByWidth(label,tabW-4)),b->choose(id)).bounds(left+6+i*tabW,top+27,tabW-1,18).build());
        }
        if(view.available()){
            addRenderableWidget(Button.builder(Component.literal(compact()?"Lista":"Árbol"),b->{listMode=!listMode;filter=0;page=0;refreshWidgets();}).bounds(left+7,top+48,55,18).build()).active=w>=420&&h>=280;
            if(compact()){
                String label=switch(filter){case 1->"Disponibles";case 2->"Aprendidas";default->"Todas";};
                addRenderableWidget(Button.builder(Component.literal(label),b->{filter=(filter+1)%3;page=0;refreshWidgets();}).bounds(left+64,top+48,79,18).build());
                var list=visibleNodes();listCount=Math.max(1,Math.min(6,(h-145)/21));
                int pages=Math.max(1,(list.size()+listCount-1)/listCount);page=Math.min(Math.max(0,page),pages-1);
                var onPage=list.subList(page*listCount,Math.min(list.size(),(page+1)*listCount));
                if(onPage.stream().noneMatch(n->n.id().equals(selected))){selected=onPage.isEmpty()?"":onPage.getFirst().id();detailScroll=0;}
                addRenderableWidget(Button.builder(Component.literal("<"),b->{page--;refreshWidgets();}).bounds(left+w-76,top+48,19,18).build()).active=page>0;
                addRenderableWidget(Button.builder(Component.literal(">"),b->{page++;refreshWidgets();}).bounds(left+w-27,top+48,19,18).build()).active=page+1<pages;
                for(int i=page*listCount;i<Math.min(list.size(),(page+1)*listCount);i++){
                    var n=list.get(i);String label2=(n.state().equals("OWNED")?"● ":n.state().equals("OK")?"+ ":"· ")+n.tier()+" | "+n.title();
                    addRenderableWidget(Button.builder(Component.literal(font.plainSubstrByWidth(label2,w-24)),b->{selected=n.id();detailScroll=0;refreshWidgets();}).bounds(left+8,top+70+(i%listCount)*21,w-16,19).build());
                }
                detailY=top+72+listCount*21;
            }else {
                if(node()==null||!node().attribute().equals(attribute))selected=view.nodes().stream().filter(n->n.attribute().equals(attribute)).findFirst().map(RpgView.Node::id).orElse("");
                for(var n:view.nodes())if(n.attribute().equals(attribute)){
                String prefix=n.state().equals("OWNED")?"● ":n.state().equals("OK")?"+ ":"";
                var b=Button.builder(Component.literal(font.plainSubstrByWidth(prefix+n.title(),nodeW-6)),btn->{selected=n.id();detailScroll=0;refreshWidgets();})
                    .bounds(x(n.branch()),y(n.tier()),nodeW,19).build();addRenderableWidget(b);
            }
            }
            int bw=Math.max(24,(w-16)/5);
            raise=addRenderableWidget(Button.builder(Component.literal("+ Atributo"),b->RpgClient.request("raise",attribute)).bounds(left+6,top+h-24,bw-2,18).build());
            unlock=addRenderableWidget(Button.builder(Component.literal("Aprender"),b->RpgClient.request("unlock",selected)).bounds(left+6+bw,top+h-24,bw-2,18).build());
            refund=addRenderableWidget(Button.builder(Component.literal("Devolver"),b->RpgClient.request("refund",selected)).bounds(left+6+bw*2,top+h-24,bw-2,18).build());
            selectSlot=addRenderableWidget(Button.builder(Component.literal("Ranura "+RpgClient.key(slot)),b->{slot=(slot+1)%3;refreshWidgets();}).bounds(left+6+bw*3,top+h-24,bw-2,18).build());
            bind=addRenderableWidget(Button.builder(Component.literal("Asignar"),b->{var n=node();if(n!=null&&!n.ability().isEmpty())RpgClient.request("bind",slot+":"+(view.bindings().get(slot).equals(n.ability())?"":n.ability()));}).bounds(left+6+bw*4,top+h-24,bw-2,18).build());
            var a=attr();var n=node();
            raise.active=a!=null&&a.rank()<20&&view.attributePoints()>0;
            unlock.active=n!=null&&n.state().equals("OK");
            refund.active=n!=null&&n.state().equals("OWNED")&&view.nodes().stream().noneMatch(o->o.state().equals("OWNED")&&(o.parent().equals(n.id())||o.secondary().equals(n.id())));
            bind.active=n!=null&&n.state().equals("OWNED")&&!n.ability().isEmpty();
            if(bind.active&&n.ability().equals(view.bindings().get(slot)))bind.setMessage(Component.literal("Quitar"));
        }
    }
    private void edge(GuiGraphics g,RpgView.Node from,RpgView.Node to,int color){int a=x(from.branch())+nodeW/2,b=x(to.branch())+nodeW/2,y1=y(from.tier())+19,y2=y(to.tier());int middle=(y1+y2)/2;g.fill(a,Math.min(y1,middle),a+1,Math.max(y1,middle)+1,color);g.fill(Math.min(a,b),middle,Math.max(a,b)+1,middle+1,color);g.fill(b,Math.min(middle,y2),b+1,Math.max(middle,y2)+1,color);}
    private int color(RpgView.Node n){return n.state().equals("OWNED")?ACTIVE:n.state().equals("OK")?AVAILABLE:LOCKED;}
    private String name(String id){return view.nodes().stream().filter(n->n.id().equals(id)).map(RpgView.Node::title).findFirst().orElse(id);}
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        g.fill(0,0,width,height,0xe510151a);g.fill(left,top,left+w,top+h,BG);g.renderOutline(left,top,w,h,LINE);
        g.drawString(font,"PERSONAJE // NEON DISTRICT",left+8,top+6,ACTIVE,false);
        g.drawString(font,view.available()?"NV "+view.level()+" / 30 · XP "+view.xp()+" · Atributos "+view.attributePoints()+" · Ventajas "+view.perkPoints():"Sin conexión al distrito",left+8,top+17,LOCKED,false);
        if(view.available()){
            if(compact()){
                int pages=Math.max(1,(visibleNodes().size()+listCount-1)/listCount);
                g.drawCenteredString(font,(page+1)+"/"+pages,left+w-43,top+53,LOCKED);
                if(visibleNodes().isEmpty())g.drawString(font,"Sin ventajas en este filtro",left+10,top+77,LOCKED,false);
            }else{
            String[] lanes=switch(attribute){
                case "BODY"->new String[]{"Choque","Supervivencia","Pesadas"};case "REFLEXES"->new String[]{"Movilidad","Mensajería","Armas"};
                case "TECHNICAL"->new String[]{"Fabricación","Cromo","Materiales","Tecnología","Pulso"};case "INTELLIGENCE"->new String[]{"Sondeo","Firmware","Memoria","Acceso","Enlace"};
                default->new String[]{"Precisión","Autocontrol","Práctica","Tiro"};
            };
            for(int i=0;i<lanes.length;i++)g.drawCenteredString(font,font.plainSubstrByWidth(lanes[i],nodeW),x(i)+nodeW/2,firstY-12,ACTIVE);
            for(int tier:new int[]{4,9,15,20})g.drawString(font,""+tier,left+9,y(tier)+6,LOCKED,false);
            for(var n:view.nodes())if(n.attribute().equals(attribute)){
                if(!n.parent().isEmpty()){
                    var parent=view.nodes().stream().filter(o->o.id().equals(n.parent())).findFirst().orElse(null);
                    if(parent!=null&&parent.attribute().equals(attribute))edge(g,parent,n,parent.state().equals("OWNED")?ACTIVE:LINE);
                }
                g.renderOutline(x(n.branch())-1,y(n.tier())-1,nodeW+2,21,n.id().equals(selected)?ACTIVE:color(n));
                if(!n.secondary().isEmpty()){var other=view.nodes().stream().filter(o->o.id().equals(n.secondary())).findFirst().orElse(null);if(other!=null&&other.attribute().equals(attribute))edge(g,other,n,AVAILABLE);}
            }
            }
            int xpW=Math.max(12,w-232);int xpX=left+w-xpW-8;
            if(!compact()) {g.fill(xpX,top+51,xpX+xpW,top+55,LINE);g.fill(xpX,top+51,xpX+xpW*view.levelProgress()/100,top+55,ACTIVE);g.drawString(font,view.nextLevelXp()==0?"Nivel máximo":"Próximo nivel: "+view.nextLevelXp()+" XP",xpX,top+58,LOCKED,false);}
            var n=node();if(n!=null&&detailY<top+h-30){
                g.fill(left+7,detailY,left+w-7,top+h-28,PANEL);
                g.enableScissor(left+8,detailY,left+w-8,top+h-29);
                int yy=detailY+4-detailScroll;
                g.drawString(font,n.title()+" · "+n.tier()+" atributo · "+n.cost()+" pt",left+12,yy,color(n),false);yy+=11;
                for(var line:font.split(Component.literal(n.description()),w-25)){g.drawString(font,line,left+12,yy,0xffe4f0f0,false);yy+=10;}
                String reason=switch(n.state()){case "OWNED"->"Aprendida";case "OK"->"Disponible";case "ATTRIBUTE"->"Atributo insuficiente";case "NO_POINTS"->"Sin puntos";case "PREREQUISITE"->"Requisitos pendientes";case "EXCLUSIVE"->"Especialización incompatible";default->"No disponible";};
                if(!n.parent().isEmpty())reason+=" · "+name(n.parent());if(!n.secondary().isEmpty())reason+=" + "+name(n.secondary());
                for(var line:font.split(Component.literal(reason),w-25)){g.drawString(font,line,left+12,yy,LOCKED,false);yy+=10;}
                if(!n.ability().isEmpty()){
                    int bound=view.bindings().indexOf(n.ability());String status=n.remaining()>0?"Recarga "+((n.remaining()+19)/20)+" s":"Capacidad activa";
                    g.drawString(font,font.plainSubstrByWidth(status+(bound>=0?" · ["+RpgClient.key(bound)+"]":" · Sin asignar"),w-25),left+12,yy,AVAILABLE,false);yy+=11;
                }
                var assigned=view.bindings().get(slot);var assignedNode=view.nodes().stream().filter(v->!assigned.isEmpty()&&v.ability().equals(assigned)).findFirst().orElse(null);
                g.drawString(font,font.plainSubstrByWidth("Ranura ["+RpgClient.key(slot)+"] · "+(assignedNode==null?"Vacía":assignedNode.title()),w-25),left+12,yy,LOCKED,false);yy+=11;
                g.disableScissor();maxScroll=Math.max(0,yy+detailScroll-(top+h-29));detailScroll=Math.min(maxScroll,detailScroll);
            }
        }else g.drawCenteredString(font,"Entra al Distrito 01 para consultar tu personaje.",width/2,height/2,LOCKED);
        super.render(g,mx,my,partial);
    }
    @Override public boolean mouseScrolled(double mx,double my,double sx,double sy){
        if(mx>=left&&mx<=left+w&&my>=detailY&&my<top+h-25){detailScroll=Math.max(0,Math.min(maxScroll,detailScroll-(int)Math.round(sy*12)));return true;}return super.mouseScrolled(mx,my,sx,sy);
    }
    @Override public void tick(){if(++poll%40==0)RpgClient.request("refresh","");}
    @Override public boolean isPauseScreen(){return false;}
}
