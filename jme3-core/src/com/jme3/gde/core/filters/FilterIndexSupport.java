package com.jme3.gde.core.filters;

import com.jme3.gde.core.filters.FilterPostProcessorNode.FilterChildren;
import com.jme3.gde.core.scene.SceneApplication;
import com.jme3.post.Filter;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.Callable;
import org.openide.nodes.Index;
import org.openide.nodes.Node;

/**
 *
 * @author Nehon
 */
public class FilterIndexSupport extends Index.Support {

    FilterPostProcessorNode fppNode;
    FilterChildren children;

    public FilterIndexSupport() {
    }

    @Override
    public Node[] getNodes() {
        return fppNode.getChildren().getNodes();
    }

    @Override
    public int getNodesCount() {
        return fppNode.getChildren().getNodesCount();
    }

    public FilterPostProcessorNode getFilterPostProcessorNode() {
        return fppNode;
    }

    public void setFilterPostProcessorNode(FilterPostProcessorNode fppNode) {
        this.fppNode = fppNode;
    }

    @Override
    public void reorder(final int[] perm) {

        SceneApplication.getApplication().enqueue(new Callable<Object>() {

            public Object call() throws Exception {
                List<Filter> filters = new ArrayList<Filter>();
                for (Iterator<Filter> it = fppNode.getFilterPostProcessor().getFilterIterator(); it.hasNext();) {
                    Filter f = it.next();
                    filters.add(f);
                }
                if (filters.size() != perm.length) {
                    return null;
                }
                // NetBeans maps each old index to its new position.
                Filter[] ordered = new Filter[perm.length];
                for (int i = 0; i < perm.length; i++) {
                    if (perm[i] < 0 || perm[i] >= ordered.length || ordered[perm[i]] != null) {
                        throw new IllegalArgumentException("Invalid filter order");
                    }
                    ordered[perm[i]] = filters.get(i);
                }
                fppNode.getFilterPostProcessor().removeAllFilters();
                for (int i = 0; i < perm.length; i++) {
                    fppNode.getFilterPostProcessor().addFilter(ordered[i]);
                }
                fppNode.setModified();
                fppNode.refresh();
                return null;
            }
        });

    }
}