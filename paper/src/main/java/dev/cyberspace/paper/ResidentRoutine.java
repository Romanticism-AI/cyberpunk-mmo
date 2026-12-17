package dev.cyberspace.paper;

import java.util.*;

/** Original district coordinates; pure schedules independent of Bukkit. */
public final class ResidentRoutine {
    public record Point(int x,int y,int z){}
    public enum Role {
        MARA("Mara","mara",11,65,71,48,65,70),
        NELA("Nela","market",19,65,73,42,65,76),
        IVO("Ivo","food",23,65,73,54,65,76),
        TARO("Taro","workshop",15,65,73,43,65,111),
        VERA("Vera","housing",19,65,71,15,65,81),
        CLINIC("C01 · Matasanos","clinic",41,65,86,40,65,83),
        SIMA("Sima","",7,65,73,78,65,113),
        LIO("Lio","",7,65,71,74,65,113),
        ROOK("Rook","",11,65,73,48,65,109),
        ADA("Ada","",23,65,71,45,65,111),
        INES("Inés","",8,70,50,14,70,56),
        RUI("Rui","",23,70,50,17,70,56),
        NIKA("Nika","",38,70,50,44,70,56),
        DANTE("Dante","",53,70,50,47,70,56),
        GUARD_NORTH("Militech · Control Norte","",48,65,8,48,65,8),
        GUARD_SOUTH("Militech · Control Sur","",48,65,215,48,65,215),
        GUARD_EAST("Militech · Control Este","",182,65,144,182,65,144),
        GUARD_WEST("Militech · Control Oeste","",-49,65,96,-49,65,96),
        BRONCE("Baltasar «Bronce» Kade","salvage",69,65,74,82,65,109),
        DRAZIC("Mikael Drazic","",74,65,74,77,65,88),
        COBRE("Yara «Cobre» Sokol","",79,65,74,80,65,96),
        TIZA("Tessa «Tiza» Volkov","",84,65,74,79,65,88),
        SELENE("Dra. Selene Voss","chemical",7,65,112,24,65,117),
        MORROW("Silas Morrow","",12,65,112,17,65,103),
        AGUJA("Nadia «Aguja» Krail","",17,65,112,15,65,96),
        VELO("Elias «Velo» Korr","",22,65,112,19,65,103),
        TRAUMA("Trauma Team · Operador C02","",55,65,83,55,65,83),
        WATER_CLERK("Edda Vale","event:WATER",66,65,27,49,65,27),
        DISPATCHER("Kellan Moss","event:INDUSTRY",107,65,166,86,65,159),
        NIGHT_COOK("Juno Sable","event:FOOD",-34,65,77,-13,65,74),
        CUSTOMS_CLERK("Oren Pike","waterproject:depot",175,65,129,138,65,129);
        public final String label,page;
        public final Point home,work;
        public boolean faction(){return ordinal()>=BRONCE.ordinal()&&ordinal()<=VELO.ordinal();}
        public boolean guard(){return name().startsWith("GUARD_");}
        public boolean operator(){return ordinal()>=WATER_CLERK.ordinal();}
        Role(String label,String page,int hx,int hy,int hz,int wx,int wy,int wz){
            this.label=label;this.page=page;home=new Point(hx,hy,hz);work=new Point(wx,wy,wz);
        }
    }
    public static final Point ROOK_MARKET=new Point(43,65,77),ROOK_WORKSHOP=new Point(48,65,109);
    public record Plan(Point destination,String activity,boolean service){}
    private ResidentRoutine(){}
    public static Role operator(UrbanServices.Kind kind){return switch(kind){case WATER->Role.WATER_CLERK;case INDUSTRY->Role.DISPATCHER;case FOOD->Role.NIGHT_COOK;};}
    private static Plan operatorPlan(Role r,int t){
        int start=switch(r){case WATER_CLERK,CUSTOMS_CLERK->6000;case DISPATCHER->12000;case NIGHT_COOK->18000;default->throw new IllegalArgumentException("Operator");};
        int end=switch(r){case WATER_CLERK->10000;case DISPATCHER->17000;case NIGHT_COOK->23000;case CUSTOMS_CLERK->18000;default->throw new IllegalArgumentException("Operator");};
        String task=switch(r){case WATER_CLERK->"Recepción de agua";case DISPATCHER->"Clasificar repuestos";case NIGHT_COOK->"Recepción de caza y cocina de emergencia";case CUSTOMS_CLERK->"Custodia de manifiestos";default->throw new IllegalArgumentException("Operator");};
        if(t>=start&&t<end)return new Plan(r.work,task,true);
        if(t>=start-1200&&t<start)return new Plan(r.work,"Preparar apertura",false);
        if(t>=end&&t<Math.min(24000,end+600))return new Plan(r.work,"Cerrar inventario",false);
        return new Plan(r.home,"Descanso",false);
    }
    public static Role service(String page){return Arrays.stream(Role.values()).filter(r->!r.page.isEmpty()&&r.page.equals(page)).findFirst().orElse(null);}
    public static Plan plan(Role r,int tick,boolean cargo,boolean demand){
        if(tick<0)throw new IllegalArgumentException("clock");
        int t=tick%24000;
        boolean shift=t>=6000&&t<18000;
        if(r.operator())return operatorPlan(r,t);
        if(r==Role.TRAUMA)return new Plan(r.work,"Triaje permanente",false);
        if(r.guard())return new Plan(r.work,"Control de perímetro · acceso cerrado",false);
        if(r==Role.ROOK&&cargo)return new Plan(shift?ROOK_MARKET:ROOK_WORKSHOP,shift?"Entregar kit reservado":"Devolver mercancía",false);
        if(!shift)return new Plan(r.home,"Descanso",false);
        if(r==Role.ROOK)return new Plan(ROOK_WORKSHOP,demand?"Recoger kit":"Esperar carga",false);
        if(r==Role.ADA)return new Plan(t<12000?r.work:new Point(50,65,109),t<12000?"Revisar insumos":"Preparar despachos",false);
        if(r.faction())return new Plan(r.work,r==Role.BRONCE?"Fundición":r==Role.SELENE?"Laboratorio":"Vigilar territorio",!r.page.isEmpty());
        if(r.ordinal()>=Role.INES.ordinal())return new Plan(r.work,"Zona común",false);
        if(r==Role.LIO||r==Role.SIMA)return new Plan(r.work,"Inspeccionar recuperación",false);
        return new Plan(r.work,switch(r){case MARA->"Encargos";case NELA->"Comercio";case IVO->"Comedor";case TARO->"Taller";case VERA->"Recepción";case CLINIC->"Clínica";default->"Turno";},true);
    }
}
