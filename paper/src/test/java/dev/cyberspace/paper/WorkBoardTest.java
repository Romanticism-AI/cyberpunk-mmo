package dev.cyberspace.paper;
import java.nio.file.*;
import java.util.*;
import static dev.cyberspace.paper.DistrictWayfinding.Destination.*;
import static dev.cyberspace.paper.ResidentEconomy.Career.*;
public final class WorkBoardTest{
    static int checks;
    static void check(boolean ok){if(!ok)throw new AssertionError("check "+(checks+1));checks++;}
    static WorkBoard.Entry find(WorkBoard b,UUID p,String label,int tick){return b.entries(p,tick,20).stream().filter(x->x.label().equals(label)).findFirst().orElseThrow();}
    static void resident(ResidentStore s,ResidentEconomy e,UUID id,ResidentEconomy.Career role)throws Exception{
        check(s.transact(id,Map.of(),Map.of("intro",3,"profession_xp",1000,"credits",100,"scrap",5,"component",3),Map.of(),Map.of())&&e.choose(id,role));
    }
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("nd-board"),file=dir.resolve("ledger");
        ResidentStore s=new ResidentStore(file);ResidentEconomy e=new ResidentEconomy(s);Canteen food=new Canteen(s,e);
        UtilityService utility=new UtilityService(s,e);DistrictCampaign campaign=new DistrictCampaign(s,e);
        RelayCommons relay=new RelayCommons(s,e,campaign);WaterCooperation water=new WaterCooperation(s,e);
        IndustrialCooperation industry=new IndustrialCooperation(s,e);Clinic clinic=new Clinic(s,e);
        WorkBoard board=new WorkBoard(e,food,utility,new UrbanServices(s,e),new PriorityContracts(s,e),new ChemicalWorks(s,e),campaign,new Sanitation(s,e),
            new PizzaKitchen(s,e),clinic,industry,water,relay,new ContainmentOperation(s,e,campaign),new NightSupply(s,e));
        UUID m=UUID.randomUUID(),l=UUID.randomUUID(),doc=UUID.randomUUID();
        resident(s,e,m,MECHANIC);resident(s,e,l,LOGISTICS);resident(s,e,doc,RIPPERDOC);
        check(find(board,doc,"Acreditación clínica",6000).destination()==CLINIC);
        check(find(board,doc,"Acreditación clínica",18000).state()==WorkBoard.State.CLOSED);
        check(find(board,l,"Blackwater Works",6000).destination()==MARA);
        check(find(board,l,"Deuda bajo el asfalto",6000).destination()==WATER_DEPOT);
        check(s.transact(m,Map.of(),Map.of(),Map.of(),Map.of("story_stage",DistrictCampaign.Stage.NETWORK.ordinal(),"market_budget",200)));
        check(find(board,m,"Relay Commons",6000).state()==WorkBoard.State.READY);
        check(relay.supply(m,relay.state(),6000,20));
        check(find(board,l,"Relay Commons",6100).destination()==RELAY_SWITCH&&find(board,l,"Relay Commons",6100).state()==WorkBoard.State.READY);
        check(relay.test(l,RelayCommons.Site.SWITCH,relay.state(),6100,20));
        var custody=find(board,l,"Relay Commons",6101);check(custody.destination()==RELAY_ANTENNA&&custody.state()==WorkBoard.State.RESERVED);
        check(board.entries(l,6101,20).getFirst().state()==WorkBoard.State.RESERVED);
        check(relay.test(l,RelayCommons.Site.ANTENNA,relay.state(),6200,20));
        check(find(board,l,"Relay Commons",6201).destination()==RELAY_BOARD);
        // A custody fixture exercises display routing without creating a second real shipment.
        check(s.transact(l,Map.of(),Map.of("water_project_custody",5),Map.of(),Map.of("story_stage",DistrictCampaign.Stage.OPEN.ordinal(),"story_route",1,"water_project_serial",5,"water_project_phase",WaterCooperation.Phase.CARRYING.ordinal(),"water_project_grade",2,"water_project_due",9000)));
        check(find(board,l,"Deuda bajo el asfalto",6300).state()==WorkBoard.State.RESERVED&&find(board,l,"Deuda bajo el asfalto",6300).destination()==WATER);
        check(s.transact(l,Map.of(),Map.of(),Map.of(),Map.of("water_project_phase",WaterCooperation.Phase.INSPECTED.ordinal())));
        check(find(board,l,"Deuda bajo el asfalto",6400).destination()==FILTER);
        // A sealed shipment has priority over ordinary offers and routes to La Fosa.
        NightSupply ns=new NightSupply(s,e);int shipmentTick=12000;
        check(find(board,l,"Reparto a La Fosa",shipmentTick).state()!=WorkBoard.State.READY&&ns.quote(l,shipmentTick,20)==null);
        // Finish the previous custody fixture before accepting a separate lot.
        check(s.transact(l,Map.of("water_project_custody",5),Map.of("water_project_custody",0),Map.of(),Map.of("water_project_phase",WaterCooperation.Phase.DELIVERED.ordinal())));
        check(find(board,l,"Reparto a La Fosa",shipmentTick).state()==WorkBoard.State.READY);
        check(ns.pickup(l,ns.quote(l,shipmentTick,20),shipmentTick,20));
        var shipment=find(board,l,"Reparto a La Fosa",shipmentTick+1);
        check(shipment.state()==WorkBoard.State.RESERVED&&shipment.destination()==NIGHT_RECEIVER);
        check(e.deliveryOffer(l,20)==0&&!e.ordinaryAvailable(l,20));
        check(ns.release(l,ns.custody(l)));
        UUID cook=UUID.randomUUID(),trader=UUID.randomUUID(),chemist=UUID.randomUUID();
        resident(s,e,cook,COOK);resident(s,e,trader,TRADER);resident(s,e,chemist,CHEMIST);
        check(find(board,cook,"Consignar al comedor central",6000).destination()==FOSA_PREP);
        check(find(board,cook,"Encargo de cocina",6000).destination()==IVO);
        check(find(board,m,"Montaje de kit",6000).destination()==TARO);
        check(find(board,chemist,"Conversión química",6000).destination()==CHEMICAL);
        for(UUID p:List.of(m,l,doc,cook,trader,chemist)){
            var labels=board.entries(p,6000,20).stream().map(WorkBoard.Entry::label).toList();
            check(labels.contains("Montaje de kit")==p.equals(m));
            check(labels.contains("Encargo de cocina")==p.equals(cook));
            check(labels.contains("Conversión química")==p.equals(chemist));
            check(labels.stream().anyMatch(x->x.startsWith("Pedido · "))==p.equals(trader));
        }
        byte[] before=Files.readAllBytes(file);
        for(UUID p:List.of(m,l,doc))for(int tick:List.of(6000,10000,18000)){
            var entries=board.entries(p,tick,20);check(entries.size()<=36&&entries.stream().map(WorkBoard.Entry::label).distinct().count()==entries.size());
        }
        check(Arrays.equals(before,Files.readAllBytes(file)));
        Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_WORK_BOARD_PASS checks="+checks);
    }
}
