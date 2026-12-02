package dev.cyberspace.workshop;

import java.util.Objects;
import java.util.UUID;

/** Immutable delivery state. Inventory and payment remain the caller's responsibility.
 * Replace the authoritative current value atomically; old snapshots are not credentials.
 */
public final class DeliveryLot {
    public enum State { OFFERED, RESERVED, PICKED_UP, DELIVERED, CANCELLED }
    private final UUID id, acceptant;
    private final String origin, destination;
    private final int quantity;
    private final State state;

    private DeliveryLot(UUID id, UUID acceptant, String origin, String destination, int quantity, State state) {
        this.id=Objects.requireNonNull(id);
        this.acceptant=acceptant;
        this.origin=Objects.requireNonNull(origin).strip();
        this.destination=Objects.requireNonNull(destination).strip();
        if(quantity<=0 || this.origin.isEmpty() || this.destination.isEmpty() || this.origin.equals(this.destination))
            throw new IllegalArgumentException("Invalid delivery lot");
        this.quantity=quantity;
        this.state=state;
    }
    public static DeliveryLot offer(UUID id,String origin,String destination,int quantity) {
        return new DeliveryLot(id,null,origin,destination,quantity,State.OFFERED);
    }
    public UUID id(){return id;}
    public UUID acceptant(){return acceptant;}
    public String origin(){return origin;}
    public String destination(){return destination;}
    public int quantity(){return quantity;}
    public State state(){return state;}
    private DeliveryLot next(UUID actor,State target){
        return new DeliveryLot(id,actor,origin,destination,quantity,target);
    }
    private void require(UUID actor,State expected){
        if(state!=expected || actor==null || !actor.equals(acceptant))
            throw new IllegalStateException("Invalid actor or transition");
    }
    public DeliveryLot reserve(UUID actor){
        if(state!=State.OFFERED || actor==null)throw new IllegalStateException("Lot unavailable");
        return next(actor,State.RESERVED);
    }
    public DeliveryLot pickUp(UUID actor,String station){
        require(actor,State.RESERVED);
        if(!origin.equals(station))throw new IllegalStateException("Wrong origin");
        return next(actor,State.PICKED_UP);
    }
    public DeliveryLot deliver(UUID actor,String station){
        require(actor,State.PICKED_UP);
        if(!destination.equals(station))throw new IllegalStateException("Wrong destination");
        return next(actor,State.DELIVERED);
    }
    public DeliveryLot cancel(UUID actor){
        require(actor,State.RESERVED);
        return next(actor,State.CANCELLED);
    }
    /** Caller must confirm physical return of the complete lot at its origin before committing. */
    public DeliveryLot returnAndCancel(UUID actor,String station,int returnedQuantity){
        require(actor,State.PICKED_UP);
        if(!origin.equals(station)||returnedQuantity!=quantity)
            throw new IllegalStateException("Complete return required");
        return next(actor,State.CANCELLED);
    }
}
