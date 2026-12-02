package dev.cyberspace.workshop;
import net.minecraft.world.item.Item;

/** Fictional menu: distinct inputs, capacities, prices, labor and nutritional value. */
enum MenuFood {
    HOTDOG("Perrito sintético",1,0,0,2,6,50,30,5),
    PIZZA("Pizza de proteína recuperada",2,0,0,3,10,100,4,15),
    FRESH("Plato fresco",0,0,1,5,15,140,2,27);
    final String label;final int protein,substrate,fresh,wage,xp,ticks,cap,price;
    MenuFood(String label,int protein,int substrate,int fresh,int wage,int xp,int ticks,int cap,int price){this.label=label;this.protein=protein;this.substrate=substrate;this.fresh=fresh;this.wage=wage;this.xp=xp;this.ticks=ticks;this.cap=cap;this.price=price;}
    Item item(){return switch(this){case HOTDOG->WorkshopContent.RATION.get();case PIZZA->WorkshopContent.BIO_PIZZA.get();case FRESH->WorkshopContent.FRESH_MEAL.get();};}
}
