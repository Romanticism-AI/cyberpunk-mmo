package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
public final class ClinicalCoopTest{
    static int checks;static void check(boolean v){checks++;if(!v)throw new AssertionError("check "+checks);}
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("nd-clinic"),file=dir.resolve("ledger");
        UUID doctor=UUID.randomUUID(),patient=UUID.randomUUID(),other=UUID.randomUUID();
        ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);Clinic c=new Clinic(s,e);
        check(s.transact(doctor,Map.of(),Map.of("intro",3,"scrap",8,"component",4),Map.of(),Map.of()));
        check(s.transact(patient,Map.of(),Map.of("credits",300),Map.of(),Map.of()));
        check(e.choose(doctor,ResidentEconomy.Career.RIPPERDOC)&&!e.choose(doctor,ResidentEconomy.Career.COOK));
        check(!c.qualified(doctor)&&c.practice(doctor,"arm_r1",0,0,20)&&!c.practice(doctor,"arm_r1",1,1,20));
        check(c.practice(doctor,"eye_scrap",1,0,20)&&c.qualified(doctor)&&c.stock("eye_scrap")==1);
        check(e.count(doctor,ResidentEconomy.Material.SCRAP,false)==4&&e.count(doctor,ResidentEconomy.Material.COMPONENT,false)==2);
        check(c.consent(patient,patient,"eye_scrap",6000)==null&&c.consent(patient,other,"eye_scrap",6000)==null);
        var a=c.consent(patient,doctor,"eye_scrap",6000);
        check(a!=null&&!c.treat(other,patient,a.token(),6001,20)&&!c.treat(doctor,patient,UUID.randomUUID(),6001,20));
        c.revoke(patient);check(!c.treat(doctor,patient,a.token(),6001,20));
        var b=c.consent(patient,doctor,"eye_scrap",6000);check(!c.treat(doctor,patient,b.token(),6600,20));
        var d=c.consent(patient,doctor,"eye_scrap",6700);c.expire(6710,id->!id.equals(doctor));check(!c.treat(doctor,patient,d.token(),6711,20));
        var valid=c.consent(patient,doctor,"eye_scrap",6800);int px=e.professionalXp(doctor);
        check(c.treat(doctor,patient,valid.token(),6801,20)&&!c.treat(doctor,patient,valid.token(),6802,20));
        check(e.credits(patient)==185&&e.credits(doctor)==23&&s.global("clinic_cash")==92&&c.stock("eye_scrap")==0&&e.professionalXp(doctor)>px);
        check(c.profile(patient).used()==4&&c.activateScan(patient,7000)&&!c.activateScan(patient,7399));
        check(c.quote(patient,"eye_scrap",true,7399)==null);
        ResidentStore ss=new ResidentStore(file);ResidentEconomy ee=new ResidentEconomy(ss);Clinic cc=new Clinic(ss,ee);
        check(cc.profile(patient).readyAt()==7400&&!cc.activateScan(patient,7399)&&cc.qualified(doctor));
        check(cc.activateScan(patient,7400)&&cc.profile(patient).readyAt()==7800);
        int beforeSupply=ee.professionalXp(doctor);check(cc.supply(doctor,"eye_scrap",0,20)&&cc.stock("eye_scrap")==1&&!cc.supply(doctor,"eye_scrap",0,20));
        check(ee.credits(doctor)==59&&ss.global("clinic_cash")==56&&ee.professionalXp(doctor)==beforeSupply+40);
        var removal=cc.quote(patient,"eye_scrap",true,7800);check(removal!=null&&!cc.operate(other,removal,7800)&&cc.operate(patient,removal,7800));
        check(cc.profile(patient).used()==0&&cc.profile(patient).readyAt()==7800&&ee.credits(patient)==170);
        check(!ss.transactPair(doctor,Map.of("credits",999),Map.of("credits",1),patient,Map.of(),Map.of("credits",0),Map.of(),Map.of())&&ee.credits(patient)==170);
        Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_CLINICAL_COOP_PASS checks="+checks);
    }
}
