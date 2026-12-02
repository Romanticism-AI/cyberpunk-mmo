package dev.cyberspace.workshop;

import java.util.UUID;

public final class DeliveryLotTest {
    private static void check(boolean condition){if(!condition)throw new AssertionError();}
    private static void rejects(Runnable action){
        try{action.run();}catch(IllegalStateException|IllegalArgumentException expected){return;}
        throw new AssertionError("Expected rejection");
    }
    public static void main(String[] args){
        UUID id=UUID.randomUUID(),a=UUID.randomUUID(),b=UUID.randomUUID();
        rejects(()->DeliveryLot.offer(id,"A","A",3));
        rejects(()->DeliveryLot.offer(id,"A","B",0));
        var offer=DeliveryLot.offer(id,"A","B",3);
        rejects(()->offer.reserve(null));
        var reserved=offer.reserve(a);
        check(offer.state()==DeliveryLot.State.OFFERED && offer.acceptant()==null);
        rejects(()->reserved.reserve(b));
        rejects(()->reserved.pickUp(b,"A"));
        rejects(()->reserved.pickUp(a,"B"));
        rejects(()->reserved.deliver(a,"B"));
        rejects(()->reserved.cancel(b));
        var cancelled=reserved.cancel(a);
        check(cancelled.state()==DeliveryLot.State.CANCELLED);
        rejects(()->cancelled.reserve(b));
        rejects(()->cancelled.cancel(a));
        var picked=reserved.pickUp(a,"A");
        rejects(()->picked.pickUp(a,"A"));
        rejects(()->picked.cancel(a));
        rejects(()->picked.returnAndCancel(b,"A",3));
        rejects(()->picked.returnAndCancel(a,"B",3));
        rejects(()->picked.returnAndCancel(a,"A",2));
        rejects(()->picked.deliver(b,"B"));
        rejects(()->picked.deliver(a,"A"));
        var returned=picked.returnAndCancel(a,"A",3);
        check(returned.state()==DeliveryLot.State.CANCELLED);
        rejects(()->returned.returnAndCancel(a,"A",3));
        rejects(()->returned.deliver(a,"B"));
        var delivered=picked.deliver(a,"B");
        check(delivered.state()==DeliveryLot.State.DELIVERED && delivered.id().equals(id)
            && delivered.acceptant().equals(a) && delivered.quantity()==3);
        rejects(()->delivered.deliver(a,"B"));
        rejects(()->delivered.returnAndCancel(a,"A",3));
        System.out.println("CV_CORE_PASS delivery_lot");
    }
}
