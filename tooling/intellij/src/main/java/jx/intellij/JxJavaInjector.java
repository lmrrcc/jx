package jx.intellij;

import com.intellij.lang.injection.MultiHostInjector;
import com.intellij.lang.injection.MultiHostRegistrar;
import com.intellij.lang.java.JavaLanguage;
import com.intellij.openapi.progress.ProgressManager;
import com.intellij.openapi.util.TextRange;
import com.intellij.psi.PsiElement;
import java.util.List;
import org.jetbrains.annotations.NotNull;

/** One native Java compilation unit, with only exact copied source ranges editable. */
public final class JxJavaInjector implements MultiHostInjector {
    @Override public @NotNull List<Class<? extends PsiElement>> elementsToInjectIn() { return List.of(JxJavaInjectionHost.class); }
    @Override public void getLanguagesToInject(@NotNull MultiHostRegistrar registrar, @NotNull PsiElement context) {
        if (!(context instanceof JxJavaInjectionHost host)) return;
        var projected = JxJavaProjection.getInstance(host.getProject()).forHost(host);
        if (projected.isEmpty()) return;
        var source = projected.orElseThrow();
        var copied = source.sourceMap().segments().stream().filter(segment -> segment.linear() && segment.length() > 0).toList();
        if (copied.isEmpty()) return;
        registrar.startInjecting(JavaLanguage.INSTANCE);
        for (int index = 0; index < copied.size(); index++) {
            ProgressManager.checkCanceled();
            var segment = copied.get(index);
            String prefix = index == 0 ? source.javaSource().substring(0, segment.generatedStart()) : "";
            int end = segment.generatedStart() + segment.length();
            int next = index + 1 < copied.size() ? copied.get(index + 1).generatedStart() : source.javaSource().length();
            // Keep generated gaps with the preceding copied shred. Native field
            // insertion repeats a no-op replacement at that shred's end; giving
            // the next shred a prefix makes the SDK advance its start past end.
            // Text and editable source ranges remain exactly the same.
            String suffix = source.javaSource().substring(end, next);
            registrar.addPlace(prefix, suffix, host, new TextRange(segment.sourceStart(), segment.sourceStart() + segment.length()));
        }
        registrar.doneInjecting();
    }
}
