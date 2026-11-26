package jx.intellij;

import com.intellij.lang.java.JavaLanguage;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.progress.ProgressManager;
import com.intellij.openapi.project.DumbService;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.roots.ProjectRootModificationTracker;
import com.intellij.openapi.util.Key;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.openapi.vfs.VirtualFileManager;
import com.intellij.psi.JavaRecursiveElementWalkingVisitor;
import com.intellij.psi.PsiAnonymousClass;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiEnumConstant;
import com.intellij.psi.PsiEnumConstantInitializer;
import com.intellij.psi.PsiManager;
import com.intellij.psi.PsiModifier;
import com.intellij.psi.PsiTypeParameter;
import com.intellij.psi.SmartPointerManager;
import com.intellij.psi.SmartPsiElementPointer;
import com.intellij.psi.search.GlobalSearchScope;
import com.intellij.psi.search.PsiSearchScopeUtil;
import com.intellij.psi.search.searches.DirectClassInheritorsSearch;
import com.intellij.util.Processor;
import com.intellij.util.QueryExecutor;
import com.intellij.psi.util.CachedValue;
import com.intellij.psi.util.CachedValueProvider;
import com.intellij.psi.util.CachedValuesManager;
import com.intellij.psi.util.PsiModificationTracker;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.NotNull;

/** Contributes original authored Java class PSI to native hierarchy searches.
 * Uses the existing bounded project projection; no detached symbols or private Java index. */
public final class JxDirectInheritorsSearch implements QueryExecutor<PsiClass, DirectClassInheritorsSearch.SearchParameters> {
    private static final Logger LOG = Logger.getInstance(JxDirectInheritorsSearch.class);
    private static final int MAX_CLASSES = 100_000;
    private static final Key<CachedValue<Map<String, List<Candidate>>>> CANDIDATES = Key.create("jx.java.direct.inheritors");
    private record Candidate(VirtualFile file, SmartPsiElementPointer<PsiClass> declaration) {}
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
        for (var entry : candidates(project).getOrDefault(base.getName(), List.of())) {
            ProgressManager.checkCanceled();
            if (!entry.file().isValid() || scope instanceof GlobalSearchScope global
                    && !JxJavaProjection.inScope(project, global, entry.file())) continue;
            var candidate = entry.declaration().getElement();
            if (candidate == null || !parameters.includeAnonymous() && candidate instanceof PsiAnonymousClass) continue;
            boolean inScope = scope instanceof GlobalSearchScope || PsiSearchScopeUtil.isInScope(scope, candidate);
            if (!inScope) {
                var file = PsiManager.getInstance(project).findFile(entry.file());
                var source = JxSourceNavigation.view(file);
                var copied = source.flatMap(view -> view.copied(anchor(candidate)));
                var host = copied.isEmpty() ? null : file.findElementAt(copied.orElseThrow().getStartOffset());
                inScope = host != null && PsiSearchScopeUtil.isInScope(scope, host);
            }
            if (inScope && !candidate.getManager().areElementsEquivalent(candidate, base)
                    && candidate.isInheritor(base, false) && !processor.process(candidate)) return false;
        }
        return true;
    }

    private static Map<String, List<Candidate>> candidates(Project project) {
        return CachedValuesManager.getManager(project).getCachedValue(project, CANDIDATES,
                () -> CachedValueProvider.Result.create(readCandidates(project),
                        PsiModificationTracker.MODIFICATION_COUNT, VirtualFileManager.getInstance(),
                        ProjectRootModificationTracker.getInstance(project), DumbService.getInstance(project).getModificationTracker()), false);
    }

    private static Map<String, List<Candidate>> readCandidates(Project project) {
        var byName = new LinkedHashMap<String, List<Candidate>>();
        int[] count = {0};
        var state = JxJavaProjection.getInstance(project).snapshot();
        for (var virtual : state.files().values()) {
            ProgressManager.checkCanceled();
            var file = PsiManager.getInstance(project).findFile(virtual);
            var view = JxSourceNavigation.view(file);
            if (view.isEmpty()) continue;
            var source = view.orElseThrow();
            var visitor = new JavaRecursiveElementWalkingVisitor() {
                @Override public void visitClass(@NotNull PsiClass candidate) {
                    ProgressManager.checkCanceled();
                    if (!(candidate instanceof PsiTypeParameter) && source.copied(anchor(candidate)).isPresent()) {
                        if (count[0] == MAX_CLASSES) { stopWalking(); return; }
                        count[0]++;
                        var entry = new Candidate(virtual, SmartPointerManager.getInstance(project).createSmartPsiElementPointer(candidate));
                        for (String name : declaredSupers(candidate)) byName.computeIfAbsent(name, ignored -> new ArrayList<>()).add(entry);
                    }
                    super.visitClass(candidate);
                }
            };
            source.javaFile().accept(visitor);
            if (count[0] == MAX_CLASSES) {
                LOG.warn("JX native hierarchy analysis exceeds its 100000-class budget; remaining declarations are not indexed");
                break;
            }
        }
        byName.replaceAll((name, entries) -> List.copyOf(entries));
        return Map.copyOf(byName);
    }

    /** Syntax-only candidate keys. Native Java resolution remains authoritative after lookup. */
    private static java.util.Set<String> declaredSupers(PsiClass type) {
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

    private static PsiElement anchor(PsiClass candidate) {
        if (candidate instanceof PsiEnumConstantInitializer && candidate.getParent() instanceof PsiEnumConstant constant)
            return constant.getNameIdentifier();
        if (candidate instanceof PsiAnonymousClass anonymous) return anonymous.getBaseClassReference();
        return candidate.getNameIdentifier();
    }
}
