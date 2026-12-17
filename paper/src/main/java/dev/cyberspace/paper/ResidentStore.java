package dev.cyberspace.paper;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Single authoritative snapshot, not a Bukkit inventory mirror. Commit before publishing. */
public final class ResidentStore {
    private final Path file;
    private Properties state = new Properties();
    private final Map<String,Set<UUID>> positiveAccounts=new HashMap<>();
    /** Only the candidate's explicitly changed keys need to update the index after commit. */
    private static final class Candidate extends Properties{
        final Set<String> touched=new HashSet<>();
        Candidate(Properties before){super.putAll(before);touched.clear();}
        @Override public synchronized Object put(Object key,Object value){
            Object old=super.put(key,value);
            if(!Objects.equals(old,value))touched.add((String)key);
            return old;
        }
    }
    public ResidentStore(Path file) throws IOException {
        this.file=file;
        if(Files.exists(file))try(InputStream in=Files.newInputStream(file)){state.load(in);}
        else state.setProperty("schema","1");
        if(!"1".equals(state.getProperty("schema")))throw new IOException("Unknown ledger schema");
        try{
            for(String key:state.stringPropertyNames()){
                if(key.equals("schema"))continue;
                if(key.startsWith("world.")){if(Long.parseLong(state.getProperty(key))<0)throw new IllegalArgumentException("Negative world value");}
                else index(key,state);
            }
        }catch(IllegalArgumentException|IllegalStateException ex){throw new IOException("Invalid ledger data",ex);}
    }
    private void index(String key,Properties snapshot){
        if(key.equals("schema")||key.startsWith("world."))return;
        int split=key.indexOf('.');
        if(split<=0||split==key.length()-1)throw new IllegalArgumentException("Invalid account key");
        UUID account=UUID.fromString(key.substring(0,split));String field=key.substring(split+1);
        if(value(snapshot,key)>0)positiveAccounts.computeIfAbsent(field,k->new HashSet<>()).add(account);
        else{
            Set<UUID> ids=positiveAccounts.get(field);
            if(ids!=null){ids.remove(account);if(ids.isEmpty())positiveAccounts.remove(field);}
        }
    }
    public synchronized int get(UUID id,String field){return value(state,id+"."+field);}
    public synchronized int global(String field){return value(state,"world."+field);}
    public synchronized long timestamp(String field){return Long.parseLong(state.getProperty("world."+field,"0"));}
    public synchronized Set<UUID> accountsWith(String field){
        return Set.copyOf(positiveAccounts.getOrDefault(field,Set.of()));
    }
    private static int value(Properties p,String k){int v=Integer.parseInt(p.getProperty(k,"0"));if(v<0)throw new IllegalStateException("Invalid negative ledger value");return v;}
    public synchronized boolean transact(UUID id,Map<String,Integer> expected,Map<String,Integer> next,Map<String,Integer> worldExpected,Map<String,Integer> worldNext) throws IOException {
        for(var e:expected.entrySet())if(get(id,e.getKey())!=e.getValue())return false;
        for(var e:worldExpected.entrySet())if(global(e.getKey())!=e.getValue())return false;
        Candidate copy=new Candidate(state);
        for(var e:next.entrySet())put(copy,id+"."+e.getKey(),e.getValue());
        for(var e:worldNext.entrySet())put(copy,"world."+e.getKey(),e.getValue());
        save(copy);return true;
    }
    /** One durable commit for two distinct residents and shared stock. */
    public synchronized boolean transactPair(UUID a,Map<String,Integer> aExpected,Map<String,Integer> aNext,
            UUID b,Map<String,Integer> bExpected,Map<String,Integer> bNext,Map<String,Integer> worldExpected,Map<String,Integer> worldNext)throws IOException{
        if(a.equals(b))return false;
        for(var row:aExpected.entrySet())if(get(a,row.getKey())!=row.getValue())return false;
        for(var row:bExpected.entrySet())if(get(b,row.getKey())!=row.getValue())return false;
        for(var row:worldExpected.entrySet())if(global(row.getKey())!=row.getValue())return false;
        Candidate copy=new Candidate(state);
        for(var row:aNext.entrySet())put(copy,a+"."+row.getKey(),row.getValue());
        for(var row:bNext.entrySet())put(copy,b+"."+row.getKey(),row.getValue());
        for(var row:worldNext.entrySet())put(copy,"world."+row.getKey(),row.getValue());
        save(copy);return true;
    }
    /** Atomic settlement of a bounded group, including offline participants. */
    public synchronized boolean transactGroup(Map<UUID,Map<String,Integer>> expected,Map<UUID,Map<String,Integer>> next,
            Map<String,Integer> worldExpected,Map<String,Integer> worldNext)throws IOException{
        if(!expected.keySet().equals(next.keySet())||expected.isEmpty()||expected.size()>400)return false;
        for(var account:expected.entrySet())for(var entry:account.getValue().entrySet())if(get(account.getKey(),entry.getKey())!=entry.getValue())return false;
        for(var row:worldExpected.entrySet())if(global(row.getKey())!=row.getValue())return false;
        Candidate copy=new Candidate(state);
        for(var account:next.entrySet())for(var row:account.getValue().entrySet())put(copy,account.getKey()+"."+row.getKey(),row.getValue());
        for(var row:worldNext.entrySet())put(copy,"world."+row.getKey(),row.getValue());
        save(copy);return true;
    }
    public synchronized boolean transactTimed(UUID id,Map<String,Integer> expected,Map<String,Integer> next,
            Map<String,Integer> worldExpected,Map<String,Integer> worldNext,String clock,long before,long after) throws IOException {
        if(before<0||after<before||timestamp(clock)!=before)return false;
        for(var e:expected.entrySet())if(get(id,e.getKey())!=e.getValue())return false;
        for(var e:worldExpected.entrySet())if(global(e.getKey())!=e.getValue())return false;
        Candidate copy=new Candidate(state);
        for(var e:next.entrySet())put(copy,id+"."+e.getKey(),e.getValue());
        for(var e:worldNext.entrySet())put(copy,"world."+e.getKey(),e.getValue());
        copy.setProperty("world."+clock,Long.toString(after));
        save(copy);return true;
    }
    public synchronized boolean recover(UUID id,String node,long now,long cooldown,int amount,int capacity,int xp) throws IOException{
        if(amount<=0||capacity<=0||xp<0||now<0||cooldown<=0)throw new IllegalArgumentException();
        if(now<timestamp("node."+node)||get(id,"scrap")>capacity-amount)return false;
        Candidate copy=new Candidate(state);
        put(copy,id+".scrap",get(id,"scrap")+amount);
        put(copy,id+".xp",xp);
        copy.setProperty("world.node."+node,Long.toString(Math.addExact(now,cooldown)));
        save(copy);return true;
    }
    private static void put(Properties p,String key,int v){if(v<0)throw new IllegalArgumentException("Negative");p.setProperty(key,Integer.toString(v));}
    private void save(Candidate copy)throws IOException{
        Files.createDirectories(file.toAbsolutePath().getParent());
        Path temp=Files.createTempFile(file.toAbsolutePath().getParent(),"ledger-",".tmp");
        try{
            try(FileOutputStream out=new FileOutputStream(temp.toFile())){copy.store(out,"NEON DISTRICT");out.getFD().sync();}
            Files.move(temp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            state=copy;
            for(String key:copy.touched)index(key,copy);
            copy.touched.clear();
        }finally{Files.deleteIfExists(temp);}
    }
}
