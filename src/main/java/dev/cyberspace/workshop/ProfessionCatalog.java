package dev.cyberspace.workshop;

/** Design catalogue. Only live professions may award XP or issue rewards. IDs are stable save keys. */
public final class ProfessionCatalog {
    public enum Job {
        RECOVERY("Recolector","Recoger residuos, clasificar componentes y limpiar zonas por encargo","reclaimer_rig","arm_r2",true),
        LOGISTICS("Repartidor","Transportar lotes y abastecer establecimientos","courier_coat","leg_r2",true),
        TRADER("Comerciante","Pedidos mayoristas y ventas por demanda","market_vest","cortex_civil",false),
        MECHANIC("Mecánico","Fabricar kits por encargo del taller; futuras reparaciones","mechanic_apron","hands_scrap",true),
        RIPPERDOC("Matasanos","Diagnosticar, fabricar e instalar implantes a terceros","trauma_response","eye_trauma",false),
        CHEMIST("Químico","Procesar reactivos y fabricar consumibles","chem_lab_coat","circulatory_chem",false),
        COOK("Cocinero","Preparar raciones y atender pedidos de alimentos","canteen_apron","circulatory_civil",false),
        FIXER("Fixer","Coordinar contratos reales y cobrar comisión por éxito","fixer_coat","cortex_mil",false),
        SECURITY("Operador de seguridad","Proteger civiles, escoltar cargamentos y responder a incidentes","militech_vest","nervous_mil",false);
        final String label,activity,outfit,implant; final boolean live;
        public String label(){return label;} public String activity(){return activity;}
        public String outfit(){return outfit;} public String implant(){return implant;} public boolean live(){return live;}
        Job(String label,String activity,String outfit,String implant,boolean live){this.label=label;this.activity=activity;this.outfit=outfit;this.implant=implant;this.live=live;}
    }
    public static String rank(int level){return switch(level){case 1->"Aprendiz";case 2->"Operario";case 3->"Especialista";case 4->"Experto";case 5->"Veterano";default->throw new IllegalArgumentException("Rank");};}
    public static int cargoLimit(int level){return level>=5?6:level>=3?5:4;}
    static Job requiredForImplant(String id){for(var j:Job.values())if(j.live&&j.implant.equals(id))return j;return null;}
    private ProfessionCatalog(){}
}
