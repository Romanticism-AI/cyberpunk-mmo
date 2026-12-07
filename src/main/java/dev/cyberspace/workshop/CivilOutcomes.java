package dev.cyberspace.workshop;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;

/** Latest non-completion civil contract result per owner. Actual paid work remains in receipts. */
final class CivilOutcomes {
    enum Kind {
        COOK("Ivo","Preparación de raciones"), HUNT("Ivo","Abastecimiento U01"), COMMUNITY("Ivo","Abastecimiento comunitario"), CHEMIST("Dra. Selene Voss","Preparación Q01"), SUPPLY("Mara","Suministros de emergencia"), SUPPLY_WORKSHOP("Taro","Suministros del taller"), MECHANIC("Taro","Fabricación profesional"),
        MARKET("Nela","Limpieza comercial"), INCIDENT("Mara","Limpieza de incidente");
        final String sender,label;
        Kind(String sender,String label){this.sender=sender;this.label=label;}
    }
    enum Reason { CANCELLED, EXPIRED }
    record Outcome(UUID event,Kind kind,Reason reason,long tick,int paid){
        Outcome{if(event==null||kind==null||reason==null||tick<0||paid<0||paid>1000)throw new IllegalArgumentException("Invalid outcome");}
        LinkInboxData.Notice notice(){return new LinkInboxData.Notice(LinkInboxData.Channel.CIVIL_RESULT,event.toString(),kind.sender,
            kind.label+": "+(reason==Reason.EXPIRED?"venció el plazo.":"cancelación confirmada.")+
            (paid>0?" Trabajo parcial liquidado: "+paid+" cr.":" Sin pago por finalización.")+" No se concede bonus por completar.");}
    }
    private final Map<UUID,Outcome> rows=new HashMap<>();
    void put(UUID id,Kind kind,Reason reason,long tick,int paid){rows.put(id,new Outcome(UUID.randomUUID(),kind,reason,tick,paid));}
    Outcome get(UUID id){return rows.get(id);}
    CompoundTag save(){
        var root=new CompoundTag();
        rows.forEach((id,o)->{var row=new CompoundTag();row.putUUID("Event",o.event());row.putString("Kind",o.kind().name());row.putString("Reason",o.reason().name());row.putLong("Tick",o.tick());row.putInt("Paid",o.paid());root.put(id.toString(),row);});
        return root;
    }
    void load(CompoundTag root,long now){
        rows.clear();for(String key:root.getAllKeys())try{
            var row=root.getCompound(key);var outcome=new Outcome(row.getUUID("Event"),Kind.valueOf(row.getString("Kind")),Reason.valueOf(row.getString("Reason")),row.getLong("Tick"),row.getInt("Paid"));
            if(outcome.tick()<=now)rows.put(UUID.fromString(key),outcome);
        }catch(IllegalArgumentException malformed){/* skip invalid nonfinancial journal row */}
    }
}
