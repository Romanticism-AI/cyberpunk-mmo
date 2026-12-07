package dev.cyberspace.workshop;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

final class BackpackService {
    private BackpackService(){}
    static WorkshopLedger ledger(ServerPlayer p){return WorkshopLedger.get(p.serverLevel().getServer().overworld());}
    private static boolean eligible(ServerPlayer p){return p.isAlive()&&!p.isCreative()&&!p.isSpectator()&&ledger(p).mapBound()&&ledger(p).inventoryLimited();}
    private static int say(ServerPlayer p,String text,boolean ok){p.sendSystemMessage(Component.literal(text));return ok?1:0;}
    static int equip(ServerPlayer p){
        if(!eligible(p))return 0;
        var item=p.getMainHandItem();var l=ledger(p);if(!BackpackStorage.valid(item)||!l.back(p.getUUID()).isEmpty())return say(p,"Espalda ocupada o mochila no válida.",false);
        if(l.welcomeEnabled(p.getUUID())&&l.welcome.stage(p.getUUID())!=WelcomeContract.Stage.CLAIMED)return say(p,"Completa Una mano en el distrito con Mara antes de equipar una mochila.",false);
        p.closeContainer();if(!l.equipBack(p.getUUID(),item))return say(p,"No puedes equipar esta mochila todavía.",false);
        p.getInventory().setItem(p.getInventory().selected,ItemStack.EMPTY);p.getInventory().setChanged();
        return say(p,"Mochila equipada · /district backpack para abrir.",true);
    }
    static int unequip(ServerPlayer p){
        if(!eligible(p))return 0;
        p.closeContainer();boolean ok=ledger(p).unequipBack(p.getUUID(),p.getInventory(),36);
        return say(p,ok?"Mochila retirada; conserva su contenido.":"Necesitas un espacio libre en la hotbar.",ok);
    }
    static int open(ServerPlayer p){
        if(!eligible(p))return 0;
        var l=ledger(p);var bag=l.back(p.getUUID());if(!BackpackStorage.valid(bag))return say(p,"Equipa una mochila primero.",false);
        p.closeContainer();
        p.openMenu(new SimpleMenuProvider((id,inv,player)->new ChestMenu(MenuType.GENERIC_9x1,id,inv,new BackpackStorage(l,p.getUUID(),bag),1),Component.literal("Mochila")));
        return 1;
    }
}
