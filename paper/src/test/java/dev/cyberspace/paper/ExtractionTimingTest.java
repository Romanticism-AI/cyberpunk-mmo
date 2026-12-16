package dev.cyberspace.paper;
import static dev.cyberspace.paper.ExtractionTiming.Attempt.*;
import dev.cyberspace.workshop.PaperDomainAccess;
public final class ExtractionTimingTest {
 static void check(boolean b){if(!b)throw new AssertionError("Extraction timing");}
 public static void main(String[] args){
  var t=new ExtractionTiming(100,160,0,2);
  check(t.attempt(100)==IGNORED&&t.attempt(138)==HIT&&t.attempt(139)==IGNORED&&t.attempt(178)==HIT&&t.attempt(218)==HIT&&t.hits()==3);
  check(t.gradeRoll(0)==0&&t.gradeRoll(95)==77&&t.attempt(260)==IGNORED);
  var early=new ExtractionTiming(100,160,0,3);
  check(early.gradeRoll(45)==45&&early.attempt(130)==MISS&&early.attempt(138)==IGNORED&&early.attempt(178)==HIT);
  for(int rank=1;rank<=10;rank++)for(int roll=0;roll<100;roll++)
   check(PaperDomainAccess.recoveryGrade(rank,3,t.gradeRoll(roll))>=PaperDomainAccess.recoveryGrade(rank,3,roll));
  System.out.println("ND_PAPER_EXTRACTION_TIMING_PASS");
 }
}
