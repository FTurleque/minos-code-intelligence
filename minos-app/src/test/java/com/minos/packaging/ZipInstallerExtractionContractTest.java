package com.minos.packaging;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The ZIP installer reads its package with the .NET Framework class: {@code Expand-Archive} belongs to a script module
 * that a Windows PowerShell 5.1 session can fail to load (display language without that module's resources, inherited
 * PowerShell 7 module path), and the installation then stops.
 */
class ZipInstallerExtractionContractTest {

    @Test
    void zipInstallerDoesNotDependOnTheArchiveModule() throws IOException {
        String installer = Files.readString(installer());

        assertFalse(installer.contains("Expand-Archive "), "the archive module is not used");
        assertTrue(installer.contains("[System.IO.Compression.ZipFile]::ExtractToDirectory("),
                "the package is read by the .NET Framework class");
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void zipInstallerExtractsItsPackageWithoutAnyModulePath(@TempDir Path work) throws Exception {
        Path zip = work.resolve("package.zip");
        try (OutputStream out = Files.newOutputStream(zip); ZipOutputStream entries = new ZipOutputStream(out)) {
            entries.putNextEntry(new ZipEntry("minos-0.0.0-windows-x64/VERSION"));
            entries.write("0.0.0".getBytes(StandardCharsets.US_ASCII));
            entries.closeEntry();
        }
        // Runs the installer's own extraction statement, found by the PowerShell parser, with no module to load.
        Path harness = work.resolve("harness.ps1");
        Files.writeString(harness, """
                param([string] $ScriptPath, [string] $ResolvedPackage, [string] $Temporary)
                $ErrorActionPreference = 'Stop'
                Set-StrictMode -Version Latest
                $tokens = $null; $errors = $null
                $ast = [System.Management.Automation.Language.Parser]::ParseFile($ScriptPath, [ref] $tokens, [ref] $errors)
                if ($errors.Count -gt 0) { throw "parse failed: $($errors[0].Message)" }
                $isExtraction = { param($n)
                    $n -is [System.Management.Automation.Language.IfStatementAst] -and
                    $n.Clauses[0].Item1.Extent.Text -like '*-ieq ''.zip''*' }
                $found = @($ast.FindAll($isExtraction, $true))
                if ($found.Count -ne 1) { throw "expected one extraction statement, found $($found.Count)" }
                New-Item -ItemType Directory -Path $Temporary -Force | Out-Null
                Import-Module Microsoft.PowerShell.Utility
                $PSModuleAutoLoadingPreference = 'None'
                . ([scriptblock]::Create($found[0].Extent.Text))
                [Console]::Out.WriteLine('SOURCE=' + (Split-Path -Leaf $Source))
                [Console]::Out.WriteLine('VERSION=' + [System.IO.File]::ReadAllText((Join-Path $Source 'VERSION')))
                """, StandardCharsets.UTF_8);

        String output = WindowsPowerShellHarness.run(work, harness, "-ScriptPath", installer().toString(),
                "-ResolvedPackage", zip.toString(), "-Temporary", work.resolve("extracted").toString());

        assertTrue(output.contains("SOURCE=minos-0.0.0-windows-x64"), "harness output:\n" + output);
        assertTrue(output.contains("VERSION=0.0.0"), "harness output:\n" + output);
    }

    private static Path installer() throws IOException {
        Path candidate = Path.of("").toAbsolutePath().normalize();
        for (int i = 0; i < 5 && candidate != null; i++, candidate = candidate.getParent()) {
            Path script = candidate.resolve("scripts/install/install-windows.ps1");
            if (Files.isRegularFile(script)) {
                return script;
            }
        }
        throw new IOException("installer script not found from " + Path.of("").toAbsolutePath());
    }
}
