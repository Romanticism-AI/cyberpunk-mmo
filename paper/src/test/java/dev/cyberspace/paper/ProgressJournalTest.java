package dev.cyberspace.paper;
import java.nio.file.*;import java.util.*;
public final class ProgressJournalTest{
 static void check(boolean b){if(!b)throw new AssertionError("Journal");}
 public static void main(String[] args)throws Exception{
  var a=ProgressJournal.character(0);check(a.rank()==1&&a.total()==80&&a.remaining()==80);
  var b=ProgressJournal.character(1210);check(b.rank()==6&&b.current()==0&&b.remaining()>0);
  var max=ProgressJournal.character(Integer.MAX_VALUE);check(max.rank()==30&&max.capped()&&max.remaining()==0);
  var p=ProgressJournal.profession(2999);check(p.rank()==2&&p.remaining()==1);
  check(ProgressJournal.profession(18000).capped());
  var dir=Files.createTempDirectory("nd-journal");var file=dir.resolve("ledger");var s=new ResidentStore(file);var e=new ResidentEconomy(s);var id=UUID.randomUUID();
  check(s.transact(id,Map.of(),Map.of("xp",1210,"profession_xp",600,"quota_day",20,"ordinary",2,"practice_day",20,"practice",100,"profession_day",20,"profession_today",200),Map.of(),Map.of()));
  var today=ProgressJournal.today(s,e,id,20);check(today.ordinary()==1&&today.practiceRemaining()==80&&today.fullRemaining()==160);
  check(ProgressJournal.today(s,e,id,19).equals(today));
  var tomorrow=ProgressJournal.today(s,e,id,21);check(tomorrow.ordinary()==3&&tomorrow.practiceRemaining()==180&&tomorrow.fullRemaining()==360);
  check(ProgressJournal.MILESTONES.size()==5&&ProgressJournal.MILESTONES.getLast().level()==27);
  Files.delete(file);Files.delete(dir);System.out.println("ND_PAPER_PROGRESS_JOURNAL_PASS");
 }
}
