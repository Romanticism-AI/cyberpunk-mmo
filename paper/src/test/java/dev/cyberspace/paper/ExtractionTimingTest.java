package dev.cyberspace.paper;
public final class ExtractionTimingTest {
 static void check(boolean b){if(!b)throw new AssertionError("Extraction timing");}
 public static void main(String[] args){
  var t=new ExtractionTiming(100,160,0,2);
  check(!t.strike(100)&&t.strike(138)&&!t.strike(139)&&t.strike(178)&&t.strike(218)&&t.hits()==3);
  check(t.gradeRoll(0)==18&&t.gradeRoll(95)==99);
  check(!t.strike(260));
  var empty=new ExtractionTiming(100,160,0,3);
  check(empty.gradeRoll(45)==45&&!empty.strike(130)&&empty.strike(138));
  System.out.println("ND_PAPER_EXTRACTION_TIMING_PASS");
 }
}
