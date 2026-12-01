package dev.cyberspace.workshop;

import java.util.EnumSet;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import static dev.cyberspace.workshop.DistrictTalents.Talent;

/** Composure comes from patient physical play, not crouching, spellcasting or fictitious stealth. */
public final class RpgComposure {
    private RpgComposure(){}
    private record Focus(Vec3 pos,int still,boolean ready){}
    private static final WeakHashMap<ServerPlayer,Focus> focus=new WeakHashMap<>();
    static int required(EnumSet<Talent> perks){return perks.contains(Talent.CONTROLLED_BREATH)?20:40;}
    static float mitigation(EnumSet<Talent> perks,boolean critical){return critical&&perks.contains(Talent.UNFLINCHING)?.25f:perks.contains(Talent.RECOVERY_NERVE)?.15f:.10f;}
    static void tick(ServerPlayer p){
        var perks=DistrictTalentRuntime.active(p);
        if(!perks.contains(Talent.COMPOSURE)){focus.remove(p);return;}
        var pos=p.position();var old=focus.get(p);
        boolean stable=old!=null&&pos.distanceToSqr(old.pos())<.01&&p.onGround()&&!p.isSprinting();
        int still=stable?Math.min(40,old.still()+5):0;
        boolean ready=still>=required(perks);
        if(ready&&(old==null||!old.ready()))p.displayClientMessage(net.minecraft.network.chat.Component.literal("TEMPLE · concentración preparada"),true);
        focus.put(p,new Focus(pos,still,ready));
    }
    static boolean consume(ServerPlayer p){var f=focus.remove(p);return f!=null&&f.ready();}
    public static void damage(LivingIncomingDamageEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!DistrictTalentRuntime.eligible(p)||e.getAmount()<=0||e.isCanceled())return;
        var f=focus.remove(p);if(f==null||!f.ready()||e.getSource().getEntity()==null)return;
        var perks=DistrictTalentRuntime.active(p);
        if(!perks.contains(Talent.COMPOSURE))return;
        e.setAmount(e.getAmount()*(1-mitigation(perks,p.getHealth()<p.getMaxHealth()*.5)));
    }
}
