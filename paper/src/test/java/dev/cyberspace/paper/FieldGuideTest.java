package dev.cyberspace.paper;
import java.nio.file.*;import java.util.*;
public final class FieldGuideTest{
 static void check(boolean b){if(!b)throw new AssertionError("Field guide");}
 public static void main(String[] args)throws Exception{
  var dir=Files.createTempDirectory("nd-fieldguide");var file=dir.resolve("ledger");var s=new ResidentStore(file);var p=UUID.randomUUID();
  var e=new ResidentEconomy(s);var sewer=new SewerFood(s,e);
  check(FieldGuide.recorded(s,p)==0&&FieldGuide.Entry.values().length==5);
  check(sewer.admit(0,1000,0)&&sewer.hunt(p,0,sewer.generation(0),1000,20));
  check(FieldGuide.recorded(s,p)==1&&FieldGuide.count(s,p,FieldGuide.Entry.RAT)==1);
  s=new ResidentStore(file);check(FieldGuide.recorded(s,p)==1&&FieldGuide.count(s,p,FieldGuide.Entry.RAT)==1);
  check(FieldGuide.species(Wildlife.Species.MUTANT,3)==FieldGuide.Entry.BITE&&FieldGuide.species(Wildlife.Species.MUTANT,4)==FieldGuide.Entry.SPORE);
  Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_FIELD_GUIDE_PASS");
 }
}
