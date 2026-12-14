package dev.cyberspace.paper;
import static dev.cyberspace.paper.DepositState.*;
public final class DepositStateTest{
 static void check(boolean v){if(!v)throw new AssertionError("Deposit presentation");}
 public static void main(String[] args){
  check(view(0,true,9999,0).status()==Status.DEPLETED);
  check(view(1,true,9999,0).status()==Status.RESERVED);
  check(view(1,false,1001,0).equals(new View(Status.RECOVERING,2)));
  check(view(1,false,1000,1000).status()==Status.AVAILABLE);
  check(view(1,false,0,1000).seconds()==0);
  System.out.println("ND_PAPER_DEPOSIT_DISPLAY_PASS");
 }
}
