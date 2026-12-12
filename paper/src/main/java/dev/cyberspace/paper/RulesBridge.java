package dev.cyberspace.paper;
import dev.cyberspace.workshop.PaperDomainAccess;
public final class RulesBridge {
    private RulesBridge(){}
    public static int level(int xp){return PaperDomainAccess.level(xp);}
    public static int recoveryYield(int roll){return PaperDomainAccess.recoveryYield(roll);}
    public static int welcomeXp(int xp){return PaperDomainAccess.welcomeXp(xp);}
}
