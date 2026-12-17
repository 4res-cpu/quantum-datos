import com.sun.source.util.JavacTask;
import javax.tools.*;
import java.nio.file.*;
import java.util.*;
/** Validación sintáctica Java 21 sin resolver dependencias de Minecraft. No sustituye Gradle. */
public class ParseSources {
    public static void main(String[] args) throws Exception {
        var files=new ArrayList<Path>();
        for(String dir:args) try(var stream=Files.walk(Path.of(dir))) {
            stream.filter(p->p.toString().endsWith(".java")).forEach(files::add);
        }
        var c=ToolProvider.getSystemJavaCompiler(); var d=new DiagnosticCollector<JavaFileObject>();
        try(var fm=c.getStandardFileManager(d,null,java.nio.charset.StandardCharsets.UTF_8)){
            JavacTask task=(JavacTask)c.getTask(null,fm,d,List.of("-source","21","-proc:none"),null,fm.getJavaFileObjectsFromPaths(files));
            int n=0; for(var unit:task.parse())n++;
            for(var diag:d.getDiagnostics())System.out.println(diag);
            if(d.getDiagnostics().stream().anyMatch(x->x.getKind()==Diagnostic.Kind.ERROR))throw new IllegalStateException("Errores de sintaxis");
            System.out.println("Sintaxis Java 21 correcta: "+n+" archivos");
        }
    }
}
