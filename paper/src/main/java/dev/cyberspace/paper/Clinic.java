package dev.cyberspace.paper;
import dev.cyberspace.cyberware.Cyberware;
import java.io.IOException;
import java.util.*;
import java.util.function.Predicate;

/** Clinical profiles and exact, session-only consent. Patient, clinician and stock
 * settle atomically in the same ledger. No paid service can be performed on oneself. */
public final class Clinic {
    private final ResidentStore s;
    private final ResidentEconomy e;
    public static final List<String> AVAILABLE=List.of("arm_r1","leg_r1","eye_scrap","hands_civil","os_deck");
    private final Map<UUID,Consent> consents=new HashMap<>();
    public Clinic(ResidentStore s,ResidentEconomy e){this.s=s;this.e=e;}
    private String key(Cyberware.Slot slot){return "implant_"+slot.name();}
    private String stockKey(String id){return "clinic_stock_"+id;}
    public int stock(String id){return s.global(stockKey(id));}
    public int training(UUID p){return s.get(p,"clinical_training");}
    public boolean qualified(UUID p){return e.career(p)==ResidentEconomy.Career.RIPPERDOC&&training(p)==3;}
    public Cyberware.Profile profile(UUID p){
        Map<Cyberware.Slot,String> installed=new EnumMap<>(Cyberware.Slot.class);
        for(var slot:Cyberware.Slot.values()){
            int n=s.get(p,key(slot));
            if(n>0){if(n>Cyberware.CATALOG.size())throw new IllegalStateException("Bad implant ID");
                var part=Cyberware.CATALOG.get(n-1);if(part.slot()!=slot)throw new IllegalStateException("Bad implant slot");
                installed.put(slot,part.id());}
        }
        return new Cyberware.Profile(installed,s.get(p,"implant_ready"),s.get(p,"implant_revision"));
    }
    public record Quote(UUID patient,String id,boolean remove,int revision,int stock,int cost,int balance,int clinicCash){}
    public Quote quote(UUID p,String id,boolean remove){return quote(p,id,remove,0);}
    public Quote quote(UUID p,String id,boolean remove,int tick){
        synchronized(s){
            if(!AVAILABLE.contains(id)||tick<0)return null;
            var part=Cyberware.find(id).orElseThrow();var old=profile(p);
            if(tick<old.readyAt())return null;
            boolean occupied=old.installed().containsKey(part.slot());
            if(remove?!id.equals(old.installed().get(part.slot())):occupied)return null;
            if(!remove&&(stock(id)==0||old.install(id).result()!=Cyberware.Result.OK))return null;
            int cost=remove?Cyberware.REMOVAL_FEE:Cyberware.surgeryPrice(part,false),balance=e.credits(p),cash=s.global("clinic_cash");
            if(balance<cost||cash>Integer.MAX_VALUE-cost||old.revision()>=Integer.MAX_VALUE)return null;
            return new Quote(p,id,remove,(int)old.revision(),stock(id),cost,balance,cash);
        }
    }
    private Map<String,Integer> patientBefore(Quote q){
        var part=Cyberware.find(q.id).orElseThrow();int n=Cyberware.CATALOG.indexOf(part)+1;
        return Map.of(key(part.slot()),q.remove?n:0,"credits",q.balance,"implant_revision",q.revision);
    }
    private Map<String,Integer> patientAfter(Quote q){
        var part=Cyberware.find(q.id).orElseThrow();int n=Cyberware.CATALOG.indexOf(part)+1;
        return Map.of(key(part.slot()),q.remove?0:n,"credits",q.balance-q.cost,"implant_revision",q.revision+1);
    }
    private Map<String,Integer> stockBefore(Quote q){return Map.of(stockKey(q.id),q.stock,"clinic_cash",q.clinicCash);}
    private Map<String,Integer> stockAfter(Quote q,int fee){return Map.of(stockKey(q.id),q.stock-(q.remove?0:1),"clinic_cash",q.clinicCash+q.cost-fee);}
    public boolean operate(UUID p,Quote q)throws IOException{return operate(p,q,0);}
    public boolean operate(UUID p,Quote q,int tick)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(quote(p,q.id,q.remove,tick)))return false;
            boolean ok=s.transact(p,patientBefore(q),patientAfter(q),stockBefore(q),stockAfter(q,0));
            if(ok)revokeParticipant(p);
            return ok;
        }
    }
    private int practiceBit(String id){return switch(id){case "arm_r1"->1;case "eye_scrap"->2;default->0;};}
    public boolean practice(UUID p,String id,int expectedTraining,int expectedStock,int day)throws IOException{
        synchronized(s){
            int bit=practiceBit(id),t=training(p),stock=stock(id),ch=e.count(p,ResidentEconomy.Material.SCRAP,false),el=e.count(p,ResidentEconomy.Material.COMPONENT,false);
            if(e.career(p)!=ResidentEconomy.Career.RIPPERDOC||bit==0||t!=expectedTraining||stock!=expectedStock||(t&bit)!=0||ch<2||el<1)return false;
            Map<String,Integer> prev=new HashMap<>(Map.of("clinical_training",t,"scrap",ch,"component",el)),next=new HashMap<>(Map.of("clinical_training",t|bit));
            if(stock<2){next.put("scrap",ch-2);next.put("component",el-1);}
            e.addPractice(p,day,30,prev,next);e.addProfession(p,day,60,prev,next);
            return s.transact(p,prev,next,Map.of(stockKey(id),stock),Map.of(stockKey(id),Math.min(2,stock+1)));
        }
    }
    public boolean neuralPart(String id){return "hands_civil".equals(id)||"os_deck".equals(id);}
    public int procurementPay(String id){return "hands_civil".equals(id)?48:"os_deck".equals(id)?80:0;}
    private boolean supplyNeural(UUID p,String id,int expectedStock)throws IOException{
        int stock=stock(id),cash=s.global("clinic_cash"),pay=procurementPay(id),balance=e.credits(p),rank="os_deck".equals(id)?3:2;
        if(!qualified(p)||e.rank(p)<rank||RulesBridge.level(e.xp(p))<(rank==3?12:6)||stock!=expectedStock||stock>=2||cash<pay||balance>Integer.MAX_VALUE-pay)return false;
        Map<String,Integer> before=new HashMap<>(),after=new HashMap<>();
        if(!IndustrialMaterials.take(s,p,"scrap",2,rank==3?2:0,0,before,after)||!IndustrialMaterials.take(s,p,"component",1,1,0,before,after))return false;
        before.put("credits",balance);after.put("credits",balance+pay);
        return s.transact(p,before,after,Map.of(stockKey(id),stock,"clinic_cash",cash),Map.of(stockKey(id),stock+1,"clinic_cash",cash-pay));
    }
    /** Qualified clinicians donate additional original materials; no repeat practice XP. */
    public boolean supply(UUID p,String id,int expectedStock)throws IOException{
        synchronized(s){
            if(neuralPart(id))return supplyNeural(p,id,expectedStock);
            int stock=stock(id),ch=e.count(p,ResidentEconomy.Material.SCRAP,false),el=e.count(p,ResidentEconomy.Material.COMPONENT,false);
            if(!qualified(p)||!AVAILABLE.contains(id)||stock!=expectedStock||stock>=2||ch<2||el<1)return false;
            return s.transact(p,Map.of("scrap",ch,"component",el),Map.of("scrap",ch-2,"component",el-1),Map.of(stockKey(id),stock),Map.of(stockKey(id),stock+1));
        }
    }
    public record Consent(UUID operator,Quote quote,int expires,UUID token){}
    public Consent consent(UUID patient,UUID operator,String id,int tick){
        if(patient.equals(operator)||!qualified(operator)||tick<0||tick>Integer.MAX_VALUE-600)return null;
        Quote q=quote(patient,id,false,tick);if(q==null)return null;
        Consent c=new Consent(operator,q,tick+600,UUID.randomUUID());
        consents.put(patient,c);return c;
    }
    public void revoke(UUID patient){consents.remove(patient);}
    public void revokeParticipant(UUID p){revoke(p);consents.entrySet().removeIf(row->row.getValue().operator.equals(p));}
    public void expire(int tick,Predicate<UUID> present){
        consents.entrySet().removeIf(row->tick>=row.getValue().expires||tick<row.getValue().expires-600||!present.test(row.getKey())||!present.test(row.getValue().operator));
    }
    public boolean treat(UUID operator,UUID patient,UUID token,int tick,int day)throws IOException{
        synchronized(s){
            Consent c=consents.get(patient);
            if(c==null||operator.equals(patient)||!qualified(operator)||!c.operator.equals(operator)||!c.token.equals(token)||tick>=c.expires||tick<c.expires-600)return false;
            Quote q=c.quote;
            if(!q.equals(quote(patient,q.id,false,tick))){revoke(patient);return false;}
            int fee=q.cost/5,balance=e.credits(operator);
            if(balance>Integer.MAX_VALUE-fee)return false;
            Map<String,Integer> prev=new HashMap<>(Map.of("credits",balance)),next=new HashMap<>(Map.of("credits",balance+fee));
            e.addProfession(operator,day,48,prev,next);e.addPractice(operator,day,5,prev,next);DistrictCampaign.proof(s,e,operator,ResidentEconomy.Career.RIPPERDOC,prev,next);
            boolean ok=s.transactPair(patient,patientBefore(q),patientAfter(q),operator,prev,next,stockBefore(q),stockAfter(q,fee));
            if(ok)revokeParticipant(patient);
            return ok;
        }
    }
    /** Active shared cooldown persists across reconnect and removal. Only the migrated eye scan is enabled. */
    public boolean activateScan(UUID p,int tick)throws IOException{
        synchronized(s){
            var old=profile(p);
            var changed=old.activate("eye_scrap",tick);
            if(changed.result()!=Cyberware.Result.OK||changed.profile().readyAt()>Integer.MAX_VALUE||changed.profile().revision()>Integer.MAX_VALUE)return false;
            boolean ok=s.transact(p,Map.of("implant_ready",(int)old.readyAt(),"implant_revision",(int)old.revision()),
                Map.of("implant_ready",(int)changed.profile().readyAt(),"implant_revision",(int)changed.profile().revision()),Map.of(),Map.of());
            if(ok)revokeParticipant(p);
            return ok;
        }
    }
    public boolean fabricate(String id,int expectedStock,int expectedScrap,int expectedEl)throws IOException{
        synchronized(s){
            if(neuralPart(id)||!AVAILABLE.contains(id)||stock(id)!=expectedStock||expectedStock>=2||e.workshopStock()!=expectedScrap||e.workshopComponents()!=expectedEl||expectedScrap<2||expectedEl<1)return false;
            return s.transact(new UUID(0,0),Map.of(),Map.of(),Map.of(stockKey(id),expectedStock,"workshop_scrap",expectedScrap,"workshop_component",expectedEl),
                Map.of(stockKey(id),expectedStock+1,"workshop_scrap",expectedScrap-2,"workshop_component",expectedEl-1));
        }
    }
}
