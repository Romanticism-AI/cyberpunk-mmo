package dev.cyberspace.core;

/** Authoritative tick-based policy, independent of Minecraft. */
public final class Rules {
    private Rules() {}
    public static final int SIGHT=16, HEARING=12, MEMORY=160, PURSUIT=240, RADIUS=24;
    public static final int WARN=100, GLOBAL_COOLDOWN=2400, CIVIL_WAIT=400, RETREAT_WAIT=600;
    public static final int MAG=6, RESERVE=12, RELOAD=40, SHOT_INTERVAL=20, ALERT_COOLDOWN=900;
    public static final int RESTOCK=1200, RESPAWN=2400, STUCK=100, RETRY_WAIT=200;
    public static final int MIN_RANGE=4, MAX_RANGE=14, DAMAGE=4;
    public enum Role { C, A, B; public boolean rival(Role other) { return this!=C && other!=C && this!=other; } }
    public enum State { PATROL, WORK, WAIT, FLEE, WARNING, COVER, EXPOSE, RELOAD, RETREAT, INCAPACITATED }
    public enum Action { ROUTINE, SAFE, STOP, COVER, EXPOSE, FIRE, RELOAD, RESPAWN }
    public record Input(long now, double healthRatio, boolean incident, boolean warning,
                        boolean threat, boolean seen, boolean safe, boolean covered,
                        boolean coverAvailable, boolean atExposure, boolean clearShot,
                        boolean navigationFailed, boolean pursueAllowed, int phaseOffset) {}
    public record Decision(State state, Action action, String reason) {}
    public static final class Brain {
        public final Role role;
        public State state=State.WAIT;
        public int magazine=MAG, reserve=RESERVE;
        public long lastSeen=-1, lastDanger=-1, lastShot=-10000, reloadUntil=-1, safeSince=-1, downSince=-1;
        public boolean withdrawing=false, civilFlee=false;
        public Brain(Role role) { this.role=role; }
        private Decision d(State s, Action a, String why) { state=s; return new Decision(s,a,why); }
        public Decision decide(Input i) {
            long t=i.now;
            if (i.seen) lastSeen=t;
            if (i.threat) lastDanger=t;
            if (i.healthRatio<=0 || downSince>=0) {
                if (downSince<0) downSince=t;
                return d(State.INCAPACITATED,t-downSince>=RESPAWN?Action.RESPAWN:Action.STOP,"incapacitado");
            }
            if (role==Role.C) {
                if (i.threat) civilFlee=true;
                if (civilFlee) {
                    if (!i.safe) return d(State.FLEE,Action.SAFE,"peligro: buscar refugio");
                    if (t-lastDanger<CIVIL_WAIT) return d(State.FLEE,Action.STOP,"espera civil");
                    civilFlee=false;
                }
                return d(State.WORK,Action.ROUTINE,"ronda civil");
            }
            if (i.healthRatio<=0.30 || magazine+reserve==0 || (i.incident && (i.navigationFailed || !i.pursueAllowed))) {
                if (!withdrawing) { withdrawing=true; safeSince=-1; reloadUntil=-1; }
            }
            if (withdrawing) {
                if (!i.safe || i.threat) {safeSince=-1; return d(State.RETREAT,i.safe?Action.STOP:Action.SAFE,"retirada");}
                if (safeSince<0) safeSince=t;
                if (t-safeSince<RETREAT_WAIT || ((i.healthRatio<=.30 || magazine+reserve==0) && t-safeSince<RESTOCK))
                    return d(State.RETREAT,Action.STOP,"reposo seguro");
                withdrawing=false;
                return d(State.PATROL,Action.ROUTINE,"retorno de retirada");
            }
            if (!i.incident) {reloadUntil=-1; return d(State.PATROL,Action.ROUTINE,"patrulla");}
            if (i.warning) return d(State.WARNING,Action.STOP,"advertencia 5 s");
            if (magazine==0 && reserve>0) {
                if (!i.covered) {reloadUntil=-1; if (!i.coverAvailable) {withdrawing=true;safeSince=-1;return d(State.RETREAT,Action.SAFE,"sin cobertura para recarga");} return d(State.COVER,Action.COVER,"buscar cubierta para recarga");}
                if (reloadUntil<0) reloadUntil=t+RELOAD;
                if (t>=reloadUntil) {int n=Math.min(MAG-magazine,reserve); magazine+=n; reserve-=n; reloadUntil=-1;}
                return d(State.RELOAD,Action.STOP,"recarga cubierta");
            }
            if (!i.coverAvailable) {withdrawing=true; safeSince=-1; return d(State.RETREAT,Action.SAFE,"sin cobertura alcanzable");}
            // Alternating exposure windows (3 s covered, 2 s exposed), offset by role.
            boolean expose=Math.floorMod(t+i.phaseOffset,100)>=60;
            if (!expose) return d(State.COVER,Action.COVER,"cubrirse");
            if (!i.atExposure) return d(State.EXPOSE,Action.EXPOSE,"salir de cubierta");
            if (i.seen && i.clearShot && t-lastShot>=SHOT_INTERVAL && magazine>0)
                return d(State.EXPOSE,Action.FIRE,"proyectil validable");
            return d(State.EXPOSE,Action.STOP,"espera contacto o intervalo");
        }
        /** Called only after server geometry and target are revalidated. */
        public boolean commitShot(long t) { if(magazine<=0 || t-lastShot<SHOT_INTERVAL) return false; magazine--; lastShot=t; return true; }
        public void refill() {magazine=MAG; reserve=RESERVE; reloadUntil=-1;}
        public void revived() {downSince=-1; withdrawing=false; civilFlee=false; safeSince=-1; lastSeen=-1; lastDanger=-1; lastShot=-10000; refill(); state=State.WAIT;}
    }
    public static boolean validShot(Role from,Role to,double distance,boolean sight,boolean clearTrajectory,boolean protectedArea) {
        return from.rival(to) && distance>=MIN_RANGE && distance<=MAX_RANGE && sight && clearTrajectory && !protectedArea;
    }
    public record HelpEvent(int incidentId, Role sender, double distance, boolean sameFaction, boolean available, boolean leavesBaseUnguarded) {
        public boolean accepted(){return incidentId>0 && sender!=Role.C && distance>=0 && distance<=24 && sameFaction && available && !leavesBaseUnguarded;}
    }
    public static boolean remembers(long now,long last) {return last>=0 && now-last<=MEMORY;}
    public static boolean pursuit(long now,long last,double distance) {return last>=0 && now-last<=PURSUIT && distance<=RADIUS;}
    public static final class Incident {
        public long started=-1, ended=-GLOBAL_COOLDOWN; public int id=0;
        public boolean active(){return started>=0;}
        public boolean start(long t, boolean validEncounter){if(active() || !validEncounter || t-ended<GLOBAL_COOLDOWN)return false; started=t; id++; return true;}
        public boolean warning(long t){return active() && t-started<WARN;}
        public void end(long t){if(active()){started=-1;ended=t;}}
    }
    public static final class RouteWatch {
        public enum Result { NONE, RECALCULATE, WAIT, RETRY }
        private long lastProgress=-1, waitUntil=-1; private boolean retried=false;
        public void reset(long t){lastProgress=t;waitUntil=-1;retried=false;}
        public Result update(long t,boolean progress){
            if(waitUntil>=0){if(t<waitUntil)return Result.NONE;reset(t);return Result.RETRY;}
            if(lastProgress<0 || progress){lastProgress=t; if(progress)retried=false;return Result.NONE;}
            if(t-lastProgress<STUCK)return Result.NONE;
            lastProgress=t;
            if(!retried){retried=true;return Result.RECALCULATE;}
            waitUntil=t+RETRY_WAIT;return Result.WAIT;
        }
        public boolean waiting(){return waitUntil>=0;}
    }
    public static final class AlertGate {
        private long last=-10000; private int incident=-1;
        public boolean emit(long t,int id){if(id==incident || t-last<ALERT_COOLDOWN)return false;incident=id;last=t;return true;}
    }
}
