package dev.cyberspace.workshop;

import com.google.gson.Gson;
import java.util.List;

/** Public wire format: only the recipient's build and fixed catalogue. */
public record RpgView(boolean available,int level,int xp,int attributePoints,int perkPoints,List<Attribute> attributes,List<Node> nodes,List<String> bindings){
    private static final Gson GSON=new Gson();
    public record Attribute(String id,String title,int rank){}
    public record Node(String id,String attribute,int branch,int tier,int cost,String title,String description,String parent,String secondary,String state,String ability,long remaining){}
    public RpgView{
        attributes=List.copyOf(attributes);nodes=List.copyOf(nodes);bindings=List.copyOf(bindings);
        if(attributes.size()>5||nodes.size()>80||bindings.size()!=3)throw new IllegalArgumentException("Invalid RPG view");
    }
    static RpgView offline(){return new RpgView(false,0,0,0,0,List.of(),List.of(),List.of("","",""));}
    static RpgView of(WorkshopLedger l,DistrictTalents t,java.util.UUID id){
        if(!t.valid(l,id))return offline();
        var attrs=new java.util.ArrayList<Attribute>();var nodes=new java.util.ArrayList<Node>();
        for(var a:DistrictTalents.Attribute.values())attrs.add(new Attribute(a.name(),a.label,t.attribute(id,a)));
        for(var n:DistrictTalents.Talent.values()){
            var action=java.util.Arrays.stream(DistrictRpgActions.Ability.values()).filter(a->a.required==n).findFirst().orElse(null);
            nodes.add(new Node(n.name(),n.attribute.name(),n.branch,n.rank,n.cost(),n.label,n.description,n.prerequisite==null?"":n.prerequisite.name(),
                n.secondary==null?"":n.secondary.name(),t.check(l,id,n).name(),action==null?"":action.name(),action==null?0:t.remaining(l,id,n)));
        }
        return new RpgView(true,DistrictTalents.level(l,id),DistrictTalents.xp(l,id),t.attributePoints(l,id),t.perkPoints(l,id),attrs,nodes,java.util.List.of(t.binding(id,0),t.binding(id,1),t.binding(id,2)));
    }
    String encode(){String json=GSON.toJson(this);if(json.length()>24000)throw new IllegalArgumentException("RPG packet too large");return json;}
    public static RpgView decode(String json){
        if(json==null||json.length()>24000)throw new IllegalArgumentException("RPG packet too large");
        var view=GSON.fromJson(json,RpgView.class);if(view==null)throw new IllegalArgumentException("Invalid RPG view");
        return view;
    }
}
