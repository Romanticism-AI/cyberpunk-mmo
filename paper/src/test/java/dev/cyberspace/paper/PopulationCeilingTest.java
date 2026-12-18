package dev.cyberspace.paper;
/** Boundary diagnosis, not a capacity promise. Reuses the same physical
 * resource sites without grants or expansion. Existing transaction and stock
 * conservation checks in PopulationPressureTest remain active. */
public final class PopulationCeilingTest{
    public static void main(String[] args)throws Exception{
        var diagnostic=PopulationPressureTest.run(36,true,4);
        System.out.println("ND_PAPER_POPULATION_CEILING "+diagnostic);
        if(diagnostic.people()!=36||diagnostic.marketIncome()<=0||diagnostic.produced()<=0)
            throw new AssertionError("diagnostic not exercised");
        System.out.println("ND_PAPER_POPULATION_CEILING_PASS checks="+PopulationPressureTest.checks);
    }
}
