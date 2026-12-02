package dev.cyberspace.workshop;

import net.minecraft.world.Container;
import net.minecraft.world.item.Item;

/** Nonstandard stock is not silently pooled into cheap T1 stock. Server-owned quantities. */
final class MaterialLots {
    static final int SIZE=36,CAP=24,PER_LOT=8;
    private final int[] stock=new int[SIZE];
    static boolean supports(Item item){return item==WorkshopContent.SCRAP.get()||item==WorkshopContent.ELECTRONICS.get();}
    static int base(Item item){return ResourceQuality.family(item)*12+1;}
    static boolean valid(int key){return key>=0&&key<SIZE&&(key>=24?key>=28:key%12!=1);}
    static int tier(int key){return key%12/4+1;}
    static int grade(int key){return key%4;}
    static Item item(int key){return key/12==0?WorkshopContent.SCRAP.get():key/12==1?WorkshopContent.ELECTRONICS.get():tier(key)==2?WorkshopContent.BAT_GUANO.get():WorkshopContent.SUBSTRATE.get();}
    static int price(int key){int value=DistrictBalance.resourceValue(key/12,tier(key),grade(key));return Math.max(value+1,(value*155+99)/100);}
    static String label(int key){return (key/12==0?"Chatarra":key/12==1?"Componentes":tier(key)==2?"Guano / nutriente":"Sustrato condensado")+" T"+tier(key)+" · "+switch(grade(key)){case 0->"Contaminado";case 2->"Seleccionado";case 3->"Superior";default->"Estándar";};}
    static int[] select(Container inv,int slots,Item item,int quantity){
        var out=new int[SIZE];int left=quantity;slots=DistrictInventory.usable(inv,slots);
        for(int i=0;i<slots&&left>0;i++){var s=inv.getItem(i);if(!s.is(item))continue;int n=Math.min(left,s.getCount());out[ResourceQuality.family(item)*12+(ResourceQuality.tier(s)-1)*4+ResourceQuality.grade(s)]+=n;left-=n;}
        return left==0?out:null;
    }
    int count(int key){return valid(key)?stock[key]:0;}
    boolean canReceive(int[] lots,int base,int baseRoom){
        if(lots==null||lots[base]>baseRoom)return false;
        int sum=0,t2=0,t3=0;for(int k=0;k<SIZE;k++){if(!valid(k)){if(k!=base&&lots[k]!=0)return false;continue;}int n=stock[k]+lots[k];if(n>PER_LOT)return false;sum+=n;if(k>=28){if(tier(k)==2)t2+=n;else t3+=n;}}return sum<=CAP&&t2<=4&&t3<=2;
    }
    void receive(int[] lots){for(int k=0;k<SIZE;k++)if(valid(k))stock[k]+=lots[k];}
    void take(int key){if(count(key)<1)throw new IllegalStateException("Missing material lot");stock[key]--;}
    int civicKey(int foodBudget){for(int k=29;k<=31;k++)if(count(k)>0&&CivicProcurement.affordable(price(k),foodBudget))return k;return -1;}
    int exportOne(int budget){return exportOne(budget,-1);}
    int exportOne(int budget,int reserve){for(int k=SIZE-1;k>=0;k--)if(count(k)>(k==reserve?1:0)){int pay=price(k);if(pay<=budget){take(k);return pay;}}return 0;}
    int[] save(){return stock.clone();}
    void load(int[] data){if(data.length==0)return;if(data.length==24)data=java.util.Arrays.copyOf(data,SIZE);if(data.length!=SIZE)throw new IllegalStateException("Invalid material lots");int sum=0;for(int k=0;k<SIZE;k++){if(data[k]<0||data[k]>PER_LOT||!valid(k)&&data[k]!=0)throw new IllegalStateException("Invalid lot");sum+=data[k];}if(sum>CAP||java.util.Arrays.stream(data,28,32).sum()>4||java.util.Arrays.stream(data,32,36).sum()>2)throw new IllegalStateException("Material stock overflow");System.arraycopy(data,0,stock,0,SIZE);}
}
