package dev.cyberspace.paper;
/** Alternate player scheduling choice, not the established survival pass.
 * This explicitly measures the 45-second handoff, while the original pressure
 * scenario retains its independent need-floor/food dispatch regressions. */
public final class EarlyNightReceiptPressureTest{
    public static void main(String[] args)throws Exception{
        var result=PopulationPressureTest.run(36,true,4,true);
        System.out.println("ND_PAPER_EARLY_RECEIPT_DIAGNOSTIC "+result);
        PopulationPressureTest.check(result.people()==36&&result.earlyNightDeliveries()>0&&result.earlyNightDeliveries()<=result.nightDeliveries()&&result.nightDeliveries()<=4);
        PopulationPressureTest.check(result.marketIncome()>0&&result.pumpDeliveries()>0&&result.lockerSales()>0);
        // The run validates exact stock/escrow conservation at every
        // simulated settlement. Its needs and occupational cash remain
        // reported diagnostics; they must not be advertised as readiness.
        System.out.println("ND_PAPER_EARLY_RECEIPT_CONSERVATION_PASS checks="+PopulationPressureTest.checks);
    }
}
