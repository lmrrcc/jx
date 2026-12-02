package jx.maven;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugin.descriptor.PluginDescriptor;
import org.apache.maven.plugins.annotations.*;

/** Create an independent Java/React/Spring application without an existing POM.
 * Copies a bundled template atomically; executes no project code or dependency installation. */
@Mojo(name = "create", requiresProject = false, aggregator = true, threadSafe = true)
public final class CreateMojo extends AbstractMojo {
    @Parameter(property = "groupId", defaultValue = "org.example")
    private String groupId;
    @Parameter(property = "artifactId", defaultValue = "my-app")
    private String artifactId;
    /** Java package; defaults to groupId plus artifactId with hyphens replaced by underscores. */
    @Parameter(property = "package")
    private String packageName;
    /** The destination itself, not its parent. Defaults to ./artifactId. Its parent must exist. */
    @Parameter(property = "jx.directory")
    private File directory;
    @Parameter(property = "jx.template", defaultValue = "spring")
    private String template;
    @Parameter(defaultValue = "${plugin}", readonly = true, required = true)
    private PluginDescriptor plugin;

    @Override public void execute() throws MojoExecutionException, MojoFailureException {
        try {
            if (!"spring".equals(template)) throw new IllegalArgumentException("Supported template: spring");
            String selectedPackage = packageName == null ? groupId + "." + artifactId.replace('-', '_') : packageName;
            var coordinates = new ProjectCreation.Coordinates(groupId, artifactId, selectedPackage, plugin.getVersion());
            Path destination = new ProjectCreation().create(directory == null ? Path.of(artifactId) : directory.toPath(), coordinates);
            getLog().info("Created JX application: " + destination);
            getLog().info("See README.md for the pinned toolchain, build and development commands.");
        } catch (IllegalArgumentException invalid) {
            throw new MojoFailureException(invalid.getMessage(), invalid);
        } catch (IOException failure) {
            throw new MojoExecutionException("Cannot create JX application: " + failure.getMessage(), failure);
        }
    }
}
