package com.jme3.gde.codecheck.hints;

import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.Tree;
import com.sun.source.util.TreePath;
import com.sun.source.util.Trees;
import java.util.Set;
import javax.lang.model.element.Element;
import javax.lang.model.element.Modifier;
import org.netbeans.spi.editor.hints.ErrorDescription;
import org.netbeans.spi.editor.hints.Severity;
import org.netbeans.spi.java.hints.ErrorDescriptionFactory;
import org.netbeans.spi.java.hints.Hint;
import org.netbeans.spi.java.hints.HintContext;
import org.netbeans.spi.java.hints.TriggerTreeKind;
import org.openide.util.NbBundle;

@Hint(id = "#ReadOnlyPrimitiveHint.id", displayName = "#ReadOnlyPrimitiveHint.display-name",
        description = "#ReadOnlyPrimitiveHint.description", severity = Severity.WARNING,
        category = "general")
@NbBundle.Messages({
    "ReadOnlyPrimitiveHint.display-name=Avoid modifying a shared or read-only jME value",
    "ReadOnlyPrimitiveHint.id=ReadOnly Primitives",
    "ReadOnlyPrimitiveHint.description=Check setters on jME math constants and spatial transform getters."
})
public class ReadOnlyPrimitiveHint {
    private static final Set<String> MATH_TYPES = Set.of("Vector2f", "Vector3f", "Vector4f",
            "Quaternion", "Matrix3f", "Matrix4f", "ColorRGBA");
    private static final Set<String> TRANSFORMS = Set.of("getLocalTranslation", "getLocalRotation",
            "getLocalScale", "getWorldTranslation", "getWorldRotation", "getWorldScale");

    @TriggerTreeKind(Tree.Kind.METHOD_INVOCATION)
    public static ErrorDescription hint(HintContext ctx) {
        return mutatesReadOnly(ctx.getPath(), ctx.getInfo().getTrees())
                ? ErrorDescriptionFactory.forName(ctx, ctx.getPath(), Bundle.ReadOnlyPrimitiveHint_display_name())
                : null;
    }

    static boolean mutatesReadOnly(TreePath path, Trees trees) {
        var call = (MethodInvocationTree) path.getLeaf();
        if (!(call.getMethodSelect() instanceof MemberSelectTree select)
                || !select.getIdentifier().toString().startsWith("set") || trees.getElement(path) == null) {
            return false;
        }
        var target = new TreePath(new TreePath(path, select), select.getExpression());
        if (target.getLeaf() instanceof MethodInvocationTree invocation) {
            target = new TreePath(target, invocation.getMethodSelect());
        }
        Element receiver = trees.getElement(target);
        if (receiver == null || receiver.getEnclosingElement() == null) {
            return false;
        }
        if (receiver.getAnnotationMirrors().stream().anyMatch(a ->
                a.getAnnotationType().toString().equals("com.jme3.system.Annotations.ReadOnly"))) {
            return true;
        }
        String owner = receiver.getEnclosingElement().toString();
        if (owner.equals("com.jme3.scene.Spatial")) {
            return TRANSFORMS.contains(receiver.getSimpleName().toString());
        }
        return receiver.getKind().isField() && receiver.getModifiers().containsAll(Set.of(Modifier.STATIC, Modifier.FINAL))
                && owner.startsWith("com.jme3.math.") && MATH_TYPES.contains(owner.substring("com.jme3.math.".length()));
    }
}
