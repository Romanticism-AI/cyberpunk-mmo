package dev.cyberspace.paper;
/** Same geometry policy for player admission, target interaction and navigation. */
public final class AccessPolicyTest{
    static int checks;
    static void check(boolean ok){if(!ok)throw new AssertionError("check "+(checks+1));checks++;}
    public static void main(String[] args){
        var publicOnly=new PublicRoutePolicy(false,false,0);
        check(publicOnly.allowedPosition(48.5,65,96.5));
        check(publicOnly.allowedPosition(104.99,65,97.5));
        check(!publicOnly.allowedPosition(105,65,97.5));
        check(!publicOnly.allowedPosition(114.5,65,93.5));
        check(!publicOnly.allowedPosition(75.5,50,113.5));
        check(publicOnly.allowedPosition(89.5,58,120.5));
        check(!publicOnly.allowedPosition(192,65,96.5)&&!publicOnly.allowedPosition(48,45.99,96));
        check(!publicOnly.allowedPosition(Double.NaN,65,96)&&!publicOnly.allowedPosition(48,Double.POSITIVE_INFINITY,96));
        var yard=new PublicRoutePolicy(true,false,0);
        check(yard.allowedPosition(114.5,65,93.5)&&!yard.allowedPosition(75.5,50,113.5));
        var deep=new PublicRoutePolicy(false,true,0);
        check(deep.allowedPosition(75.5,50,113.5)&&!deep.allowedPosition(114.5,65,93.5));
        for(int i=Housing.FIRST;i<=Housing.LAST;i++){
            var u=Housing.unit(i);var p=u.storage();var owner=new PublicRoutePolicy(true,true,i);
            check(Housing.roomAt(p.x()+.5,p.y(),p.z()+.5)==i);
            check(owner.allowedPosition(p.x()+.5,p.y(),p.z()+.5)&&!publicOnly.allowedPosition(p.x()+.5,p.y(),p.z()+.5));
            check(publicOnly.allowedPosition(u.entrance().x()+.5,u.entrance().y(),u.entrance().z()+.5));
            check(owner.allowed(new WalkGraph.Point(p.x(),p.y(),p.z()))==owner.allowedPosition(p.x()+.5,p.y(),p.z()+.5));
        }
        System.out.println("ND_PAPER_ACCESS_POLICY_PASS checks="+checks);
    }
}
