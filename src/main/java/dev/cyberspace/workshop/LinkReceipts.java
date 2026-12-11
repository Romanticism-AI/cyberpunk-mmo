package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

/** Bounded settlement journal, stored in the same SavedData as the authoritative economy. */
final class LinkReceipts {
    static final int LIMIT=48;
    enum Kind {
        SUPPLY("Mara","Suministros de emergencia recibidos. Buen trabajo."),
        SUPPLY_WORKSHOP("Taro","Suministros recibidos en el taller. Buen trabajo."),
        DELIVERY("Taro","La carga llegó al taller. Gracias por la entrega."),
        REGIONAL_IMPORT("Ciro","Lote de recuperación entregado en su barrio."),
        FOUNDRY_EXPORT("Bram","Exportación industrial certificada."),
        FOUNDRY_INPUT("Bram","Compra industrial local registrada.",false,false),
        FOUNDRY_PRODUCTION("Bram","Producción industrial almacenada."),
        MEAL_FREIGHT("Ivo","Reparto de comidas certificado."),
        PUMP_FREIGHT("Niko","Repuesto de Fundición recibido en bombeo."),
        GALLERY_WATER("Elena","Reserva hidráulica abastecida."),
        SORTING_MATERIALS("Vesta","Materiales de rehabilitación adquiridos."),
        SORTING_INSTALL("Vesta","Cámara de Clasificación rehabilitada."),
        SORTING_PROCESS("Nadir","Tratamiento de material T2 registrado."),
        SUBSTATION_PARTS("Arel","Calibradores adquiridos."),
        SUBSTATION_INSTALL("Arel","Subestación rehabilitada."),
        SUBSTATION_CERTIFY("Iria","Lote certificado y flete financiado."),
        SUBSTATION_FREIGHT("Rhea","Componentes certificados recibidos."),
        SUBSTATION_MAINTENANCE("Iria","Calibración eléctrica restaurada."),
        NEIGHBORHOOD_WATER("Red vecinal","Entrega de agua a barrio."),
        NEIGHBORHOOD_BUY("Red vecinal","Compra local de agua.",true,false),
        TRAUMA_FREIGHT("Nadia · Trauma Team","Suministros corporativos recibidos."),
        TRAUMA_PREP("Keira · Trauma Team","Preparación clínica corporativa."),
        TRAUMA_PATIENT("Trauma Team","Estabilización presencial.",true,false),
        TRIAGE_INSTALL("Amal","Sala de Triaje rehabilitada."),
        TRIAGE_FREIGHT("Soren","Suministros estériles recibidos."),
        TRIAGE_PATIENT("Soren","Atención clínica liquidada."),
        TRIAGE_MEDIC("Soren","Atención de triaje acreditada."),
        CUSTOMS_INSTALL("Belen","Depósito bajo custodia rehabilitado."),
        CUSTOMS_AUDIT("Dario","Consignación liberada."),
        WALKWAY_REPAIR("Tania","Tramo de paso vecinal reparado."),
        INCIDENT_REPLACEMENT("Militech","Reposición de existencias registrada.",false,false),
        NIGHT_PURCHASE("Risco","Consignación recibida en el pasaje."),
        NIGHT_FREIGHT("S02","Consignación nocturna entregada."),
        PLAYER_MARKET_BUY("Lonja","Compra de lote de otro jugador.",true,false),
        PLAYER_MARKET_SELL("Lonja","Tu lote se vendió a otro jugador.",false,true),
        PLAYER_ORDER_DEPOSIT("Lonja","Pedido financiado.",true,false),
        PLAYER_ORDER_READY("Lonja","Tu pedido está listo para recoger.",false,false),
        PLAYER_ORDER_REFUND("Lonja","Fondos del pedido devueltos.",false,false),
        MECHANIC("Taro","Los componentes están listos. Buen trabajo en el banco."),
        MARKET("Nela","El mercado quedó limpio. Gracias por tu ayuda."),
        MARKET_PROCUREMENT("Nela","Lote de abastecimiento comercial recibido."),
        URBAN_EVENT("Mara","Turno público liquidado."),
        UTILITY_REPAIR("Acueducto","Mantenimiento de bomba liquidado."),
        PUBLIC_WORKS("Obras públicas","Certificación de obra liquidada."),
        WORKS_DONATION("Obras públicas","Aporte voluntario de capital.",true,false),
        INCIDENT("Mara","La retirada de residuos está confirmada. Buen trabajo."),
        EQUIPMENT_SERVICE("Taro","Servicio de equipamiento entregado.",true,true),
        RETAIL_BUY("Nela","Compra en el mercado.",true,false),
        BACKPACK_BUY("Vera","Mochila adquirida en recepción.",true,false),
        RETAIL_SELL("Nela","Venta en el mercado.",false,false),
        WATER_TREATMENT("U02","Servicio de agua.",true,false),
        UTILITY_SUPPLY("U02","Insumo industrial recibido.",false,false),
        FOOD_BUY("Ivo","Compra de ración.",true,false),
        CIVIC_SERUM("Ivo","Nutriente recibido para el huerto vecinal.",false,false),
        FOOD_SELL("Ivo","Venta de ración.",false,false),
        HOUSING_RENT("Vera","Asignación de vivienda.",true,false),
        CLINIC_PRODUCTION("Iris · C01","Implante básico fabricado para la clínica."),
        CLINIC_INSTALL("Clínica","Instalación clínica.",true,false),
        CLINIC_REMOVE("Clínica","Retirada clínica.",true,false),
        CLINIC_SERVICE("Clínica","Comisión por tratamiento autorizado.",false,false),
        COOK("Ivo","Pedido de cocina completado."),
        HUNT("Ivo","Abastecimiento de U01 completado."),
        COMMUNITY_FOOD("Ivo","Abastecimiento comunitario completado."),
        FACTION_LICENSE("Organización","Permiso temporal de recuperación.",true,false),
        CHEMICAL_ORGANIC("Dra. Selene Voss","Suministro orgánico Q01 registrado.",false,false),
        CHEMICAL_WORK("Dra. Selene Voss","Pedido Q01 completado."), CHEMICAL_SUPPLY("Dra. Selene Voss","Suministro de mantenimiento Q01.",false,false),
        CHEMICAL_BUY("Quimiobarones","Compra en Q01.",true,false),
        SALVAGE_BUY("Chatarreros","Compra en S02.",true,false), SALVAGE_SELL("Chatarreros","Entrega de material en S02.",false,false),
        MARKET_PARTIAL("Nela","Liquidación parcial de limpieza.",false,false),
        INCIDENT_PARTIAL("Mara","Liquidación parcial de retirada.",false,false);
        boolean debit(){return debit;}
        boolean notifies(){return notify;}
        final String sender,text;private final boolean debit,notify;
        Kind(String sender,String text){this(sender,text,false,true);}
        Kind(String sender,String text,boolean debit,boolean notify){this.sender=sender;this.text=text;this.debit=debit;this.notify=notify;}
    }
    record Receipt(UUID id,Kind kind,int credits,long tick,String detail){
        Receipt {
            if(id==null||kind==null||credits<0||tick<0||detail==null||detail.length()>100)throw new IllegalArgumentException("Invalid receipt");
        }
        LinkInboxData.Notice notice(){
            return new LinkInboxData.Notice(LinkInboxData.Channel.RECEIPT,id.toString(),kind.sender,
                    kind.text+(detail.isEmpty()?"":" "+detail+".")+(kind==Kind.PLAYER_ORDER_READY?"":(kind.debit()?" Cargo confirmado: ":" Pago confirmado: ")+credits+" cr."));
        }
    }
    private final Map<UUID,ArrayList<Receipt>> rows=new HashMap<>();
    List<Receipt> forPlayer(UUID player){
        var list=rows.get(player);return list==null?List.of():List.copyOf(list);
    }
    void add(UUID player,Kind kind,int credits,long tick){add(player,kind,credits,tick,"");}
    void add(UUID player,Kind kind,int credits,long tick,String detail){
        var list=rows.computeIfAbsent(player,ignored->new ArrayList<>());
        list.add(new Receipt(UUID.randomUUID(),kind,credits,tick,detail));
        if(list.size()>LIMIT)list.removeFirst();
    }
    CompoundTag save(){
        var root=new CompoundTag();
        rows.forEach((id,list)->{
            var entries=new ListTag();
            for(var receipt:list){
                var row=new CompoundTag();row.putUUID("Id",receipt.id());row.putString("Kind",receipt.kind().name());
                row.putInt("Credits",receipt.credits());row.putLong("Tick",receipt.tick());row.putString("Detail",receipt.detail());entries.add(row);
            }
            root.put(id.toString(),entries);
        });
        return root;
    }
    void load(CompoundTag root,long now){
        rows.clear();
        for(String key:root.getAllKeys()){
            UUID player;try{player=UUID.fromString(key);}catch(IllegalArgumentException ex){continue;}
            var entries=root.getList(key,10);var list=new ArrayList<Receipt>();
            for(int i=Math.max(0,entries.size()-LIMIT);i<entries.size();i++){
                var row=entries.getCompound(i);
                try{
                    var receipt=new Receipt(row.getUUID("Id"),Kind.valueOf(row.getString("Kind")),row.getInt("Credits"),row.getLong("Tick"),row.getString("Detail"));
                    if(receipt.tick()<=now&&list.stream().noneMatch(old->old.id().equals(receipt.id())))list.add(receipt);
                }catch(IllegalArgumentException ex){/* discard malformed row */}
            }
            if(!list.isEmpty())rows.put(player,list);
        }
    }
}
