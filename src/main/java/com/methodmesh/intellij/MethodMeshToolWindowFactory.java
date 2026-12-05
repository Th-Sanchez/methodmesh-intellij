package com.methodmesh.intellij;

import com.intellij.openapi.project.DumbAware;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Key;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowFactory;
import com.intellij.openapi.wm.ToolWindowManager;
import com.intellij.ui.content.Content;
import com.intellij.ui.content.ContentFactory;
import org.jetbrains.annotations.NotNull;

public final class MethodMeshToolWindowFactory implements ToolWindowFactory, DumbAware {

    public static final String TOOL_WINDOW_ID = "MethodMesh";
    private static final Key<MethodMeshToolWindowPanel> PANEL_KEY = Key.create("MethodMeshToolWindowPanel");

    @Override
    public void createToolWindowContent(@NotNull Project project, @NotNull ToolWindow toolWindow) {
        MethodMeshToolWindowPanel panel = new MethodMeshToolWindowPanel(project);
        Content content = ContentFactory.getInstance().createContent(panel, "", false);
        content.setDisposer(panel);
        content.putUserData(PANEL_KEY, panel);
        toolWindow.getContentManager().addContent(content);
    }

    public static void openLocation(@NotNull Project project, @NotNull String relativeFilePath, int line) {
        ToolWindow toolWindow = ToolWindowManager.getInstance(project).getToolWindow(TOOL_WINDOW_ID);
        if (toolWindow == null) {
            return;
        }
        toolWindow.activate(() -> {
            Content content = toolWindow.getContentManager().getContent(0);
            if (content == null) {
                return;
            }
            MethodMeshToolWindowPanel panel = content.getUserData(PANEL_KEY);
            if (panel != null) {
                panel.openAtLocation(relativeFilePath, line);
            }
        }, true);
    }
}
