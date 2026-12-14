package dev.cyberspace.paper;
/** Public stock presentation; never used to grant extraction. */
final class DepositState {
    enum Status { AVAILABLE, RESERVED, RECOVERING, DEPLETED }
    record View(Status status,long seconds){}
    static View view(int stock,boolean reserved,long due,long now){
        if(stock<=0)return new View(Status.DEPLETED,0);
        if(reserved)return new View(Status.RESERVED,0);
        if(due>now){long remaining=due-now;return new View(Status.RECOVERING,remaining/1000+(remaining%1000==0?0:1));}
        return new View(Status.AVAILABLE,0);
    }
    private DepositState(){}
}
