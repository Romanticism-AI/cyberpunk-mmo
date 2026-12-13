package dev.cyberspace.paper;
import java.io.IOException;
import java.util.*;

/** Perimeter policy from the authored district. Physical gates are authoritative;
 * safety return for invalid positions, and bounded penalties for surface bypass. */
public final class DistrictSecurity{
    public enum Gate{
        NORTH("Norte · cuarentena",48,8,48,0),SOUTH("Sur · viaducto caído",48,215,48,223),
        EAST("Este · aduana cerrada",182,144,191,144),WEST("Oeste · canal industrial",-49,96,-64,96);
        public final String label;public final int x,z,outerX,outerZ;
        Gate(String label,int x,int z,int ox,int oz){this.label=label;this.x=x;this.z=z;outerX=ox;outerZ=oz;}
        public int[] interior(){return new int[]{x,65,z};}
        public int[] bars(){return new int[]{outerX,66,outerZ};}
    }
    private final ResidentStore s;
    public DistrictSecurity(ResidentStore s){this.s=s;}
    public static boolean horizontal(double x,double z){return Double.isFinite(x)&&Double.isFinite(z)&&x>=-64&&x<192&&z>=0&&z<224;}
    public static boolean outside(double x,double y,double z){return !horizontal(x,z)||!Double.isFinite(y)||y<46||y>=110;}
    public static boolean crossing(double x,double y,double z){return !horizontal(x,z)&&Double.isFinite(y)&&y>=64&&y<110;}
    public static Gate nearest(double x,double z){
        if(!Double.isFinite(x)||!Double.isFinite(z))return Gate.NORTH;
        return Arrays.stream(Gate.values()).min(Comparator.comparingDouble(g->Math.pow(g.x+.5-x,2)+Math.pow(g.z+.5-z,2))).orElseThrow();
    }
    public int affinity(UUID p){int encoded=s.get(p,"militech_affinity");return encoded==0?0:encoded-101;}
    public int infringements(UUID p){return s.get(p,"militech_infractions");}
    public boolean record(UUID p,int tick)throws IOException{
        synchronized(s){
            int before=s.get(p,"militech_last"),count=infringements(p),score=s.get(p,"militech_affinity");
            if(tick<0||tick==Integer.MAX_VALUE||count==Integer.MAX_VALUE||before>0&&(long)tick-(before-1L)<1200)return false;
            return s.transact(p,Map.of("militech_last",before,"militech_infractions",count,"militech_affinity",score),
                Map.of("militech_last",tick+1,"militech_infractions",count+1,"militech_affinity",Math.max(-100,affinity(p)-4)+101),Map.of(),Map.of());
        }
    }
    public String standing(UUID p){int n=affinity(p);return n<=-12?"Hostil":n>=30?"Aliado":n>=12?"Conocido":"Neutral";}
}
