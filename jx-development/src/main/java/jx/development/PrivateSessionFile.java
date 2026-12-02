package jx.development;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.*;
import java.util.*;

/** Capability files must remain private even in a shared development checkout. */
final class PrivateSessionFile {
    static Path create(Path directory, String prefix) throws IOException {
        Path file;
        if (Files.getFileStore(directory).supportsFileAttributeView(PosixFileAttributeView.class))
            file = Files.createTempFile(directory, prefix, ".json", PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
        else {
            file = Files.createTempFile(directory, prefix, ".json");
            try {
                var acl = Files.getFileAttributeView(file, AclFileAttributeView.class, LinkOption.NOFOLLOW_LINKS);
                if (acl == null) throw new IOException("Filesystem does not support private development credentials");
                acl.setAcl(List.of(AclEntry.newBuilder().setType(AclEntryType.ALLOW).setPrincipal(acl.getOwner())
                        .setPermissions(EnumSet.allOf(AclEntryPermission.class)).build()));
            } catch (IOException failure) { Files.deleteIfExists(file); throw failure; }
        }
        return file;
    }
    static void check(Path file) throws IOException {
        if (Files.isSymbolicLink(file) || !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS))
            throw new IOException("Development session descriptor is not a regular private file");
        var owner = file.getFileSystem().getUserPrincipalLookupService().lookupPrincipalByName(System.getProperty("user.name"));
        if (!Files.getOwner(file, LinkOption.NOFOLLOW_LINKS).equals(owner))
            throw new IOException("Development descriptor belongs to a different user");
        var posix = Files.getFileAttributeView(file, PosixFileAttributeView.class, LinkOption.NOFOLLOW_LINKS);
        if (posix != null) {
            if (!PosixFilePermissions.fromString("rw-------").containsAll(posix.readAttributes().permissions()))
                throw new IOException("Development descriptor permissions must be private to its owner");
        } else {
            var acl = Files.getFileAttributeView(file, AclFileAttributeView.class, LinkOption.NOFOLLOW_LINKS);
            if (acl == null || acl.getAcl().stream().anyMatch(entry -> entry.type() == AclEntryType.ALLOW && !entry.principal().equals(owner)))
                throw new IOException("Development descriptor permissions are not private");
        }
        if (Files.size(file) > 8192) throw new IOException("Development descriptor exceeds eight KiB");
    }
    private PrivateSessionFile() {}
}
