import com.sun.source.util.JavacTask;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaFileObject;
import javax.tools.ToolProvider;
import java.util.List;
import java.util.Locale;

/** Syntax-only validation when the Android SDK and Gradle dependencies are unavailable. */
public final class PlayerJavacParse {
    public static void main(String[] files) throws Exception {
        var compiler = ToolProvider.getSystemJavaCompiler();
        var diagnostics = new DiagnosticCollector<JavaFileObject>();
        try (var manager = compiler.getStandardFileManager(diagnostics, Locale.ROOT, null)) {
            var task = (JavacTask) compiler.getTask(null, manager, diagnostics,
                    List.of("-source", "17", "-proc:none", "-Xlint:-options"), null,
                    manager.getJavaFileObjectsFromStrings(List.of(files)));
            for (var ignored : task.parse()) {}
            for (var report : diagnostics.getDiagnostics()) {
                if (report.getKind() == Diagnostic.Kind.ERROR) {
                    throw new IllegalStateException(report.toString());
                }
            }
            System.out.println("Player Android Java syntax: " + files.length + " files passed");
        }
    }
}
