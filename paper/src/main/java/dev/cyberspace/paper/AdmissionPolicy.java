package dev.cyberspace.paper;
/** Dedicated closed-alpha admission. Admins can repair/configure the server
 * but cannot use the MMO without the normal resource pack and ledger checks. */
final class AdmissionPolicy{
    static final long PACK_TIMEOUT_NANOS=120_000_000_000L;
    enum PackState{WAIT,READY,FAILED}
    static boolean mayLogin(boolean admin,boolean active,boolean bound,boolean whitelist){
        return admin||active&&bound&&whitelist;
    }
    static PackState packState(String status){
        return switch(status){
            case "ACCEPTED","DOWNLOADED"->PackState.WAIT;
            case "SUCCESSFULLY_LOADED"->PackState.READY;
            default->PackState.FAILED;
        };
    }
    static boolean expired(long started,long now){return now-started>=PACK_TIMEOUT_NANOS;}
    private AdmissionPolicy(){}
}
