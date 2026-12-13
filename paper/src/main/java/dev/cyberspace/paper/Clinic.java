package dev.cyberspace.paper;
import dev.cyberspace.cyberware.Cyberware;
import java.io.IOException;
import java.util.*;

/** A limited civil clinic port; the original immutable profile remains the authority. */
public final class Clinic {
    private final ResidentStore s;
    private final ResidentEconomy e;
    public static final List<String> AVAILABLE=List.of("arm_r1","leg_r1");
    public Clinic(ResidentStore s,ResidentEconomy e){this.s=s;this.e=e;}
    private String key(Cyberware.Slot slot){return "implant_"+slot.name();}
    private String stockKey(String id){return "clinic_stock_"+id;}
    public int stock(String id){return s.global(stockKey(id));}
    public Cyberware.Profile profile(UUID p){
        Map<Cyberware.Slot,String> installed=new EnumMap<>(Cyberware.Slot.class);
        for(var slot:Cyberware.Slot.values()){
            int n=s.get(p,key(slot));
            if(n>0){if(n>Cyberware.CATALOG.size())throw new IllegalStateException("Bad implant ID");
                var part=Cyberware.CATALOG.get(n-1);if(part.slot()!=slot)throw new IllegalStateException("Bad implant slot");
                installed.put(slot,part.id());}
        }
        return new Cyberware.Profile(installed,0,s.get(p,"implant_revision"));
    }
    public record Quote(String id,boolean remove,int revision,int stock,int cost,int balance,int clinicCash){}
    public Quote quote(UUID p,String id,boolean remove){
        synchronized(s){
            if(!AVAILABLE.contains(id))return null;
            var part=Cyberware.find(id).orElseThrow();var old=profile(p);
            boolean occupied=old.installed().containsKey(part.slot());
            if(remove?!id.equals(old.installed().get(part.slot())):occupied)return null;
            if(!remove&&(stock(id)==0||old.install(id).result()!=Cyberware.Result.OK))return null;
            int cost=remove?Cyberware.REMOVAL_FEE:Cyberware.surgeryPrice(part,false),balance=e.credits(p),cash=s.global("clinic_cash");
            if(balance<cost||cash>Integer.MAX_VALUE-cost||old.revision()>=Integer.MAX_VALUE)return null;
            return new Quote(id,remove,(int)old.revision(),stock(id),cost,balance,cash);
        }
    }
    public boolean operate(UUID p,Quote q)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(quote(p,q.id,q.remove)))return false;
            var part=Cyberware.find(q.id).orElseThrow();
            int n=Cyberware.CATALOG.indexOf(part)+1;
            return s.transact(p,Map.of(key(part.slot()),q.remove?n:0,"credits",q.balance,"implant_revision",q.revision),
                Map.of(key(part.slot()),q.remove?0:n,"credits",q.balance-q.cost,"implant_revision",q.revision+1),
                Map.of(stockKey(q.id),q.stock,"clinic_cash",q.clinicCash),Map.of(stockKey(q.id),q.stock-(q.remove?0:1),"clinic_cash",q.clinicCash+q.cost));
        }
    }
    public boolean fabricate(String id,int expectedStock,int expectedScrap,int expectedEl)throws IOException{
        synchronized(s){
            if(!AVAILABLE.contains(id)||stock(id)!=expectedStock||expectedStock>=2||e.workshopStock()!=expectedScrap||e.workshopComponents()!=expectedEl||expectedScrap<2||expectedEl<1)return false;
            return s.transact(new UUID(0,0),Map.of(),Map.of(),Map.of(stockKey(id),expectedStock,"workshop_scrap",expectedScrap,"workshop_component",expectedEl),
                Map.of(stockKey(id),expectedStock+1,"workshop_scrap",expectedScrap-2,"workshop_component",expectedEl-1));
        }
    }
}
