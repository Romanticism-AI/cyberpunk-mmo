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
    private int x,y,w,h,page,rows,poll,body,footer,listW,detailScroll,maxScroll,pendingTicks;
    private String filter="all",pendingToken="",armedDecision="";
    private final java.util.ArrayList<Button> filters=new java.util.ArrayList<>();
    private record Filter(String id,String label){}
    private java.util.List<Filter> categories(){return switch(view.desk()){
        case "MARA"->java.util.List.of(new Filter("all","Todo"),new Filter("jobs","Encargos"),new Filter("combat","Intervención"),new Filter("factions","Facciones"),new Filter("uniform","Carrera"));
        case "NELA"->java.util.List.of(new Filter("all","Todo"),new Filter("buy","Comprar"),new Filter("sell","Vender"),new Filter("jobs","Encargos"));
        case "TARO"->java.util.List.of(new Filter("all","Todo"),new Filter("jobs","Entrega"),new Filter("mechanic","Profesión"),new Filter("equipment","Equipo"));
        case "LONJA_DEPOSIT"->java.util.List.of(new Filter("all","Todo"),new Filter("pm_sales","Ventas"),new Filter("pm_requests","Solicitar"),new Filter("pm_fill","Abastecer"));
        case "LONJA_PICKUP"->java.util.List.of(new Filter("all","Todo"),new Filter("pm_purchases","Compras"));
        case "PULSE_WEST","PULSE_EAST"->java.util.List.of(new Filter("all","Sincronía"));
        case "SOCIAL_RUN"->java.util.List.of(new Filter("all","Circuito"));
        case "WATER_DISPATCH","WATER_BRIDGE","WATER_COURT"->java.util.List.of(new Filter("all","Agua vecinal"));
        case "CLINIC_PRODUCTION"->java.util.List.of(new Filter("all","Fabricación"));
        case "TRAUMA_DESK","TRAUMA_BENCH","TRAUMA_DISPATCH"->java.util.List.of(new Filter("all","Trauma Team"));
        case "NIGHT_EXCHANGE"->java.util.List.of(new Filter("all","Consignación"));
        case "CUSTODY_SUMIDERO","CUSTODY_PUERTO","CUSTODY_PUERTO_BONDED","CUSTODY_CALDERAS"->java.util.List.of(new Filter("all","Custodia"));
        case "TRIAGE_BENCH"->java.util.List.of(new Filter("all","Triaje"));
        case "FOUNDRY"->java.util.List.of(new Filter("all","Fundición"));
        case "CANTEEN_FOUNDRY","CANTEEN_DOCK","CANTEEN_CALDERAS"->java.util.List.of(new Filter("all","Comedor"));
        case "INCIDENT_SUMIDERO","INCIDENT_PUERTO","INCIDENT_CALDERAS"->java.util.List.of(new Filter("all","Expediente"));
        case "S02","Q01"->java.util.List.of(new Filter("all","Intercambio"));
        case "IVO"->java.util.List.of(new Filter("all","Todo"),new Filter("buy","Comprar"),new Filter("sell","Vender"),new Filter("cook","Cocina"),new Filter("jobs","Encargos"));
        default->java.util.List.of(new Filter("all","Viviendas"));
    };}
    private boolean accepts(FixerNet.Row r){return dev.cyberspace.workshop.DeskMenu.accepts(filter,r.id());}
    private java.util.List<FixerNet.Row> visibleRows(){return view.rows().stream().filter(this::accepts).toList();}
    private Button prev,next,confirm;
    private final java.util.ArrayList<Button> entries=new java.util.ArrayList<>();
    private FixerScreen(FixerNet.View view,String token){super(Component.literal("MARA // FIXER"));this.view=view;this.token=token;}
    static FixerScreen fixture(FixerNet.View view){return new FixerScreen(view,"fixture");}
    /** Exercise the same button handlers as a player, without sending fixture packets. */
    void exerciseFixture(String category,String action){
        if(!LocalUiSmoke.active()||!"fixture".equals(token))throw new IllegalStateException("Not a UI fixture");
        selectForSmoke(category,action);
    }
    FixerNet.Request confirmLiveSale(){
        if(!Boolean.getBoolean("cyberspace.tacz.clientSmoke")||LocalUiSmoke.active()||token.isEmpty()||token.equals("fixture")||!view.desk().equals("NELA"))
            throw new IllegalStateException("Not a live market smoke");
        selectForSmoke("sell","sell_scrap");
        var row=chosen();if(!confirm.active||row==null)throw new IllegalStateException("Live market quote disabled");
        var original=new FixerNet.Request(row.id(),row.key(),token);
        confirm.onPress();return original;
    }
    boolean liveSaleAcknowledged(FixerNet.Request original,int expectedCredits){
        return Boolean.getBoolean("cyberspace.tacz.clientSmoke")&&view.credits()==expectedCredits&&!token.equals(original.token())&&pendingToken.isEmpty();
    }
    private void selectForSmoke(String category,String action){
        var cats=categories();int filterIndex=-1;
        for(int i=0;i<cats.size();i++)if(cats.get(i).id().equals(category)){filterIndex=i;break;}
        if(filterIndex<0)throw new IllegalStateException("Missing filter "+category);
        if(!filter.equals(category))filters.get(filterIndex).onPress();
        var list=visibleRows();int index=-1;
        for(int i=0;i<list.size();i++)if(list.get(i).id().equals(action)){index=i;break;}
        if(index<0)throw new IllegalStateException("Missing classified action "+action);
        int target=index/rows;
        while(page<target){if(!next.active)throw new IllegalStateException("Blocked next page");next.onPress();}
        while(page>target){if(!prev.active)throw new IllegalStateException("Blocked previous page");prev.onPress();}
        entries.get(index%rows).onPress();
        var chosen=chosen();
        if(chosen==null||!chosen.id().equals(action)||confirm.active!=chosen.enabled())
            throw new IllegalStateException("Fixture selection or quote state diverged "+action);
    }
    public static void receive(FixerNet.Snapshot packet){
        var mc=Minecraft.getInstance();mc.execute(()->{
            if(mc.player==null)return;
            try{
                var v=FixerNet.View.decode(packet.json());
                if(mc.screen instanceof FixerScreen current){
                    if(!v.accessible()){current.onClose();return;}
                    boolean deskChanged=!current.view.desk().equals(v.desk());
                    if(!current.pendingToken.equals(packet.token())){current.pendingToken="";current.pendingTicks=0;}
                    current.view=v;current.token=packet.token();
                    if(deskChanged){current.filter="all";current.selected="";current.armedDecision="";current.page=0;current.detailScroll=0;current.rebuild();}else current.buttons();
                }else if(packet.open()&&v.accessible()&&mc.screen==null)mc.setScreen(new FixerScreen(v,packet.token()));
            }catch(RuntimeException invalid){if(mc.screen instanceof FixerScreen current)current.onClose();}
        });
    }
    private void send(String id,String key){if(!LocalUiSmoke.active()&&minecraft!=null&&minecraft.player!=null)PacketDistributor.sendToServer(new FixerNet.Request(id,key,token));}
    private FixerNet.Row chosen(){return visibleRows().stream().filter(r->r.id().equals(selected)).findFirst().orElse(null);}
    private void rebuild(){clearWidgets();init();}
    @Override protected void init(){
        w=Math.min(448,width-8);h=Math.min(246,height-8);x=(width-w)/2;y=(height-h)/2;
        listW=Math.max(86,(w-20)*46/100);body=y+65;footer=y+h-25;rows=Math.max(1,(footer-body-4)/20);
        entries.clear();filters.clear();var cats=categories();int fw=(w-16)/cats.size();
        for(int i=0;i<cats.size();i++){var cat=cats.get(i);filters.add(addRenderableWidget(Button.builder(Component.literal(cat.label()),b->{filter=cat.id();selected="";armedDecision="";page=0;detailScroll=0;buttons();}).bounds(x+8+i*fw,y+35,fw-2,18).build()));}
        for(int i=0;i<rows;i++){int n=i;entries.add(addRenderableWidget(Button.builder(Component.empty(),b->{int at=page*rows+n;var list=visibleRows();if(at<list.size()){selected=list.get(at).id();armedDecision="";detailScroll=0;buttons();}}).bounds(x+8,body+i*20,listW,18).build()));}
        prev=addRenderableWidget(Button.builder(Component.literal("<"),b->{page--;selected="";detailScroll=0;buttons();}).bounds(x+8,footer,28,18).build());
        next=addRenderableWidget(Button.builder(Component.literal(">"),b->{page++;selected="";detailScroll=0;buttons();}).bounds(x+40,footer,28,18).build());
        int dx=x+listW+16;
        confirm=addRenderableWidget(Button.builder(Component.literal("Confirmar"),b->{var r=chosen();if(r!=null&&r.enabled()&&pendingToken.isEmpty()){if(irreversible(r)&&!armedDecision.equals(decision(r))){armedDecision=decision(r);buttons();return;}armedDecision="";pendingToken=token;pendingTicks=0;send(r.id(),r.key());buttons();}}).bounds(dx,footer,x+w-8-dx,18).build());
        buttons();
    }
    private static boolean irreversible(FixerNet.Row r){return r.id().equals("mi_return")||r.id().equals("mi_replace")||r.id().startsWith("pm_list_")||r.id().startsWith("pm_buy_")||r.id().startsWith("pm_order_")||r.id().startsWith("pm_fill_")||r.id().startsWith("focus_")||r.id().equals("story_civic")||r.id().equals("story_commercial")||r.id().equals("story_deposit");}
    private static String decision(FixerNet.Row r){return r.id()+":"+r.key();}
    private void buttons(){
        if(confirm==null)return;
        var list=visibleRows();var cats=categories();
        for(int i=0;i<filters.size();i++)filters.get(i).active=!cats.get(i).id().equals(filter);
        page=Math.clamp(page,0,Math.max(0,(list.size()-1)/rows));
        int selectedIndex=-1;for(int i=0;i<list.size();i++)if(list.get(i).id().equals(selected)){selectedIndex=i;break;}
        if(selectedIndex>=0)page=selectedIndex/rows;else{selected=list.isEmpty()?"":list.get(page*rows).id();detailScroll=0;}
        for(int i=0;i<entries.size();i++){
            int at=page*rows+i;var b=entries.get(i);b.visible=at<list.size();b.active=b.visible;
            if(b.visible){var r=list.get(at);String prefix=(r.id().equals(selected)?"› ":"")+(r.enabled()?"+ ":"· ");b.setMessage(Component.literal(font.plainSubstrByWidth(prefix+r.title(),listW-8)));}
        }
        prev.active=page>0;next.active=(page+1)*rows<list.size();
        var r=chosen();if(r==null||!r.enabled()||!armedDecision.equals(decision(r)))armedDecision="";confirm.active=r!=null&&r.enabled()&&pendingToken.isEmpty();confirm.setMessage(Component.literal(!pendingToken.isEmpty()?"Confirmando…":r==null?"Sin oferta":!armedDecision.isEmpty()?"Confirmar elección":r.button()));
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        g.fill(0,0,width,height,0xaa071014);g.fill(x,y,x+w,y+h,0xff10191e);g.renderOutline(x,y,x+w,y+h,0xff38535a);
        g.drawString(font,switch(view.desk()){case "NELA"->"NELA // MERCADO Y LOGÍSTICA";case "TARO"->"TARO // TALLER Y ENTREGAS";case "IVO"->"IVO // COMEDOR";case "VERA"->"VERA // RECEPCIÓN";case "S02"->"CHATARREROS // CLASIFICACIÓN S02";case "Q01"->"QUIMIOBARONES // PREPARACIÓN Q01";case "INCIDENT_SUMIDERO"->"MILITECH // SUMIDERO";case "INCIDENT_PUERTO"->"MILITECH // PUERTO SECO";case "INCIDENT_CALDERAS"->"MILITECH // CALDERAS";case "PULSE_WEST"->"SINCRONÍA // OESTE";case "PULSE_EAST"->"SINCRONÍA // ESTE";case "SOCIAL_RUN"->"FRECUENCIA CERO // LEX";case "WATER_DISPATCH"->"NIKO // RED VECINAL";case "WATER_BRIDGE"->"ASHA // BAJO PUENTE";case "WATER_COURT"->"YUN // VENTILACIÓN";case "CLINIC_PRODUCTION"->"IRIS // FABRICACIÓN C01";case "TRAUMA_DESK"->"NADIA // TRAUMA TEAM";case "TRAUMA_BENCH"->"KEIRA // TRAUMA TEAM";case "TRAUMA_DISPATCH"->"CIRO // CARGA SANITARIA";case "NIGHT_EXCHANGE"->"RISCO // PASAJE DEL HUMO";case "CUSTODY_SUMIDERO","CUSTODY_PUERTO","CUSTODY_PUERTO_BONDED","CUSTODY_CALDERAS"->"MILITECH // CONTROL DE DEPÓSITO";case "TRIAGE_BENCH"->"AMAL // SALA DE TRIAJE";case "FOUNDRY"->"BRAM // FUNDICIÓN INDUSTRIAL";case "CANTEEN_FOUNDRY"->"EDA // COMEDOR OBRERO";case "CANTEEN_DOCK"->"MILO // COMEDOR DE ESTIBADORES";case "CANTEEN_CALDERAS"->"LUMA // COMEDOR DE MERCADO";case "LONJA_DEPOSIT"->"ALMA // LONJA Y PEDIDOS";case "LONJA_PICKUP"->"EREN // COMPRAS Y RECOGIDA";default->"MARA // MESA DE ENCARGOS";},x+8,y+8,0xff68d8c7,false);
        g.drawString(font,"Saldo "+view.credits()+" cr · Selección voluntaria",x+8,y+22,0xffd3e7e6,false);
        int dx=x+listW+16,dw=x+w-8-dx;
        g.fill(dx-4,body-4,x+w-6,footer-4,0xff1c2c32);
        var r=chosen();
        if(r!=null){
            g.enableScissor(dx,body,x+w-8,footer-5);
            int yy=body-detailScroll;
            for(var line:font.split(Component.literal(r.title()),dw)){g.drawString(font,line,dx,yy,0xff68d8c7,false);yy+=11;}
            yy+=6;for(var line:font.split(Component.literal(r.detail()),dw)){g.drawString(font,line,dx,yy,0xffd3e7e6,false);yy+=11;}
            if(!armedDecision.isEmpty()){yy+=6;for(var line:font.split(Component.literal((r.id().startsWith("pm_")||r.id().startsWith("mi_"))?"Confirma los materiales y el precio. Pulsa otra vez para realizar la operación.":"Decisión definitiva. Pulsa confirmar otra vez o cambia de selección."),dw)){g.drawString(font,line,dx,yy,0xffe4b66a,false);yy+=11;}}
            yy+=6;g.drawString(font,r.enabled()?"Disponible":"No disponible",dx,yy,r.enabled()?0xff68d8c7:0xffe4b66a,false);yy+=12;
            g.disableScissor();maxScroll=Math.max(0,yy+detailScroll-(footer-5));detailScroll=Math.min(detailScroll,maxScroll);
        }else{g.drawString(font,"Sin opciones en esta categoría.",dx,body,0xff98b1b8,false);maxScroll=detailScroll=0;}
        g.drawString(font,(page+1)+"/"+Math.max(1,(visibleRows().size()+rows-1)/rows),x+72,footer+5,0xff98b1b8,false);
        super.render(g,mx,my,partial);
    }
    @Override public boolean mouseScrolled(double mx,double my,double sx,double sy){
        if(mx>=x+listW+16&&mx<x+w&&my>=body&&my<footer){detailScroll=Math.clamp(detailScroll-(int)Math.round(sy*16),0,maxScroll);return true;}
        return super.mouseScrolled(mx,my,sx,sy);
    }
    @Override public void tick(){super.tick();if(++poll>=20){poll=0;send("refresh","");}
        if(!pendingToken.isEmpty()&&++pendingTicks>=60){pendingToken="";buttons();}
    }
    @Override public void onClose(){send("close","");super.onClose();}
    @Override public boolean isPauseScreen(){return false;}
}
