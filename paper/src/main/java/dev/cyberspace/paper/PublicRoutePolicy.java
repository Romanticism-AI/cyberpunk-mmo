package dev.cyberspace.paper;
/** Snapshot of current authorization, captured on the server thread.
 * Route search cannot consult mutable ledgers or Bukkit asynchronously. */
record PublicRoutePolicy(boolean yard,boolean deep,int home) {
    boolean allowed(WalkGraph.Point p){
        int unit=Housing.roomAt(p.x()+.5,p.y(),p.z()+.5);
        if(unit!=0&&unit!=home)return false;
        var zone=DistrictCampaign.zone(p.x()+.5,p.y(),p.z()+.5);
        return zone==null||zone==DistrictCampaign.Zone.YARD&&yard||zone==DistrictCampaign.Zone.DEEP&&deep;
    }
}
