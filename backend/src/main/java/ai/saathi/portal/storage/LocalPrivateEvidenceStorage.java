package ai.saathi.portal.storage;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.LinkOption;
import java.nio.file.attribute.AclEntry;
import java.nio.file.attribute.AclEntryFlag;
import java.nio.file.attribute.AclEntryPermission;
import java.nio.file.attribute.AclEntryType;
import java.nio.file.attribute.AclFileAttributeView;
import java.nio.file.attribute.UserPrincipal;
import java.nio.file.attribute.PosixFilePermission;
import java.util.EnumSet;
import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class LocalPrivateEvidenceStorage implements PrivateEvidenceStorage {
    private static final Set<PosixFilePermission> DIRECTORY_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE,
            PosixFilePermission.OWNER_EXECUTE);
    private static final Set<PosixFilePermission> FILE_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE);

    private final Path root;

    public LocalPrivateEvidenceStorage(
            @Value("${app.storage.evidence-directory:${java.io.tmpdir}/saathi-private-evidence}") String directory) {
        this.root = Path.of(directory).toAbsolutePath().normalize();
        if (isInsideWebContent(root, Path.of("").toAbsolutePath().normalize())) {
            throw new IllegalArgumentException("Evidence storage must be outside frontend/static web content.");
        }
        try {
            Files.createDirectories(root);
            setPermissions(root, DIRECTORY_PERMISSIONS);
        } catch (IOException exception) {
            throw new IllegalStateException("Private evidence storage could not be initialized.", exception);
        }
    }

    private boolean isInsideWebContent(Path storageRoot, Path workingDirectory) {
        return storageRoot.startsWith(workingDirectory.resolve("frontend"))
                || storageRoot.startsWith(workingDirectory.resolve("static"))
                || storageRoot.startsWith(workingDirectory.resolve("public"))
                || storageRoot.startsWith(workingDirectory.resolve("src/main/resources/static"))
                || storageRoot.startsWith(workingDirectory.resolve("../frontend").normalize());
    }

    @Override
    public String store(InputStream content, String safeObjectKey) throws IOException {
        Path target = resolve(safeObjectKey);
        Files.copy(content, target);
        setPermissions(target, FILE_PERMISSIONS);
        return safeObjectKey;
    }

    @Override
    public InputStream open(String safeObjectKey) throws IOException {
        return Files.newInputStream(resolve(safeObjectKey));
    }

    @Override
    public void delete(String safeObjectKey) throws IOException {
        Files.deleteIfExists(resolve(safeObjectKey));
    }

    private Path resolve(String objectKey) {
        if (objectKey == null || !objectKey.matches("[a-f0-9-]{36}")) {
            throw new IllegalArgumentException("Invalid private object key.");
        }
        Path resolved = root.resolve(objectKey).normalize();
        if (!resolved.getParent().equals(root)) {
            throw new IllegalArgumentException("Invalid private object key.");
        }
        return resolved;
    }

    private void setPermissions(Path path, Set<PosixFilePermission> permissions) throws IOException {
        try {
            Files.setPosixFilePermissions(path, permissions);
        } catch (UnsupportedOperationException ignored) {
            AclFileAttributeView aclView = Files.getFileAttributeView(
                    path,
                    AclFileAttributeView.class,
                    LinkOption.NOFOLLOW_LINKS);
            if (aclView == null) {
                throw new IOException("Private evidence storage requires POSIX permissions or filesystem ACLs.");
            }
            UserPrincipal owner = Files.getOwner(path, LinkOption.NOFOLLOW_LINKS);
            AclEntry.Builder ownerEntry = AclEntry.newBuilder()
                    .setType(AclEntryType.ALLOW)
                    .setPrincipal(owner)
                    .setPermissions(EnumSet.allOf(AclEntryPermission.class));
            if (Files.isDirectory(path)) {
                ownerEntry.setFlags(AclEntryFlag.DIRECTORY_INHERIT, AclEntryFlag.FILE_INHERIT);
            }
            aclView.setAcl(java.util.List.of(ownerEntry.build()));
        }
    }
}
