package dev.cyberspace.paper;
/** Snapshot of current authorization, captured on the server thread.
 * Route search cannot consult mutable ledgers or Bukkit asynchronously. */
record PublicRoutePolicy(boolean yard,boolean deep,int home) {
    boolean allowed(WalkGraph.Point p){
        return allowedPosition(p.x()+.5,p.y(),p.z()+.5);
    }
    boolean allowedPosition(double x,double y,double z){
        if(DistrictSecurity.outside(x,y,z))return false;
        int unit=Housing.roomAt(x,y,z);
        if(unit!=0&&unit!=home)return false;
        var zone=DistrictCampaign.zone(x,y,z);
        return zone==null||zone==DistrictCampaign.Zone.YARD&&yard||zone==DistrictCampaign.Zone.DEEP&&deep;
    }
}
