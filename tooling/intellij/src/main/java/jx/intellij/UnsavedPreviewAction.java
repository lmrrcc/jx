package jx.intellij;

import com.intellij.ide.impl.TrustedProjects;
import com.intellij.openapi.actionSystem.*;
import com.intellij.openapi.project.DumbAware;
import com.intellij.openapi.roots.ProjectFileIndex;
import java.nio.file.Path;
import org.jetbrains.annotations.NotNull;

public final class UnsavedPreviewAction extends AnAction implements DumbAware {
    @Override public @NotNull ActionUpdateThread getActionUpdateThread() { return ActionUpdateThread.BGT; }
    @Override public void update(@NotNull AnActionEvent event) {
        var project = event.getProject(); var file = event.getData(CommonDataKeys.VIRTUAL_FILE);
        event.getPresentation().setEnabled(project != null && !project.isDisposed() && TrustedProjects.isTrusted(project)
                && file != null && file.isInLocalFileSystem() && ProjectFileIndex.getInstance(project).isInContent(file));
    }
    @Override public void actionPerformed(@NotNull AnActionEvent event) {
        var project = event.getProject(); var file = event.getData(CommonDataKeys.VIRTUAL_FILE);
        if (project != null && file != null && ProjectFileIndex.getInstance(project).isInContent(file))
            JxUnsavedPreviewService.getInstance(project).start(Path.of(file.getPath()));
    }
}
