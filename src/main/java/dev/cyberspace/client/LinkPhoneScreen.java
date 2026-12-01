package dev.cyberspace.client;

import dev.cyberspace.workshop.LinkPhoneNet;
import dev.cyberspace.workshop.LinkPhoneView;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Native responsive phone screen; server owns all data and accepts only explicit actions. */
final class LinkPhoneScreen extends Screen {
    private static final int BACK=0xff10191e,PANEL=0xff1b2c32,LINE=0xff31565d,ACCENT=0xff62d8c7,TEXT=0xffe4f0f0,DIM=0xff98b1b8;
    private enum Tab { MESSAGES("Mensajes"), CONTACTS("Contactos"), JOBS("Encargos"), HISTORY("Historial"), RECEIPTS("Pagos"), DISTRICT("Distrito"), THREADS("Chats"), CAREERS("Profesiones");
        final String label;Tab(String label){this.label=label;}
    }
    private LinkPhoneView view;
    private Tab tab=Tab.MESSAGES;
    private int index,poll,left,top,pw,ph,detailTop,detailBottom,scroll,maxScroll;
    private Button prev,next,yes,no,mark,mute,track,askWork,askServices,thread,referral,visit;
    private String contactFilter="",careerFilter="";
    private Button careerTree,careerBack,careerUnlock;
    LinkPhoneScreen(LinkPhoneView view){super(Component.literal("DISTRICT LINK"));this.view=view;if(view.signal()&&view.contacts().isEmpty()&&view.messages().isEmpty()&&!view.district().isEmpty()){tab=Tab.DISTRICT;index=view.district().size()>1?1:0;}}
    private List<LinkPhoneView.Row> rows(){return switch(tab){
        case MESSAGES->view.messages();case CONTACTS->view.contacts();case JOBS->view.jobs();case HISTORY->view.history();case RECEIPTS->view.receipts();case DISTRICT->view.district();case CAREERS->view.careers().stream().filter(r->careerFilter.isEmpty()?r.key().equals("career"):r.key().equals("talent:"+careerFilter)).toList();case THREADS->view.conversations().stream().filter(r->contactFilter.isEmpty()||r.id().equals(contactFilter)).toList();
    };}
    private LinkPhoneView.Row selected(){var list=rows();return list.isEmpty()?null:list.get(Math.min(index,list.size()-1));}
    void update(LinkPhoneView nextView){
        var old=selected();view=nextView;var list=rows();
        if(old!=null){int at=-1;for(int i=0;i<list.size();i++)if(list.get(i).id().equals(old.id())&&list.get(i).key().equals(old.key())){at=i;break;}
            index=at>=0?at:Math.max(0,Math.min(index,list.size()-1));if(at<0)scroll=0;
        }else index=0;
        buttons();
    }
    static LinkPhoneScreen careerFixture(LinkPhoneView view){var screen=new LinkPhoneScreen(view);screen.tab=Tab.CAREERS;screen.index=0;return screen;}
    private void tab(Tab target){tab=target;contactFilter="";careerFilter="";index=0;scroll=0;buttons();}
    private void openThread(){var row=selected();if(row==null)return;contactFilter=row.id();tab=Tab.THREADS;index=0;scroll=0;buttons();}
    private void change(int delta){index=Math.max(0,Math.min(rows().size()-1,index+delta));scroll=0;buttons();}
    private void action(String action,String choice){
        var row=selected();if(row==null||!view.signal()||LocalUiSmoke.active())return;
        PacketDistributor.sendToServer(new LinkPhoneNet.Request(action,row.id(),row.key(),choice));
    }
    @Override protected void init(){
        pw=Math.min(420,width-8);ph=Math.min(300,height-8);left=(width-pw)/2;top=(height-ph)/2;
        int columns=4,tw=(pw-12)/columns;
        for(int i=0;i<Tab.values().length;i++){var t=Tab.values()[i];addRenderableWidget(Button.builder(Component.literal(font.plainSubstrByWidth(t.label,tw-5)),b->tab(t)).bounds(left+6+(i%columns)*tw,top+30+(i/columns)*20,tw-1,18).build());}
        detailTop=top+98;detailBottom=top+ph-72;
        int footer=top+ph-25;
        prev=addRenderableWidget(Button.builder(Component.literal("<"),b->change(-1)).bounds(left+8,footer,20,18).build());
        next=addRenderableWidget(Button.builder(Component.literal(">"),b->change(1)).bounds(left+31,footer,20,18).build());
        int aw=Math.max(48,(pw-20)/3);
        yes=addRenderableWidget(Button.builder(Component.literal("Me interesa"),b->action("reply","interested")).bounds(left+7,detailBottom+4,aw,18).build());
        no=addRenderableWidget(Button.builder(Component.literal("Ahora no"),b->action("reply","later")).bounds(left+9+aw,detailBottom+4,aw,18).build());
        mark=addRenderableWidget(Button.builder(Component.literal("Leer"),b->action("read","")).bounds(left+11+aw*2,detailBottom+4,aw,18).build());
        mute=addRenderableWidget(Button.builder(Component.literal("Silenciar"),b->{var row=selected();if(row!=null)action(row.choice().equals("MUTED")?"unmute":"mute","");}).bounds(left+7,detailBottom+4,aw,18).build());
        askWork=addRenderableWidget(Button.builder(Component.literal("Trabajo"),b->action("ask","WORK")).bounds(left+9+aw,detailBottom+4,aw,18).build());
        askServices=addRenderableWidget(Button.builder(Component.literal("Servicios"),b->action("ask","SERVICES")).bounds(left+11+aw*2,detailBottom+4,aw,18).build());
        track=addRenderableWidget(Button.builder(Component.literal("Seguir objetivo"),b->{var row=selected();if(row!=null)action(row.choice().equals("TRACKED")?"untrack":tab==Tab.DISTRICT?"directory":"track","");}).bounds(left+7,detailBottom+4,aw*2,18).build());
        thread=addRenderableWidget(Button.builder(Component.literal("Conversación"),b->openThread()).bounds(left+7,detailBottom+24,aw,18).build());
        referral=addRenderableWidget(Button.builder(Component.literal("Referencias"),b->action("ask","REFERRAL")).bounds(left+9+aw,detailBottom+24,aw,18).build());
        visit=addRenderableWidget(Button.builder(Component.literal("Visitar puesto"),b->{var row=selected();if(row!=null)action(row.key().equals("tracked")?"untrack":"visit","");}).bounds(left+11+aw*2,detailBottom+24,aw,18).build());
        careerTree=addRenderableWidget(Button.builder(Component.literal("Árbol de talentos"),b->{var r=selected();if(r!=null){careerFilter=r.id();index=0;scroll=0;buttons();}}).bounds(left+7,detailBottom+4,aw*2,18).build());
        careerBack=addRenderableWidget(Button.builder(Component.literal("Profesiones"),b->{careerFilter="";index=0;scroll=0;buttons();}).bounds(left+7,detailBottom+4,aw,18).build());
        careerUnlock=addRenderableWidget(Button.builder(Component.literal("Aprender"),b->action("prof_unlock","")).bounds(left+9+aw,detailBottom+4,aw*2,18).build());
        addRenderableWidget(Button.builder(Component.literal("Cerrar"),b->onClose()).bounds(left+pw-62,footer,54,18).build());
        buttons();
    }
    private void buttons(){
        if(prev==null)return;
        var row=selected();boolean active=view.signal()&&row!=null;
        prev.active=active&&index>0;next.active=active&&index<rows().size()-1;
        yes.visible=no.visible=active&&tab==Tab.MESSAGES&&row.reply();
        yes.active=yes.visible&&!row.choice().equals("INTERESTED");no.active=no.visible&&!row.choice().equals("LATER");
        mark.visible=active&&tab==Tab.MESSAGES;mark.active=mark.visible&&row.unread();
        mute.visible=active&&tab==Tab.CONTACTS;mute.active=mute.visible;
        askWork.visible=askServices.visible=thread.visible=mute.visible;askWork.active=askServices.active=thread.active=mute.visible;
        referral.visible=mute.visible&&row.id().equals("MARA");referral.active=referral.visible;
        visit.visible=mute.visible&&!row.key().isEmpty();visit.active=visit.visible;
        if(visit.visible)visit.setMessage(Component.literal(row.key().equals("tracked")?"Dejar de seguir":"Visitar puesto"));
        if(mute.visible)mute.setMessage(Component.literal(row.choice().equals("MUTED")?"Reactivar":"Silenciar"));
        track.visible=active&&((tab==Tab.JOBS&&!row.key().equals("status"))||(tab==Tab.DISTRICT&&(row.id().startsWith("directory:")||row.id().equals("home:own"))));track.active=track.visible;
        careerTree.visible=active&&tab==Tab.CAREERS&&careerFilter.isEmpty();careerTree.active=careerTree.visible;
        careerBack.visible=careerUnlock.visible=active&&tab==Tab.CAREERS&&!careerFilter.isEmpty();careerBack.active=careerBack.visible;careerUnlock.active=careerUnlock.visible&&row.choice().equals("UNLOCK");
        if(track.visible)track.setMessage(Component.literal(row.choice().equals("TRACKED")?"Dejar de seguir":"Seguir objetivo"));
    }
    @Override public void tick(){if(!LocalUiSmoke.active()&&++poll%40==0)PacketDistributor.sendToServer(LinkPhoneNet.Request.refresh());}
    private int wrapped(GuiGraphics g,String text,int x,int y,int w,int color){
        for(var line:font.split(Component.literal(text),Math.max(20,w))){g.drawString(font,line,x,y,color,false);y+=11;}return y+5;
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        g.fill(0,0,width,height,0xe5091014);g.fill(left,top,left+pw,top+ph,BACK);g.renderOutline(left,top,pw,ph,LINE);
        g.drawString(font,"DISTRICT LINK // "+(view.signal()?"EN LÍNEA":"SIN SEÑAL"),left+8,top+6,ACCENT,false);
        g.drawString(font,view.signal()?view.credits()+" cr · "+view.renown()+" trabajos completados":"Fuera de cobertura del distrito",left+8,top+18,DIM,false);
        var row=selected();
        g.fill(left+7,top+71,left+pw-7,detailBottom,PANEL);
        g.drawString(font,(tab==Tab.CAREERS&&!careerFilter.isEmpty()?"Talentos · "+careerFilter:tab.label)+" · "+rows().size(),left+12,top+77,ACCENT,false);
        if(row!=null&&view.signal()){
            g.drawString(font,(row.unread()?"● ":"")+row.title(),left+12,top+88,TEXT,false);
            int yy=detailTop+4-scroll;g.enableScissor(left+9,detailTop,left+pw-9,detailBottom);
            yy=wrapped(g,row.subtitle(),left+12,yy,pw-25,DIM);
            yy=wrapped(g,row.body(),left+12,yy,pw-25,TEXT);
            if(tab==Tab.MESSAGES&&!row.choice().isEmpty())yy=wrapped(g,"Tu respuesta: "+(row.choice().equals("INTERESTED")?"Me interesa":"Ahora no"),left+12,yy,pw-25,ACCENT);
            if((tab==Tab.JOBS||tab==Tab.DISTRICT)&&row.choice().equals("TRACKED"))yy=wrapped(g,"Seguimiento activo en HUD",left+12,yy,pw-25,ACCENT);
            if(tab==Tab.CAREERS&&row.choice().equals("CLAIMABLE"))yy=wrapped(g,"Uniforme disponible: visita a Mara y selecciónalo en su mesa.",left+12,yy,pw-25,ACCENT);
            if(tab==Tab.MESSAGES&&row.reply())yy=wrapped(g,"El interés no reserva el encargo. Confirma con el NPC.",left+12,yy,pw-25,DIM);
            g.disableScissor();maxScroll=Math.max(0,yy+scroll-detailBottom);scroll=Math.min(scroll,maxScroll);
        }else{
            wrapped(g,view.signal()?(tab==Tab.MESSAGES||tab==Tab.CONTACTS?"Todavía no hay contactos o mensajes. Consulta Distrito para encontrar los puestos públicos.":"No hay registros en esta sección."):"Acércate al distrito para recuperar la conexión.",left+12,detailTop+5,pw-25,DIM);
            maxScroll=scroll=0;
        }
        g.drawString(font,rows().isEmpty()?"0 / 0":(index+1)+" / "+rows().size(),left+57,top+ph-19,DIM,false);
        super.render(g,mx,my,partial);
    }
    @Override public boolean mouseScrolled(double mx,double my,double sx,double sy){
        if(mx>=left+7&&mx<left+pw-7&&my>=detailTop&&my<detailBottom){scroll=Math.max(0,Math.min(maxScroll,scroll-(int)Math.round(sy*20)));return true;}
        return super.mouseScrolled(mx,my,sx,sy);
    }
    @Override public boolean isPauseScreen(){return false;}
}
