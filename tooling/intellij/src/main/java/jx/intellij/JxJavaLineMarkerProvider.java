package jx.intellij;

import com.intellij.codeInsight.daemon.GutterIconDescriptor;
import com.intellij.codeInsight.daemon.LineMarkerInfo;
import com.intellij.codeInsight.daemon.LineMarkerProviderDescriptor;
import com.intellij.codeInsight.daemon.LineMarkerProviders;
import com.intellij.codeInsight.daemon.LineMarkerSettings;
import com.intellij.codeInsight.daemon.impl.JavaLineMarkerProvider;
import com.intellij.codeInsight.daemon.impl.GutterTooltipHelper;
import com.intellij.codeInsight.daemon.impl.MarkerType;
import com.intellij.codeInsight.navigation.PsiTargetNavigator;
import com.intellij.icons.AllIcons;
import com.intellij.java.JavaBundle;
import com.intellij.lang.injection.InjectedLanguageManager;
import com.intellij.lang.java.JavaLanguage;
import com.intellij.openapi.editor.markup.GutterIconRenderer;
import com.intellij.openapi.fileEditor.OpenFileDescriptor;
import com.intellij.ide.util.EditSourceUtil;
import com.intellij.ui.awt.RelativePoint;
import com.intellij.openapi.actionSystem.IdeActions;
import com.intellij.openapi.module.ModuleUtilCore;
import com.intellij.openapi.progress.ProgressManager;
import com.intellij.openapi.project.DumbService;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiIdentifier;
import com.intellij.psi.PsiMethod;
import com.intellij.psi.PsiModifier;
import com.intellij.psi.PsiTypeParameter;
import com.intellij.psi.SmartPointerManager;
import com.intellij.psi.search.searches.OverridingMethodsSearch;
import com.intellij.psi.search.PsiSearchHelper;
import com.intellij.psi.search.GlobalSearchScope;
import com.intellij.psi.search.searches.SuperMethodsSearch;
import com.intellij.psi.search.searches.ClassInheritorsSearch;
import com.intellij.psi.util.PsiUtil;
import com.intellij.psi.util.MethodSignatureUtil;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import javax.swing.Icon;
import org.jetbrains.annotations.NotNull;

/** Native Java inheritance queries/actions, anchored exclusively to copied authored identifiers.
 * Native providers construct markers before mapping injected offsets, which the pinned SDK
 * checks against the shorter host file. Only the display anchor is adapted here; Java owns
 * hierarchy resolution, tooltip contents and navigation of the original injected method. */
public final class JxJavaLineMarkerProvider extends LineMarkerProviderDescriptor {
    @Override public String getName() { return "Java inheritance in JX"; }

    @Override public LineMarkerInfo<?> getLineMarkerInfo(@NotNull PsiElement element) {
        PsiIdentifier identifier = declarationIdentifier(element);
        if (identifier == null || !(identifier.getParent() instanceof PsiMethod method)) return null;
        var signature = SuperMethodsSearch.search(method, null, true, false).findFirst();
        if (signature == null) return null;
        boolean overrides = method.hasModifierProperty(PsiModifier.ABSTRACT)
                == signature.getMethod().hasModifierProperty(PsiModifier.ABSTRACT);
        if (!enabled(overrides ? "java.overriding" : "java.implementing")) return null;
        return marker(element, identifier, MarkerType.OVERRIDING_METHOD,
                overrides ? AllIcons.Gutter.OverridingMethod : AllIcons.Gutter.ImplementingMethod,
                GutterIconRenderer.Alignment.LEFT);
    }

    @Override public void collectSlowLineMarkers(@NotNull List<? extends PsiElement> elements,
                                                 @NotNull Collection<? super LineMarkerInfo<?>> result) {
        for (PsiElement element : elements) {
            ProgressManager.checkCanceled();
            PsiIdentifier identifier = declarationIdentifier(element);
            if (identifier == null) continue;
            if (identifier.getParent() instanceof PsiClass type) {
                if (!type.hasModifierProperty(PsiModifier.FINAL) && !"java.lang.Object".equals(type.getQualifiedName())
                        && enabled(type.isInterface() ? "java.implemented" : "java.overridden")
                        && !inheritingClasses(type, 1).isEmpty())
                    result.add(marker(element, identifier, MarkerType.SUBCLASSED_CLASS,
                            type.isInterface() ? AllIcons.Gutter.ImplementedMethod : AllIcons.Gutter.OverridenMethod,
                            GutterIconRenderer.Alignment.RIGHT));
                continue;
            }
            var method = (PsiMethod) identifier.getParent();
            boolean abstractMethod = method.hasModifierProperty(PsiModifier.ABSTRACT);
            if (!enabled(abstractMethod ? "java.implemented" : "java.overridden")
                    || !PsiUtil.canBeOverridden(method)
                    || overridingMethods(method, 1).isEmpty()) continue;
            result.add(marker(element, identifier, MarkerType.OVERRIDDEN_METHOD,
                    abstractMethod ? AllIcons.Gutter.ImplementedMethod : AllIcons.Gutter.OverridenMethod,
                    GutterIconRenderer.Alignment.RIGHT));
        }
    }

    private static List<PsiClass> inheritingClasses(PsiClass type, int limit) {
        var file = InjectedLanguageManager.getInstance(type.getProject()).getTopLevelFile(type);
        var module = ModuleUtilCore.findModuleForPsiElement(file);
        if (module == null) return List.of();
        var scope = PsiSearchHelper.getInstance(type.getProject()).getUseScope(type)
                .intersectWith(GlobalSearchScope.moduleWithDependentsScope(module));
        var found = new ArrayList<PsiClass>();
        ClassInheritorsSearch.search(type, scope, true).forEach(candidate -> {
            ProgressManager.checkCanceled();
            if (candidate.isInheritor(type, true)) found.add(candidate);
            return found.size() < limit;
        });
        return List.copyOf(found);
    }

    private static String subclassTooltip(PsiClass type) {
        var classes = inheritingClasses(type, 6);
        if (classes.isEmpty()) return null;
        String key = type.isInterface() ? "tooltip.is.implemented.by" : "tooltip.is.subclassed.by";
        if (classes.size() > 5) return GutterTooltipHelper.getTooltipText(List.of(), JavaBundle.message(
                type.isInterface() ? "tooltip.is.implemented.by.several.subclasses" : "tooltip.is.overridden.by.several.subclasses"),
                true, IdeActions.ACTION_GOTO_IMPLEMENTATION);
        return GutterTooltipHelper.getTooltipText(classes, JavaBundle.message(key), true, IdeActions.ACTION_GOTO_IMPLEMENTATION);
    }

    private static List<PsiMethod> overridingMethods(PsiMethod method, int limit) {
        var file = InjectedLanguageManager.getInstance(method.getProject()).getTopLevelFile(method);
        var module = ModuleUtilCore.findModuleForPsiElement(file);
        if (module == null) return List.of();
        var scope = PsiSearchHelper.getInstance(method.getProject()).getUseScope(method)
                .intersectWith(GlobalSearchScope.moduleWithDependentsScope(module));
        var found = new ArrayList<PsiMethod>();
        OverridingMethodsSearch.search(method, scope, true).forEach(candidate -> {
            ProgressManager.checkCanceled();
            // The injected member's additional project scope can expose indexed names
            // whose superclass is not resolvable from the candidate's own module.
            // Recheck the actual Java hierarchy/signature, not just the index candidate.
            if (MethodSignatureUtil.isSuperMethod(method, candidate)) found.add(candidate);
            return found.size() < limit;
        });
        return List.copyOf(found);
    }

    private static String overriddenTooltip(PsiMethod method) {
        var methods = overridingMethods(method, 6);
        if (methods.isEmpty()) return null;
        String key = method.hasModifierProperty(PsiModifier.ABSTRACT)
                ? "tooltip.is.implemented.in" : "tooltip.is.overridden.in";
        if (methods.size() > 5) return GutterTooltipHelper.getTooltipText(List.of(),
                JavaBundle.message(key + ".several.subclasses"), true, IdeActions.ACTION_GOTO_IMPLEMENTATION);
        return GutterTooltipHelper.getTooltipText(methods, JavaBundle.message(key), true, IdeActions.ACTION_GOTO_IMPLEMENTATION);
    }

    private static PsiIdentifier declarationIdentifier(PsiElement element) {
        if (element.getFirstChild() != null || !(element.getParent() instanceof JxJavaInjectionHost)
                || element.getNode().getElementType() != JxLexer.TEXT || DumbService.isDumb(element.getProject())) return null;
        var view = JxSourceNavigation.view(element.getContainingFile());
        if (view.isEmpty()) return null;
        var source = view.orElseThrow();
        var offset = source.source().sourceMap().generatedOffset(element.getTextOffset() - source.hostOffset());
        if (offset.isEmpty()) return null;
        var java = source.javaFile().findElementAt(offset.getAsInt());
        if (!(java instanceof PsiIdentifier identifier) || !source.copied(identifier).filter(element.getTextRange()::equals).isPresent()) return null;
        boolean declared = identifier.getParent() instanceof PsiMethod method && method.getNameIdentifier() == identifier
                || identifier.getParent() instanceof PsiClass type && !(type instanceof PsiTypeParameter) && type.getNameIdentifier() == identifier;
        if (!declared) return null;
        return identifier;
    }

    private static boolean enabled(String id) {
        for (var provider : LineMarkerProviders.getInstance().allForLanguage(JavaLanguage.INSTANCE)) {
            if (!(provider instanceof JavaLineMarkerProvider java)) continue;
            if (!LineMarkerSettings.getSettings().isEnabled(java)) return false;
            for (GutterIconDescriptor.Option option : java.getOptions())
                if (option.getId().equals(id)) return option.isEnabled();
        }
        return false;
    }

    private static LineMarkerInfo<PsiElement> marker(PsiElement host, PsiIdentifier java, MarkerType type,
                                                    Icon icon, GutterIconRenderer.Alignment alignment) {
        var pointer = SmartPointerManager.getInstance(host.getProject()).createSmartPsiElementPointer(java);
        return new LineMarkerInfo<>(host, host.getTextRange(), icon, ignored -> {
            var current = pointer.getElement();
            if (current == null) return null;
            if (type == MarkerType.SUBCLASSED_CLASS && current.getParent() instanceof PsiClass declaration)
                return subclassTooltip(declaration);
            return type == MarkerType.OVERRIDDEN_METHOD && current.getParent() instanceof PsiMethod method
                    ? overriddenTooltip(method) : type.getTooltip().fun(current);
        }, (event, ignored) -> {
            var current = pointer.getElement();
            if (current == null) return;
            if (type == MarkerType.SUBCLASSED_CLASS && current.getParent() instanceof PsiClass declaration) {
                new PsiTargetNavigator<PsiClass>(() -> inheritingClasses(declaration, Integer.MAX_VALUE))
                        .navigate(new RelativePoint(event), "Implementations of " + declaration.getName(), declaration.getProject(),
                                JxJavaLineMarkerProvider::navigateTarget);
            } else if (type == MarkerType.OVERRIDDEN_METHOD && current.getParent() instanceof PsiMethod method) {
                // GotoImplementation's default method search uses the injected file-local
                // scope. Supply the existing project-symbol scope to the same native
                // method query and native target navigator; do not copy/wrap Java PSI.
                new PsiTargetNavigator<PsiMethod>(() -> overridingMethods(method, Integer.MAX_VALUE))
                        .navigate(new RelativePoint(event), "Implementations of " + method.getName(), method.getProject(),
                                JxJavaLineMarkerProvider::navigateTarget);
            } else type.getNavigationHandler().navigate(event, current);
        }, alignment, () -> "Java inheritance");
    }

    private static boolean navigateTarget(PsiElement target) {
        var authored = InjectedLanguageManager.getInstance(target.getProject()).getTopLevelFile(target);
        if (authored != null && authored.getFileType() == JxFileType.INSTANCE) {
            PsiElement identifier = target instanceof PsiMethod method ? method.getNameIdentifier()
                    : target instanceof PsiClass type ? type.getNameIdentifier() : null;
            var range = JxSourceNavigation.view(authored).flatMap(view -> view.copied(identifier));
            if (range.isEmpty() || authored.getVirtualFile() == null) return false;
            new OpenFileDescriptor(target.getProject(), authored.getVirtualFile(), range.orElseThrow().getStartOffset()).navigate(true);
            return true;
        }
        return EditSourceUtil.navigateToPsiElement(target);
    }
}
