package com.jme3.gde.codecheck.hints;

import com.sun.source.tree.MethodTree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.TreePathScanner;
import com.sun.source.util.Trees;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TempVarsHintTest {
    @Test void tracksAcquisitionsAcrossBlocksBySymbol() throws Exception {
        var source = new SimpleJavaFileObject(URI.create("string:///Example.java"), JavaFileObject.Kind.SOURCE) {
            @Override public CharSequence getCharContent(boolean ignoreEncodingErrors) {
                return """
                    package com.jme3.util;
                    class TempVars {
                        static TempVars get() { return new TempVars(); }
                        void release() {}
                    }
                    class Example {
                        void ok() { TempVars t = TempVars.get(); try {} finally { t.release(); } }
                        void leak() { try { var t = TempVars.get(); } finally {} }
                        void scopes() { { var t = TempVars.get(); } { var t = TempVars.get(); t.release(); } }
                        void borrowed(TempVars source) { TempVars t = source; }
                        void deferred() { var t = TempVars.get(); Runnable r = () -> t.release(); }
                    }
                    """;
            }
        };
        var compiler = ToolProvider.getSystemJavaCompiler();
        try (var files = compiler.getStandardFileManager(null, null, null)) {
            var task = (JavacTask) compiler.getTask(null, files, null, List.of("-proc:none"), null, List.of(source));
            var unit = task.parse().iterator().next();
            task.analyze();
            var trees = Trees.instance(task);
            Map<String, Integer> counts = new LinkedHashMap<>();
            new TreePathScanner<Void, Void>() {
                @Override public Void visitMethod(MethodTree method, Void unused) {
                    counts.put(method.getName().toString(), TempVarsHint.unreleased(getCurrentPath(), trees).size());
                    return null;
                }
            }.scan(unit, null);
            assertEquals(0, counts.get("ok"));
            assertEquals(1, counts.get("leak"));
            assertEquals(1, counts.get("scopes"));
            assertEquals(0, counts.get("borrowed"));
            assertEquals(1, counts.get("deferred"));
        }
    }
}
