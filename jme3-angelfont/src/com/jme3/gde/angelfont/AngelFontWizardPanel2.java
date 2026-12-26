/*
 * To change this template, choose Tools | Templates
 * and open the template in the editor.
 */
package com.jme3.gde.angelfont;

import java.awt.Component;
import javax.swing.event.ChangeListener;
import org.openide.WizardDescriptor;
import org.openide.util.HelpCtx;

@SuppressWarnings({"unchecked", "rawtypes"})
public class AngelFontWizardPanel2 implements WizardDescriptor.Panel {

    /**
     * The visual component that displays this panel. If you need to access the
     * component from this class, just use getComponent().
     */
    private AngelFontVisualPanel2 component;

    // Get the visual component for the panel. In this template, the component
    // is kept separate. This can be more efficient: if the wizard is created
    // but never displayed, or not all panels are displayed, it is better to
    // create only those which really need to be visible.
    public Component getComponent() {
        if (component == null) {
            component = new AngelFontVisualPanel2();
            component.addPropertyChangeListener("canExport", event -> changes.fireChange());
        }
        return component;
    }

    public HelpCtx getHelp() {
        // Show no Help button for this panel:
        return HelpCtx.DEFAULT_HELP;
        // If you have context help:
        // return new HelpCtx(SampleWizardPanel1.class);
    }

    private final org.openide.util.ChangeSupport changes = new org.openide.util.ChangeSupport(this);

    @Override public boolean isValid() {
        return component != null && component.canExport();
    }

    @Override public void addChangeListener(ChangeListener listener) {
        changes.addChangeListener(listener);
    }

    @Override public void removeChangeListener(ChangeListener listener) {
        changes.removeChangeListener(listener);
    }

    public void readSettings(Object settings) {
        component.setFont((String)((WizardDescriptor)settings).getProperty("font_name"));
    }

    public void storeSettings(Object settings) {
        ((WizardDescriptor)settings).putProperty("font_style", component.style);
        ((WizardDescriptor)settings).putProperty("font_size", component.fontSize);
        ((WizardDescriptor)settings).putProperty("image_size", component.imageSize);
        ((WizardDescriptor)settings).putProperty("file_name", component.getFileName());
        ((WizardDescriptor)settings).putProperty("padding_x", component.paddingX);
        ((WizardDescriptor)settings).putProperty("padding_y", component.paddingY);
        ((WizardDescriptor)settings).putProperty("letter_spacing", component.letterSpacing);
        ((WizardDescriptor)settings).putProperty("first_char", component.charRangeStart);
        ((WizardDescriptor)settings).putProperty("last_char", component.charRangeEnd);
    }
}
