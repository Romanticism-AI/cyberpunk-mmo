package dev.cyberspace.cyberware;
import java.util.*;
/** Owner-only quote; real stock and professional authorization are independent. */
public record ClinicView(boolean present,boolean open,int credits,Map<String,Integer> stock,Set<String> restricted) {
    public enum BlockReason { OK, OUTSIDE, CLOSED, NOT_OFFERED, RANK, OUT_OF_STOCK, FUNDS, CAPACITY }
    public ClinicView(boolean present,boolean open,int credits,Map<String,Integer> stock){this(present,open,credits,stock,Set.of());}
    public ClinicView {
        stock=Map.copyOf(stock);restricted=Set.copyOf(restricted);
        if(credits<0||(!present&&(open||credits!=0||!stock.isEmpty()))||stock.size()>Cyberware.CATALOG.size()||!stock.keySet().containsAll(restricted))throw new IllegalArgumentException("Invalid clinic view");
        stock.forEach((id,n)->{if(Cyberware.find(id).isEmpty()||n<0||n>2)throw new IllegalArgumentException("Invalid stock");});
    }
    public static ClinicView absent(){return new ClinicView(false,false,0,Map.of());}
    public String encode(){
        if(!present)return "";
        var out=new StringJoiner(";");out.add(open?"1":"0").add(Integer.toString(credits));
        stock.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e->out.add(e.getKey()+"="+e.getValue()+(restricted.contains(e.getKey())?"!":"")));
        return out.toString();
    }
    public static ClinicView decode(String s){
        if(s.isEmpty())return absent();
        if(s.length()>1024)throw new IllegalArgumentException("Oversized clinic view");
        String[] fields=s.split(";",-1);
        if(fields.length<2||!Set.of("0","1").contains(fields[0]))throw new IllegalArgumentException("Invalid header");
        var stock=new HashMap<String,Integer>();var restricted=new HashSet<String>();
        for(int i=2;i<fields.length;i++){
            String[] entry=fields[i].split("=",-1);
            if(entry.length!=2||!entry[1].matches("[0-2]!?"))throw new IllegalArgumentException("Invalid entry");
            if(stock.putIfAbsent(entry[0],entry[1].charAt(0)-'0')!=null)throw new IllegalArgumentException("Duplicate entry");
            if(entry[1].endsWith("!"))restricted.add(entry[0]);
        }
        return new ClinicView(true,fields[0].equals("1"),Integer.parseInt(fields[1]),stock,restricted);
    }
    public int price(Cyberware.Profile p,Cyberware.Part part){
        if(part.id().equals(p.installed().get(part.slot())))return Cyberware.REMOVAL_FEE;
        return Cyberware.surgeryPrice(part,p.installed().containsKey(part.slot()));
    }
    public BlockReason reason(Cyberware.Profile p,Cyberware.Part part){
        if(!present)return BlockReason.OUTSIDE;
        if(!open)return BlockReason.CLOSED;
        String old=p.installed().get(part.slot());
        if(part.id().equals(old))return credits>=price(p,part)?BlockReason.OK:BlockReason.FUNDS;
        if(!stock.containsKey(part.id()))return BlockReason.NOT_OFFERED;
        if(restricted.contains(part.id()))return BlockReason.RANK;
        if(stock.get(part.id())==0)return BlockReason.OUT_OF_STOCK;
        if(credits<price(p,part))return BlockReason.FUNDS;
        int used=p.used()-Cyberware.find(old==null?"":old).map(Cyberware.Part::capacity).orElse(0)+part.capacity();
        return used<=Cyberware.CAPACITY?BlockReason.OK:BlockReason.CAPACITY;
    }
    public boolean allowed(Cyberware.Profile p,Cyberware.Part part){return reason(p,part)==BlockReason.OK;}
}
