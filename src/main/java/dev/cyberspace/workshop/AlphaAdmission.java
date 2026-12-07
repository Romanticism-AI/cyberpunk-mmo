package dev.cyberspace.workshop;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Fail closed after an interrupted initial installation, without blocking the first genuine arrival. */
public final class AlphaAdmission {
    private AlphaAdmission(){}
    static boolean allowed(WorkshopLedger ledger,boolean creative,boolean spectator,boolean operator){
        return !ledger.alphaProvisioning()||operator&&(creative||spectator);
    }
    static boolean maintenanceOperator(ServerPlayer player){
        return player.hasPermissions(2)&&(player.isCreative()||player.isSpectator());
    }
    private static void check(ServerPlayer player,WorkshopLedger ledger){
        if(!allowed(ledger,player.isCreative(),player.isSpectator(),player.hasPermissions(2)))
            player.connection.disconnect(Component.literal("NEON DISTRICT · Instalación incompleta. Acceso cerrado hasta que el administrador prepare un mundo válido."));
    }
    public static void login(PlayerEvent.PlayerLoggedInEvent event){
        if(event.getEntity() instanceof ServerPlayer player)
            check(player,WorkshopLedger.get(player.serverLevel().getServer().overworld()));
    }
    public static void tick(ServerTickEvent.Post event){
        var server=event.getServer();
        if(server.getTickCount()%20!=0||server.getPlayerList().getPlayers().isEmpty())return;
        var ledger=WorkshopLedger.get(server.overworld());
        if(!ledger.alphaProvisioning())return;
        // Copy: disconnect can remove a player from the live server list.
        for(var player:List.copyOf(server.getPlayerList().getPlayers()))check(player,ledger);
    }
}
