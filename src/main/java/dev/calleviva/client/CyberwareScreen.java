package dev.calleviva.client;

import dev.calleviva.cyberware.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;

final class CyberwareScreen extends Screen {
    private Cyberware.Profile profile;private long ready;private Cyberware.Slot selected=Cyberware.Slot.EYES;private int variant;
    private int left,top,panelW,panelH;private Button activate;
    private static final int BACK=0xff10191e, PANEL=0xff19272e, LINE=0xff2d555d, TEXT=0xffd8e7e7, DIM=0xff96aeb4, ACCENT=0xff62d8c7;
    CyberwareScreen(Cyberware.Profile p,long ticks){super(Component.literal("CYBERWARE / BODY LINK"));update(p,ticks);}
    void update(Cyberware.Profile p,long ticks){profile=p;ready=System.currentTimeMillis()+Math.max(0,ticks)*50L;}
    private List<Cyberware.Part> variants(){return Cyberware.CATALOG.stream().filter(p->p.slot()==selected).toList();}
    private Cyberware.Part chosen(){
        var list=variants();if(list.isEmpty())return null;
        return list.get(Math.floorMod(variant,list.size()));
    }
    private void select(Cyberware.Slot slot){selected=slot;variant=0;var l=variants();for(int i=0;i<l.size();i++)if(l.get(i).id().equals(profile.installed().get(slot)))variant=i;}
    @Override protected void init(){
        panelW=Math.min(460,width-12);panelH=Math.min(252,height-12);left=(width-panelW)/2;top=(height-panelH)/2;
        int bw=Math.min(105,panelW/3-4);int row=Math.max(13,Math.min(18,(panelH-59)/5));
        var slots=Cyberware.Slot.values();
        for(int i=0;i<slots.length;i++){
            var slot=slots[i];int x=left+8+(i/5)*(bw+4),y=top+45+(i%5)*row;
            addRenderableWidget(Button.builder(Component.literal(shortName(slot)),b->select(slot)).bounds(x,y,bw,row-2).build());
        }
        int bx=left+panelW/2+14,by=top+panelH-26;
        addRenderableWidget(Button.builder(Component.literal("<"),b->variant--).bounds(bx,by,20,18).build());
        addRenderableWidget(Button.builder(Component.literal(">"),b->variant++).bounds(bx+24,by,20,18).build());
        activate=addRenderableWidget(Button.builder(Component.literal("Activar"),b->{var p=chosen();if(p!=null)PacketDistributor.sendToServer(new CyberwareNet.Request("activate:"+p.id()));}).bounds(bx+50,by,Math.max(38,panelW/2-72),18).build());
    }
    private static String shortName(Cyberware.Slot s){return switch(s){
        case ARM_LEFT->"Brazo I";case ARM_RIGHT->"Brazo D";case LEG_LEFT->"Pierna I";case LEG_RIGHT->"Pierna D";case EYES->"Óptica";
        case NERVOUS->"Nervioso";case CIRCULATORY->"Circulatorio";case SKELETON->"Esqueleto";case SKIN->"Piel";case OS->"Sistema";
    };}
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        g.fill(0,0,width,height,0xe5091014);
        g.fill(left,top,left+panelW,top+panelH,BACK);g.renderOutline(left,top,panelW,panelH,LINE);
        g.drawString(font,"BODY LINK // CYBERWARE",left+8,top+8,ACCENT,false);
        g.drawString(font,"CAPACIDAD "+profile.used()+"/"+Cyberware.CAPACITY,left+8,top+21,TEXT,false);
        int bar=Math.max(25,panelW-155);
        g.fill(left+139,top+20,left+139+bar,top+27,LINE);g.fill(left+139,top+20,left+139+bar*profile.used()/Cyberware.CAPACITY,top+27,ACCENT);
        int split=left+panelW/2+7,detailWidth=left+panelW-split-12;
        g.fill(split,top+35,left+panelW-6,top+panelH-32,PANEL);
        // Live character preview sits below the two banks of anatomical buttons.
        if(minecraft!=null&&minecraft.player!=null&&panelH>=190)
            InventoryScreen.renderEntityInInventoryFollowsMouse(g,left+12,top+138,split-8,top+panelH-8,Math.min(42,(panelH-149)/2),.06f,mx,my,minecraft.player);
        var part=chosen();int y=top+43;
        g.drawString(font,shortName(selected).toUpperCase(Locale.ROOT),split+6,y,ACCENT,false);y+=13;
        if(part!=null){
            boolean installed=part.id().equals(profile.installed().get(part.slot()));
            g.drawWordWrap(font,Component.literal(part.label()),split+6,y,detailWidth,part.maker().color);y+=20;
            g.drawString(font,installed?"INSTALADO":profile.installed().containsKey(selected)?"RANURA OCUPADA":"CATÁLOGO",split+6,y,TEXT,false);y+=12;
            g.drawString(font,part.maker().label+" / "+part.capacity()+" CAP",split+6,y,DIM,false);y+=12;
            g.drawWordWrap(font,Component.literal(part.origin()),split+6,y,detailWidth,TEXT);y+=32;
            String stats=part.stats().isEmpty()?"Sin bonificación pasiva":part.stats().toString();
            g.drawWordWrap(font,Component.literal(stats),split+6,y,detailWidth,ACCENT);y+=20;
            if(y+21<top+panelH-34)g.drawWordWrap(font,Component.literal(part.tradeoff()),split+6,y,detailWidth,DIM);
            activate.active=installed&&part.ability()!=Cyberware.Ability.NONE&&System.currentTimeMillis()>=ready;
            activate.setMessage(Component.literal(System.currentTimeMillis()<ready?"Recargando":"Activar"));
        }else{g.drawWordWrap(font,Component.literal("No hay piezas disponibles para esta región."),split+6,y,detailWidth,DIM);activate.active=false;}
        super.render(g,mx,my,partial);
    }
    @Override public boolean isPauseScreen(){return false;}
}
