package dev.cyberspace.cyberware;
import java.util.*;
/** Private quote, never an authority to debit or install. */
public record ClinicView(boolean present,boolean open,int credits,Map<String,Integer> stock) {
    public ClinicView {
        stock=Map.copyOf(stock);
        if(credits<0||(!present&&(open||credits!=0||!stock.isEmpty()))||stock.size()>Cyberware.CATALOG.size())throw new IllegalArgumentException("Invalid clinic view");
        stock.forEach((id,n)->{if(Cyberware.find(id).isEmpty()||n<0||n>2)throw new IllegalArgumentException("Invalid stock");});
    }
    public static ClinicView absent(){return new ClinicView(false,false,0,Map.of());}
    public String encode(){
        if(!present)return "";
        var out=new StringJoiner(";");out.add(open?"1":"0").add(Integer.toString(credits));
        stock.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e->out.add(e.getKey()+"="+e.getValue()));
        return out.toString();
    }
    public static ClinicView decode(String s){
        if(s.isEmpty())return absent();
        if(s.length()>1024)throw new IllegalArgumentException("Oversized clinic view");
        String[] fields=s.split(";",-1);
        if(fields.length<2||!Set.of("0","1").contains(fields[0]))throw new IllegalArgumentException("Invalid header");
        var stock=new HashMap<String,Integer>();
        for(int i=2;i<fields.length;i++){
            String[] entry=fields[i].split("=",-1);
            if(entry.length!=2||stock.putIfAbsent(entry[0],Integer.parseInt(entry[1]))!=null)throw new IllegalArgumentException("Invalid entry");
        }
        return new ClinicView(true,fields[0].equals("1"),Integer.parseInt(fields[1]),stock);
    }
    public int price(Cyberware.Profile p,Cyberware.Part part){
        if(part.id().equals(p.installed().get(part.slot())))return Cyberware.REMOVAL_FEE;
        return Cyberware.surgeryPrice(part,p.installed().containsKey(part.slot()));
    }
    public boolean allowed(Cyberware.Profile p,Cyberware.Part part){
        if(!present||!open||credits<price(p,part))return false;
        String old=p.installed().get(part.slot());
        if(part.id().equals(old))return true;
        int used=p.used()-Cyberware.find(old==null?"":old).map(Cyberware.Part::capacity).orElse(0)+part.capacity();
        return stock.getOrDefault(part.id(),0)>0&&used<=Cyberware.CAPACITY;
    }
}
