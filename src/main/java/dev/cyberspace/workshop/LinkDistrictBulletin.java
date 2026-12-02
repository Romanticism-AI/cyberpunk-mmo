package dev.cyberspace.workshop;

/** Public safety feed derived from the faction simulation, not a new incident generator. */
final class LinkDistrictBulletin {
    record Bulletin(String key,String title,String body,boolean alert){
        LinkInboxData.Notice notice(){return new LinkInboxData.Notice(LinkInboxData.Channel.DISTRICT_BULLETIN,key,"Red del distrito",body);}
        LinkPhoneView.Row row(){return new LinkPhoneView.Row("district",key,title,alert?"Aviso público":"Estado del distrito",body,false,false,"");}
    }
    static Bulletin current(DistrictFactions.State state,long now){
        if(!state.enabled)return new Bulletin("disabled","Red del distrito","Servicio de seguridad no activo.",false);
        if(state.unfinished>=0&&state.incidentId>0)
            return new Bulletin("incident:"+state.incidentId+":open","Incidente en curso",
                "Se ha registrado un altercado en el distrito. Evita las zonas de enfrentamiento y utiliza los refugios habilitados.",true);
        var last=state.history.peekLast();
        if(last!=null&&now>=last.end()&&now-last.end()<=1200)
            return new Bulletin("incident:"+last.id()+":closed","Incidente finalizado",
                "El enfrentamiento registrado ha finalizado. Mantén precaución: esto no garantiza que toda la zona sea segura.",true);
        return new Bulletin("normal","Red del distrito","No hay incidentes activos registrados. Sigue las indicaciones locales.",false);
    }
}
