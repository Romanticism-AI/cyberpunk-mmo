package dev.cyberspace.core;

import dev.cyberspace.core.Rules.*;
import dev.cyberspace.core.LabLayout.Point;
import java.util.*;

/** No Minecraft stubs, no dependencies, no JUnit required. A failing check exits non-zero. */
public final class RulesTest {
    private static int passed=0;
    private static void check(String name,boolean condition){if(!condition)throw new AssertionError(name);passed++;System.out.printf("PASS %02d %s%n",passed,name);}
    private static Input i(long t,double hp,boolean incident,boolean warn,boolean threat,boolean seen,boolean safe,boolean covered,boolean cover,boolean exposure,boolean shot,boolean failed,boolean pursue){return new Input(t,hp,incident,warn,threat,seen,safe,covered,cover,exposure,shot,failed,pursue,0);}
    private static Input calm(long t,boolean safe){return i(t,1,false,false,false,false,safe,false,true,false,false,false,true);}
    private static Input fight(long t,boolean covered,boolean cover,boolean exposure,boolean shot){return i(t,1,true,false,true,true,false,covered,cover,exposure,shot,false,true);}
    // Discrete layout tests, not the Minecraft pathfinder or collision shape.
    private static boolean ray(Point a,Point b){for(int i=0;i<=1000;i++){double t=i/1000.;int x=(int)Math.floor(a.x()+.5+(b.x()-a.x())*t),z=(int)Math.floor(a.z()+.5+(b.z()-a.z())*t);if(LabLayout.solid(x,z))return false;}return true;}
    private static Set<Point> connected(Point origin){Set<Point> seen=new HashSet<>();ArrayDeque<Point> q=new ArrayDeque<>();seen.add(origin);q.add(origin);while(!q.isEmpty()){Point p=q.remove();for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){Point n=new Point(p.x()+d[0],p.z()+d[1]);if(!LabLayout.solid(n.x(),n.z())&&seen.add(n))q.add(n);}}return seen;}
    public static void main(String[] args){
        Brain c=new Brain(Role.C);check("civil starts work",c.decide(calm(0,false)).action()==Action.ROUTINE);
        check("civil flees on threat",c.decide(i(10,1,true,true,true,false,false,false,true,false,false,false,true)).action()==Action.SAFE);
        check("civil never attacks",c.state==State.FLEE);
        check("civil waits at safe before 400 ticks",c.decide(calm(409,true)).action()==Action.STOP);
        check("civil resumes exactly after 400 ticks",c.decide(calm(410,true)).action()==Action.ROUTINE);
        c.decide(i(500,1,true,false,true,false,true,false,true,false,false,false,true));
        c.decide(i(850,1,true,false,true,false,true,false,true,false,false,false,true));
        check("fresh alarm extends civilian wait",c.decide(calm(900,true)).state()==State.FLEE);
        check("civil resumes after most recent alarm",c.decide(calm(1250,true)).state()==State.WORK);
        Brain a=new Brain(Role.A);check("fighter patrols in peace",a.decide(calm(0,false)).state()==State.PATROL);
        check("warning precedes combat",a.decide(i(10,1,true,true,true,true,false,false,false,false,false,false,true)).state()==State.WARNING);
        check("warning prevents shooting",a.decide(i(60,1,true,true,true,true,false,false,true,true,true,false,true)).action()==Action.STOP);
        check("fighter selects cover in covered interval",a.decide(fight(100,false,true,false,true)).action()==Action.COVER);
        check("fighter moves out in exposure interval",a.decide(fight(160,true,true,false,true)).action()==Action.EXPOSE);
        check("blocked trajectory prevents firing",a.decide(fight(170,false,true,true,false)).action()==Action.STOP);
        check("clear trajectory permits fire",a.decide(fight(170,false,true,true,true)).action()==Action.FIRE);
        check("decision doesn't consume ammo",a.magazine==6);
        check("validated shot commits once",a.commitShot(170)&&a.magazine==5);
        check("interval rejects duplicate/early shot",!a.commitShot(170)&&!a.commitShot(189)&&a.magazine==5);
        check("one second interval accepted",a.commitShot(190)&&a.magazine==4);
        a.magazine=0;a.reserve=12;
        check("empty magazine seeks cover before reload",a.decide(fight(200,false,true,false,false)).action()==Action.COVER);
        check("reload begins behind cover",a.decide(fight(210,true,true,false,false)).state()==State.RELOAD&&a.magazine==0);
        check("reload not completed early",a.decide(fight(249,true,true,false,false)).state()==State.RELOAD&&a.magazine==0);
        check("reload transfers six from reserve",a.decide(fight(250,true,true,false,false)).state()==State.RELOAD&&a.magazine==6&&a.reserve==6);
        a.magazine=0;a.reserve=2;a.decide(fight(260,true,true,false,false));a.decide(fight(300,true,true,false,false));
        check("partial reserve reload conserved",a.magazine==2&&a.reserve==0);
        a.magazine=0;
        check("total ammo exhausted -> retreat",a.decide(fight(310,false,true,false,false)).state()==State.RETREAT);
        Brain low=new Brain(Role.B);
        check("health exactly 30 percent -> retreat",low.decide(i(0,.30,true,true,true,true,false,false,true,true,true,false,true)).action()==Action.SAFE);
        check("retreat priority overrides warning",low.state==State.RETREAT);
        check("retreat starts safe recovery",low.decide(i(10,.3,false,false,false,false,true,false,true,false,false,false,true)).action()==Action.STOP);
        check("low HP keeps recovering after 30 seconds",low.decide(i(610,.3,false,false,false,false,true,false,true,false,false,false,true)).state()==State.RETREAT);
        check("after health refill and rest period may resume",low.decide(calm(1210,true)).state()==State.PATROL);
        Brain nocover=new Brain(Role.A);check("no cover -> retreat",nocover.decide(fight(100,false,false,false,false)).state()==State.RETREAT);
        Brain blocked=new Brain(Role.B);check("blocked combat navigation -> retreat",blocked.decide(i(100,1,true,false,true,true,false,false,true,false,false,true,true)).state()==State.RETREAT);
        Brain reload=new Brain(Role.B);reload.magazine=0;check("no cover for reload -> retreat",reload.decide(fight(100,false,false,false,false)).state()==State.RETREAT);
        Brain down=new Brain(Role.B);check("incapacitated overrides combat",down.decide(i(100,0,true,false,true,true,false,false,true,true,true,false,true)).state()==State.INCAPACITATED);
        check("no early respawn",down.decide(calm(2499,true)).action()==Action.STOP);
        check("120s respawn authorization",down.decide(calm(2500,true)).action()==Action.RESPAWN);
        down.revived();check("revived resets ammo and flags",down.downSince==-1&&down.magazine==6&&!down.withdrawing);
        check("memory expires after 160 ticks",Rules.remembers(160,0)&&!Rules.remembers(161,0)&&!Rules.remembers(0,-1));
        check("pursuit limited by time and radius",Rules.pursuit(240,0,24)&&!Rules.pursuit(241,0,24)&&!Rules.pursuit(240,0,24.01));
        Incident inc=new Incident();check("no invalid encounter",!inc.start(0,false));check("valid encounter starts exactly once",inc.start(0,true)&&!inc.start(1,true)&&inc.id==1);
        check("warning 100 ticks",inc.warning(99)&&!inc.warning(100));inc.end(110);check("global 120s cooldown",!inc.start(2509,true)&&inc.start(2510,true)&&inc.id==2);
        AlertGate gate=new AlertGate();check("one alert per incident",gate.emit(10,1)&&!gate.emit(910,1));check("alert cooldown 45s",!gate.emit(909,2)&&gate.emit(910,2));
        check("simulated ally within 24 accepts",new HelpEvent(1,Role.A,24,true,true,false).accepted());
        check("distant or rival ally denied",!new HelpEvent(1,Role.A,24.1,true,true,false).accepted()&&!new HelpEvent(1,Role.A,8,false,true,false).accepted());
        check("unavailable or sole guard denied",!new HelpEvent(1,Role.A,8,true,false,false).accepted()&&!new HelpEvent(1,Role.A,8,true,true,true).accepted());
        RouteWatch w=new RouteWatch();w.reset(0);check("route no retry before 5s",w.update(99,false)==RouteWatch.Result.NONE);check("route recalc at 5s",w.update(100,false)==RouteWatch.Result.RECALCULATE);check("route waits after second 5s",w.update(200,false)==RouteWatch.Result.WAIT&&w.waiting());check("route waits full 10s",w.update(399,false)==RouteWatch.Result.NONE);check("route retries after wait",w.update(400,false)==RouteWatch.Result.RETRY&&!w.waiting());
        w.update(480,true);check("movement resets watchdog",w.update(579,false)==RouteWatch.Result.NONE);
        int cases=0;boolean valid=true;
        for(Role from:Role.values())for(Role to:Role.values())for(double d:new double[]{0,3.99,4,7,14,14.01,16})for(int mask=0;mask<8;mask++){
            boolean sight=(mask&1)!=0,clear=(mask&2)!=0,zone=(mask&4)!=0;
            boolean expected=from!=Role.C&&to!=Role.C&&from!=to&&d>=4&&d<=14&&sight&&clear&&!zone;
            valid &= expected==Rules.validShot(from,to,d,sight,clear,zone);cases++;
        }
        check("shot policy truth table: "+cases+" combinations",valid);
        Set<Point> connected=connected(LabLayout.home(Role.C));boolean all=true;for(Role r:Role.values()){all&=connected.contains(LabLayout.home(r));for(Point m:LabLayout.route(r))all&=connected.contains(m);}
        check("32x24 static ground: all route/home markers connected",all&&LabLayout.WIDTH==32&&LabLayout.DEPTH==24);
        check("wall separates marked covers in 2D",!ray(LabLayout.cover(Role.A),LabLayout.cover(Role.B)));
        check("both covers occlude opposite exposure in 2D",!ray(LabLayout.exposure(Role.B),LabLayout.cover(Role.A))&&!ray(LabLayout.exposure(Role.A),LabLayout.cover(Role.B)));
        check("exposure markers have open 2D sight",ray(LabLayout.exposure(Role.A),LabLayout.exposure(Role.B)));
        check("all homes protected",Arrays.stream(Role.values()).allMatch(r->LabLayout.protectedArea(LabLayout.home(r).x()+.5,LabLayout.home(r).z()+.5)));
        System.out.printf("RESULT %d/%d checks passed; policy only, not Minecraft.%n",passed,passed);
    }
}
