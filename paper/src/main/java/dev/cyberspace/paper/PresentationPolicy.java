package dev.cyberspace.paper;
/** Presentation only. Never use a carrier as proof of ownership. */
final class PresentationPolicy {
    static final int WEAPON=0,BASIC=1,ADVANCED=2;
    enum Action { KEEP, REMOVE, PLACE, REPLACE }
    static boolean valid(int slot,int model){
        return switch(slot){case WEAPON->model>=721001&&model<=721013;case BASIC->model==721014;case ADVANCED->model>=721015&&model<=721020;default->false;};
    }
    static Action reconcile(int slot,boolean empty,boolean tagged,boolean exact,int desired){
        boolean show=valid(slot,desired);
        if(tagged)return !show?Action.REMOVE:exact?Action.KEEP:Action.REPLACE;
        return empty&&show?Action.PLACE:Action.KEEP;
    }
    private PresentationPolicy(){}
}
