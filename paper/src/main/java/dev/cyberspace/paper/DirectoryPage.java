package dev.cyberspace.paper;
import java.util.List;
/** Shared bounded directory pagination; content occupies slots 9–44 only. */
final class DirectoryPage{
    static final int SIZE=36;
    static int pages(int size){return Math.max(1,(int)(((long)size+SIZE-1)/SIZE));}
    static int requested(String kind){int i=kind.indexOf(':');if(i<0)return 0;try{return Math.max(0,Integer.parseInt(kind.substring(i+1)));}catch(NumberFormatException ex){return 0;}}
    static int index(String kind,int size){return Math.min(requested(kind),pages(size)-1);}
    static <T> List<T> slice(List<T> entries,int page){int start=Math.min(Math.max(0,page),pages(entries.size())-1)*SIZE;return List.copyOf(entries.subList(start,Math.min(entries.size(),start+SIZE)));}
}
