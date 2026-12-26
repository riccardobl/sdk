package com.jme3.gde.codecheck.hints;

import com.sun.source.tree.BlockTree;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.VariableTree;
import com.sun.source.util.TreePath;
import com.sun.source.util.TreePathScanner;
import com.sun.source.util.Trees;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.lang.model.element.Element;
import org.netbeans.api.java.source.CompilationInfo;
import org.netbeans.spi.editor.hints.ErrorDescription;
import org.netbeans.spi.editor.hints.Fix;
import org.netbeans.spi.editor.hints.Severity;
import org.netbeans.spi.java.hints.ErrorDescriptionFactory;
import org.netbeans.spi.java.hints.Hint;
import org.netbeans.spi.java.hints.HintContext;
import org.netbeans.spi.java.hints.JavaFix;
import org.netbeans.spi.java.hints.TriggerTreeKind;
import org.openide.util.NbBundle;

@Hint(id = "#TempVarsHint.id", displayName = "#TempVarsHint.display-name",
        description = "#TempVarsHint.description", severity = Severity.WARNING,
        category = "general")
@NbBundle.Messages({
    "TempVarsHint.display-name=TempVars might not be released",
    "TempVarsHint.id=TempVars release check",
    "TempVarsHint.description=Checks local TempVars acquisitions for a corresponding release() call.",
    "TempVarsHint.fix-text=Add a release() call at the end of the method",})
public class TempVarsHint {

    @TriggerTreeKind(Tree.Kind.METHOD)
    public static List<ErrorDescription> hint(HintContext ctx) {
        CompilationInfo info = ctx.getInfo();
        var positions = info.getTrees().getSourcePositions();
        var unit = info.getCompilationUnit();
        var warnings = new ArrayList<ErrorDescription>();
        for (VariableTree variable : unreleased(ctx.getPath(), info.getTrees())) {
            int start = (int) positions.getStartPosition(unit, variable);
            int end = (int) positions.getEndPosition(unit, variable);
            if (start >= 0 && end >= start) {
                // Appending a release outside the variable's block or after a return is invalid.
                var body = ((MethodTree) ctx.getPath().getLeaf()).getBody();
                Fix[] fixes = !body.getStatements().isEmpty() && body.getStatements().getLast() == variable
                        ? new Fix[]{new FixImpl(info, ctx.getPath(), variable.getName().toString()).toEditorFix()}
                        : new Fix[0];
                warnings.add(ErrorDescriptionFactory.forSpan(ctx, start, end,
                        Bundle.TempVarsHint_display_name(), fixes));
            }
        }
        return warnings;
    }

    /** Match symbols, not names. This is a missing-call check, not a control-flow proof. */
    static List<VariableTree> unreleased(TreePath method, Trees trees) {
        Map<Element, VariableTree> acquired = new LinkedHashMap<>();
        new TreePathScanner<Void, Void>() {
            @Override public Void visitVariable(VariableTree variable, Void unused) {
                if (variable.getInitializer() instanceof MethodInvocationTree call) {
                    var value = trees.getElement(getCurrentPath());
                    var factory = trees.getElement(new TreePath(getCurrentPath(), call));
                    if (value != null && factory != null && factory.getSimpleName().contentEquals("get")
                            && factory.getEnclosingElement().toString().equals("com.jme3.util.TempVars")) {
                        acquired.put(value, variable);
                    }
                }
                return super.visitVariable(variable, unused);
            }

            @Override public Void visitMethodInvocation(MethodInvocationTree call, Void unused) {
                if (call.getMethodSelect() instanceof MemberSelectTree select
                        && select.getIdentifier().contentEquals("release") && call.getArguments().isEmpty()) {
                    var target = new TreePath(getCurrentPath(), select);
                    acquired.remove(trees.getElement(new TreePath(target, select.getExpression())));
                }
                return super.visitMethodInvocation(call, unused);
            }

            @Override public Void visitClass(ClassTree tree, Void unused) { return null; }
            @Override public Void visitLambdaExpression(LambdaExpressionTree tree, Void unused) { return null; }
        }.scan(method, null);
        return List.copyOf(acquired.values());
    }

    private static final class FixImpl extends JavaFix {
        private final String name;

        FixImpl(CompilationInfo info, TreePath path, String name) {
            super(info, path);
            this.name = name;
        }

        @Override protected String getText() {
            return Bundle.TempVarsHint_fix_text();
        }

        @Override protected void performRewrite(JavaFix.TransformationContext tc) {
            var wc = tc.getWorkingCopy();
            BlockTree body = ((MethodTree) tc.getPath().getLeaf()).getBody();
            if (body == null || body.getStatements().isEmpty()
                    || !(body.getStatements().getLast() instanceof VariableTree variable)
                    || !variable.getName().contentEquals(name)) {
                return;
            }
            var make = wc.getTreeMaker();
            var release = make.MethodInvocation(List.of(),
                    make.MemberSelect(make.Identifier(name), "release"), List.of());
            wc.rewrite(body, make.addBlockStatement(body, make.ExpressionStatement(release)));
        }
    }
}
