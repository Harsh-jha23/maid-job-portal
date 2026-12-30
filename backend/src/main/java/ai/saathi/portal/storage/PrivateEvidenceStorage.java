package ai.saathi.portal.storage;

import java.io.IOException;
import java.io.InputStream;

public interface PrivateEvidenceStorage {
    String store(InputStream content, String safeObjectKey) throws IOException;

    InputStream open(String safeObjectKey) throws IOException;

    void delete(String safeObjectKey) throws IOException;
}
