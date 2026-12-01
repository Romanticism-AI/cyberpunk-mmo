package dev.cyberspace.client;

import dev.cyberspace.workshop.MissionJournal;
import dev.cyberspace.workshop.MissionNet;
import static dev.cyberspace.workshop.MissionJournal.*;
import java.util.EnumMap;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Four mission types, one detail pane. Server-confirmed actions use the current quote token. */
final class MissionScreen extends Screen{
    private static final int BACK=0xff10191e,PANEL=0xff19272e,LINE=0xff31535c,TEXT=0xffe0e8e8,DIM=0xff9badb3,ACCENT=0xff62d8c7,WARN=0xffe2b46c;
    private MissionJournal data;private Kind chosen=Kind.MARKET;
    private final EnumMap<Kind,Button> tabs=new EnumMap<>(Kind.class);
    private int left,top,w,h,qty=1,poll;
    private Button primary,secondary,minus,plus,track;
    private String armed="";
    MissionScreen(MissionJournal data){super(Component.literal("DISTRICT LINK / ENCARGOS"));this.data=data;for(var e:data.entries())if(e.owned()){chosen=e.kind();break;}}
    private Entry current(){return data.find(chosen).orElse(null);}
    void update(MissionJournal next){
        var old=current();data=next;var n=current();if(old==null||n==null||!old.token().equals(n.token()))armed="";
        if(n!=null)qty=Math.max(1,Math.min(qty,n.acceptMax()));refresh();
    }
    @Override protected void init(){
        w=Math.min(440,width-12);h=Math.min(244,height-12);left=(width-w)/2;top=(height-h)/2;
        tabs.clear();int tw=(w-14)/4;
        for(var k:Kind.values()){var b=addRenderableWidget(Button.builder(Component.literal(shortName(k)),x->{chosen=k;qty=1;armed="";refresh();}).bounds(left+7+k.ordinal()*tw,top+29,tw-2,18).build());tabs.put(k,b);}
        track=addRenderableWidget(Button.builder(Component.literal("Fijar"),b->{var e=current();if(e!=null){MissionClient.toggle(e);refresh();}}).bounds(left+w-82,top+5,75,18).build());
        int y=top+h-24;int aw=Math.min(110,Math.max(62,(w-92)/2));
        minus=addRenderableWidget(Button.builder(Component.literal("-"),b->{qty=Math.max(1,qty-1);refresh();}).bounds(left+7,y,18,18).build());
        plus=addRenderableWidget(Button.builder(Component.literal("+"),b->{var e=current();if(e!=null)qty=Math.min(e.acceptMax(),qty+1);refresh();}).bounds(left+48,y,18,18).build());
        secondary=addRenderableWidget(Button.builder(Component.literal("Cancelar"),b->act(false)).bounds(left+w-2*aw-10,y,aw,18).build());
        primary=addRenderableWidget(Button.builder(Component.literal("Aceptar"),b->act(true)).bounds(left+w-aw-7,y,aw,18).build());
        refresh();
    }
    private void refresh(){
        if(primary==null)return;var e=current();
        for(var entry:tabs.entrySet()){
            var k=entry.getKey();entry.getValue().setMessage(Component.literal((k==chosen?"› ":"")+shortName(k)));
        }
        var a=e==null?Action.NONE:e.primary();var b=e==null?Action.NONE:e.secondary();
        primary.active=a!=Action.NONE;primary.setMessage(Component.literal(actionLabel(a)));
        secondary.active=b!=Action.NONE;secondary.visible=secondary.active;
        secondary.setMessage(Component.literal(e!=null&&armed.equals(e.token())?"Confirmar":actionLabel(b)));
        track.visible=e!=null&&e.owned();track.active=track.visible;
        track.setMessage(Component.literal(e!=null&&MissionClient.pinned(e)?"Desfijar":"Fijar"));
        boolean picker=e!=null&&e.acceptMax()>1;minus.visible=plus.visible=picker;minus.active=qty>1;plus.active=picker&&qty<e.acceptMax();
    }
    private void act(boolean main){
        var e=current();if(e==null)return;var a=main?e.primary():e.secondary();if(a==Action.NONE)return;
        if(!main&&!armed.equals(e.token())){armed=e.token();refresh();return;}
        armed="";int amount=a==Action.ACCEPT?Math.min(qty,e.acceptMax()):0;
        PacketDistributor.sendToServer(new MissionNet.Request("act:"+e.kind()+":"+a+":"+amount+":"+e.token()));refresh();
    }
    @Override public void tick(){if(++poll%40==0)PacketDistributor.sendToServer(new MissionNet.Request("refresh"));}
    @Override public boolean isPauseScreen(){return false;}
    private static String shortName(Kind k){return switch(k){case MARKET->"Comercio";case INCIDENT->"Incidente";case DELIVERY->"Reparto";case MECHANIC->"Taller";};}
    private static String profession(Kind k){return switch(k){case MARKET,INCIDENT->"Recolector";case DELIVERY->"Repartidor";case MECHANIC->"Mecánico";};}
    static String title(Kind k){return switch(k){case MARKET->"Limpieza comercial";case INCIDENT->"Residuos tras altercado";case DELIVERY->"Abastecimiento del taller";case MECHANIC->"Fabricación de kits";};}
    private static String state(State s){return switch(s){case AVAILABLE->"Disponible";case LOCKED->"Rango insuficiente";case CLOSED->"Fuera de horario";case BUSY->"Asignado a otro profesional";case NO_DEMAND->"Sin necesidad actual";case COLLECTING->"Recogida pendiente";case RESERVED->"Reservado";case IN_TRANSIT->"En tránsito";case READY->"Listo para cobrar";case WORKING->"Fabricando";};}
    static String target(Target t){return switch(t){case NELA->"Nela / Comercio";case MARA->"Mara / Fixer";case TARO->"Taro / Taller";case MARKET_BIN->"Contenedor comercial";case INCIDENT_BIN->"Contenedor de incidentes";};}
    private static String actionLabel(Action a){return switch(a){case NONE->"—";case ACCEPT->"Aceptar";case PICKUP->"Recoger carga";case DELIVER->"Entregar";case WORK->"Fabricar";case FINISH->"Cobrar";case CANCEL->"Cancelar";case RETURN->"Devolver";};}
    private static String instructions(Entry e){
        if(e.state()==State.COLLECTING)return "Retira los residuos en el contenedor con mano vacía. Cancelación: emisor.";
        if(e.state()==State.IN_TRANSIT)return "Entrega a Taro. Para devolver la carga, visita a Nela.";
        if(e.state()==State.RESERVED&&e.kind()==Kind.DELIVERY)return "Recoge con Nela. Para cancelar visita a Mara.";
        if(e.state()==State.RESERVED&&e.kind()==Kind.MECHANIC)return "Trabaja junto a Taro y permanece cerca del banco.";
        if(e.state()==State.LOCKED)return "Sube tu rango mediante actividades de esta profesión.";
        if(e.state()==State.READY)return "Vuelve al emisor para cobrar el trabajo realizado.";
        return "Las acciones requieren presencia física y horario de atención del NPC.";
    }
    private int line(GuiGraphics g,String s,int x,int y,int color){
        for(var seq:font.split(Component.literal(s),Math.max(20,w-24))){g.drawString(font,seq,x,y,color,false);y+=10;}
        return y+3;
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        g.fill(0,0,width,height,0xe5091014);g.fill(left,top,left+w,top+h,BACK);g.renderOutline(left,top,w,h,LINE);
        g.drawString(font,"DISTRICT LINK // ENCARGOS",left+8,top+6,ACCENT,false);
        g.drawString(font,data.bound()?"Día "+data.day()+"  |  "+data.credits()+" cr":"Distrito no vinculado",left+8,top+17,DIM,false);
        var e=current();int x=left+12,y=top+53,limit=top+h-29;
        g.fill(left+7,top+50,left+w-7,limit,PANEL);
        if(e==null){line(g,"No hay datos del distrito. Entra en el mundo de prueba vinculado.",x,y,TEXT);}
        else{
            y=line(g,title(e.kind())+"  /  "+state(e.state()),x,y,e.state()==State.LOCKED||e.state()==State.CLOSED?WARN:TEXT);
            y=line(g,profession(e.kind())+" · nivel "+e.rank()+" · requiere "+e.minRank(),x,y,DIM);
            int scale=e.state()==State.AVAILABLE&&e.acceptMax()>1?qty:Math.max(1,e.total());
            int pay=e.state()==State.AVAILABLE&&e.acceptMax()>1?e.pay()*scale/Math.max(1,e.total()):e.pay();
            y=line(g,"Remuneración "+pay+" cr · XP disponible hasta "+(e.state()==State.AVAILABLE&&e.acceptMax()>1?Math.min(e.xp(),qty*(e.kind()==Kind.DELIVERY?4:15)):e.xp()),x,y,ACCENT);
            if(e.total()>0)y=line(g,"Unidades "+e.remaining()+"/"+e.total()+(e.ticks()>=0?" · plazo "+(e.ticks()+19)/20+" s activos":""),x,y,TEXT);
            if(e.owned()&&e.total()>0&&(e.state()==State.COLLECTING||e.state()==State.READY)){
                int bw=w-24;g.fill(x,y,x+bw,y+5,LINE);g.fill(x,y,x+bw*(e.total()-e.remaining())/e.total(),y+5,ACCENT);y+=9;
            }
            y=line(g,"Destino: "+target(e.target())+" · "+e.x()+", "+e.y()+", "+e.z(),x,y,TEXT);
            if(minecraft!=null&&minecraft.player!=null){
                var p=minecraft.player.position();long d=Math.round(Math.sqrt(p.distanceToSqr(e.x()+.5,e.y(),e.z()+.5)));y=line(g,"Distancia aproximada: "+d+" bloques",x,y,DIM);
            }
            if(y+24<limit)line(g,instructions(e),x,y,DIM);
            if(e.acceptMax()>1)g.drawString(font,""+qty,left+30,top+h-20,TEXT,false);
        }
        super.render(g,mx,my,partial);
    }
}
