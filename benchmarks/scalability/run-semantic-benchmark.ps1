[CmdletBinding()]
param(
    # Receives the scratch MINOS homes, the raw METRIC and REFUSED lines and the summary. Outside the repository.
    [Parameter(Mandatory = $true)][string] $OutputDirectory,

    # Read from the repository when it is relative; semantic.json, next to this script, when it is not given.
    [string] $ConfigurationPath,

    # PostgreSQL datasets: JDBC URL of a dedicated database (scripts/dev/start-test-postgres.ps1) and its user.
    # The password is read from MINOS_TEST_POSTGRES_PASSWORD, or from the restricted file given here.
    [string] $PostgresUrl,
    [string] $PostgresUser,
    [string] $PostgresPasswordFile,

    # Reduced runs: only these datasets (storage:documents, as in the configuration, separated by commas) and these
    # counts.
    [string[]] $Only,
    [int] $Warmup = -1,
    [int] $Iterations = -1,

    # Pads the content of every synthetic document to this many characters (0: the short generated contents), so
    # that an index constructible by the synchronization weighs what real chunks do. Written in the dataset label.
    [int] $ContentPaddingChars = 0,

    # The index of one project of an existing MINOS home, in place of the synthetic datasets. Its projects, snapshots
    # and index are only read; the projection it holds is replaced when -PrepareProjection asks for it.
    [string] $ExistingHome,
    [string] $ExistingProject,
    [switch] $PrepareProjection
)

# Runs the semantic benchmark (see benchmarks/scalability/README.md): projection preparation and routes of the
# exploration surface. The Java harness is a test-source main class of minos-explorer: it never runs in
# `mvn verify`. Runs on Windows under Windows PowerShell 5.1 and PowerShell 7, and on Linux under PowerShell 7.
# Tests: scripts/dev/test_run_semantic_benchmark.py.

$ErrorActionPreference = "Stop"
Set-StrictMode -Version Latest

# What depends on the system. The platform is a parameter ("Win32NT" or "Unix", the values of OSVersion.Platform, which
# Windows PowerShell 5.1 knows too), so that the tests play the cases of both systems on either of them.

function Get-MavenWrapperName([string] $Platform) {
    if ($Platform -eq "Win32NT") { "mvnw.cmd" } else { "mvnw" }
}

function Get-JavaName([string] $Platform) {
    if ($Platform -eq "Win32NT") { "java.exe" } else { "java" }
}

# Whether a full path is the directory or is below it.
function Test-InsideDirectory([string] $Path, [string] $Directory, [string] $Platform) {
    $Windows = $Platform -eq "Win32NT"
    $Separator = if ($Windows) { "\" } else { "/" }
    $Comparison = if ($Windows) { [System.StringComparison]::OrdinalIgnoreCase } else { [System.StringComparison]::Ordinal }
    ($Path.TrimEnd($Separator) + $Separator).StartsWith($Directory.TrimEnd($Separator) + $Separator, $Comparison)
}

# The target of a directory that is a junction or a symbolic link; $null for anything else, and for what is absent.
function Get-LinkTarget([string] $Path) {
    try { $Item = Get-Item -Force -LiteralPath $Path }
    catch [System.Management.Automation.ItemNotFoundException] { return $null }
    catch { throw "A directory of the run cannot be read." }
    if (@("Junction", "SymbolicLink") -notcontains $Item.LinkType) { return $null }
    # A list under Windows PowerShell 5.1, a string under PowerShell 7.
    [string] (@($Item.Target)[0]) -replace '^\\(\\\?|\?\?)\\', ''
}

# The full path a full path leads to: every junction and symbolic link of what exists is followed, so that a link does
# not hide where a run writes. What does not exist yet is kept as it is written.
function Resolve-LinkedPath([string] $Path) {
    $Separators = [char[]] @([System.IO.Path]::DirectorySeparatorChar, [System.IO.Path]::AltDirectorySeparatorChar)
    $Resolved = [System.IO.Path]::GetPathRoot($Path)
    $Names = @($Path.Substring($Resolved.Length).Split($Separators) | Where-Object { $_ })
    $Links = 0
    while ($Names.Count -gt 0) {
        $Current = [System.IO.Path]::Combine($Resolved, $Names[0])
        $Names = @($Names | Select-Object -Skip 1)
        $Target = Get-LinkTarget $Current
        if (-not $Target) { $Resolved = $Current; continue }
        $Links++
        if ($Links -gt 40) { throw "Too many links in a directory of the run." }
        $Target = [System.IO.Path]::GetFullPath([System.IO.Path]::Combine($Resolved, $Target))
        $Resolved = [System.IO.Path]::GetPathRoot($Target)
        $Names = @($Target.Substring($Resolved.Length).Split($Separators) | Where-Object { $_ }) + $Names
    }
    $Resolved
}

# The first value of a file of /proc that the expression captures; $null when the file or the value is missing.
function Read-ProcValue([string] $Path, [string] $Expression) {
    if (-not (Test-Path -LiteralPath $Path)) { return $null }
    foreach ($Line in [System.IO.File]::ReadAllLines($Path)) {
        if ($Line -match $Expression) { return $Matches[1] }
    }
    return $null
}

function Get-ProcessorName([string] $Platform, [string] $CpuInfo = "/proc/cpuinfo") {
    if ($Platform -eq "Win32NT") { return (Get-CimInstance Win32_Processor | Select-Object -First 1).Name.Trim() }
    $Name = Read-ProcValue $CpuInfo '^model name\s*:\s*(\S.*?)\s*$'
    if ($null -eq $Name) { "unknown" } else { $Name }
}

function Get-PhysicalMemoryBytes([string] $Platform, [string] $MemoryInfo = "/proc/meminfo") {
    if ($Platform -eq "Win32NT") { return [string] (Get-CimInstance Win32_ComputerSystem).TotalPhysicalMemory }
    $Kilobytes = Read-ProcValue $MemoryInfo '^MemTotal:\s*([0-9]+) kB'
    if ($null -eq $Kilobytes) { "unknown" } else { [string] ([long] $Kilobytes * 1024) }
}

# One argument of Start-Process, which joins them: quoted when it holds a space or a quote, by the rules the runtime of
# a native program reads (a backslash counts only before a quote).
function ConvertTo-NativeArgument([string] $Value) {
    if ($Value -ne "" -and $Value -notmatch '[\s"]') { return $Value }
    '"' + (($Value -replace '(\\*)"', '$1$1\"') -replace '(\\+)$', '$1$1') + '"'
}

# The standard output of `java --version` only: its error stream repeats JAVA_TOOL_OPTIONS, which may hold a path, and
# Windows PowerShell 5.1 would take that line for a failure.
function Get-JavaVersion([string] $Java) {
    $ErrorActionPreference = "Continue"
    $Version = @(& $Java --version 2>&1 | Where-Object { $_ -isnot [System.Management.Automation.ErrorRecord] })
    if ($LASTEXITCODE -ne 0) { throw "java --version failed ($LASTEXITCODE)." }
    $Version -join [Environment]::NewLine
}

$Platform = [string] [System.Environment]::OSVersion.Platform
$RepoRoot = (Resolve-Path (Join-Path (Join-Path $PSScriptRoot "..") "..")).Path
# A relative path is resolved against the current PowerShell location, not the working directory of the process.
function Resolve-FullPath([string] $Path) {
    [System.IO.Path]::GetFullPath($ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($Path))
}
$Output = Resolve-FullPath $OutputDirectory
$OutputTarget = Resolve-LinkedPath $Output
if (Test-InsideDirectory $OutputTarget (Resolve-LinkedPath $RepoRoot) $Platform) {
    throw "Benchmark data must stay outside the repository: $Output"
}
if (Test-Path -LiteralPath (Join-Path $Output "work")) {
    throw "The output directory already holds a benchmark run, use a fresh one: $Output"
}

$Existing = [bool] ($ExistingHome -or $ExistingProject)
if ($Existing) {
    if (-not $ExistingHome -or -not $ExistingProject) { throw "-ExistingHome and -ExistingProject go together." }
    foreach ($Name in "Only", "ContentPaddingChars", "PostgresUrl", "PostgresUser", "PostgresPasswordFile") {
        if ($PSBoundParameters.ContainsKey($Name)) { throw "-$Name applies to the synthetic datasets, not to an existing index." }
    }
    $ExistingHome = Resolve-FullPath $ExistingHome
    if (Test-InsideDirectory $OutputTarget (Resolve-LinkedPath $ExistingHome) $Platform) {
        throw "Benchmark data must stay outside the MINOS home to measure."
    }
}
elseif ($PrepareProjection) { throw "-PrepareProjection needs -ExistingHome and -ExistingProject." }

if (-not $ConfigurationPath) { $ConfigurationPath = Join-Path $PSScriptRoot "semantic.json" }
$ConfigurationFile = if ([System.IO.Path]::IsPathRooted($ConfigurationPath)) { $ConfigurationPath } else { Join-Path $RepoRoot $ConfigurationPath }
$Configuration = Get-Content -Raw -LiteralPath $ConfigurationFile | ConvertFrom-Json

# `-File` passes "a,b" as one string: the commas are read here.
$Chosen = @($Only | ForEach-Object { $_ -split "," } | ForEach-Object { $_.Trim() } | Where-Object { $_ })
$DatasetArguments = @()
$NeedsPostgres = $false
foreach ($Dataset in @($Configuration.datasets)) {
    if ($Existing) { break }
    $Name = "$($Dataset.storage):$($Dataset.documents)"
    if ($PSBoundParameters.ContainsKey("Only") -and $Chosen -notcontains $Name) { continue }
    $Value = $Name
    if ($Dataset.PSObject.Properties.Name -contains "expectRefusal") {
        $Value += ":expect-refusal=$(@($Dataset.expectRefusal) -join '+')"
    }
    if ($Dataset.storage -eq "postgresql") { $NeedsPostgres = $true }
    $DatasetArguments += "--dataset=$Value"
}
if (-not $Existing -and $DatasetArguments.Count -eq 0) { throw "No dataset of the configuration matches -Only." }
if ($Warmup -lt 0) { $Warmup = [int] $Configuration.warmup }
if ($Iterations -lt 0) { $Iterations = [int] $Configuration.iterations }

New-Item -ItemType Directory -Force -Path $Output | Out-Null
$Classpath = Join-Path $Output "classpath.txt"
Push-Location $RepoRoot
try {
    & (Join-Path $RepoRoot (Get-MavenWrapperName $Platform)) -q -pl minos-explorer -am test-compile dependency:build-classpath "-Dmdep.outputFile=$Classpath"
    if ($LASTEXITCODE -ne 0) { throw "Maven failed to compile the harness ($LASTEXITCODE)." }
    $Commit = (& git rev-parse HEAD).Trim()
    if ($LASTEXITCODE -ne 0) { throw "git rev-parse failed ($LASTEXITCODE)." }
}
finally {
    Pop-Location
}
# The PostgreSQL backend is registered by the minos-app assembly only (ADR 0068): the registration used by the
# tests of minos-bootstrap is put on the classpath, without any dependency of minos-explorer on minos-storage.
$RuntimeClasspath = @(
    [System.IO.Path]::Combine($RepoRoot, "minos-explorer", "target", "test-classes"),
    [System.IO.Path]::Combine($RepoRoot, "minos-explorer", "target", "classes"),
    [System.IO.Path]::Combine([string[]] @($RepoRoot, "minos-bootstrap", "src", "test", "postgresql-backend")),
    [System.IO.File]::ReadAllText($Classpath).Trim()
) -join [System.IO.Path]::PathSeparator

$JvmArguments = @($Configuration.jvmArguments)
if ($Existing) {
    # The user.home of the operator is kept: MINOS refuses to open it, or a parent of it, as a MINOS home.
    $SourceArguments = @("--existing-home=$ExistingHome", "--existing-project=$ExistingProject")
    if ($PrepareProjection) { $SourceArguments += "--prepare-existing=true" }
}
else {
    $UserHome = Join-Path $Output "user-home"
    New-Item -ItemType Directory -Force -Path $UserHome | Out-Null
    $JvmArguments += "-Duser.home=$UserHome"
    $SourceArguments = $DatasetArguments
}
$Arguments = $JvmArguments + @(
    "-classpath", $RuntimeClasspath,
    $Configuration.mainClass,
    "--work=$(Join-Path $Output 'work')"
)
if (-not $Existing) { $Arguments += "--dimensions=$($Configuration.dimensions)" }
$Arguments += @(
    "--seed=$($Configuration.seed)",
    "--warmup=$Warmup",
    "--iterations=$Iterations",
    "--deep-page=$($Configuration.deepPage)",
    "--max-points=$($Configuration.maxPoints)",
    "--max-memory-bytes=$([long] $Configuration.maxMemoryMegabytes * 1024 * 1024)",
    "--request-timeout-seconds=$($Configuration.requestTimeoutSeconds)",
    "--run-id=$([DateTime]::Now.ToString('yyyyMMddHHmmss', [Globalization.CultureInfo]::InvariantCulture))"
) + $SourceArguments
if ($ContentPaddingChars -gt 0) { $Arguments += "--content-padding-chars=$ContentPaddingChars" }

# The launcher does not read the configuration of an existing home, so it does not know its storage.
$PostgresHost = if ($Existing) { "unknown" } else { "none" }
$PassPassword = $false
if ($NeedsPostgres) {
    if ($PostgresUrl) {
        $Arguments += "--postgres-url=$PostgresUrl"
        if ($PostgresUrl -match '^jdbc:postgresql://([^/?]+)') { $PostgresHost = $Matches[1] -replace '^.*@', '' }
    }
    if ($PostgresUser) { $Arguments += "--postgres-user=$PostgresUser" }
    if ($PostgresPasswordFile) { $Arguments += "--postgres-password-file=$(Resolve-FullPath $PostgresPasswordFile)" }
    elseif ($env:MINOS_TEST_POSTGRES_PASSWORD) { $PassPassword = $true }
}

# The JDK of JAVA_HOME when it is set, never a java of the current directory.
$Java = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME (Join-Path "bin" (Get-JavaName $Platform)) }
else { (Get-Command java -CommandType Application | Select-Object -First 1).Source }

# No secret here: the PostgreSQL URL is reduced to its host and port. Of an existing index, neither its home nor the
# reference of its project is written.
$Environment = @(
    "date=$([DateTimeOffset]::Now.ToString('o'))",
    "gitCommit=$Commit",
    "os=$([System.Environment]::OSVersion.VersionString)",
    "processor=$(Get-ProcessorName $Platform)",
    "logicalProcessors=$([System.Environment]::ProcessorCount)",
    "totalPhysicalMemoryBytes=$(Get-PhysicalMemoryBytes $Platform)",
    "jvmArguments=$(@($Configuration.jvmArguments) -join ' ')",
    "datasets=$(if ($Existing) { 'existing-index' } else { ($DatasetArguments | ForEach-Object { $_.Substring(10) }) -join ' ' })",
    "warmup=$Warmup",
    "iterations=$Iterations",
    "contentPaddingChars=$ContentPaddingChars",
    "postgresHost=$PostgresHost",
    "=== java --version ===",
    (Get-JavaVersion $Java)
)
[System.IO.File]::WriteAllText((Join-Path $Output "environment.txt"), ($Environment -join [Environment]::NewLine) + [Environment]::NewLine,
    [System.Text.UTF8Encoding]::new($false))

$Result = Join-Path $Output "result.tsv"
$Errors = Join-Path $Output "stderr.txt"
$Started = Get-Date
# The password is inherited by the benchmark JVM through the environment, never written in an argument or a file;
# Windows PowerShell 5.1 has no per-process environment, so the variable is set for the launch only and the
# previous value of the calling session is restored afterwards.
$PreviousPassword = $env:MINOS_POSTGRES_PASSWORD
try {
    if ($PassPassword) { $env:MINOS_POSTGRES_PASSWORD = $env:MINOS_TEST_POSTGRES_PASSWORD }
    $Process = Start-Process -FilePath $Java -ArgumentList ($Arguments | ForEach-Object { ConvertTo-NativeArgument $_ }) `
        -NoNewWindow -Wait -PassThru -RedirectStandardOutput $Result -RedirectStandardError $Errors
}
finally {
    if ($null -eq $PreviousPassword) { Remove-Item -LiteralPath Env:MINOS_POSTGRES_PASSWORD -ErrorAction SilentlyContinue }
    else { $env:MINOS_POSTGRES_PASSWORD = $PreviousPassword }
}
$Elapsed = (Get-Date) - $Started

# Summary: one object per section and dataset, built from the METRIC lines; the refusals are listed apart.
$Summary = [ordered]@{}
$Refused = @()
foreach ($Line in Get-Content -LiteralPath $Result) {
    $Parts = $Line -split "`t"
    if ($Parts.Count -eq 5 -and $Parts[0] -eq "METRIC") {
        $Key = "$($Parts[1])/$($Parts[2])"
        if (-not $Summary.Contains($Key)) { $Summary[$Key] = [ordered]@{} }
        $Summary[$Key][$Parts[3]] = $Parts[4]
    }
    elseif ($Parts.Count -eq 4 -and $Parts[0] -eq "REFUSED") {
        $Refused += [ordered]@{ section = $Parts[1]; dataset = $Parts[2]; reason = $Parts[3] }
    }
}
[ordered]@{ elapsedSeconds = [int] $Elapsed.TotalSeconds; exitCode = $Process.ExitCode; metrics = $Summary; refused = $Refused } |
    ConvertTo-Json -Depth 5 | Out-File -Encoding utf8 (Join-Path $Output "summary.json")
Write-Host "Results: $Result ($([int] $Elapsed.TotalSeconds) s)"
if ($Process.ExitCode -ne 0) {
    Write-Warning "The benchmark ended with code $($Process.ExitCode): an unexpected refusal, or an expected refusal that did not happen; see $Result and $Errors"
    exit $Process.ExitCode
}
