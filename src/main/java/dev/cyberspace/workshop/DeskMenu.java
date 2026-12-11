package dev.cyberspace.workshop;

/** Presentation-only classification of existing server action IDs.
 * Never authorizes an action or changes the financial quote. */
public final class DeskMenu {
    private DeskMenu(){}
    public static boolean accepts(String filter,String id){
        if(filter==null||id==null)return false;
        return switch(filter){
            case "all"->true;
            case "pm_sales"->id.startsWith("pm_list_")||id.equals("pm_reclaim");
            case "pm_requests"->id.startsWith("pm_order_")||id.equals("pm_cancel");
            case "pm_fill"->id.startsWith("pm_fill_");
            case "pm_purchases"->id.startsWith("pm_buy_")||id.equals("pm_claim");
            case "buy"->id.startsWith("buy_")||id.startsWith("lotbuy_")||id.equals("water_buy")
                ||id.equals("water_relief")||id.equals("farm_kit")||id.equals("farm_refill")||id.equals("bat_meal_buy");
            case "sell"->id.startsWith("sell_")||id.startsWith("fertilizer_sell_")||id.startsWith("protein_sell_")
                ||id.startsWith("rat_carcass_sell")||id.startsWith("sewer_meat_sell")||id.startsWith("flour_sell")
                ||id.equals("substrate_sell")||id.equals("civic_serum")||id.equals("fresh_produce_sell")||id.equals("bat_carcass_sell")||id.equals("bat_meat_sell");
            case "combat"->id.startsWith("intervention_");
            case "uniform"->id.startsWith("uniform_")||id.startsWith("focus_");
            case "factions"->id.startsWith("faction_");
            case "mechanic"->id.startsWith("mechanic_")||id.startsWith("tool_")||id.startsWith("repair_tool_");
            case "cook"->id.equals("food_info")||id.equals("knife_make")||id.equals("rat_butcher")||id.equals("rat_skewer")
                ||id.equals("bat_butcher")||id.equals("bat_cook")||id.startsWith("cook_");
            case "equipment"->id.equals("open_equipment");
            case "jobs"->id.startsWith("procure_")||id.startsWith("story_")||id.startsWith("welcome_")||id.equals("next_objective")||id.equals("opportunity_board")||id.startsWith("transport_")||id.startsWith("supply_")||id.startsWith("market_")
                ||id.startsWith("incident_")||id.startsWith("hunt_")||id.startsWith("community_")||id.startsWith("cook_");
            default->false;
        };
    }
}
