package jx.development;

import java.io.IOException;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class DevelopmentProjectTest {
    @TempDir Path root;
    @Test void selectsOnlyTheExplicitFrontendCoordinatorWithoutExecutingMaven() throws Exception {
        Path web = root.resolve("web"), backend = root.resolve("server");
        Files.createDirectories(web); Files.createDirectories(backend);
        Files.writeString(web.resolve("pom.xml"), "<project/>");
        Files.writeString(backend.resolve("pom.xml"), "<project/>");
        Files.writeString(root.resolve("pom.xml"), """
                <project><packaging>pom</packaging><properties>
                <jx.webModule>web</jx.webModule><jx.serverModule>server</jx.serverModule>
                <jx.contractModule>contract</jx.contractModule></properties></project>
                """);
        var found = DevelopmentProject.discover(web.resolve("src/main/jx/App.jx"));
        assertEquals(web.toRealPath(), found.module()); assertEquals(root.toRealPath(), found.launchModule());
        assertEquals(found, DevelopmentProject.discover(root));
        assertEquals(backend.toRealPath(), DevelopmentProject.discover(backend).launchModule());
        Files.writeString(root.resolve("pom.xml"), """
                <!DOCTYPE project [<!ENTITY unsafe SYSTEM "file:///private/secret">]>
                <project><name>&unsafe;</name></project>
                """);
        assertThrows(IOException.class, () -> DevelopmentProject.discover(web));
    }
}
