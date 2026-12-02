package jx.maven;

import java.nio.file.*;
import java.util.*;
import org.apache.maven.execution.DefaultMavenExecutionRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class DevelopmentMavenTest {
    @TempDir Path directory;
    @Test void ownedBuildsRetainRepositoryPolicySettingsProfilesAndToolchains() throws Exception {
        Path settings = Files.writeString(directory.resolve("candidate settings.xml"), "<settings/>");
        Path global = Files.writeString(directory.resolve("global.xml"), "<settings/>");
        Path tools = Files.writeString(directory.resolve("toolchains.xml"), "<toolchains/>");
        var request = new DefaultMavenExecutionRequest();
        request.setUserSettingsFile(settings.toFile()).setGlobalSettingsFile(global.toFile())
                .setUserToolchainsFile(tools.toFile()).setGlobalToolchainsFile(directory.resolve("absent.xml").toFile())
                .setLocalRepositoryPath(directory.resolve("isolated").toFile()).setOffline(true).setGlobalChecksumPolicy("fail")
                .setActiveProfiles(List.of("candidate")).setInactiveProfiles(List.of("production"));
        var properties = new Properties(); properties.setProperty("fixture.secret", "keep-private");
        properties.setProperty("maven.repo.local", "relative-must-not-win"); request.setUserProperties(properties);
        var captured = DevelopmentMaven.capture(request);
        assertEquals(List.of("-s", settings.toString(), "-gs", global.toString(), "-t", tools.toString(),
                "-Dmaven.repo.local=" + directory.resolve("isolated"), "-o", "-C", "-P", "candidate,!production",
                "-Dfixture.secret=keep-private"), captured.arguments());
        assertTrue(captured.configuration().contains(directory.resolve("absent.xml")), "Creating a previously absent settings file invalidates the session");
        assertFalse(captured.toString().contains("keep-private"));
        properties.setProperty("fixture.secret", "later");
        assertTrue(captured.arguments().contains("-Dfixture.secret=keep-private"));
    }
}
