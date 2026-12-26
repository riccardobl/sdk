package com.jme3.gde.codecheck.hints;

import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.TreePathScanner;
import com.sun.source.util.Trees;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ReadOnlyPrimitiveHintTest {
    @Test void checksTheReceiverAndLeavesCopiesAlone() throws Exception {
        var source = new SimpleJavaFileObject(URI.create("string:///Example.java"), JavaFileObject.Kind.SOURCE) {
            @Override public CharSequence getCharContent(boolean ignoreEncodingErrors) {
                return """
                    import com.jme3.math.Vector3f;
                    import com.jme3.scene.Node;
                    class Example {
                        void edit(Node n, Vector3f v) {
                            n.getLocalTranslation().set(v);
                            Vector3f.ZERO.set(v);
                            v.set(Vector3f.ZERO);
                            n.getLocalTranslation().clone().set(v);
                            n.setLocalTranslation(v);
                        }
                    }
                    """;
            }
        };
        var compiler = ToolProvider.getSystemJavaCompiler();
        try (var files = compiler.getStandardFileManager(null, null, null)) {
            var engine = com.jme3.scene.Node.class.getProtectionDomain().getCodeSource().getLocation();
            var options = List.of("-proc:none", "-classpath", java.nio.file.Path.of(engine.toURI()).toString());
            var task = (JavacTask) compiler.getTask(null, files, null, options, null, List.of(source));
            var unit = task.parse().iterator().next();
            task.analyze();
            var trees = Trees.instance(task);
            var results = new ArrayList<String>();
            new TreePathScanner<Void, Void>() {
                @Override public Void visitMethodInvocation(MethodInvocationTree call, Void unused) {
                    if (ReadOnlyPrimitiveHint.mutatesReadOnly(getCurrentPath(), trees)) {
                        results.add(call.toString());
                    }
                    return super.visitMethodInvocation(call, unused);
                }
            }.scan(unit, null);
            assertEquals(List.of("n.getLocalTranslation().set(v)", "Vector3f.ZERO.set(v)"), results);
        }
    }
}
