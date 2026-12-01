package dev.cyberspace.workshop;

import java.util.*;

/** Bounded server quote: no coordinates, price or inventory supplied by the client. */
public record DialogueView(UUID token,Speaker speaker,boolean open,int credits,int trust,List<Option> options){
    public enum Speaker { MARA,NELA,TARO,IVO,VERA,ADA }
    public enum Action {
        MISSIONS,PROFILE,SUPPLY_ACCEPT,SUPPLY_DELIVER,SUPPLY_CANCEL,
        BUY_SCRAP,BUY_ELECTRONICS,BUY_KIT,BUY_RATION,RENT_05,RENT_06,RENT_07,RENT_08
    }
    public enum Reason { AVAILABLE,CLOSED,NO_STOCK,NO_FUNDS,UNAVAILABLE,OWNED }
    public record Option(Action action,int price,int stock,Reason reason){
        public Option{if(action==null||reason==null||price<0||price>70||stock<0||stock>64)throw new IllegalArgumentException("Invalid option");}
        public boolean enabled(){return reason==Reason.AVAILABLE;}
    }
    public DialogueView{
        options=List.copyOf(options);
        if(token==null||speaker==null||credits<0||trust<0||trust>100||options.size()>8||options.stream().map(Option::action).distinct().count()!=options.size()||options.stream().anyMatch(o->!supports(speaker,o.action())))throw new IllegalArgumentException("Invalid dialogue");
    }
    public static boolean supports(Speaker s,Action a){
        return switch(s){
            case MARA->a==Action.MISSIONS||a==Action.PROFILE||a==Action.SUPPLY_ACCEPT||a==Action.SUPPLY_DELIVER||a==Action.SUPPLY_CANCEL;
            case NELA->a==Action.MISSIONS||a==Action.BUY_SCRAP||a==Action.BUY_ELECTRONICS||a==Action.BUY_KIT;
            case TARO,ADA->a==Action.MISSIONS||a==Action.PROFILE;
            case IVO->a==Action.BUY_RATION;
            case VERA->a==Action.RENT_05||a==Action.RENT_06||a==Action.RENT_07||a==Action.RENT_08;
        };
    }
    public boolean allows(Action a,UUID presented){return token.equals(presented)&&options.stream().anyMatch(o->o.action()==a&&o.enabled());}
    public String encode(){
        var out=new StringJoiner(";");out.add(token+","+speaker+","+(open?"1":"0")+","+credits+","+trust);
        for(var o:options)out.add(o.action()+","+o.price()+","+o.stock()+","+o.reason());
        return out.toString();
    }
    public static DialogueView decode(String data){
        if(data.length()>1024)throw new IllegalArgumentException("Oversized dialogue");
        var fields=data.split(";",-1);var h=fields[0].split(",",-1);
        if(fields.length>9||h.length!=5||!Set.of("0","1").contains(h[2]))throw new IllegalArgumentException("Invalid dialogue header");
        var rows=new ArrayList<Option>();
        for(int i=1;i<fields.length;i++){var a=fields[i].split(",",-1);if(a.length!=4)throw new IllegalArgumentException("Invalid option");rows.add(new Option(Action.valueOf(a[0]),Integer.parseInt(a[1]),Integer.parseInt(a[2]),Reason.valueOf(a[3])));}
        return new DialogueView(UUID.fromString(h[0]),Speaker.valueOf(h[1]),h[2].equals("1"),Integer.parseInt(h[3]),Integer.parseInt(h[4]),rows);
    }
    public static Reason purchase(boolean open,int stock,int funds,int price){
        return !open?Reason.CLOSED:stock<=0?Reason.NO_STOCK:funds<price?Reason.NO_FUNDS:Reason.AVAILABLE;
    }
}
