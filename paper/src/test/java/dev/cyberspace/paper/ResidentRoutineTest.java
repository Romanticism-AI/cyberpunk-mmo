package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
import static dev.cyberspace.paper.ResidentRoutine.*;
public final class ResidentRoutineTest{
    static int checks;static void check(boolean ok){checks++;if(!ok)throw new AssertionError("check "+checks);}
    public static void main(String[] args)throws Exception{
        Set<Point> homes=new HashSet<>();
        for(Role r:Role.values()){
            check(homes.add(r.home));check(plan(r,0,false,false).destination().equals(r.home));
            if(r.operator())continue;
            check(!plan(r,5999,false,false).service());
            check(plan(r,6000,false,false).service()==!r.page.isEmpty());
            check(!plan(r,18000,false,false).service());
        }
        check(Role.values().length==31&&service("mara")==Role.MARA&&service("")==null);
        check(plan(Role.GUARD_NORTH,23000,false,false).destination().equals(Role.GUARD_NORTH.work)&&!plan(Role.GUARD_NORTH,23000,false,false).service());
        check(plan(Role.TRAUMA,0,false,false).destination().equals(Role.TRAUMA.work)&&plan(Role.TRAUMA,18000,false,false).activity().equals("Triaje permanente")&&!Role.TRAUMA.faction()&&!Role.TRAUMA.guard());
        check(plan(Role.ROOK,12000,true,false).destination().equals(ROOK_MARKET));
        check(plan(Role.ROOK,18000,true,false).destination().equals(ROOK_WORKSHOP));
        for(var kind:UrbanServices.Kind.values()){
            Role r=operator(kind);
            check(!plan(r,kind.start-1,false,false).service()&&plan(r,kind.start-1,false,false).destination().equals(r.work));
            check(plan(r,kind.start,false,false).service()&&plan(r,kind.end-1,false,false).service()&&!plan(r,kind.end,false,false).service());
        }
        check(plan(Role.CUSTOMS_CLERK,6000,false,false).service()&&!plan(Role.CUSTOMS_CLERK,18000,false,false).service());
        check(!Role.DISPATCHER.faction()&&!Role.CUSTOMS_CLERK.guard()&&service("event:FOOD")==Role.NIGHT_COOK);
        Path dir=Files.createTempDirectory("nd-rook"),file=dir.resolve("ledger");
        ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);
        check(s.transact(new UUID(0,0),Map.of(),Map.of(),Map.of(),Map.of("workshop_kits",2)));
        check(e.reserveRookKit(0)&&!e.reserveRookKit(0)&&e.treasury()==368&&e.workshopKits()==1);
        ResidentStore ss=new ResidentStore(file);ResidentEconomy ee=new ResidentEconomy(ss);
        check(ee.rookCargo()&&ee.returnRookKit()&&!ee.returnRookKit()&&ee.treasury()==400&&ee.workshopKits()==2);
        check(ee.reserveRookKit(0)&&ee.deliverRookKit(0)&&!ee.deliverRookKit(0)&&!ee.reserveRookKit(0));
        check(ee.treasury()==368&&ee.workshopKits()==1&&ee.marketKits()==3&&ss.global("workshop_service_funds")==32);
        Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_RESIDENT_ROUTINE_PASS checks="+checks);
    }
}
