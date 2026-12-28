package com.minos.bootstrap.application;

import com.minos.application.MinosApplication;
import com.minos.storage.postgresql.PostgresStorageBackendProvider;
import com.minos.storage.postgresql.PostgresTestSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

/** The default identity of an import over PostgreSQL, which refuses another content under a stored identifier. */
class ImportedSnapshotIdentityPostgresTest extends PostgresTestSupport {

    @TempDir
    Path temp;

    @Test
    void anArtifactImportedWithoutModulesIsImportedAgain() throws Exception {
        ImportedSnapshotIdentity.anArtifactImportedWithoutModulesIsImportedAgain(temp, this::open);
    }

    @Test
    void aModuleIsImposedAfterAnImportWithoutDiscovery() throws Exception {
        ImportedSnapshotIdentity.aModuleIsImposedAfterAnImportWithoutDiscovery(temp, this::open);
    }

    @Test
    void aRepeatedImportKeepsItsIdentifier() throws Exception {
        ImportedSnapshotIdentity.aRepeatedImportKeepsItsIdentifier(temp, this::open);
    }

    @Test
    void anArtifactReplacedDuringItsImportIsRefused() throws Exception {
        ImportedSnapshotIdentity.anArtifactReplacedDuringItsImportIsRefused(temp, this::open);
    }

    private MinosApplication open(ImportedSnapshotIdentity.Customization customization) throws Exception {
        Path home = temp.resolve("home");
        return customization.apply(MinosApplication.builder(home).storageBackend(
                new PostgresStorageBackendProvider().open(configuration(home, null, null, null)))).build();
    }
}
