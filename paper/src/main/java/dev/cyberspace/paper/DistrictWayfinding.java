package dev.cyberspace.paper;

/** Authored public landmarks and floor transition guidance. Bearings are
 * straight-line hints, never a claim of collision-free route or shortest path. */
final class DistrictWayfinding {
    record Point(int x,int y,int z){}
    enum Destination {
        CROSSROADS("Central Crossroads",48,65,96),
        MARA("Mara · encargos",48,65,70),
        NELA("Nela · mercado",42,65,76),
        NIGHT_LOCKER("Mercado · máquina nocturna",37,65,74),
        IVO("Ivo · comedor",54,65,76),
        TARO("Taro · taller",43,65,111),
        VERA("Vera · viviendas",15,65,81),
        CLINIC("C01 · Matasanos",40,65,83),
        TRAUMA("C02 · Trauma Team",55,65,83),
        FOSA("La Fosa", -30,65,96),
        FOSA_GROW("La Fosa · Cooperativa hidropónica",-9,65,54),
        FOSA_PREP("La Fosa · Cocina cooperativa",-10,65,58),
        AGUJAS("Las Agujas",48,65,16),
        DRENAJE("Drenaje Sur",48,65,184),
        SOUTH_INTAKE("Drenaje · Captación de escorrentía",20,65,200),
        ADUANA("Aduana Este",156,65,144),
        WATER("Blue Line Water Office",50,65,26),
        INDUSTRY("Foundry Dispatch",85,65,159),
        FOOD("The Night Kitchen",-12,65,73),
        NIGHT_RECEIVER("La Fosa · depósito municipal",-11,65,73),
        STARTER_SALVAGE("Recuperación · chatarra T1",74,65,113),
        SEWER("Entrada U01",90,65,121),
        FILTER("U02 · Biofiltro",74,58,121),
        LAB("U02 · Laboratorio",76,58,119),
        MILL("U02 · Molino",80,58,121),
        SALVAGE("S02 · Bronce",82,65,109),
        CHEMICAL("Q01 · Selene",24,65,117),
        GARDEN("Huerto vecinal",59,65,77),
        MARKET_WASTE("Contenedor comercial",36,65,80),
        INCIDENT_WASTE("Contenedor municipal",33,65,102),
        WATER_DEPOT("Aduana · depósito del biofiltro",139,65,128),
        WATER_ARCHIVE("Blue Line · archivo",46,70,27),
        WATER_CONTROL("Blue Line · control",46,75,27),
        BLACKWATER("Blackwater · contención",88,50,116),
        BLACKWATER_CONTROL("Blackwater · depurador",120,50,118),
        RELAY_EXCHANGE("Relay Commons · Exchange",106,65,38),
        RELAY_SWITCH("Relay Commons · Switch Cabin",120,65,40),
        RELAY_ANTENNA("Relay Commons · Antenna",95,80,54),
        RELAY_BOARD("Relay Commons · Dispatch Board",106,65,54);
        final String label;final Point point;
        Destination(String label,int x,int y,int z){this.label=label;point=new Point(x,y,z);}
    }
    record Hint(Point point,String instruction,boolean arrival,int metres,String bearing){}
    private static final Point SURFACE=new Point(90,65,121),SEWER=new Point(90,58,121);
    static Hint hint(Destination target,double x,double y,double z){
        Point next=target.point;String instruction=target.label;boolean finalLeg=true;
        double shaft=Math.hypot(x-90.5,z-121.5);
        boolean blueLine=x>=38&&x<56&&z>=24&&z<31;
        if(y>=64&&target.point.y>=70&&target.point.x==46&&target.point.z==27&&Math.abs(y-target.point.y)>1){
            next=blueLine?new Point(39,(Math.hypot(x-39.5,z-25.5)<=2?target.point.y:(int)y),25):new Point(46,65,31);instruction="Blue Line · escalera interior";finalLeg=false;
        }else if(blueLine&&y>=69&&target.point.y<69){next=new Point(39,Math.hypot(x-39.5,z-25.5)<=2?65:(int)y,25);instruction="Blue Line · baja a recepción";finalLeg=false;}
        else if(y<57&&target.point.y>=57){next=SEWER;instruction=shaft<=3?"Sube por la escalera a U01":"Regresa a la escalera profunda";finalLeg=false;}
        else if(y>=57&&y<64&&target.point.y<57){next=new Point(90,shaft<=3?50:58,121);instruction="Desciende a Blackwater";finalLeg=false;}
        else if(y<64&&target.point.y>=64){next=shaft<=3?SURFACE:SEWER;instruction=shaft<=3?"Sube a superficie":"Busca la escalera de salida";finalLeg=false;}
        else if(y>=64&&target.point.y<64){next=shaft<=3?SEWER:SURFACE;instruction=shaft<=3?"Desciende a U01":"Busca la entrada U01";finalLeg=false;}
        double dx=next.x+.5-x,dz=next.z+.5-z,dy=next.y-y,dist=Math.sqrt(dx*dx+dy*dy+dz*dz);
        return new Hint(next,instruction,finalLeg&&dist<=4,(int)Math.ceil(dist),bearing(dx,dy,dz));
    }
    static String bearing(double dx,double dy,double dz){
        String[] directions={"N","NE","E","SE","S","SO","O","NO"};
        return Math.hypot(dx,dz)<.9?(dy>.5?"ARRIBA":dy<-.5?"ABAJO":"CERCA"):directions[Math.floorMod((int)Math.round(Math.toDegrees(Math.atan2(dx,-dz))/45),8)];
    }
    private DistrictWayfinding(){}
}
