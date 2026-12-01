package dev.cyberspace.workshop;
import java.util.EnumSet;
import static dev.cyberspace.workshop.DistrictTalents.Talent;

final class DistrictRpgEconomy {
    private DistrictRpgEconomy(){}
    static int buy(int base,boolean kit,EnumSet<Talent> perks){
        if(kit&&perks.contains(Talent.MARKET_MASTER))return (base*85+99)/100;
        return Math.max(1,base-(perks.contains(Talent.STREET_DEAL)?1:0));
    }
    static int sale(int base,boolean premium,EnumSet<Talent> perks){return base+(premium&&perks.contains(Talent.BROKER)?2:0);}
    static int ration(EnumSet<Talent> perks){return perks.contains(Talent.LOCAL_MEAL)?4:5;}
    static int deliveryDeadline(EnumSet<Talent> perks){return WorkshopLedger.DELIVERY_DEADLINE+(perks.contains(Talent.DEADLINE)?6000:0);}
}
