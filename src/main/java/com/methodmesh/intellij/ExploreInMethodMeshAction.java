package com.methodmesh.intellij;

import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.CommonDataKeys;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.project.DumbAware;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vfs.VirtualFile;
import java.nio.file.Path;
import org.jetbrains.annotations.NotNull;

public final class ExploreInMethodMeshAction extends AnAction implements DumbAware {

    @Override
    public @NotNull ActionUpdateThread getActionUpdateThread() {
        return ActionUpdateThread.BGT;
    }

    @Override
    public void update(@NotNull AnActionEvent e) {
        Project project = e.getProject();
        VirtualFile file = e.getData(CommonDataKeys.VIRTUAL_FILE);
        boolean enabled = project != null
                && project.getBasePath() != null
                && file != null
                && !file.isDirectory()
                && "java".equalsIgnoreCase(file.getExtension());
        e.getPresentation().setEnabledAndVisible(enabled);
    }

    @Override
    public void actionPerformed(@NotNull AnActionEvent e) {
        Project project = e.getProject();
        VirtualFile file = e.getData(CommonDataKeys.VIRTUAL_FILE);
        if (project == null || project.getBasePath() == null || file == null) {
            return;
        }

        Editor editor = e.getData(CommonDataKeys.EDITOR);
        int line = editor != null ? editor.getCaretModel().getLogicalPosition().line + 1 : 1;

        Path basePath = Path.of(project.getBasePath()).toAbsolutePath().normalize();
        Path filePath = Path.of(file.getPath()).toAbsolutePath().normalize();
        if (!filePath.startsWith(basePath)) {
            return;
        }

        String relativePath = basePath.relativize(filePath).toString().replace('\\', '/');
        MethodMeshToolWindowFactory.openLocation(project, relativePath, line);
    }
}
