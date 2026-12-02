package jx.intellij;

import com.intellij.openapi.Disposable;
import com.intellij.openapi.module.Module;
import com.intellij.openapi.vfs.LocalFileSystem;
import com.intellij.psi.JavaPsiFacade;
import com.intellij.psi.search.GlobalSearchScope;
import com.intellij.testFramework.IndexingTestUtil;
import com.intellij.testFramework.PsiTestUtil;
import java.nio.file.Files;
import java.nio.file.Path;
import junit.framework.Assert;

/** Installs the actual reactor output and waits for native Java indexing, including cold IDE caches. */
final class JxTestLibraries {
    private JxTestLibraries() {}

    static void core(Disposable lifetime, Module module) {
        Path root = Path.of(System.getProperty("jx.repositoryRoot")).resolve("jx-core/target/classes");
        Assert.assertTrue("Build the real JX core before IDE acceptance tests",
                Files.isRegularFile(root.resolve("jx/ClassComponent.class")));
        var binaries = LocalFileSystem.getInstance().refreshAndFindFileByNioFile(root);
        Assert.assertNotNull("Compiled core library directory", binaries);
        binaries.refresh(false, true);
        PsiTestUtil.addLibrary(lifetime, module, "jx-core", root.getParent().toString(), root.getFileName().toString());
        IndexingTestUtil.waitUntilIndexesAreReady(module.getProject());
        Assert.assertNotNull("Native project library must expose the real compiled ClassComponent",
                JavaPsiFacade.getInstance(module.getProject()).findClass("jx.ClassComponent",
                        GlobalSearchScope.moduleWithDependenciesAndLibrariesScope(module)));
    }
}
