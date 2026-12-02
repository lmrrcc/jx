package jx.intellij;

import com.intellij.lang.annotation.*;
import com.intellij.openapi.util.TextRange;
import com.intellij.psi.*;
import org.jetbrains.annotations.NotNull;

/** Displays compiler results without replacing the native Java inspections. */
public final class JxPreviewAnnotator implements Annotator {
    @Override public void annotate(@NotNull PsiElement element, @NotNull AnnotationHolder holder) {
        if (!(element instanceof PsiFile file)) return;
        var document = PsiDocumentManager.getInstance(file.getProject()).getCachedDocument(file);
        var service = file.getProject().getServiceIfCreated(JxUnsavedPreviewService.class);
        if (document == null || service == null) return;
        for (var problem : service.problems(document))
            holder.newAnnotation("ERROR".equals(problem.severity()) ? HighlightSeverity.ERROR : HighlightSeverity.WARNING,
                    "JX preview: " + problem.message()).range(new TextRange(problem.start(), problem.end())).create();
    }
}
