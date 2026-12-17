package dev.cyberspace.paper;
public final class AdmissionPolicyTest{
    static int checks;
    static void check(boolean ok){if(!ok)throw new AssertionError("check "+(checks+1));checks++;}
    public static void main(String[] args){
        for(boolean a:new boolean[]{false,true})for(boolean b:new boolean[]{false,true})for(boolean w:new boolean[]{false,true}){
            check(AdmissionPolicy.mayLogin(false,a,b,w)==(a&&b&&w));
            check(AdmissionPolicy.mayLogin(true,a,b,w));
        }
        for(String name:new String[]{"ACCEPTED","DOWNLOADED"})check(AdmissionPolicy.packState(name)==AdmissionPolicy.PackState.WAIT);
        check(AdmissionPolicy.packState("SUCCESSFULLY_LOADED")==AdmissionPolicy.PackState.READY);
        for(String name:new String[]{"DECLINED","FAILED_DOWNLOAD","FAILED_RELOAD","DISCARDED","INVALID_URL","FUTURE_UNKNOWN"})
            check(AdmissionPolicy.packState(name)==AdmissionPolicy.PackState.FAILED);
        long start=500L;
        check(!AdmissionPolicy.expired(start,start+AdmissionPolicy.PACK_TIMEOUT_NANOS-1));
        check(AdmissionPolicy.expired(start,start+AdmissionPolicy.PACK_TIMEOUT_NANOS));
        long wrap=Long.MAX_VALUE-10;
        check(AdmissionPolicy.expired(wrap,wrap+AdmissionPolicy.PACK_TIMEOUT_NANOS));
        System.out.println("ND_PAPER_ADMISSION_POLICY_PASS checks="+checks);
    }
}
