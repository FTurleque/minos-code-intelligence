#!/usr/bin/env pwsh
# Behavioural tests of the evidence and of the exit codes of the offline installation qualification.
#
# Three levels, none of which needs the network, a certificate or a built distribution:
#   1. the real functions of offline-evidence.ps1, on any platform;
#   2. the real Complete-OfflineQualification of qualify-offline-install.ps1, which cannot be dot-sourced (it qualifies at
#      load time): its definition is extracted with the PowerShell parser, which also checks what runs inside the `try`;
#   3. under Windows, the real script against a fake package, in a disposable copy where only Test-Reachable is replaced:
#      the network of the machine is neither changed nor what the verdict depends on.
# Runs under PowerShell 7 (invariants job, Linux) and Windows PowerShell 5.1 (Verify (windows-2022)).

[CmdletBinding()]
param()

$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest

. (Join-Path $PSScriptRoot 'offline-evidence.ps1')

$QualifyScript = Join-Path $PSScriptRoot 'qualify-offline-install.ps1'
$ParseErrors = $null
$QualifyAst = [System.Management.Automation.Language.Parser]::ParseFile($QualifyScript, [ref]$null, [ref]$ParseErrors)
if ($ParseErrors.Count -gt 0) { throw "qualify-offline-install.ps1 does not parse: $($ParseErrors[0].Message)" }

$script:Failures = @()

function Test-Case([string] $Name, [scriptblock] $Body) {
    try {
        & $Body
        Write-Host "  PASS  $Name"
    }
    catch {
        $script:Failures += "$Name -- $($_.Exception.Message)"
        Write-Host "  FAIL  $Name -- $($_.Exception.Message)"
    }
}

function Assert-Equal($Expected, $Actual, [string] $Because) {
    if ($Expected -ne $Actual) { throw "expected '$Expected' but got '$Actual' ($Because)" }
}

function Assert-Throws([scriptblock] $Body, [string] $ExpectedSubstring) {
    try { & $Body }
    catch {
        if ($_.Exception.Message -notlike "*$ExpectedSubstring*") {
            throw "threw, but message did not contain '$ExpectedSubstring': $($_.Exception.Message)"
        }
        return
    }
    throw "expected a failure containing '$ExpectedSubstring', got none"
}

function Get-QualifyFunction([string] $Name) {
    $Found = @($QualifyAst.FindAll({ param($Node)
        $Node -is [System.Management.Automation.Language.FunctionDefinitionAst] -and $Node.Name -eq $Name }, $true))
    if ($Found.Count -ne 1) { throw "qualify-offline-install.ps1 must define $Name exactly once (found $($Found.Count))." }
    return $Found[0]
}

function New-Check([string] $Name, [string] $Result, [string] $Detail) {
    return [pscustomobject]@{ Check = $Name; Result = $Result; Detail = $Detail }
}

function Get-EvidenceFiles([string] $Directory) {
    if (-not (Test-Path -LiteralPath $Directory -PathType Container)) { return , @() }
    return , @(Get-ChildItem -LiteralPath $Directory -File -Force | Sort-Object -Property Name | ForEach-Object { $_.FullName })
}

function Read-Evidence([string] $Path) {
    return [System.IO.File]::ReadAllText($Path) | ConvertFrom-Json
}

$Offline = New-Check 'machine is offline' 'PASS' 'DNS resolution and TCP connections all fail'
$Online = New-Check 'machine is offline' 'FAIL' 'rehearsal only: DNS resolves a host'
$Good = New-Check 'TypeScript indexing succeeds' 'PASS' 'status: SUCCEEDED'
$Bad = New-Check 'TypeScript indexing succeeds' 'FAIL' 'status: FAILED'

$Work = Join-Path ([System.IO.Path]::GetTempPath()) ('minos-offline-evidence-' + [guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $Work | Out-Null
try {
    Write-Host 'Verdict and exit code'
    Test-Case 'offline, every check passed: PASS, 0' {
        $Outcome = Get-OfflineOutcome -Results @($Offline, $Good) -NetworkReachable $false
        Assert-Equal 'PASS' $Outcome.Verdict 'verdict'
        Assert-Equal 0 $Outcome.ExitCode 'code'
    }
    Test-Case 'offline, one check failed: FAIL, 1' {
        $Outcome = Get-OfflineOutcome -Results @($Offline, $Bad) -NetworkReachable $false
        Assert-Equal 'FAIL' $Outcome.Verdict 'verdict'
        Assert-Equal 1 $Outcome.ExitCode 'code'
        Assert-Equal 1 $Outcome.FailedChecks 'failed checks'
    }
    Test-Case 'online, every other check passed: REHEARSAL, 3, never 0' {
        $Outcome = Get-OfflineOutcome -Results @($Online, $Good) -NetworkReachable $true
        Assert-Equal 'REHEARSAL' $Outcome.Verdict 'verdict'
        Assert-Equal 3 $Outcome.ExitCode 'code'
        Assert-Equal 0 $Outcome.FailedChecks 'the offline probe is not counted'
    }
    Test-Case 'online, another check failed: REHEARSAL, 1' {
        $Outcome = Get-OfflineOutcome -Results @($Online, $Bad) -NetworkReachable $true
        Assert-Equal 'REHEARSAL' $Outcome.Verdict 'verdict'
        Assert-Equal 1 $Outcome.ExitCode 'code'
    }
    Test-Case 'nothing checked beyond the offline probe proves nothing: 1' {
        Assert-Equal 1 (Get-OfflineOutcome -Results @() -NetworkReachable $false).ExitCode 'no check at all'
        Assert-Equal 'FAIL' (Get-OfflineOutcome -Results @($Offline) -NetworkReachable $false).Verdict 'probe only, offline'
        Assert-Equal 1 (Get-OfflineOutcome -Results @($Online) -NetworkReachable $true).ExitCode 'probe only, online'
    }

    Write-Host 'Identity of the package'
    $PackageDirectory = Join-Path $Work 'packages'
    New-Item -ItemType Directory -Path $PackageDirectory | Out-Null
    $Zip = Join-Path $PackageDirectory 'minos-9.9.9-windows-x64.zip'
    [System.IO.File]::WriteAllText($Zip, 'abc')
    Test-Case 'name, version and SHA-256 come from the file' {
        $Identity = Get-OfflinePackageIdentity $Zip
        Assert-Equal 'minos-9.9.9-windows-x64.zip' $Identity.name 'name'
        Assert-Equal '9.9.9' $Identity.version 'version'
        # Published SHA-256 test vector of "abc", split so that it does not read as a credential.
        Assert-Equal ('ba7816bf8f01cfea414140de5dae2223' + 'b00361a396177a9cb410ff61f20015ad') $Identity.sha256 'sha256'
    }
    Test-Case 'a pre-release version is kept whole' {
        $Snapshot = Join-Path $PackageDirectory 'minos-1.4.0-SNAPSHOT-windows-x64.zip'
        [System.IO.File]::WriteAllText($Snapshot, 'x')
        Assert-Equal '1.4.0-SNAPSHOT' (Get-OfflinePackageIdentity $Snapshot).version 'version'
    }
    foreach ($Name in @('minos-9.9.9-windows-x64-lite.zip', 'minos-windows-x64.zip', 'minos.zip', 'minos-latest-windows-x64.zip', 'copy of minos-9.9.9-windows-x64.zip')) {
        Test-Case "a package named '$Name' is refused" {
            $Other = Join-Path $PackageDirectory $Name
            [System.IO.File]::WriteAllText($Other, 'x')
            Assert-Throws { Get-OfflinePackageIdentity $Other } 'minos-<version>-windows-x64.zip'
        }
    }

    Write-Host 'Paths removed from the details'
    $Roots = @(
        [pscustomobject]@{ Label = '{profile}'; Path = 'C:\Users\Jane'; KeepRest = $false },
        [pscustomobject]@{ Label = '{temp}'; Path = 'C:\Users\Jane\AppData\Local\Temp\'; KeepRest = $false },
        [pscustomobject]@{ Label = '{work}'; Path = 'C:\Users\Jane\AppData\Local\Temp\minos-offline-1'; KeepRest = $true },
        [pscustomobject]@{ Label = '{package-directory}'; Path = 'D:\Down loads'; KeepRest = $false },
        [pscustomobject]@{ Label = '{repository}'; Path = 'E:/src/minos'; KeepRest = $true }
    )
    $Names = @([pscustomobject]@{ Label = '{account}'; Name = 'Jane' }, [pscustomobject]@{ Label = '{machine}'; Name = 'DESK-01' })
    foreach ($Case in @(
        @('the longest root wins', 'at C:\Users\Jane\AppData\Local\Temp\minos-offline-1\home', 'at {work}\home'),
        @('case and slashes mixed', 'at c:/USERS\jane/appdata\LOCAL/temp\MINOS-offline-1/home', 'at {work}/home'),
        @('backslashes escaped by JSON', 'at C:\\Users\\Jane\\AppData\\Local\\Temp\\x', 'at {temp}'),
        @('a root alone', 'C:\Users\Jane', '{profile}'),
        @('a root with a space', 'open D:\Down loads\a.zip', 'open {package-directory}'),
        @('a root written with slashes', 'E:\src\minos\pom.xml', '{repository}\pom.xml'),
        @('a sibling whose name starts like a root', 'C:\Users\Janet\x', '{path}'),
        @('an unknown absolute path', 'JAVA_HOME=C:\Program Files (x86)\Java\jdk; next', 'JAVA_HOME={path}; next'),
        @('what follows the profile goes with it', 'at C:\Users\Jane\Client Secret\x.txt; next', 'at {profile}; next'),
        @('a file URL', 'file:///C:/Users/Jane/x', 'file:///{profile}'),
        @('the short name of another profile', 'C:\Users\JANE~1\AppData\x', '{path}'),
        @('a file URL below the working directory', 'file:///C:/Users/Jane/AppData/Local/Temp/minos-offline-1/home', 'file:///{work}/home'),
        @('a network share', 'copy \\server\share\Jane\x', 'copy {path}'),
        @('a network share escaped by JSON', 'path:\\\\server\\share\\x', 'path:{path}'),
        @('a network share with slashes', 'copy //server/share/x; next', 'copy {path}; next'),
        @('a network share in a file URL', 'file://server/share/x', 'file:{path}'),
        @('a Windows drive seen from WSL', 'at /mnt/c/Users/Jane/x; next', 'at {path}; next'),
        @('a longer name than a WSL drive', 'at /mnt/cdrom', 'at /mnt/cdrom'),
        @('the account and the machine alone', 'user DESK-01\jane refused', 'user {machine}\{account} refused'),
        @('text without a path', 'https://github.com: state=READY; tools\TOOLS-MANIFEST.json, 127.0.0.1:50000', 'https://github.com: state=READY; tools\TOOLS-MANIFEST.json, 127.0.0.1:50000'),
        @('an empty detail', '', '')
    )) {
        Test-Case $Case[0] { Assert-Equal $Case[2] (ConvertTo-PublicDetail -Text $Case[1] -Roots $Roots -Names $Names) 'detail' }
    }
    Test-Case 'a drive root or an empty root is left to the general rule' {
        $Short = @([pscustomobject]@{ Label = '{temp}'; Path = ''; KeepRest = $false }, [pscustomobject]@{ Label = '{package-directory}'; Path = 'D:\'; KeepRest = $false })
        Assert-Equal 'in {path}' (ConvertTo-PublicDetail -Text 'in D:\a\b' -Roots $Short -Names @()) 'detail'
    }

    Write-Host 'Evidence file'
    $Package = Get-OfflinePackageIdentity $Zip
    $Start = [datetime]::new(2026, 1, 2, 3, 4, 5, [System.DateTimeKind]::Utc)
    $Common = @{ Package = $Package; StartedUtc = $Start; Roots = $Roots; Names = $Names }
    $Directory = Join-Path $Work 'evidence'
    Test-Case 'every field is written, the details without a path' {
        $Leaky = New-Check 'scip-typescript READY' 'FAIL' 'home C:\Users\Jane\AppData\Local\Temp\minos-offline-1\home'
        $Path = Write-OfflineEvidence @Common -Directory $Directory -Verdict 'FAIL' -Results @($Offline, $Leaky)
        if ([System.IO.Path]::GetFileName($Path) -notmatch '^offline-9\.9\.9-20260102T030405Z-[0-9a-f]{8}\.json$') { throw "unexpected name: $Path" }
        $Raw = [System.IO.File]::ReadAllText($Path)
        if ($Raw -match 'Jane') { throw "the evidence names the account: $Raw" }
        if ($Raw -notmatch '"date":\s*"2026-01-02T03:04:05Z"') { throw "no UTC start date: $Raw" }
        $Read = Read-Evidence $Path
        Assert-Equal 1 $Read.formatVersion 'formatVersion'
        Assert-Equal $Package.name $Read.package.name 'package name'
        Assert-Equal $Package.version $Read.package.version 'package version'
        Assert-Equal $Package.sha256 $Read.package.sha256 'package sha256'
        Assert-Equal ([Environment]::OSVersion.VersionString) $Read.system.windows 'system'
        Assert-Equal ($PSVersionTable.PSVersion.ToString()) $Read.system.powershell 'PowerShell'
        Assert-Equal 'FAIL' $Read.verdict 'verdict'
        Assert-Equal 2 @($Read.checks).Count 'checks'
        Assert-Equal 'scip-typescript READY' $Read.checks[1].name 'check name'
        Assert-Equal 'FAIL' $Read.checks[1].result 'check result'
        Assert-Equal 'home {work}\home' $Read.checks[1].detail 'check detail'
    }
    Test-Case 'a single check stays a list' {
        $Path = Write-OfflineEvidence @Common -Directory (Join-Path $Work 'single') -Verdict 'FAIL' -Results @($Offline)
        if ([System.IO.File]::ReadAllText($Path) -notmatch '"checks":\s*\[') { throw 'checks is not a list' }
    }
    Test-Case 'a second evidence of the same package leaves the first one unchanged' {
        $First = (Get-EvidenceFiles $Directory)[0]
        $Before = [System.IO.File]::ReadAllText($First)
        $Second = Write-OfflineEvidence @Common -Directory $Directory -Verdict 'PASS' -Results @($Offline, $Good)
        if ($Second -eq $First) { throw 'the same file was written twice' }
        Assert-Equal $Before ([System.IO.File]::ReadAllText($First)) 'first evidence'
        Assert-Equal 2 (Get-EvidenceFiles $Directory).Count 'files, no temporary left'
    }
    Test-Case 'an existing file is never replaced, and no temporary file is left' {
        $Taken = Join-Path $Work 'taken'
        $Path = Write-OfflineEvidence @Common -Directory $Taken -Verdict 'PASS' -Results @($Offline, $Good) -Suffix '00000000'
        $Before = [System.IO.File]::ReadAllText($Path)
        Assert-Throws { Write-OfflineEvidence @Common -Directory $Taken -Verdict 'FAIL' -Results @($Offline, $Bad) -Suffix '00000000' } ''
        Assert-Equal $Before ([System.IO.File]::ReadAllText($Path)) 'existing evidence'
        Assert-Equal 1 (Get-EvidenceFiles $Taken).Count 'files'
    }
    $NotADirectory = Join-Path $Work 'not-a-directory'
    [System.IO.File]::WriteAllText($NotADirectory, 'a file')
    Test-Case 'a directory that cannot be written fails' {
        Assert-Throws { Write-OfflineEvidence @Common -Directory $NotADirectory -Verdict 'PASS' -Results @($Offline, $Good) } ''
    }
    Test-Case 'an evidence directory inside the disposable directory is refused' {
        $Disposable = Join-Path $Work 'disposable'
        Assert-Throws { Assert-EvidenceSurvives -EvidenceDirectory $Disposable -WorkDirectory $Disposable } 'would be deleted'
        Assert-Throws { Assert-EvidenceSurvives -EvidenceDirectory (Join-Path $Disposable 'a') -WorkDirectory ($Disposable + '/') } 'would be deleted'
        Assert-EvidenceSurvives -EvidenceDirectory ($Disposable + '-evidence') -WorkDirectory $Disposable
        Assert-EvidenceSurvives -EvidenceDirectory $Work -WorkDirectory $Disposable
    }

    Write-Host 'End of the qualification (Complete-OfflineQualification of qualify-offline-install.ps1)'
    . ([scriptblock]::Create((Get-QualifyFunction 'Complete-OfflineQualification').Extent.Text))
    function Invoke-Completion([object[]] $Results, [bool] $Reachable, [string] $EvidenceDirectory, [switch] $Keep) {
        $Disposable = Join-Path $Work ('run-' + [guid]::NewGuid().ToString('N'))
        New-Item -ItemType Directory -Path $Disposable | Out-Null
        if ($EvidenceDirectory -eq '') { $EvidenceDirectory = Join-Path $Disposable 'evidence' }
        $Output = @(Complete-OfflineQualification -Results $Results -NetworkReachable $Reachable -Package $Package -StartedUtc $Start `
            -EvidenceDirectory $EvidenceDirectory -WorkDirectory $Disposable -Roots $Roots -Names $Names -Keep:$Keep 6>&1)
        return [pscustomobject]@{
            ExitCode = $Output[-1]; Lines = @($Output | Select-Object -SkipLast 1 | ForEach-Object { [string]$_ })
            WorkKept = Test-Path -LiteralPath $Disposable
        }
    }
    $script:Ends = 0
    foreach ($Case in @(
        @('PASS: 0, disposable directory removed', @($Offline, $Good), $false, $false, 0, $false, 'PASS', 'OFFLINE QUALIFICATION PASS'),
        @('PASS with -Keep: 0, disposable directory kept', @($Offline, $Good), $false, $true, 0, $true, 'PASS', 'OFFLINE QUALIFICATION PASS'),
        @('FAIL: 1, disposable directory kept', @($Offline, $Bad), $false, $false, 1, $true, 'FAIL', 'OFFLINE QUALIFICATION FAIL'),
        @('REHEARSAL: 3, disposable directory removed', @($Online, $Good), $true, $false, 3, $false, 'REHEARSAL', 'OFFLINE QUALIFICATION REHEARSAL*'),
        @('REHEARSAL with -Keep: 3, disposable directory kept', @($Online, $Good), $true, $true, 3, $true, 'REHEARSAL', 'OFFLINE QUALIFICATION REHEARSAL*'),
        @('failed REHEARSAL: 1, disposable directory kept', @($Online, $Bad), $true, $false, 1, $true, 'REHEARSAL', 'OFFLINE QUALIFICATION REHEARSAL*')
    )) {
        Test-Case $Case[0] {
            $script:Ends++
            $Target = Join-Path $Work "end-$($script:Ends)"
            $End = Invoke-Completion -Results $Case[1] -Reachable $Case[2] -EvidenceDirectory $Target -Keep:$Case[3]
            Assert-Equal $Case[4] $End.ExitCode 'code'
            Assert-Equal $Case[5] $End.WorkKept 'disposable directory kept'
            $Files = Get-EvidenceFiles $Target
            Assert-Equal 1 $Files.Count 'evidence files'
            Assert-Equal $Case[6] (Read-Evidence $Files[0]).verdict 'verdict of the evidence'
            Assert-Equal "Evidence: $($Files[0])" $End.Lines[-2] 'the evidence is the last line before the verdict'
            if ($End.Lines[-1] -notlike $Case[7]) { throw "unexpected verdict line: $($End.Lines[-1])" }
        }
    }
    foreach ($Case in @(@('PASS', @($Offline, $Good), $false), @('REHEARSAL', @($Online, $Good), $true))) {
        Test-Case "$($Case[0]) without a writable evidence: 1, no success announced, disposable directory kept" {
            $End = Invoke-Completion -Results $Case[1] -Reachable $Case[2] -EvidenceDirectory $NotADirectory
            Assert-Equal 1 $End.ExitCode 'code'
            Assert-Equal $true $End.WorkKept 'disposable directory kept'
            Assert-Equal 'OFFLINE QUALIFICATION FAIL' $End.Lines[-1] 'verdict line'
            if (($End.Lines -join "`n") -match 'QUALIFICATION (PASS|REHEARSAL)') { throw 'a success or a rehearsal was announced' }
        }
    }

    Test-Case 'an evidence that the cleanup deleted: 1, no success announced' {
        $End = Invoke-Completion -Results @($Offline, $Good) -Reachable $false -EvidenceDirectory ''
        Assert-Equal 1 $End.ExitCode 'code'
        Assert-Equal 'OFFLINE QUALIFICATION FAIL' $End.Lines[-1] 'verdict line'
        if (($End.Lines -join "`n") -match 'QUALIFICATION PASS|Evidence: ') { throw 'a success or a missing evidence was announced' }
    }

    Write-Host 'Structure of qualify-offline-install.ps1 (PowerShell parser)'
    Test-Case 'the evidence is written before the success is shown and before the disposable directory is removed' {
        $End = Get-QualifyFunction 'Complete-OfflineQualification'
        $Commands = @($End.FindAll({ param($Node) $Node -is [System.Management.Automation.Language.CommandAst] }, $true))
        $Writes = @($Commands | Where-Object { $_.GetCommandName() -eq 'Write-OfflineEvidence' })
        $Removals = @($Commands | Where-Object { $_.GetCommandName() -eq 'Remove-Item' })
        Assert-Equal 1 $Writes.Count 'evidence writes'
        Assert-Equal 1 $Removals.Count 'removals'
        if ($Removals[0].Extent.StartOffset -lt $Writes[0].Extent.EndOffset) { throw 'the directory is removed before the evidence is written' }
        $Shown = @($QualifyAst.FindAll({ param($Node)
            $Node -is [System.Management.Automation.Language.StringConstantExpressionAst] -and $Node.Value -like '*OFFLINE QUALIFICATION PASS*' }, $true))
        Assert-Equal 1 $Shown.Count 'places that show the success'
        if ($Shown[0].Extent.StartOffset -lt $Writes[0].Extent.EndOffset -or $Shown[0].Extent.EndOffset -gt $End.Extent.EndOffset) {
            throw 'the success is shown outside the end of the qualification, or before the evidence is written'
        }
        $AllRemovals = @($QualifyAst.FindAll({ param($Node)
            $Node -is [System.Management.Automation.Language.CommandAst] -and $Node.GetCommandName() -eq 'Remove-Item' }, $true))
        Assert-Equal 1 $AllRemovals.Count 'removals in the whole script'
    }
    Test-Case 'the disposable directory and the canary port are opened inside the try that records a failure' {
        $Tries = @($QualifyAst.EndBlock.Statements | Where-Object { $_ -is [System.Management.Automation.Language.TryStatementAst] })
        Assert-Equal 1 $Tries.Count 'top-level try statements'
        $Inside = $Tries[0].Body.Extent
        if ($Tries[0].CatchClauses[0].Extent.Text -notmatch 'Add-Result .+ \$false') { throw 'the catch records no failed check' }
        $Create = @($QualifyAst.FindAll({ param($Node)
            $Node -is [System.Management.Automation.Language.InvokeMemberExpressionAst] -and $Node.Extent.Text -eq '[System.IO.Directory]::CreateDirectory($WorkDirectory)' }, $true))
        $Open = @($QualifyAst.FindAll({ param($Node)
            $Node -is [System.Management.Automation.Language.InvokeMemberExpressionAst] -and $Node.Extent.Text -eq '$Listener.Start()' }, $true))
        Assert-Equal 1 $Create.Count 'creations of the disposable directory'
        Assert-Equal 1 $Open.Count 'openings of the canary port'
        foreach ($Step in @($Create[0], $Open[0])) {
            if ($Step.Extent.StartOffset -lt $Inside.StartOffset -or $Step.Extent.EndOffset -gt $Inside.EndOffset) {
                throw "outside the try: $($Step.Extent.Text)"
            }
        }
    }

    if ($PSVersionTable.PSVersion.Major -lt 6 -or $IsWindows) {
        Write-Host 'The real script against a fake package (Windows; the network probe alone is replaced)'
        Add-Type -AssemblyName System.IO.Compression.FileSystem
        $HostExecutable = (Get-Process -Id $PID).Path

        function New-FakePackage([string] $Name, [string] $IndexStatus, [int] $InstallerCode = 0) {
            # Same shape as the real zip. Its installer writes a launcher that answers `tools verify` and `index`, and its
            # diagnostics quote paths of the machine, as the real ones do.
            $Payload = Join-Path $Work "payload-$Name\minos-9.9.9-windows-x64"
            New-Item -ItemType Directory -Path $Payload | Out-Null
            $Installer = @'
param([string] $Package, [string] $InstallRoot)
New-Item -ItemType Directory -Force -Path (Join-Path $InstallRoot 'tools') | Out-Null
Set-Content -LiteralPath (Join-Path $InstallRoot 'tools\TOOLS-MANIFEST.json') -Value '{}' -Encoding ascii
$Origin = 'tools origin: node=embedded in ' + $InstallRoot + '; profile ' + $env:USERPROFILE + '\.minos; package ' + $Package
$Providers = @{ providers = @(
    @{ id = 'scip-typescript'; state = 'READY'; diagnostics = @($Origin) },
    @{ id = 'scip-java'; state = 'BLOCKED'; diagnostics = @('tools origin: coursier=embedded maven=embedded') }) }
Set-Content -LiteralPath (Join-Path $InstallRoot 'providers.json') -Value ($Providers | ConvertTo-Json -Depth 5) -Encoding ascii
Set-Content -LiteralPath (Join-Path $InstallRoot 'index.txt') -Value 'status: INDEX_STATUS' -Encoding ascii
Set-Content -LiteralPath (Join-Path $InstallRoot 'minos.cmd') -Encoding ascii -Value @(
    '@echo off'
    'if "%~1"=="tools" mkdir "%MINOS_HOME%\tools"'
    'if "%~1"=="tools" type "%~dp0providers.json"'
    'if "%~1"=="index" type "%~dp0index.txt"'
    'exit /b 0')
exit INSTALLER_CODE
'@
            [System.IO.File]::WriteAllText((Join-Path $Payload 'install.ps1'), $Installer.Replace('INDEX_STATUS', $IndexStatus).Replace('INSTALLER_CODE', [string]$InstallerCode))
            $Target = Join-Path $Work "zip-$Name\minos-9.9.9-windows-x64.zip"
            New-Item -ItemType Directory -Path (Split-Path -Parent $Target) | Out-Null
            [System.IO.Compression.ZipFile]::CreateFromDirectory($Payload, $Target, [System.IO.Compression.CompressionLevel]::Fastest, $true)
            return $Target
        }

        function New-Scenario([string] $Name, [string] $Probe, [int] $RunSamples = 3, [string] $ObserverError = '$null') {
            # A disposable repository: the default evidence directory of the script falls inside it.
            $Scripts = Join-Path $Work "$Name\scripts\release"
            New-Item -ItemType Directory -Path $Scripts | Out-Null
            Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'offline-evidence.ps1') -Destination $Scripts
            # -ObserveNetwork reads this observer: the real one would report the other programs of the machine. One sample
            # precedes the run, as the baseline of the real one does.
            $Observer = @'
function Start-NetworkObserver([int] $RootProcessId) { return [pscustomobject]@{ State = @{ Phase = 'start'; Ticks = 1 } } }
function Set-NetworkObserverPhase($Observer, [string] $Phase) { $Observer.State.Phase = $Phase }
function Stop-NetworkObserver($Observer) {
    return [pscustomobject]@{ Ticks = 1 + RUN_SAMPLES; MeanIntervalMs = 100; TreeSize = 1; Hits = @(); UdpEndpoints = @(); OtherExternal = @(); Error = OBSERVER_ERROR }
}
function Get-DnsCacheSnapshot { return @{} }
function Compare-DnsCacheSnapshots($Before, $After) { return @() }
'@
            [System.IO.File]::WriteAllText((Join-Path $Scripts 'network-observer.ps1'),
                $Observer.Replace('RUN_SAMPLES', [string]$RunSamples).Replace('OBSERVER_ERROR', $ObserverError))
            $Definition = (Get-QualifyFunction 'Test-Reachable').Extent
            $Text = $QualifyAst.Extent.Text
            $Text = $Text.Remove($Definition.StartOffset, $Definition.EndOffset - $Definition.StartOffset).Insert(
                $Definition.StartOffset, "function Test-Reachable { return $Probe }")
            [System.IO.File]::WriteAllText((Join-Path $Scripts 'qualify-offline-install.ps1'), $Text)
            return Join-Path $Work $Name
        }

        function Invoke-Scenario([string] $Repository, [string] $PackagePath, [string] $Disposable, [string[]] $More = @()) {
            $Arguments = @('-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', (Join-Path $Repository 'scripts\release\qualify-offline-install.ps1'),
                '-Package', $PackagePath, '-WorkDirectory', $Disposable, '-Fixture', $PackageDirectory) + $More
            $Previous = $ErrorActionPreference
            $ErrorActionPreference = 'Continue'
            try { $Lines = @(& $HostExecutable @Arguments 2>&1 | ForEach-Object { [string]$_ }) ; $Code = $LASTEXITCODE }
            finally { $ErrorActionPreference = $Previous }
            return [pscustomobject]@{
                ExitCode = $Code; Lines = $Lines; Text = ($Lines -join "`n"); WorkKept = Test-Path -LiteralPath $Disposable
                Evidence = Get-EvidenceFiles (Join-Path $Repository 'target\qualification\offline-install')
            }
        }

        function Assert-Run($Run, [int] $ExitCode, [bool] $WorkKept, [int] $EvidenceCount) {
            if ($Run.ExitCode -ne $ExitCode -or $Run.WorkKept -ne $WorkKept -or $Run.Evidence.Count -ne $EvidenceCount) {
                throw "code $($Run.ExitCode) (expected $ExitCode), directory kept $($Run.WorkKept) (expected $WorkKept), $($Run.Evidence.Count) evidence file(s) (expected $EvidenceCount):`n$($Run.Text)"
            }
        }

        $GoodZip = New-FakePackage 'good' 'SUCCEEDED'
        $BadZip = New-FakePackage 'bad' 'FAILED'
        $BrokenZip = New-FakePackage 'broken' 'SUCCEEDED' 7
        $OfflineRepository = New-Scenario 'offline' '$null'
        $OnlineRepository = New-Scenario 'online' "'a stub answers'"
        $script:FirstEvidence = $null
        # Offline when the run starts, reachable once checks have been recorded.
        $BackAtEnd = '$(if ($Results.Count -gt 0) { "a stub answers" } else { $null })'

        Test-Case 'offline, success: evidence of this package kept, disposable directory removed, 0' {
            $Run = Invoke-Scenario $OfflineRepository $GoodZip (Join-Path $Work 'w1') @('-ObserveNetwork')
            Assert-Run $Run 0 $false 1
            Assert-Equal 'OFFLINE QUALIFICATION PASS' $Run.Lines[-1] 'verdict line'
            Assert-Equal "Evidence: $($Run.Evidence[0])" $Run.Lines[-2] 'evidence line'
            $Read = Read-Evidence $Run.Evidence[0]
            Assert-Equal 'PASS' $Read.verdict 'verdict'
            Assert-Equal (Get-OfflinePackageIdentity $GoodZip).sha256 $Read.package.sha256 'sha256'
            $Raw = [System.IO.File]::ReadAllText($Run.Evidence[0])
            foreach ($Label in @('{work}', '{profile}', '{package-directory}')) {
                if (-not $Raw.Contains($Label)) { throw "no $Label in the evidence: $Raw" }
            }
            if ($Raw -match '[A-Za-z]:\\') { throw "a path is left in the evidence: $Raw" }
            if ($Raw -match ('(?i)(?<!\w)' + [regex]::Escape([Environment]::UserName) + '(?!\w)')) { throw 'the account is left in the evidence' }
            $script:FirstEvidence = @($Run.Evidence[0], $Raw)
        }
        Test-Case 'offline, failed check: evidence FAIL naming it, disposable directory kept, first evidence unchanged, 1' {
            $Run = Invoke-Scenario $OfflineRepository $BadZip (Join-Path $Work 'w2')
            Assert-Run $Run 1 $true 2
            Assert-Equal $script:FirstEvidence[1] ([System.IO.File]::ReadAllText($script:FirstEvidence[0])) 'first evidence'
            $Read = Read-Evidence @($Run.Evidence | Where-Object { $_ -ne $script:FirstEvidence[0] })[0]
            Assert-Equal 'FAIL' $Read.verdict 'verdict'
            Assert-Equal 'TypeScript indexing succeeds' (@($Read.checks | Where-Object { $_.result -eq 'FAIL' } | ForEach-Object { $_.name }) -join ', ') 'failed checks'
        }
        Test-Case 'offline, disposable directory impossible to create: evidence FAIL, 1' {
            $Run = Invoke-Scenario (New-Scenario 'blocked' '$null') $GoodZip (Join-Path $NotADirectory 'below')
            Assert-Run $Run 1 $false 1
            $Read = Read-Evidence $Run.Evidence[0]
            Assert-Equal 'FAIL' $Read.verdict 'verdict'
            Assert-Equal 'machine is offline, qualification script completed' (@($Read.checks | ForEach-Object { $_.name }) -join ', ') 'the run stops at the creation'
        }
        Test-Case 'offline, evidence impossible to write: no success, disposable directory kept, 1' {
            $Run = Invoke-Scenario (New-Scenario 'unwritable' '$null') $GoodZip (Join-Path $Work 'w4') @('-EvidenceDirectory', $NotADirectory)
            Assert-Run $Run 1 $true 0
            if ($Run.Text -match 'QUALIFICATION PASS') { throw 'a success was announced' }
        }
        Test-Case 'online, rehearsal allowed: evidence REHEARSAL, disposable directory removed, 3' {
            $Run = Invoke-Scenario $OnlineRepository $GoodZip (Join-Path $Work 'w5') @('-AllowOnline')
            Assert-Run $Run 3 $false 1
            Assert-Equal 'REHEARSAL' (Read-Evidence $Run.Evidence[0]).verdict 'verdict'
        }
        Test-Case 'online, failed rehearsal: evidence REHEARSAL naming the check, disposable directory kept, 1' {
            $Run = Invoke-Scenario (New-Scenario 'online-bad' "'a stub answers'") $BadZip (Join-Path $Work 'w6') @('-AllowOnline')
            Assert-Run $Run 1 $true 1
            $Read = Read-Evidence $Run.Evidence[0]
            Assert-Equal 'REHEARSAL' $Read.verdict 'verdict'
            Assert-Equal 'FAIL' (@($Read.checks | Where-Object { $_.name -eq 'TypeScript indexing succeeds' })[0].result) 'failed check'
        }
        Test-Case 'online, rehearsal not allowed: not run, nothing installed, no evidence, 2' {
            $Run = Invoke-Scenario (New-Scenario 'refused' "'a stub answers'") $GoodZip (Join-Path $Work 'w7')
            Assert-Run $Run 2 $false 0
            Assert-Equal 'OFFLINE QUALIFICATION NOT RUN' $Run.Lines[-1] 'verdict line'
        }
        Test-Case 'installer in error, network back at the end, no sample of the run: each one is a failed check, 1' {
            $Run = Invoke-Scenario (New-Scenario 'degraded' $BackAtEnd -RunSamples 0) $BrokenZip (Join-Path $Work 'w9') @('-ObserveNetwork', '-Keep')
            Assert-Run $Run 1 $true 1
            $Read = Read-Evidence $Run.Evidence[0]
            Assert-Equal 'FAIL' $Read.verdict 'verdict'
            Assert-Equal ('installed from the zip | offline: no external TCP entry at all appeared during the run (attributed or not) | ' +
                'no non-loopback TCP connection owned by the MINOS process tree during the run | machine is still offline at the end') (
                @($Read.checks | Where-Object { $_.result -eq 'FAIL' } | ForEach-Object { $_.name }) -join ' | ') 'failed checks'
        }
        Test-Case 'an observer in error is a failed check, 1' {
            $Run = Invoke-Scenario (New-Scenario 'observer-error' '$null' -ObserverError "'the sampler failed'") $GoodZip (Join-Path $Work 'w10') @('-ObserveNetwork')
            Assert-Run $Run 1 $true 1
            $FailedNames = @((Read-Evidence $Run.Evidence[0]).checks | Where-Object { $_.result -eq 'FAIL' })
            Assert-Equal 2 $FailedNames.Count 'failed checks'
            if ($FailedNames[1].detail -notlike '*the sampler failed*') { throw "the cause is missing: $($FailedNames[1].detail)" }
        }

        function Get-Snapshot([string] $Path) {
            return @(Get-ChildItem -LiteralPath $Path -Recurse -Force | ForEach-Object {
                $Content = if ($_.PSIsContainer) { 'directory' } else { [System.IO.File]::ReadAllText($_.FullName) }
                "$($_.FullName) $Content"
            }) -join "`n"
        }
        $Full = Join-Path $Work 'existing-full'
        New-Item -ItemType Directory -Path $Full | Out-Null
        [System.IO.File]::WriteAllText((Join-Path $Full 'mine.txt'), 'mine')
        $Empty = Join-Path $Work 'existing-empty'
        New-Item -ItemType Directory -Path $Empty | Out-Null
        $Junction = Join-Path $Work 'existing-junction'
        New-Item -ItemType Junction -Path $Junction -Value $Full | Out-Null
        foreach ($Case in @(@('a directory with a file', $Full), @('an empty directory', $Empty), @('a junction to a directory with a file', $Junction),
                @('a file', $NotADirectory), @('the directory kept by a previous run', (Join-Path $Work 'w9')))) {
            Test-Case "existing working directory refused, content untouched: $($Case[0])" {
                $Before = Get-Snapshot $Case[1]
                $Repository = New-Scenario ('existing-' + [guid]::NewGuid().ToString('N')) '$null'
                $Run = Invoke-Scenario $Repository $BrokenZip $Case[1]
                if ($Run.ExitCode -eq 0 -or $Run.Text -notlike '*already exists*') { throw "not refused: $($Run.ExitCode) $($Run.Text)" }
                Assert-Equal 0 $Run.Evidence.Count 'evidence files'
                Assert-Equal $true $Run.WorkKept 'path kept'
                Assert-Equal $Before (Get-Snapshot $Case[1]) 'content'
                Assert-Equal 'mine' ([System.IO.File]::ReadAllText((Join-Path $Full 'mine.txt'))) 'file behind the junction'
            }
        }
        Test-Case 'a relative working directory is read from the location of the caller' {
            $Command = "Set-Location -LiteralPath '$Work'; & '$(Join-Path $OnlineRepository 'scripts\release\qualify-offline-install.ps1')' " +
                "-Package '$GoodZip' -Fixture '$PackageDirectory' -WorkDirectory 'existing-full'; exit `$LASTEXITCODE"
            $ErrorActionPreference = 'Continue'
            $Text = @(& $HostExecutable -NoProfile -ExecutionPolicy Bypass -Command $Command 2>&1 | ForEach-Object { [string]$_ }) -join "`n"
            if ($Text -notlike '*already exists*') { throw "not refused: $Text" }
        }
        Test-Case 'an evidence directory inside the disposable directory is refused at launch' {
            $Run = Invoke-Scenario (New-Scenario 'nested' '$null') $GoodZip (Join-Path $Work 'w8') @('-EvidenceDirectory', (Join-Path $Work 'w8\evidence'))
            if ($Run.ExitCode -eq 0 -or $Run.WorkKept) { throw "not refused: $($Run.Text)" }
        }
    }
    else {
        Write-Host '  SKIP  the real script against a fake package (Windows only: runs on Verify (windows-2022))'
    }
}
finally {
    Remove-Item -LiteralPath $Work -Recurse -Force -ErrorAction SilentlyContinue
}

if ($script:Failures.Count -gt 0) {
    Write-Host ''
    Write-Host "OFFLINE EVIDENCE TESTS FAILED ($($script:Failures.Count))" -ForegroundColor Red
    $script:Failures | ForEach-Object { Write-Host " - $_" }
    exit 1
}
Write-Host ''
Write-Host 'OFFLINE EVIDENCE TESTS SUCCESS' -ForegroundColor Green
