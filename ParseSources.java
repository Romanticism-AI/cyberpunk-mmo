import com.sun.source.util.JavacTask;
import javax.tools.*;
import java.nio.file.*;
import java.util.*;
public class ParseSources {
 public static void main(String[] args) throws Exception {
  var c=ToolProvider.getSystemJavaCompiler();var diagnostics=new DiagnosticCollector<JavaFileObject>();
  try(var fm=c.getStandardFileManager(diagnostics,null,null);var stream=Files.walk(Path.of("src"))){
   var files=stream.filter(p->p.toString().endsWith(".java")).toList();
   var task=(JavacTask)c.getTask(null,fm,diagnostics,List.of("--release","21","-proc:none"),null,fm.getJavaFileObjectsFromPaths(files));
   int n=0;for(var ignored:task.parse())n++;
   diagnostics.getDiagnostics().forEach(System.out::println);
   if(diagnostics.getDiagnostics().stream().anyMatch(d->d.getKind()==Diagnostic.Kind.ERROR))System.exit(1);
   System.out.println("PARSE OK: "+n+" Java source files; grammar only, no dependency or type checking.");
  }
 }
}
