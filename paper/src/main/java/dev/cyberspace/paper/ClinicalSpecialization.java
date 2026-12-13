package dev.cyberspace.paper;
import java.io.IOException;
import java.util.*;

/** Rank-earned professional points, separate from character talents. */
public final class ClinicalSpecialization {
    public enum Node{
        STUDY(2,"Registro clínico","+2 XP nominal por tratamiento"),
        FEE(2,"Confianza profesional","Honorario 25%"),
        PRECISION(4,"Especialización clínica","Honorario 30% y tratamientos avanzados",STUDY,FEE),
        MASTER(5,"Maestro clínico","+6 XP nominal por tratamiento",PRECISION);
        public final int rank;public final String label,description;final List<Node> needs;
        Node(int rank,String label,String description,Node... needs){this.rank=rank;this.label=label;this.description=description;this.needs=List.of(needs);}
        String key(){return "clinical_perk_"+name();}
    }
    private final ResidentStore s;private final ResidentEconomy e;
    public ClinicalSpecialization(ResidentStore s,ResidentEconomy e){this.s=s;this.e=e;}
    public boolean has(UUID p,Node n){return e.career(p)==ResidentEconomy.Career.RIPPERDOC&&s.get(p,"clinical_training")==3&&e.rank(p)>=n.rank&&s.get(p,n.key())==1&&n.needs.stream().allMatch(x->has(p,x));}
    public int points(UUID p){return e.career(p)!=ResidentEconomy.Career.RIPPERDOC?0:Math.max(0,e.rank(p)-1-(int)Arrays.stream(Node.values()).filter(n->s.get(p,n.key())==1).count());}
    public boolean canUnlock(UUID p,Node n){return n!=null&&e.career(p)==ResidentEconomy.Career.RIPPERDOC&&s.get(p,"clinical_training")==3&&e.rank(p)>=n.rank&&s.get(p,n.key())==0&&points(p)>0&&n.needs.stream().allMatch(x->has(p,x));}
    public boolean unlock(UUID p,Node n)throws IOException{synchronized(s){return canUnlock(p,n)&&s.transact(p,Map.of(n.key(),0),Map.of(n.key(),1),Map.of(),Map.of());}}
    public int fee(UUID p,int cost){return (int)((long)cost*(has(p,Node.PRECISION)?30:has(p,Node.FEE)?25:20)/100);}
    public int xp(UUID p){return has(p,Node.MASTER)?6:has(p,Node.STUDY)?2:0;}
}
