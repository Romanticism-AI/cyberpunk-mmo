package dev.cyberspace.paper;
import java.util.*;
import java.io.IOException;
import static dev.cyberspace.paper.ResidentEconomy.Career.*;

/** Rank-earned choices independent of RPG points. Clinical tree remains canonical
 * in ClinicalSpecialization; no duplicate clinical budget. */
public final class ProfessionalSpecialization {
    public enum Node {
        RECOVERY_SPEED(RECOVERY,2,"Clasificación ágil","Extracción profesional -3 ticks"),
        RECOVERY_STUDY(RECOVERY,2,"Identificación de residuos","+4 XP nominal por extracción"),
        RECOVERY_PRECISION(RECOVERY,4,"Despiece experto","Extracción -6 ticks en total",RECOVERY_SPEED,RECOVERY_STUDY),
        RECOVERY_MASTER(RECOVERY,5,"Maestro recuperador","+12 XP nominal por extracción en total",RECOVERY_PRECISION),
        LOGISTICS_LOAD(LOGISTICS,2,"Carga compacta","+1 unidad de capacidad de reserva"),
        LOGISTICS_STUDY(LOGISTICS,2,"Control de entregas","+8 XP nominal por entrega"),
        LOGISTICS_MASTER_LOAD(LOGISTICS,4,"Estiba avanzada","+2 unidades de capacidad en total",LOGISTICS_LOAD,LOGISTICS_STUDY),
        LOGISTICS_MASTER(LOGISTICS,5,"Ruta profesional","+16 XP nominal por entrega en total",LOGISTICS_MASTER_LOAD),
        MECHANIC_SPEED(MECHANIC,2,"Preparación del banco","Encargo de kit -15% de tiempo"),
        MECHANIC_STUDY(MECHANIC,2,"Control de calidad","+12 XP nominal por kit"),
        MECHANIC_PRECISION(MECHANIC,4,"Banco profesional","Encargo de kit -25% de tiempo",MECHANIC_SPEED,MECHANIC_STUDY),
        MECHANIC_MASTER(MECHANIC,5,"Maestro de taller","+20 XP nominal por kit",MECHANIC_PRECISION),
        COOK_SPEED(COOK,2,"Puesta a punto","Encargos de cocina -20% de tiempo"),
        COOK_SUPPLY(COOK,2,"Selección de proteína","Despiece de murciélago +8 XP; encargo de pizza de proteína"),
        COOK_PRECISION(COOK,4,"Cocina de turno","Encargos -35%; preparar plato fresco por encargo",COOK_SPEED,COOK_SUPPLY),
        COOK_MASTER(COOK,5,"Maestro del comedor","+12 XP nominal por ración preparada",COOK_PRECISION),
        CHEMIST_SPEED(CHEMIST,2,"Preparación segura","Q01 y cultivos -20% de tiempo"),
        CHEMIST_SUPPLY(CHEMIST,2,"Mantenimiento de laboratorio","+8 XP nominal por suministro químico pagado"),
        CHEMIST_BATCH(CHEMIST,4,"Lote industrial","Hasta dos celdas; Q01 y cultivo -35%; +1 cosecha protegida",CHEMIST_SPEED,CHEMIST_SUPPLY),
        CHEMIST_MASTER(CHEMIST,5,"Control de calidad Q01","+20 XP nominal por celda",CHEMIST_BATCH),
        TRADER_STUDY(TRADER,2,"Evaluación de mercancías","+4 XP nominal por unidad original vendida"),
        TRADER_MARGIN(TRADER,2,"Negociación mayorista","+1 cr en suministro de tres unidades"),
        TRADER_BULK(TRADER,4,"Gestión de lotes","Venta de tres cuerpos de rata o harinas",TRADER_STUDY,TRADER_MARGIN),
        TRADER_MASTER(TRADER,5,"Red de proveedores","+3 cr en total por lote de tres",TRADER_BULK);
        public final ResidentEconomy.Career career;public final int rank;public final String label,description;public final List<Node> needs;
        Node(ResidentEconomy.Career c,int rank,String label,String description,Node... needs){career=c;this.rank=rank;this.label=label;this.description=description;this.needs=List.of(needs);}
        String key(){return "professional_perk_"+name();}
    }
    private final ResidentStore s;private final ResidentEconomy e;
    public ProfessionalSpecialization(ResidentStore s,ResidentEconomy e){this.s=s;this.e=e;}
    public boolean has(UUID p,Node n){return e.career(p)==n.career&&e.rank(p)>=n.rank&&s.get(p,n.key())==1&&n.needs.stream().allMatch(x->has(p,x));}
    public int points(UUID p){var career=e.career(p);return career==null||career==RIPPERDOC?0:Math.max(0,e.rank(p)-1-(int)Arrays.stream(Node.values()).filter(n->n.career==career&&s.get(p,n.key())==1).count());}
    public boolean canUnlock(UUID p,Node n){return n!=null&&e.intro(p)==ResidentEconomy.CLAIMED&&e.career(p)==n.career&&e.rank(p)>=n.rank&&s.get(p,n.key())==0&&points(p)>0&&n.needs.stream().allMatch(x->has(p,x))&&(n.career!=CHEMIST||s.get(p,"chemistry_training")==3&&s.get(p,"chemical_favors")==3);}
    public boolean unlock(UUID p,Node n)throws IOException{synchronized(s){return canUnlock(p,n)&&s.transact(p,Map.of(n.key(),0),Map.of(n.key(),1),Map.of(),Map.of());}}
    public int recoveryTicks(UUID p,int ticks){return Math.max(20,ticks-(has(p,Node.RECOVERY_PRECISION)?6:has(p,Node.RECOVERY_SPEED)?3:0));}
    public int recoveryXp(UUID p){return has(p,Node.RECOVERY_MASTER)?12:has(p,Node.RECOVERY_STUDY)?4:0;}
    public int cargoBonus(UUID p){return has(p,Node.LOGISTICS_MASTER_LOAD)?2:has(p,Node.LOGISTICS_LOAD)?1:0;}
    public int logisticsXp(UUID p){return has(p,Node.LOGISTICS_MASTER)?16:has(p,Node.LOGISTICS_STUDY)?8:0;}
    public int mechanicTicks(UUID p,int ticks){return Math.max(20,(int)Math.ceil(ticks*(has(p,Node.MECHANIC_PRECISION)?.75:has(p,Node.MECHANIC_SPEED)?.85:1)));}
    public int mechanicXp(UUID p){return has(p,Node.MECHANIC_MASTER)?20:has(p,Node.MECHANIC_STUDY)?12:0;}
    public int cookTicks(UUID p,int ticks){return Math.max(20,(int)Math.ceil(ticks*(has(p,Node.COOK_PRECISION)?.65:has(p,Node.COOK_SPEED)?.8:1)));}
    public int cookXp(UUID p,int portions){return has(p,Node.COOK_MASTER)?12*portions:0;}
    public int chemicalTicks(UUID p,int ticks){return Math.max(20,(int)Math.ceil(ticks*(has(p,Node.CHEMIST_BATCH)?.65:has(p,Node.CHEMIST_SPEED)?.8:1)));}
    public int chemicalXp(UUID p,int cells){return has(p,Node.CHEMIST_MASTER)?20*cells:0;}
    public int traderXp(UUID p,int units){return has(p,Node.TRADER_STUDY)?4*units:0;}
    public int traderMargin(UUID p,int units){return units<3?0:has(p,Node.TRADER_MASTER)?3:has(p,Node.TRADER_MARGIN)?1:0;}
}
