package jx.maven;

import java.io.IOException;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugins.annotations.*;
import org.apache.maven.project.MavenProject;

/** Validate the template toolchain and install exact npm-lock dependencies when needed.
 * Bind once on the application's root POM with inherited=false. */
@Mojo(name = "setup", defaultPhase = LifecyclePhase.VALIDATE, threadSafe = false)
public final class SetupMojo extends AbstractMojo {
    @Parameter(defaultValue = "${project}", readonly = true, required = true)
    private MavenProject project;
    @Override public void execute() throws MojoExecutionException {
        try { BrowserTools.prepare(project.getBasedir().toPath(), getLog()); }
        catch (IOException failure) { throw new MojoExecutionException("JX tool setup failed: " + failure.getMessage(), failure); }
        catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt(); throw new MojoExecutionException("JX tool setup interrupted", interrupted);
        }
    }
}
