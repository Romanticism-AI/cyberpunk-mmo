package dev.cyberspace.workshop;
public final class ContactStandingTest{
    private static void check(boolean result,String name){if(!result)throw new AssertionError(name);}
    public static void main(String[] args){
        var a=ContactStanding.EMPTY.complete(5,0).complete(5,0).complete(5,0);
        check(a.points()==12&&a.today()==12&&a.completed()==3,"Daily cap preserves completed count");
        a=a.complete(6,1);check(a.points()==18&&a.today()==6&&a.completed()==4,"New day");
        check(a.complete(6,0).equals(a),"No backward day");
        check(ContactStanding.legacy(150).points()==100&&ContactStanding.legacy(150).completed()==0,"Bounded migration");
        check(!ContactStanding.qualified(2,10,25)&&!ContactStanding.qualified(3,9,25)&&!ContactStanding.qualified(3,10,24)&&ContactStanding.qualified(3,10,25),"All three requirements");
        for(int i=2;i<20;i++)a=a.complete(12,i);
        check(a.points()==100&&a.today()<=12,"Global cap");
        check(ContactStanding.rank(9).equals("Desconocido")&&ContactStanding.rank(25).equals("Profesional reconocido"),"Rank thresholds");
        System.out.println("Contact standing: 7 checks passed");
    }
}
