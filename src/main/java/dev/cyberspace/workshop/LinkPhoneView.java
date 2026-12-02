package dev.cyberspace.workshop;

import com.google.gson.Gson;
import java.util.List;

/** Bounded display-only snapshot. No player UUID, inventory or mutation authority crosses the wire. */
public record LinkPhoneView(boolean signal,int credits,int renown,List<Row> messages,List<Row> contacts,List<Row> jobs,List<Row> history,List<Row> receipts,List<Row> district,List<Row> conversations,List<Row> careers){
    private static final Gson GSON=new Gson();
    public record Row(String id,String key,String title,String subtitle,String body,boolean unread,boolean reply,String choice){
        public Row{
            if(id==null||key==null||title==null||subtitle==null||body==null||choice==null
                    ||id.length()>64||key.length()>96||title.length()>96||subtitle.length()>160||body.length()>640||choice.length()>16)
                throw new IllegalArgumentException("Invalid phone row");
        }
    }
    public LinkPhoneView{
        messages=bounded(messages,20);contacts=bounded(contacts,9);jobs=bounded(jobs,10);
        history=bounded(history,32);receipts=bounded(receipts,32);district=bounded(district,13);conversations=bounded(conversations,24);careers=bounded(careers,40);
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
    public String encode(){
        String text=GSON.toJson(this);
        // Trim oldest optional records rather than dropping the whole phone packet.
        int c=conversations.size(),h=history.size(),r=receipts.size();
        while(text.length()>30000&&(c>0||h>0||r>0)){
            if(c>0)c--;else if(h>0)h--;else r--;
            text=GSON.toJson(new LinkPhoneView(signal,credits,renown,messages,contacts,jobs,history.subList(0,h),receipts.subList(0,r),district,conversations.subList(0,c),careers));
        }
        if(text.length()>30000)throw new IllegalArgumentException("Phone snapshot too large");
        return text;
    }
    public static LinkPhoneView decode(String text){
        if(text==null||text.length()>30000)throw new IllegalArgumentException("Invalid snapshot size");
        var view=GSON.fromJson(text,LinkPhoneView.class);
        if(view==null)throw new IllegalArgumentException("Missing snapshot");
        return view;
    }
}
