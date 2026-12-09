package dev.cyberspace.workshop;

import com.google.gson.Gson;
import java.util.List;

/** Bounded display-only snapshot. No player UUID, inventory or mutation authority crosses the wire. */
public record LinkPhoneView(boolean signal,int credits,int renown,List<Row> messages,List<Row> contacts,List<Row> jobs,List<Row> history,List<Row> receipts,List<Row> district,List<Row> conversations,List<Row> careers){
    public static final int WIRE_LIMIT=128_000;
    private static final Gson GSON=new com.google.gson.GsonBuilder().disableHtmlEscaping().create();
    public record Row(String id,String key,String title,String subtitle,String body,boolean unread,boolean reply,String choice){
        public Row{
            if(id==null||key==null||title==null||subtitle==null||body==null||choice==null
                    ||id.length()>64||key.length()>96||title.length()>96||subtitle.length()>160||body.length()>640||choice.length()>16)
                throw new IllegalArgumentException("Invalid phone row");
        }
    }
    public LinkPhoneView{
        messages=bounded(messages,20);contacts=bounded(contacts,16);jobs=bounded(jobs,10);
        history=bounded(history,32);receipts=bounded(receipts,32);district=bounded(district,64);conversations=bounded(conversations,24);careers=bounded(careers,42);
    }
    private static List<Row> bounded(List<Row> rows,int max){
        if(rows==null||rows.size()>max)throw new IllegalArgumentException("Invalid phone list");
        return List.copyOf(rows);
    }
    public LinkPhoneView(boolean signal,int credits,int renown,List<Row> messages,List<Row> contacts,List<Row> jobs,List<Row> history,List<Row> receipts){
        this(signal,credits,renown,messages,contacts,jobs,history,receipts,List.of(),List.of(),List.of());
    }
    public LinkPhoneView withDistrict(Row row){return new LinkPhoneView(signal,credits,renown,messages,contacts,jobs,history,receipts,List.of(row),conversations,careers);}
    public LinkPhoneView withDirectory(List<Row> rows){
        var all=new java.util.ArrayList<>(district);all.addAll(rows);
        return new LinkPhoneView(signal,credits,renown,messages,contacts,jobs,history,receipts,all,conversations,careers);
    }
    public LinkPhoneView withConversations(List<Row> rows){return new LinkPhoneView(signal,credits,renown,messages,contacts,jobs,history,receipts,district,rows,careers);}
    public LinkPhoneView withCareers(List<Row> rows){return new LinkPhoneView(signal,credits,renown,messages,contacts,jobs,history,receipts,district,conversations,rows);}
    public static LinkPhoneView offline(){return new LinkPhoneView(false,0,0,List.of(),List.of(),List.of(),List.of(),List.of(),List.of(),List.of(),List.of());}
    private static boolean fits(String text){return text.length()<=WIRE_LIMIT&&text.getBytes(java.nio.charset.StandardCharsets.UTF_8).length<=WIRE_LIMIT;}
    private static String shorten(String text,int max){
        if(text.length()<=max)return text;
        int end=max-1;if(end>0&&Character.isHighSurrogate(text.charAt(end-1)))end--;
        return text.substring(0,end)+"…";
    }
    private static List<Row> compact(List<Row> rows,int body,int label){
        return rows.stream().map(r->new Row(r.id(),r.key(),shorten(r.title(),label),shorten(r.subtitle(),label),shorten(r.body(),body),r.unread(),r.reply(),r.choice())).toList();
    }
    public String encode(){
        String text=GSON.toJson(this);
        if(fits(text))return text;
        // Optional journals are newest first. Preserve all live contracts, actions and talents.
        int c=conversations.size(),h=history.size(),r=receipts.size();
        while(c>0||h>0||r>0){
            if(c>0)c=Math.max(0,c-4);else if(h>0)h=Math.max(0,h-4);else r=Math.max(0,r-4);
            text=GSON.toJson(new LinkPhoneView(signal,credits,renown,messages,contacts,jobs,history.subList(0,h),receipts.subList(0,r),district,conversations.subList(0,c),careers));
            if(fits(text))return text;
        }
        // Defensive fallback for extreme text: compact presentation only, never action IDs/keys.
        for(int limit:new int[]{320,160,80,32}){
            int label=Math.min(96,limit);
            text=GSON.toJson(new LinkPhoneView(signal,credits,renown,compact(messages,limit,label),compact(contacts,limit,label),compact(jobs,limit,label),List.of(),List.of(),compact(district,limit,label),List.of(),compact(careers,limit,label)));
            if(fits(text))return text;
        }
        throw new IllegalArgumentException("Phone snapshot too large");
    }
    public static LinkPhoneView decode(String text){
        if(text==null||!fits(text))throw new IllegalArgumentException("Invalid snapshot size");
        var view=GSON.fromJson(text,LinkPhoneView.class);
        if(view==null)throw new IllegalArgumentException("Missing snapshot");
        return view;
    }
}
