package dev.cyberspace.paper;
import java.util.*;
import java.util.stream.IntStream;
public final class DirectoryPageTest{
    public static void main(String[] args){
        for(int n:new int[]{0,1,35,36,37,72,73,200}){
            var all=IntStream.range(0,n).boxed().toList();var combined=new ArrayList<Integer>();
            for(int p=0;p<DirectoryPage.pages(n);p++){var part=DirectoryPage.slice(all,p);if(part.size()>36)throw new AssertionError();combined.addAll(part);}
            if(!combined.equals(all)||DirectoryPage.index("route:999",n)!=DirectoryPage.pages(n)-1||DirectoryPage.index("route:-1",n)!=0||DirectoryPage.index("route:bad",n)!=0)throw new AssertionError();
        }
        System.out.println("ND_PAPER_DIRECTORY_PAGE_PASS");
    }
}
