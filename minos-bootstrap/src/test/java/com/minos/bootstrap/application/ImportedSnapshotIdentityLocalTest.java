package com.minos.bootstrap.application;

import com.minos.application.MinosApplication;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

/** The default identity of an import over the file storage. */
class ImportedSnapshotIdentityLocalTest {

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
        return customization.apply(MinosApplication.builder(temp.resolve("home"))).build();
    }
}
