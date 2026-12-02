package jx.maven;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import jx.compiler.HttpApiGenerator;
import org.apache.maven.artifact.DependencyResolutionRequiredException;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.*;
import org.apache.maven.project.MavenProject;

/** Generate cancellable browser clients or strict Spring MVC adapters from portable HTTP contracts. */
@Mojo(name = "http-apis", defaultPhase = LifecyclePhase.GENERATE_SOURCES,
        requiresDependencyResolution = ResolutionScope.COMPILE, threadSafe = true)
public final class HttpApisMojo extends AbstractMojo {
    @Parameter(defaultValue = "${project}", readonly = true, required = true)
    private MavenProject project;
    /** Fully qualified @HttpApi interfaces in compiled dependency artifacts. */
    @Parameter(required = true)
    private List<String> apiTypes = List.of();
    /** browser or spring. Server dependencies never enter the browser output. */
    @Parameter(defaultValue = "browser", property = "jx.apiTarget")
    private String apiTarget;
    @Parameter(defaultValue = "${project.build.directory}/generated-sources/jx-http", required = true)
    private File apiOutputDirectory;
    @Parameter(defaultValue = "${project.build.directory}/jx/http", required = true)
    private File apiMetadataDirectory;

    @Override public void execute() throws MojoExecutionException, MojoFailureException {
        try {
            var target = HttpApiGenerator.Target.valueOf(apiTarget.toUpperCase(Locale.ROOT));
            var sources = new HttpApiGenerator().generate(apiTypes == null ? List.of() : apiTypes,
                    project.getCompileClasspathElements().stream().map(Path::of).toList(), target);
            var result = new ContractSourceOutput().write(ContractSourceOutput.Profile.HTTP, sources,
                    apiOutputDirectory.toPath(), apiMetadataDirectory.toPath(), Path.of(project.getBuild().getOutputDirectory()));
            project.addCompileSourceRoot(apiOutputDirectory.getAbsolutePath());
            getLog().info("JX HTTP contracts: " + result.written() + " changed, " + result.removed() + " removed");
        } catch (IllegalArgumentException invalid) {
            throw new MojoFailureException("Cannot generate HTTP contracts (apiTarget must be browser or spring): " + invalid.getMessage(), invalid);
        } catch (IOException | DependencyResolutionRequiredException failure) {
            throw new MojoExecutionException("Cannot generate HTTP contracts", failure);
        }
    }
}
