package jx.maven;

import java.io.IOException;
import java.io.File;
import java.util.List;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.ResolutionScope;
import org.apache.maven.artifact.DependencyResolutionRequiredException;
import org.apache.maven.plugins.annotations.Parameter;

/** Generate ordinary Java and source maps from src/main/jx and register the source root. */
@Mojo(name = "generate", defaultPhase = LifecyclePhase.GENERATE_SOURCES, requiresDependencyResolution = ResolutionScope.COMPILE, threadSafe = true)
public final class GenerateMojo extends AbstractJxMojo {
    /** Opt-in application entry, called only when the generated neutral TeaVM main runs. */
    @Parameter(property = "jx.browserMainClass")
    private String browserMainClass;
    /** Additional static ClassComponentType fields from dependency JARs or ordinary Java. */
    @Parameter
    private List<String> browserCheckpointDescriptors = List.of();
    @Parameter(defaultValue = "${project.build.directory}/generated-sources/jx-bootstrap", property = "jx.browserBootstrapDirectory", required = true)
    private File browserBootstrapDirectory;

    @Override public void execute() throws MojoExecutionException, MojoFailureException {
        try {
            var result = new GenerationService().generate(sourceDirectory.toPath(), List.of(), outputDirectory.toPath(),
                    metadataDirectory.toPath(), classDirectory.toPath(), componentClasspath(false), Boolean.getBoolean("jx.hotReload"));
            report(result.compilation().diagnostics());
            new BrowserBootstrap().generate(result.compilation(), browserMainClass,
                    browserCheckpointDescriptors == null ? List.of() : browserCheckpointDescriptors,
                    browserBootstrapDirectory.toPath(), metadataDirectory.toPath(), classDirectory.toPath());
            project.addCompileSourceRoot(outputDirectory.getAbsolutePath());
            if (browserMainClass != null) project.addCompileSourceRoot(browserBootstrapDirectory.getAbsolutePath());
            getLog().info("JX generated " + result.written() + " changed source(s), removed " + result.deleted() + " owned source(s)");
        } catch (GenerationService.InvalidSources ex) { report(ex.diagnostics); }
        catch (IOException | IllegalStateException | IllegalArgumentException | DependencyResolutionRequiredException ex) { throw new MojoExecutionException("Cannot generate JX sources", ex); }
    }
}
