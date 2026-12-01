package dev.cyberspace.client;

import java.util.*;
import dev.cyberspace.workshop.DialogueNet;
import static dev.cyberspace.workshop.DialogueView.*;
import dev.cyberspace.workshop.DialogueView;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Contextual conversation: opening never purchases or accepts anything. */
final class DialogueScreen extends Screen{
    private static final int BG=0xff10191e,PANEL=0xff19272e,TEXT=0xffe0e8e8,DIM=0xff9badb3,LINE=0xff31535c,ACCENT=0xff62d8c7;
    private DialogueView data;private UUID pending;private Action armed;
    private int left,top,w,h,poll,offset;
    private final List<Button> buttons=new ArrayList<>();
    private Button prev,next;
    DialogueScreen(DialogueView data){super(Component.literal("DISTRICT LINK / CONVERSACIÓN"));this.data=data;}
    void update(DialogueView view){
        if(!data.token().equals(view.token())){pending=null;armed=null;}
        if(data.speaker()!=view.speaker()){offset=0;armed=null;}
        data=view;refresh();
    }
    @Override protected void init(){
        w=Math.min(width-12,400);h=Math.min(height-12,244);left=(width-w)/2;top=(height-h)/2;
        buttons.clear();int rows=Math.max(1,Math.min(5,(h-102)/22));
        for(int i=0;i<rows;i++){final int row=i;buttons.add(addRenderableWidget(Button.builder(Component.literal(""),b->choose(row)).bounds(left+12,top+76+i*22,w-24,20).build()));}
        prev=addRenderableWidget(Button.builder(Component.literal("<"),b->{offset=Math.max(0,offset-buttons.size());armed=null;refresh();}).bounds(left+12,top+h-23,20,18).build());
        next=addRenderableWidget(Button.builder(Component.literal(">"),b->{offset+=buttons.size();armed=null;refresh();}).bounds(left+36,top+h-23,20,18).build());
        addRenderableWidget(Button.builder(Component.literal("Salir"),b->onClose()).bounds(left+w-80,top+h-23,68,18).build());
        refresh();
    }
    private void refresh(){
        if(prev==null)return;
        offset=Math.max(0,Math.min(offset,Math.max(0,data.options().size()-buttons.size())));
        for(int i=0;i<buttons.size();i++){
            var b=buttons.get(i);int n=i+offset;b.visible=n<data.options().size();if(!b.visible)continue;
            var o=data.options().get(n);b.active=o.enabled()&&pending==null;
            String label=armed==o.action()?"Confirmar: "+label(o.action()):label(o.action());
            if(o.price()>0)label+=" · "+o.price()+" cr";
            if(!o.enabled())label+=" · "+reason(o.reason());
            b.setMessage(Component.literal(font.plainSubstrByWidth(label,w-38)));
        }
        prev.active=offset>0;next.active=offset+buttons.size()<data.options().size();
    }
    private void choose(int row){
        int n=row+offset;if(n>=data.options().size()||pending!=null)return;var o=data.options().get(n);if(!o.enabled())return;
        if((o.price()>0||o.action()==Action.SUPPLY_CANCEL)&&armed!=o.action()){armed=o.action();refresh();return;}
        pending=data.token();armed=null;poll=0;PacketDistributor.sendToServer(new DialogueNet.Request(o.action()+":"+data.token()));refresh();
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick(){
        if(++poll%40==0){
            // A lost response can be retried, but the server never reuses a consumed quote.
            if(pending!=null){pending=null;refresh();}
            PacketDistributor.sendToServer(new DialogueNet.Request("refresh"));
        }
    }
    private static String name(Speaker s){return switch(s){case MARA->"Mara / Fixer";case NELA->"Nela / Comercio";case TARO->"Taro / Taller";case IVO->"Ivo / Cantina";case VERA->"Vera / Viviendas";case ADA->"Ada / Auxiliar";};}
    private static String label(Action a){return switch(a){
        case MISSIONS->"Consultar encargos";case PROFILE->"Perfil profesional";case SUPPLY_ACCEPT->"Aceptar suministro (70 cr)";case SUPPLY_DELIVER->"Entregar 3 CH + 1 EL";case SUPPLY_CANCEL->"Cancelar suministro";
        case BUY_SCRAP->"Comprar chatarra";case BUY_ELECTRONICS->"Comprar electrónica";case BUY_KIT->"Comprar kit";case BUY_RATION->"Comprar ración";
        case RENT_05->"Asignar unidad H01-05";case RENT_06->"Asignar unidad H01-06";case RENT_07->"Asignar unidad H01-07";case RENT_08->"Asignar unidad H01-08";
    };}
    private static String reason(Reason r){return switch(r){case AVAILABLE->"";case CLOSED->"Cerrado";case NO_STOCK->"Sin stock";case NO_FUNDS->"Sin fondos";case UNAVAILABLE->"No disponible";case OWNED->"Tu unidad";};}
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        g.fill(0,0,width,height,0xe5091014);g.fill(left,top,left+w,top+h,BG);g.renderOutline(left,top,w,h,LINE);
        g.drawString(font,"DISTRICT LINK // CONVERSACIÓN",left+8,top+6,ACCENT,false);
        g.drawString(font,name(data.speaker())+"  |  "+data.credits()+" cr",left+8,top+20,TEXT,false);
        g.fill(left+7,top+32,left+w-7,top+71,PANEL);
        String greeting=!data.open()?"Ahora no estoy atendiendo. Vuelve durante mi jornada.":data.trust()>=25?"Buen trabajo. Conocemos tu experiencia.":data.trust()>=10?"Me alegra verte de nuevo.":"¿En qué puedo ayudarte?";
        int y=top+38;for(var seq:font.split(Component.literal(greeting),Math.max(20,w-26))){g.drawString(font,seq,left+12,y,DIM,false);y+=10;}
        int index=0;for(var o:data.options())if(o.price()>0&&o.action().name().startsWith("BUY"))index+=o.stock();
        String footer=data.speaker()==Speaker.NELA?"Vende sosteniendo el material.":data.speaker()==Speaker.IVO?"Compra solo al confirmar.":data.speaker()==Speaker.VERA?"Asignación piloto sin renovación.":"Servicios sujetos al horario.";
        g.drawString(font,font.plainSubstrByWidth(footer,Math.max(20,w-146)),left+62,top+h-19,DIM,false);
        super.render(g,mx,my,partial);
    }
}
