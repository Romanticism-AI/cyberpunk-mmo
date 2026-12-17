package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
public final class LedgerScaleTest{
    static int checks;
    static void check(boolean ok){if(!ok)throw new AssertionError("check "+(checks+1));checks++;}
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("nd-ledger-scale"),file=dir.resolve("ledger");
        ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);Canteen c=new Canteen(s,e);
        List<UUID> ids=new ArrayList<>();
        Map<UUID,Map<String,Integer>> before=new HashMap<>(),after=new HashMap<>();
        Map<UUID,Canteen.Elapsed> elapsed=new HashMap<>();
        for(int i=0;i<100;i++){
            UUID id=new UUID(1,i+1);ids.add(id);before.put(id,Map.of("home",0));after.put(id,Map.of("home",i%2,"nested.home",1,"credits",10));
            elapsed.put(id,new Canteen.Elapsed(60,i%2==0?0:60));
        }
        check(s.transactGroup(before,after,Map.of(),Map.of()));
        check(s.accountsWith("home").size()==50&&s.accountsWith("nested.home").size()==100&&s.accountsWith("credits").size()==100);
        Set<UUID> old=s.accountsWith("home");
        UUID a=ids.get(0),b=ids.get(1);
        check(s.transactPair(a,Map.of("home",0),Map.of("home",1),b,Map.of("home",1),Map.of("home",0),Map.of(),Map.of()));
        check(s.accountsWith("home").contains(a)&&!s.accountsWith("home").contains(b)&&old.contains(b)&&!old.contains(a));
        check(!s.transact(b,Map.of("home",1),Map.of("home",1),Map.of(),Map.of())&&!s.accountsWith("home").contains(b));
        c.advanceAll(elapsed);
        check(c.needs(a).thirst()==19&&c.needs(a).hunger()==20&&c.needs(b).thirst()==16&&c.needs(b).hunger()==19);
        check(s.accountsWith("needs_init").size()==100&&s.accountsWith("credits").size()==100);
        check(s.recover(a,"index-test",1000,90,2,9,0)&&s.accountsWith("scrap").equals(Set.of(a)));
        check(s.transactTimed(a,Map.of("home",1),Map.of("home",0),Map.of(),Map.of(),"node.other",0,Long.MAX_VALUE));
        check(!s.accountsWith("home").contains(a));
        ResidentStore loaded=new ResidentStore(file);Canteen restored=new Canteen(loaded,new ResidentEconomy(loaded));
        for(String key:List.of("home","nested.home","needs_init","credits","scrap"))check(s.accountsWith(key).equals(loaded.accountsWith(key)));
        check(restored.needs(a).equals(c.needs(a))&&restored.needs(b).equals(c.needs(b))&&loaded.timestamp("node.other")==Long.MAX_VALUE);
        // Simulate atomic replacement failure without corrupting the prior committed data.
        Path fail=dir.resolve("blocked");ResidentStore blocked=new ResidentStore(fail);Files.createDirectory(fail);
        Files.writeString(fail.resolve("keep"),"block replacement");boolean rejected=false;
        try{blocked.transact(a,Map.of(),Map.of("home",1),Map.of(),Map.of());}catch(java.io.IOException ex){rejected=true;}
        check(rejected&&blocked.get(a,"home")==0&&blocked.accountsWith("home").isEmpty());
        Files.delete(fail.resolve("keep"));Files.delete(fail);
        Path corrupt=dir.resolve("corrupt");Files.writeString(corrupt,"schema=1\n"+a+".home=-1\n");boolean invalid=false;
        try{new ResidentStore(corrupt);}catch(java.io.IOException ex){invalid=true;}check(invalid);
        Files.delete(corrupt);Files.delete(file);Files.delete(dir);
        System.out.println("ND_PAPER_LEDGER_SCALE_PASS checks="+checks+" residents="+ids.size());
    }
}
