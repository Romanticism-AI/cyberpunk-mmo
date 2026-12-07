package dev.cyberspace.workshop;

import java.util.*;
import net.minecraft.nbt.CompoundTag;

/** Four independent, rank-earned points per profession; no RPG or currency conversion. */
final class ProfessionalTalents {
    enum Node {
        RECOVERY_SPEED("RECOVERY",2,"Clasificación ágil","Extracción profesional: -3 ticks."),
        RECOVERY_STUDY("RECOVERY",2,"Identificación de residuos","+1 XP por extracción profesional."),
        RECOVERY_PRECISION("RECOVERY",4,"Despiece experto","Extracción profesional: -6 ticks en total.",RECOVERY_SPEED,RECOVERY_STUDY),
        RECOVERY_MASTER("RECOVERY",5,"Maestro recuperador","+3 XP por extracción en total.",RECOVERY_PRECISION),
        LOGISTICS_LOAD("LOGISTICS",2,"Carga compacta","+1 unidad de capacidad en reservas nuevas."),
        LOGISTICS_STUDY("LOGISTICS",2,"Control de entregas","+2 XP por entrega de carga completada."),
        LOGISTICS_MASTER_LOAD("LOGISTICS",4,"Estiba avanzada","+2 unidades de capacidad en total.",LOGISTICS_LOAD,LOGISTICS_STUDY),
        LOGISTICS_MASTER("LOGISTICS",5,"Ruta profesional","+4 XP por entrega en total.",LOGISTICS_MASTER_LOAD),
        MECHANIC_SPEED("MECHANIC",2,"Preparación del banco","Encargos de kits: 15% menos tiempo."),
        MECHANIC_STUDY("MECHANIC",2,"Control de calidad","+3 XP por kit completado."),
        MECHANIC_PRECISION("MECHANIC",4,"Banco profesional","Encargos de kits: 25% menos tiempo en total.",MECHANIC_SPEED,MECHANIC_STUDY),
        MECHANIC_MASTER("MECHANIC",5,"Maestro de taller","+5 XP por kit en total.",MECHANIC_PRECISION),
        COOK_SPEED("COOK",2,"Puesta a punto","Encargos de cocina: 20% menos tiempo."),
        COOK_SUPPLY("COOK",2,"Selección de proteína","Habilita encargos de pizza con proteína y harina cuando hay demanda."),
        COOK_PRECISION("COOK",4,"Cocina de turno","Encargos de cocina: 35% menos tiempo; habilita plato fresco.",COOK_SPEED,COOK_SUPPLY),
        COOK_MASTER("COOK",5,"Maestro del comedor","+3 XP por ración preparada en encargo.",COOK_PRECISION),
        CLINIC_STUDY("RIPPERDOC",2,"Registro clínico","+2 XP por tratamiento autorizado completado."),
        CLINIC_FEE("RIPPERDOC",2,"Confianza profesional","Comisión del operador: 25% del coste en vez de 20%."),
        CLINIC_PRECISION("RIPPERDOC",4,"Especialización clínica","Comisión del operador: 30% del coste en total.",CLINIC_STUDY,CLINIC_FEE),
        CLINIC_MASTER("RIPPERDOC",5,"Maestro clínico","+6 XP por tratamiento en total.",CLINIC_PRECISION),
        CHEMIST_SPEED("CHEMIST",2,"Preparación segura","Encargo Q01 y cultivos: 20% menos tiempo."),
        CHEMIST_SUPPLY("CHEMIST",2,"Mantenimiento de laboratorio","+2 XP por suministro pagado de mantenimiento."),
        CHEMIST_BATCH("CHEMIST",4,"Lote industrial","Dos celdas por encargo; 35% menos tiempo en Q01 y cultivos; +1 grano reforzado.",CHEMIST_SPEED,CHEMIST_SUPPLY),
        CHEMIST_MASTER("CHEMIST",5,"Control de calidad Q01","+5 XP por celda completada.",CHEMIST_BATCH),
        TRADER_STUDY("TRADER",2,"Evaluación de mercancías","+1 XP comercial por unidad de suministro original."),
        TRADER_MARGIN("TRADER",2,"Negociación mayorista","+1 crédito por entrega de tres o más unidades de suministro."),
        TRADER_BULK("TRADER",4,"Gestión de lotes","Habilita lotes de tres cuerpos, carnes o harinas.",TRADER_STUDY,TRADER_MARGIN),
        TRADER_MASTER("TRADER",5,"Red de proveedores","+2 créditos adicionales por lote de tres o más unidades.",TRADER_BULK);
        final WorkshopLedger.Profession profession;final int rank;final String label,description;final List<Node> needs;
        Node(String profession,int rank,String label,String description,Node... needs){this.profession=WorkshopLedger.Profession.valueOf(profession);this.rank=rank;this.label=label;this.description=description;this.needs=List.of(needs);}
        static Node parse(String id){try{return valueOf(id);}catch(RuntimeException e){return null;}}
    }
    private final Map<UUID,EnumSet<Node>> accounts=new HashMap<>();
    boolean has(UUID id,Node n){var set=accounts.get(id);return set!=null&&set.contains(n);}
    int points(WorkshopLedger l,UUID id,WorkshopLedger.Profession p){
        var set=accounts.get(id);long used=set==null?0:set.stream().filter(n->n.profession==p).count();
        return Math.max(0,l.profession(id,p).level()-1-(int)used);
    }
    String status(WorkshopLedger l,UUID id,Node n){
        if(!l.specialist(id,n.profession))return "LOCKED";
        if(has(id,n))return "OWNED";
        if(n.profession==WorkshopLedger.Profession.CHEMIST&&!l.alchemistTrained(id)||l.profession(id,n.profession).level()<n.rank||n.needs.stream().anyMatch(p->!has(id,p))||points(l,id,n.profession)==0)return "LOCKED";
        return "UNLOCK";
    }
    boolean unlock(WorkshopLedger l,UUID id,Node n){
        if(!l.mapBound()||n==null||!status(l,id,n).equals("UNLOCK"))return false;
        accounts.computeIfAbsent(id,k->EnumSet.noneOf(Node.class)).add(n);l.setDirty();return true;
    }
    int recoveryTicks(UUID id,int base){return Math.max(20,base-(has(id,Node.RECOVERY_PRECISION)?6:has(id,Node.RECOVERY_SPEED)?3:0));}
    int recoveryXp(UUID id){return has(id,Node.RECOVERY_MASTER)?3:has(id,Node.RECOVERY_STUDY)?1:0;}
    int cargoBonus(UUID id){return has(id,Node.LOGISTICS_MASTER_LOAD)?2:has(id,Node.LOGISTICS_LOAD)?1:0;}
    int deliveryXp(UUID id){return has(id,Node.LOGISTICS_MASTER)?4:has(id,Node.LOGISTICS_STUDY)?2:0;}
    int mechanicTicks(UUID id,int base){return Math.max(20,(int)Math.ceil(base*(has(id,Node.MECHANIC_PRECISION)?.75:has(id,Node.MECHANIC_SPEED)?.85:1)));}
    int mechanicXp(UUID id){return has(id,Node.MECHANIC_MASTER)?5:has(id,Node.MECHANIC_STUDY)?3:0;}
    int cookTicks(UUID id,int base){return Math.max(20,(int)Math.ceil(base*(has(id,Node.COOK_PRECISION)?.65:has(id,Node.COOK_SPEED)?.8:1)));}
    int cookXp(UUID id){return has(id,Node.COOK_MASTER)?3:0;}
    int clinicFee(UUID id,int cost){return (int)((long)cost*(has(id,Node.CLINIC_PRECISION)?30:has(id,Node.CLINIC_FEE)?25:20)/100);}
    int clinicXp(UUID id){return has(id,Node.CLINIC_MASTER)?6:has(id,Node.CLINIC_STUDY)?2:0;}
    int chemistTicks(UUID id,int base){return Math.max(20,(int)Math.ceil(base*(has(id,Node.CHEMIST_BATCH)?.65:has(id,Node.CHEMIST_SPEED)?.8:1)));}
    int chemistXp(UUID id){return has(id,Node.CHEMIST_MASTER)?5:0;}
    int traderXp(UUID id,int units){return units*(has(id,Node.TRADER_STUDY)?2:1);}
    int traderMargin(UUID id,int units){return units<3?0:has(id,Node.TRADER_MASTER)?3:has(id,Node.TRADER_MARGIN)?1:0;}
    boolean traderBulk(UUID id){return has(id,Node.TRADER_BULK);}
    CompoundTag save(){var root=new CompoundTag();accounts.forEach((id,set)->{var row=new CompoundTag();for(var n:set)row.putBoolean(n.name(),true);root.put(id.toString(),row);});return root;}
    void load(WorkshopLedger l,CompoundTag root){
        accounts.clear();
        for(String key:root.getAllKeys())try{
            UUID id=UUID.fromString(key);var row=root.getCompound(key);
            for(var n:Node.values())if(row.getBoolean(n.name())&&status(l,id,n).equals("UNLOCK"))accounts.computeIfAbsent(id,k->EnumSet.noneOf(Node.class)).add(n);
        }catch(IllegalArgumentException ignored){}
    }
}
