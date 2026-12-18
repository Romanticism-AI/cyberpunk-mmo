package dev.cyberspace.paper;
/** Reproducible 36-account economic pressure boundary with shared real
 * resource sites. This guards the observed recovery, not live capacity. 
 * PopulationPressureTest also verifies conserved food, stock and withdrawals. */
public final class PopulationCeilingTest{
    public static void main(String[] args)throws Exception{
        var diagnostic=PopulationPressureTest.run(36,true,4);
        System.out.println("ND_PAPER_POPULATION_CEILING "+diagnostic);
        PopulationPressureTest.check(diagnostic.people()==36&&diagnostic.marketIncome()>0&&diagnostic.produced()>0);
        // Preserve substantial improvement over the previous exhausted-site
        // diagnostic (422 food and 317 water misses, both need floors zero).
        // Headroom allows recipe, pricing and job scheduling adjustments.
        PopulationPressureTest.check(diagnostic.foodMisses()<=130&&diagnostic.waterMisses()<=50);
        PopulationPressureTest.check(diagnostic.foodNoStock()<=60&&diagnostic.noDraw()<=15);
        PopulationPressureTest.check(diagnostic.minHunger()>=7&&diagnostic.minThirst()>=5);
        // The new infrastructure must actually be worked and stocked rather
        // than bypassed via implicit account-count resources or wallet grants.
        PopulationPressureTest.check(diagnostic.southDraws()>0&&diagnostic.southBatches()>0&&diagnostic.southScreens()>0);
        PopulationPressureTest.check(diagnostic.southDraws()<=diagnostic.southBatches()*SouthIntake.BATCH);
        PopulationPressureTest.check(diagnostic.annexRations()>0&&diagnostic.annexCrops()>0);
        PopulationPressureTest.check(diagnostic.coopDeliveries()>0&&diagnostic.coopDeliveries()<=4&&diagnostic.coopWages()==diagnostic.coopDeliveries()*FosaDispatch.COURIER_PAY);
        PopulationPressureTest.check(diagnostic.pumpRepairs()>=12&&diagnostic.freightRuns()==8);
        PopulationPressureTest.check(diagnostic.pumpOrders()>0&&diagnostic.pumpDeliveries()>0&&diagnostic.pumpBrokerWages()==diagnostic.pumpOrders()*PumpFreight.BROKER&&diagnostic.pumpCourierWages()==diagnostic.pumpDeliveries()*PumpFreight.COURIER);
        PopulationPressureTest.check(diagnostic.lockerLoads()>0&&diagnostic.lockerBrokered()>0&&diagnostic.lockerSales()>0&&diagnostic.lockerCommissions()>0&&diagnostic.offHoursFoodMisses()<=80);
        // Wallet poverty remains a separate unresolved balancing issue.
        PopulationPressureTest.check(diagnostic.poor()<=12);
        System.out.println("ND_PAPER_POPULATION_CEILING_PASS checks="+PopulationPressureTest.checks);
    }
}
