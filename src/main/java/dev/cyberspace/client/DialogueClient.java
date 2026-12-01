package dev.cyberspace.client;
import dev.cyberspace.workshop.DialogueNet;
import dev.cyberspace.workshop.DialogueView;
import net.minecraft.client.Minecraft;
public final class DialogueClient{
    private DialogueClient(){}
    public static void receive(DialogueNet.Snapshot packet){
        var mc=Minecraft.getInstance();if(mc.player==null)return;
        if(packet.data().isEmpty()){if(mc.screen instanceof DialogueScreen)mc.setScreen(null);return;}
        try{
            var view=DialogueView.decode(packet.data());
            if(mc.screen instanceof DialogueScreen s)s.update(view);
            else if(packet.open())mc.setScreen(new DialogueScreen(view));
        }catch(IllegalArgumentException ignored){}
    }
}
