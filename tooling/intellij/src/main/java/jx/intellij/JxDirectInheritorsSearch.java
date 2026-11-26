package jx.intellij;

import com.intellij.lang.java.JavaLanguage;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.progress.ProgressManager;
import com.intellij.openapi.project.DumbService;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Key;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.JavaRecursiveElementWalkingVisitor;
import com.intellij.psi.PsiAnonymousClass;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiEnumConstant;
import com.intellij.psi.PsiEnumConstantInitializer;
import com.intellij.psi.PsiManager;
import com.intellij.psi.PsiModifier;
import com.intellij.psi.PsiTypeParameter;
import com.intellij.psi.search.GlobalSearchScope;
import com.intellij.psi.search.PsiSearchScopeUtil;
import com.intellij.psi.search.searches.DirectClassInheritorsSearch;
import com.intellij.util.Processor;
import com.intellij.util.QueryExecutor;
import java.util.LinkedHashSet;
import java.util.List;
import org.jetbrains.annotations.NotNull;

/** Contributes original authored Java class PSI to native hierarchy searches.
 * Uses the existing bounded project projection; no detached symbols or private Java index. */
public final class JxDirectInheritorsSearch implements QueryExecutor<PsiClass, DirectClassInheritorsSearch.SearchParameters> {
    private static final Key<java.util.function.Consumer<VirtualFile>> SCAN_OBSERVER = Key.create("jx.java.direct.inheritors.test.scan");
    @org.jetbrains.annotations.TestOnly
    static void observeScans(Project project, java.util.function.Consumer<VirtualFile> observer) {
        project.putUserData(SCAN_OBSERVER, observer);
    }
    static void scanned(Project project, VirtualFile file) {
        var observer = project.getUserData(SCAN_OBSERVER);
        if (observer != null) observer.accept(file);
    }
    @Override public boolean execute(@NotNull DirectClassInheritorsSearch.SearchParameters parameters,
                                     @NotNull Processor<? super PsiClass> processor) {
        return ReadAction.compute(() -> search(parameters, processor));
    }

    private static boolean search(DirectClassInheritorsSearch.SearchParameters parameters,
                                  Processor<? super PsiClass> processor) {
        if (!parameters.shouldSearchInLanguage(JavaLanguage.INSTANCE)) return true;
        var base = parameters.getClassToProcess();
        var project = base.getProject();
        if (!base.isValid() || base.getName() == null || DumbService.isDumb(project)) return true;
        // Java's sealed-hierarchy handler resolves permits through the same Java
        // element finder and already handles explicit or same-file implicit permits.
        if (parameters.restrictSealedHierarchy() && base.hasModifierProperty(PsiModifier.SEALED)) return true;
        var scope = parameters.getScope();
        for (var virtual : project.getService(JxHierarchyCandidates.class).candidates().getOrDefault(base.getName(), List.of())) {
            ProgressManager.checkCanceled();
            if (!virtual.isValid() || scope instanceof GlobalSearchScope global
                    && !JxJavaProjection.inScope(project, global, virtual)) continue;
            var file = PsiManager.getInstance(project).findFile(virtual);
            var view = JxSourceNavigation.view(file);
            if (view.isEmpty()) continue;
            var source = view.orElseThrow();
            // Summaries contain syntax, never PSI pointers. Reacquire the original
            // injected declarations so a Java dependency edit or regenerated sibling
            // projection cannot leave stale offsets, symbols or resolved relationships.
            boolean[] proceed = {true};
            var visitor = new JavaRecursiveElementWalkingVisitor() {
                @Override public void visitClass(@NotNull PsiClass candidate) {
                    ProgressManager.checkCanceled();
                    var copied = source.copied(anchor(candidate));
                    if (!(candidate instanceof PsiTypeParameter) && copied.isPresent()
                            && (parameters.includeAnonymous() || !(candidate instanceof PsiAnonymousClass))
                            && declaredSupers(candidate).contains(base.getName())) {
                        boolean inScope = scope instanceof GlobalSearchScope || PsiSearchScopeUtil.isInScope(scope, candidate);
                        if (!inScope) {
                            var host = file.findElementAt(copied.orElseThrow().getStartOffset());
                            inScope = host != null && PsiSearchScopeUtil.isInScope(scope, host);
                        }
                        if (inScope && !candidate.getManager().areElementsEquivalent(candidate, base)
                                && candidate.isInheritor(base, false) && !processor.process(candidate)) {
                            proceed[0] = false; stopWalking(); return;
                        }
                    }
                    super.visitClass(candidate);
                }
            };
            source.javaFile().accept(visitor);
            if (!proceed[0]) return false;
        }
        return true;
    }

    /** Syntax-only candidate keys. Native Java resolution remains authoritative after lookup. */
    static java.util.Set<String> declaredSupers(PsiClass type) {
        var names = new LinkedHashSet<String>();
        if (type instanceof PsiAnonymousClass anonymous) {
            var name = anonymous.getBaseClassReference().getReferenceName();
            if (name != null) names.add(name);
            return names;
        }
        var extendsList = type.getExtendsList();
        var implementsList = type.getImplementsList();
        if (extendsList != null) for (var reference : extendsList.getReferenceElements()) {
            var name = reference.getReferenceName(); if (name != null) names.add(name);
        }
        if (implementsList != null) for (var reference : implementsList.getReferenceElements()) {
            var name = reference.getReferenceName(); if (name != null) names.add(name);
        }
        if (type.isAnnotationType()) names.add("Annotation");
        else if (type.isEnum()) names.add("Enum");
        else if (type.isRecord()) names.add("Record");
        else if (!type.isInterface() && (extendsList == null || extendsList.getReferenceElements().length == 0)) names.add("Object");
        return names;
    }

    static PsiElement anchor(PsiClass candidate) {
        if (candidate instanceof PsiEnumConstantInitializer && candidate.getParent() instanceof PsiEnumConstant constant)
            return constant.getNameIdentifier();
        if (candidate instanceof PsiAnonymousClass anonymous) return anonymous.getBaseClassReference();
        return candidate.getNameIdentifier();
    }
}
