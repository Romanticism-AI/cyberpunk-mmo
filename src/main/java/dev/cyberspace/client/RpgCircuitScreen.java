package dev.cyberspace.client;

import dev.cyberspace.workshop.RpgNet;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class RpgCircuitScreen extends Screen {
    private static final String[] SYMBOLS={"BD","1C","55","E9","7A","FF"};
    private RpgNet.CircuitView view;
    RpgCircuitScreen(RpgNet.CircuitView view){super(Component.literal("CYBERDECK // ACCESO LOCAL"));this.view=view;}
    void update(RpgNet.CircuitView view){this.view=view;rebuild();}
    private int left(){return width/2-105;}
    private int top(){return height/2-93;}
    private static String code(int n){return n>=0&&n<SYMBOLS.length?SYMBOLS[n]:"??";}
    @Override protected void init(){rebuild();}
    private void rebuild(){
        clearWidgets();int x=left(),y=top();
        for(int i=0;i<16;i++){
            int cell=i;
            boolean used=java.util.Arrays.stream(view.chosen()).anyMatch(n->n==cell);
            boolean legal=!used&&(view.progress()==0?cell<4:view.progress()==1?cell%4==view.chosen()[0]%4:view.progress()==2&&cell/4==view.chosen()[1]/4);
            var b=Button.builder(Component.literal(code(view.cells()[cell])),btn->RpgClient.request("breach_pick",""+cell))
                .bounds(x+12+cell%4*44,y+47+cell/4*23,40,20).build();b.active=legal;addRenderableWidget(b);
        }
        addRenderableWidget(Button.builder(Component.literal("Desconectar"),b->onClose()).bounds(x+12,y+149,95,18).build());
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        g.fill(0,0,width,height,0xbb10151a);int x=left(),y=top();g.fill(x,y,x+210,y+186,0xff102328);g.renderOutline(x,y,210,186,0xff69d8c6);
        g.drawString(font,"CYBERDECK // CIRCUITO LOCAL",x+8,y+7,0xff69d8c6,false);
        g.drawString(font,"Patrón:",x+10,y+23,0xffd0e3e4,false);
        for(int i=0;i<3;i++)g.drawString(font,code(view.target()[i]),x+62+i*29,y+23,i<view.progress()?0xff69d8c6:0xffe5c06c,false);
        g.drawString(font,""+view.seconds()+" s",x+166,y+23,0xffe5c06c,false);
        String instruction=view.progress()==0?"Elige en la primera fila":view.progress()==1?"Continúa por la columna":"Continúa por la fila";
        g.drawString(font,instruction,x+10,y+35,0xffd0e3e4,false);
        g.drawString(font,font.plainSubstrByWidth(view.message(),194),x+10,y+173,0xff69d8c6,false);
        super.render(g,mx,my,partial);
    }
    @Override public void onClose(){RpgClient.request("breach_cancel","");super.onClose();}
    @Override public boolean isPauseScreen(){return false;}
}
