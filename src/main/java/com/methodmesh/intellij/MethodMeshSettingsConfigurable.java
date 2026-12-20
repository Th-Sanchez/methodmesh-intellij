package com.methodmesh.intellij;

import com.intellij.openapi.fileChooser.FileChooser;
import com.intellij.openapi.fileChooser.FileChooserDescriptor;
import com.intellij.openapi.options.Configurable;
import com.intellij.openapi.ui.TextFieldWithBrowseButton;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.util.ui.FormBuilder;
import java.nio.file.Path;
import java.util.Objects;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import org.jetbrains.annotations.Nls;
import org.jetbrains.annotations.Nullable;

public final class MethodMeshSettingsConfigurable implements Configurable {

    private TextFieldWithBrowseButton jarPathField;

    @Override
    public @Nls(capitalization = Nls.Capitalization.Title) String getDisplayName() {
        return "MethodMesh";
    }

    @Override
    public @Nullable JComponent createComponent() {
        jarPathField = new TextFieldWithBrowseButton();
        FileChooserDescriptor descriptor = new FileChooserDescriptor(true, false, true, true, false, false);
        descriptor.setTitle("Select methodmesh-standalone.jar");
        descriptor.setDescription("Choose the standalone JAR built with methodmesh-api/scripts/build-standalone");
        jarPathField.addActionListener(e -> {
            VirtualFile selected = FileChooser.chooseFile(descriptor, null, null);
            if (selected != null) {
                jarPathField.setText(selected.getPath());
            }
        });

        Path detected = MethodMeshBackendService.resolveStandaloneJarPath(null).orElse(null);
        String hintText = detected != null
                ? "Auto-detected JAR: " + detected
                : "Leave blank to use the bundled JAR or METHODMESH_JAR environment variable.";

        JPanel panel = FormBuilder.createFormBuilder()
                .addLabeledComponent(new JLabel("Standalone JAR path (optional):"), jarPathField, 1, false)
                .addComponent(new JLabel("<html><small style='color:#8A8F98'>" + hintText + "</small></html>"))
                .addComponentFillVertically(new JPanel(), 0)
                .getPanel();

        reset();
        return panel;
    }

    @Override
    public boolean isModified() {
        if (jarPathField == null) {
            return false;
        }
        String current = jarPathField.getText().trim();
        return !Objects.equals(current, MethodMeshSettings.getInstance().getStandaloneJarPath());
    }

    @Override
    public void apply() {
        if (jarPathField != null) {
            MethodMeshSettings.getInstance().setStandaloneJarPath(jarPathField.getText().trim());
        }
    }

    @Override
    public void reset() {
        if (jarPathField != null) {
            jarPathField.setText(MethodMeshSettings.getInstance().getStandaloneJarPath());
        }
    }

    @Override
    public void disposeUIResources() {
        jarPathField = null;
    }
}
