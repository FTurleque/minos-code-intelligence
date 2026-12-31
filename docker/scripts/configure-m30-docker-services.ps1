[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)]
    [string] $InstallRoot,

    [Parameter(Mandatory = $true)]
    [string] $DataRoot,

    [ValidateSet('local', 'postgresql')]
    [string] $StorageBackend = 'local',

    [ValidateSet('disabled', 'local-hash', 'ollama')]
    [string] $SemanticProvider = 'disabled',

    [string] $SemanticModel = 'nomic-embed-text',

    [ValidateRange(32, 16384)]
    [int] $SemanticDimensions = 768,

    [string] $PostgresUser = 'minos',
    [string] $PostgresDatabase = 'minos',
    [string] $PostgresSchema = 'minos',

    # Empty (the default) = the image pinned by digest in the connected compose file, the single
    # place that names it. Pass a reference only to override it deliberately.
    [string] $PostgresImage = '',
    [string] $OllamaImage = '',

    [switch] $ProvisionOllamaModel,
    [switch] $Start,

    # Installer progress file; empty (the default) writes no progress.
    [string] $ProgressPath = ''
)

$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest

# Installer progress protocol, read by the Windows installer while this script runs (-ProgressPath).
# A line carries only a step id, a state and a number: no path, URL, model name or secret can reach it.
function Write-SetupProgress([string] $Step, [string] $State, [int] $Percent = -1) {
    if ([string]::IsNullOrWhiteSpace($ProgressPath)) { return }
    if ($Step -cnotmatch '^[a-z][a-z0-9-]{0,47}\z') { return }
    if (@('running', 'done', 'skipped') -cnotcontains $State) { return }
    if ($Percent -lt -1 -or $Percent -gt 100) { return }
    $Line = "MINOS-PROGRESS step=$Step state=$State"
    if ($Percent -ge 0) { $Line += " percent=$Percent" }
    for ($Attempt = 1; $Attempt -le 5; $Attempt++) {
        try {
            [System.IO.File]::AppendAllText($ProgressPath, $Line + "`r`n", [System.Text.Encoding]::ASCII)
            return
        }
        catch { Start-Sleep -Milliseconds 50 }
    }
}

# Declared before anything that can fail: PowerShell hoists the rollback `trap` below to the
# whole script scope, so it also runs for errors raised before the snapshot is taken. Under
# Set-StrictMode that trap would then fault on an undefined variable and mask the real error.
$RuntimeStateSnapshot = $null

if ($env:OS -ne 'Windows_NT') {
    throw 'The packaged M30 Docker service configurator currently targets Windows hosts.'
}

function Require-Identifier([string] $Value, [string] $Name) {
    if ([string]::IsNullOrWhiteSpace($Value) -or $Value -notmatch '^[A-Za-z_][A-Za-z0-9_]{0,62}$') {
        throw "$Name must be a safe identifier (letter/underscore first, then letters/digits/underscore)."
    }
}

function Read-BoundedUtf8([string] $Path, [long] $MaximumBytes, [string] $Label) {
    if ($MaximumBytes -lt 1) { throw 'MaximumBytes must be positive.' }
    $Stream = [System.IO.File]::Open(
        $Path,
        [System.IO.FileMode]::Open,
        [System.IO.FileAccess]::Read,
        [System.IO.FileShare]::Read)
    $Output = [System.IO.MemoryStream]::new()
    try {
        $Buffer = New-Object byte[] 4096
        while (($ReadCount = $Stream.Read($Buffer, 0, $Buffer.Length)) -gt 0) {
            if ($Output.Length + $ReadCount -gt $MaximumBytes) {
                throw "$Label exceeds byte limit: $MaximumBytes"
            }
            $Output.Write($Buffer, 0, $ReadCount)
        }
        $Utf8 = [System.Text.UTF8Encoding]::new($false, $true)
        return $Utf8.GetString($Output.ToArray())
    }
    finally {
        $Output.Dispose()
        $Stream.Dispose()
    }
}

function Read-KeyValueFile([string] $Path) {
    $Values = [ordered]@{}
    if (Test-Path -LiteralPath $Path -PathType Leaf) {
        $Content = Read-BoundedUtf8 -Path $Path -MaximumBytes 262144 -Label 'MINOS Docker environment file'
        foreach ($Line in ($Content -split "\r?\n")) {
            if ($Line -match '^([^#][^=]*)=(.*)$') {
                $Values[$Matches[1].Trim()] = $Matches[2].Trim().Trim('"')
            }
        }
    }
    return $Values
}

function Write-EnvironmentFile([string] $Path, [System.Collections.IDictionary] $Values) {
    $Lines = foreach ($Key in $Values.Keys) {
        $Value = [string]$Values[$Key]
        if ($Value.Contains(' ') -or $Value.Contains(':\') -or $Value.Contains('/')) {
            $Escaped = $Value.Replace('"', '\"')
            "$Key=`"$Escaped`""
        } else {
            "$Key=$Value"
        }
    }
    [System.IO.File]::WriteAllLines($Path, $Lines, [System.Text.UTF8Encoding]::new($false))
}

function Read-PropertiesEntries([string] $Path) {
    # The logical lines of a minos.properties: Key and Value decoded as java.util.Properties decodes them (Key is
    # $null for a comment or a blank line), Lines as written. A file MINOS could not read (not UTF-8, over 256 KiB)
    # is refused.
    if (-not (Test-Path -LiteralPath $Path -PathType Leaf)) { return , @() }
    if ((Get-Item -LiteralPath $Path -Force).Length -gt 262144) { throw 'minos.properties exceeds 256 KiB.' }
    $Utf8 = [System.Text.UTF8Encoding]::new($false, $true)
    $Physical = @($Utf8.GetString([System.IO.File]::ReadAllBytes($Path)).TrimStart([char]0xFEFF) -split "\r\n|\n|\r")
    $Unescape = {
        param($Escape)
        if ($Escape.Groups[1].Success) { return [string][char][Convert]::ToInt32($Escape.Groups[1].Value, 16) }
        return $Escape.Groups[2].Value
    }
    $Entries = New-Object System.Collections.Generic.List[object]
    $Index = 0
    while ($Index -lt $Physical.Count) {
        $Block = @($Physical[$Index])
        $Joined = $Physical[$Index] -replace '^[ \t\f]+', ''
        $Index++
        if ($Joined -eq '' -or $Joined -match '^[#!]') {
            $Entries.Add([pscustomobject]@{ Key = $null; Value = $Joined; Lines = $Block })
            continue
        }
        while ($Joined -match '(?<!\\)(?:\\\\)*\\$' -and $Index -lt $Physical.Count) {
            $Block += $Physical[$Index]
            $Joined = $Joined.Substring(0, $Joined.Length - 1) + ($Physical[$Index] -replace '^[ \t\f]+', '')
            $Index++
        }
        $Name = [regex]::Match($Joined, '^(?:\\.|[^\\=: \t\f])*').Value
        $Rest = $Joined.Substring($Name.Length) -replace '^[ \t\f]*[=:]?[ \t\f]*', ''
        $Entries.Add([pscustomobject]@{
                Key = [regex]::Replace($Name, '\\u([0-9A-Fa-f]{4})|\\(.)', $Unescape)
                Value = [regex]::Replace($Rest, '\\u([0-9A-Fa-f]{4})|\\(.)', $Unescape).Trim()
                Lines = $Block
            })
    }
    return , $Entries.ToArray()
}

function Get-PreservedPropertiesLines([string] $Path, [string[]] $ManagedKeys) {
    # What an update must keep of an existing minos.properties: every line that sets no key of the installer, as
    # written, comments included.
    $Kept = New-Object System.Collections.Generic.List[string]
    foreach ($Entry in (Read-PropertiesEntries $Path)) {
        if ($null -eq $Entry.Key) {
            if ($Entry.Value -notlike '# MINOS runtime configuration managed by*') { $Kept.Add($Entry.Lines[0]) }
        }
        elseif ($ManagedKeys -cnotcontains $Entry.Key) { foreach ($Line in $Entry.Lines) { $Kept.Add($Line) } }
    }
    while ($Kept.Count -gt 0 -and $Kept[$Kept.Count - 1].Trim() -eq '') { $Kept.RemoveAt($Kept.Count - 1) }
    return , $Kept.ToArray()
}

function Write-MinosProperties([string] $Path, [System.Collections.IDictionary] $Values) {
    $Preserved = Get-PreservedPropertiesLines -Path $Path -ManagedKeys @('minos.storage.backend', 'minos.postgres.managed',
        'minos.postgres.url', 'minos.postgres.user', 'minos.postgres.password', 'minos.postgres.passwordFile',
        'minos.postgres.schema',
        'minos.semantic.provider', 'minos.semantic.model', 'minos.semantic.dimensions', 'minos.semantic.endpoint')
    New-Item -ItemType Directory -Force -Path (Split-Path -Parent $Path) | Out-Null
    $Lines = @('# MINOS runtime configuration managed by the Windows installer')
    foreach ($Key in $Values.Keys) {
        $Value = ([string]$Values[$Key]).Replace('\', '\\')
        $Lines += "$Key=$Value"
    }
    $Lines += $Preserved
    [System.IO.File]::WriteAllLines($Path, $Lines, [System.Text.UTF8Encoding]::new($false))
}

function Restrict-FileToCurrentUser([string] $Path) {
    $Identity = [System.Security.Principal.WindowsIdentity]::GetCurrent()
    $Sid = $Identity.User.Value
    & icacls.exe $Path /inheritance:r /grant:r "*${Sid}:F" | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "Unable to restrict file ACL: $Path" }
}

function Get-FileAccessSecurity([string] $Path) {
    # FileInfo.GetAccessControl is an instance method under Windows PowerShell 5.1 (.NET Framework) and an
    # extension method under pwsh (.NET); both return the same FileSecurity. Get-Acl is not used: it depends
    # on a module that a foreign PSModulePath can hide.
    $Info = New-Object System.IO.FileInfo $Path
    $Sections = [System.Security.AccessControl.AccessControlSections]::Access
    if ($Info | Get-Member -Name GetAccessControl -MemberType Method) {
        return $Info.GetAccessControl($Sections)
    }
    return [System.IO.FileSystemAclExtensions]::GetAccessControl($Info, $Sections)
}

function Assert-FileRestrictedToCurrentUser([string] $Path) {
    # Inheritance cut and exactly one rule: full control allowed to the current user. icacls.exe reporting
    # success is not the proof; the ACL that is really on the file is. The rules are compared as security
    # identifiers, not as SDDL text: SDDL abbreviates some accounts (the built-in administrator is "LA").
    $Sid = [System.Security.Principal.WindowsIdentity]::GetCurrent().User
    $Security = Get-FileAccessSecurity $Path
    $Rules = @($Security.GetAccessRules($true, $true, [System.Security.Principal.SecurityIdentifier]))
    $Restricted = $Security.AreAccessRulesProtected -and $Rules.Count -eq 1
    if ($Restricted) {
        $Rule = $Rules[0]
        $Restricted = (-not $Rule.IsInherited) -and
            $Rule.IdentityReference -eq $Sid -and
            $Rule.AccessControlType -eq [System.Security.AccessControl.AccessControlType]::Allow -and
            $Rule.FileSystemRights -eq [System.Security.AccessControl.FileSystemRights]::FullControl
    }
    if (-not $Restricted) {
        # The access list found is named in the message (security identifiers, no secret): it tells an operator
        # who else could read the file.
        $Found = $Security.GetSecurityDescriptorSddlForm([System.Security.AccessControl.AccessControlSections]::Access)
        throw "File ACL is not restricted to the current user: $Path (found $Found)"
    }
}

function Write-PrivateSecretFile([string] $Path, [string] $Content) {
    # The secret never exists on disk with an inherited ACL: the file is created empty, restricted, verified,
    # and only then written. An existing file is removed first: its ACL is unknown. Any failure removes the file.
    if (Test-Path -LiteralPath $Path) { Remove-Item -LiteralPath $Path -Force }
    New-Item -ItemType File -Path $Path | Out-Null
    try {
        Restrict-FileToCurrentUser $Path
        Assert-FileRestrictedToCurrentUser $Path
        [System.IO.File]::WriteAllText($Path, $Content, [System.Text.UTF8Encoding]::new($false))
    } catch {
        Remove-Item -LiteralPath $Path -Force -ErrorAction SilentlyContinue
        throw
    }
}

function New-ManagedPassword([string] $Path) {
    if (Test-Path -LiteralPath $Path -PathType Leaf) {
        # An existing password is kept, but never trusted as it is: it is restricted again and verified before
        # it is read. A file found with a wider ACL may have been read by another local user.
        try {
            Restrict-FileToCurrentUser $Path
            Assert-FileRestrictedToCurrentUser $Path
        } catch {
            throw "Managed PostgreSQL secret could not be restricted to the current user; the password may have been exposed and should be changed: $Path"
        }
        $Existing = (Read-BoundedUtf8 -Path $Path -MaximumBytes 65536 -Label 'Managed PostgreSQL secret').Trim()
        if ([string]::IsNullOrWhiteSpace($Existing)) { throw "Managed PostgreSQL secret is empty: $Path" }
        return
    }
    New-Item -ItemType Directory -Force -Path (Split-Path -Parent $Path) | Out-Null
    $Bytes = New-Object byte[] 36
    # RandomNumberGenerator::Fill is .NET 5+, so it exists under pwsh but NOT under the
    # Windows PowerShell 5.1 (.NET Framework) that the installer actually uses -- it failed
    # there with "does not contain a method named 'Fill'". Create()/GetBytes is the same CSPRNG
    # and is present on both runtimes.
    $Rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try { $Rng.GetBytes($Bytes) } finally { $Rng.Dispose() }
    $Password = [Convert]::ToBase64String($Bytes).TrimEnd('=')
    Write-PrivateSecretFile $Path ($Password + [Environment]::NewLine)
}

function Test-DockerVolumeExists([string] $Name) {
    # Same Windows PowerShell 5.1 stderr-is-terminating hazard as Invoke-DockerIgnoringFailure:
    # `docker volume inspect` on an absent volume writes to stderr, which would abort the script
    # on a first-ever install (it only survived until now because the volumes already existed).
    $Previous = $ErrorActionPreference
    try {
        $ErrorActionPreference = 'Continue'
        & docker volume inspect $Name 2>&1 | Out-Null
        return ($LASTEXITCODE -eq 0)
    }
    finally { $ErrorActionPreference = $Previous }
}

function Ensure-ManagedVolume([string] $Name, [string] $Plane) {
    if (Test-DockerVolumeExists $Name) { return }
    & docker volume create `
        --label "io.minos.installation=$ComposeProject" `
        --label "io.minos.runtime-plane=$Plane" `
        $Name | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "Unable to create managed Docker volume: $Name" }
}

# The -f arguments of every Compose call: the runtime compose file, then the project mounts override that
# mcp-lifecycle.ps1 generates (one read-only mount per exposed project) when it exists. Without it, minos-mcp would be
# recreated with no project mounted.
function Get-ComposeFileArguments {
    $Files = @('-f', $ComposeFile)
    $ProjectMounts = Join-Path $RuntimeRoot 'compose-mcp.projects.yaml'
    if (Test-Path -LiteralPath $ProjectMounts -PathType Leaf) { $Files += @('-f', $ProjectMounts) }
    return , $Files
}

function Invoke-Compose([string[]] $Arguments, [string[]] $Profiles = @()) {
    $Base = @('compose', '--project-directory', $RuntimeRoot, '--env-file', $EnvironmentFile) + (Get-ComposeFileArguments)
    foreach ($Profile in $Profiles) { $Base += @('--profile', $Profile) }
    # Stdin MUST be a non-terminal pipe here, for the same reason as prod-mcp-release.ps1's
    # Compose helper: some invocation contexts (notably an installer's inherited console)
    # leave stdin attached to a handle that satisfies isatty() with no human able to answer.
    # Compose only prompts ("... Recreate (data will be lost)?") when it believes stdin is a
    # real terminal; forcing a pipe guarantees non-interactive, fail-fast behavior instead of
    # an indefinite hang.
    $null | & docker @Base @Arguments
    if ($LASTEXITCODE -ne 0) { throw "docker compose failed: $($Arguments -join ' ')" }
}

# Ollama's steady-state plane is minos-runtime, which is `internal: true` (no egress by
# design). Pulling the embedding model needs outbound access exactly once, at provisioning
# time. The compose-declared minos-admin-egress network cannot serve that here: it is
# attached only to the ephemeral minos-admin service, so Compose has not materialized it at
# this point (the base compose-mcp.prod.yaml profile declares no networks at all, and the
# connected profile's up commands only bring up minos-runtime members). Own a dedicated
# provisioning network instead -- created immediately before the pull and removed right
# after, so no persistent egress path is left attached to the runtime topology.
# Windows PowerShell 5.1 turns anything a native command writes to stderr into an ErrorRecord,
# which $ErrorActionPreference='Stop' then escalates to a terminating error -- so a best-effort
# `docker network rm` of an absent network aborts the whole script there. (pwsh 7 dropped that
# behaviour, which is why this only shows up under the installer's shell.) Mirrors
# prod-mcp-release.ps1's Invoke-DockerAllowFailure.
function Invoke-DockerIgnoringFailure([string[]] $Arguments) {
    $Previous = $ErrorActionPreference
    try {
        $ErrorActionPreference = 'Continue'
        & docker @Arguments 2>&1 | Out-Null
    }
    finally { $ErrorActionPreference = $Previous }
}

# POSTGRES_PASSWORD_FILE is only consulted by initdb, i.e. the very first time the data
# directory is created. The data volume is declared `external: true`, so it deliberately
# survives `docker compose down --volumes` and an uninstall that purges MINOS's own data root.
# Once the secret file is regenerated without the volume being destroyed -- an uninstall that
# keeps the volume, a rolled-back run, or the user clearing %LOCALAPPDATA%\MINOS -- the stored
# role password and the secret permanently disagree, and every later run dies with an opaque
# "unable to initialize MINOS PostgreSQL backend". Make the secret file authoritative instead:
# the container's own local socket is trust-authenticated, so the role password can be
# reconciled without knowing the old one and without touching the stored data.
function Sync-ManagedPostgresPassword([string] $SecretFile) {
    $Password = (Read-BoundedUtf8 -Path $SecretFile -MaximumBytes 65536 -Label 'Managed PostgreSQL secret').Trim()
    if ([string]::IsNullOrWhiteSpace($Password)) { throw "Managed PostgreSQL secret is empty: $SecretFile" }

    $Base = @('compose', '--project-directory', $RuntimeRoot, '--env-file', $EnvironmentFile) +
        (Get-ComposeFileArguments) + @('--profile', 'postgresql', 'ps', '-q', 'minos-postgres')
    $Container = ((& docker @Base) | Out-String).Trim()
    if ($LASTEXITCODE -ne 0 -or [string]::IsNullOrWhiteSpace($Container)) {
        throw 'Unable to resolve the managed PostgreSQL container.'
    }

    # Piped through stdin rather than passed as an argument so the secret never appears in the
    # container's command line. Single quotes are doubled per SQL string-literal escaping.
    $Escaped = $Password.Replace("'", "''")
    $Sql = "ALTER ROLE `"$PostgresUser`" WITH LOGIN PASSWORD '$Escaped';"
    $Previous = $ErrorActionPreference
    try {
        $ErrorActionPreference = 'Continue'
        $Output = ($Sql | & docker exec -i $Container psql -v ON_ERROR_STOP=1 -q `
            -U $PostgresUser -d $PostgresDatabase -f - 2>&1 | Out-String)
    }
    finally { $ErrorActionPreference = $Previous }
    if ($LASTEXITCODE -ne 0) {
        throw "Unable to reconcile the managed PostgreSQL role password.`n$($Output.Trim())"
    }
}

# Last download percentage of an `ollama pull` output record, or $null when the record shows none.
# Without a terminal Ollama redraws its progress with carriage returns and ANSI sequences, so the
# record is cleaned and split before the last "NN%" is taken; a value above 100 is not a percentage.
function Get-OllamaPullPercent([string] $Text) {
    $Clean = [regex]::Replace($Text, '\x1B\[[0-9;?]*[A-Za-z]', '')
    $Segments = @($Clean -split "[`r`n]" | Where-Object { $_ -match '(?<!\d)\d{1,3}%' })
    if ($Segments.Count -eq 0) { return $null }
    $Found = [regex]::Matches($Segments[$Segments.Count - 1], '(?<!\d)(\d{1,3})%')
    $Value = [int]$Found[$Found.Count - 1].Groups[1].Value
    if ($Value -gt 100) { return $null }
    return $Value
}

function New-ProvisioningEgressNetwork {
    $Name = "$ComposeProject-ollama-provisioning-egress"
    Invoke-DockerIgnoringFailure @('network', 'rm', $Name)
    & docker network create `
        --label "io.minos.installation=$ComposeProject" `
        --label 'io.minos.network-policy=ollama-provisioning-egress' `
        $Name | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "Unable to create MINOS Ollama provisioning egress network: $Name" }
    return $Name
}

$InstallRoot = [System.IO.Path]::GetFullPath($InstallRoot)
$DataRoot = [System.IO.Path]::GetFullPath($DataRoot)
Require-Identifier $PostgresUser 'PostgreSQL user'
Require-Identifier $PostgresDatabase 'PostgreSQL database'
Require-Identifier $PostgresSchema 'PostgreSQL schema'

$Docker = Get-Command docker -ErrorAction SilentlyContinue
if (-not $Docker) { throw 'Docker Desktop is required for managed PostgreSQL/Ollama services.' }
& $Docker.Source version --format '{{.Server.Version}}' | Out-Null
if ($LASTEXITCODE -ne 0) { throw 'Docker Desktop daemon does not respond.' }

$RuntimeRoot = Join-Path $InstallRoot 'runtime'
$EnvironmentFile = Join-Path $RuntimeRoot '.env'
$ComposeFile = Join-Path $RuntimeRoot 'compose-mcp.prod.yaml'
# Pre-rename name of the runtime copy (see Move-LegacyRuntimeCompose in mcp-lifecycle.ps1): superseded below by the
# connected profile written under the new name, and restored with the rest of the state if this script fails.
$LegacyComposeFile = Join-Path $RuntimeRoot 'compose.mcp.prod.yaml'
$ConnectedTemplate = [System.IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..\compose-mcp.connected.yaml'))
foreach ($Required in @($EnvironmentFile, $ConnectedTemplate)) {
    if (-not (Test-Path -LiteralPath $Required -PathType Leaf)) { throw "MINOS Docker runtime is incomplete: $Required" }
}

$Environment = Read-KeyValueFile $EnvironmentFile
$ComposeProject = [string]$Environment['MINOS_COMPOSE_PROJECT']
if ([string]::IsNullOrWhiteSpace($ComposeProject)) { throw 'MINOS Docker runtime .env has no MINOS_COMPOSE_PROJECT.' }
$ContainerName = [string]$Environment['MINOS_CONTAINER_NAME']
if ([string]::IsNullOrWhiteSpace($ContainerName)) { throw 'MINOS Docker runtime .env has no MINOS_CONTAINER_NAME.' }

$NeedsConnectedRuntime = $StorageBackend -eq 'postgresql' -or $SemanticProvider -eq 'ollama'
if (-not $NeedsConnectedRuntime) {
    Write-Host 'M30 managed Docker services are not required for the selected local configuration.' -ForegroundColor Green
    return
}

# AUD-DEP-15: the connected profile copied below runs the MCP query plane on its own image, MINOS_QUERY_IMAGE.
# A runtime .env without it was installed by a release that had a single image and has not been reinstalled since:
# copying the profile over it would produce a runtime no action can start. Refused here, before anything is
# written or started; the query plane never falls back to the administration image (same rule and same repair as
# Assert-QueryImageConfigured in mcp-lifecycle.ps1).
if ([string]::IsNullOrWhiteSpace([string]$Environment['MINOS_QUERY_IMAGE'])) {
    throw ('This MINOS Docker installation is not migrated to the separate query image: MINOS_QUERY_IMAGE is missing or empty ' +
        'in the runtime .env, and the MCP query plane never falls back to the administration image. Nothing was changed. ' +
        'Repair: run the MINOS installer again, or prod-mcp-release.ps1 -Action Install -Jar <minos.jar> -Version <version>, ' +
        'then configure the managed services again.')
}

# This script commits three pieces of durable state (the connected compose file, the runtime
# .env, and MINOS's own minos.properties) BEFORE the managed services are proven healthy. A
# failure after those writes used to leave them behind: minos.properties would still declare
# storage=postgresql pointing at a PostgreSQL that the base profile does not run, so the very
# next install attempt failed early with "unable to initialize MINOS PostgreSQL backend" --
# an unrecoverable-looking state produced by a merely-failed optional step. Snapshot the three
# files first and restore them on any failure, matching the transactional discipline
# switch-mcp-backend.ps1 already applies to the Docker runtime generation.
$PropertiesPath = Join-Path $DataRoot 'config\minos.properties'

function New-RuntimeStateSnapshot([string[]] $Paths) {
    return @($Paths | ForEach-Object {
        [pscustomobject]@{
            Path = $_
            Existed = Test-Path -LiteralPath $_ -PathType Leaf
            Bytes = if (Test-Path -LiteralPath $_ -PathType Leaf) { [System.IO.File]::ReadAllBytes($_) } else { $null }
        }
    })
}

function Restore-RuntimeStateSnapshot([object[]] $Snapshot) {
    foreach ($Entry in $Snapshot) {
        try {
            if ($Entry.Existed) {
                New-Item -ItemType Directory -Force -Path (Split-Path -Parent $Entry.Path) | Out-Null
                [System.IO.File]::WriteAllBytes($Entry.Path, $Entry.Bytes)
            }
            else {
                Remove-Item -LiteralPath $Entry.Path -Force -ErrorAction SilentlyContinue
            }
        }
        catch {
            Write-Warning "MINOS M30 rollback could not restore '$($Entry.Path)': $($_.Exception.Message)"
        }
    }
}

$RuntimeStateSnapshot = New-RuntimeStateSnapshot @($ComposeFile, $LegacyComposeFile, $EnvironmentFile, $PropertiesPath)
trap {
    if ($null -ne $RuntimeStateSnapshot) {
        Restore-RuntimeStateSnapshot $RuntimeStateSnapshot
        Write-Warning 'MINOS M30 managed-service configuration failed; previous runtime state restored.'
    }
    break
}

Copy-Item -LiteralPath $ConnectedTemplate -Destination $ComposeFile -Force
Remove-Item -LiteralPath $LegacyComposeFile -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path $DataRoot | Out-Null

$PostgresVolume = "$ComposeProject-postgres-data"
$OllamaVolume = "$ComposeProject-ollama-models"
$Environment['MINOS_POSTGRES_VOLUME'] = $PostgresVolume
$Environment['MINOS_OLLAMA_VOLUME'] = $OllamaVolume

$Configuration = [ordered]@{
    'minos.storage.backend' = $StorageBackend
    'minos.semantic.provider' = $SemanticProvider
}

if ($StorageBackend -eq 'postgresql') {
    Ensure-ManagedVolume -Name $PostgresVolume -Plane 'storage'
    $SecretFile = Join-Path $DataRoot 'secrets\postgres.password'
    New-ManagedPassword $SecretFile
    $Configuration['minos.postgres.managed'] = 'true'
    $Configuration['minos.postgres.url'] = "jdbc:postgresql://minos-postgres:5432/$PostgresDatabase"
    $Configuration['minos.postgres.user'] = $PostgresUser
    $Configuration['minos.postgres.passwordFile'] = 'secrets/postgres.password'
    $Configuration['minos.postgres.schema'] = $PostgresSchema
    $Environment['MINOS_POSTGRES_USER'] = $PostgresUser
    $Environment['MINOS_POSTGRES_DATABASE'] = $PostgresDatabase
    $Environment['MINOS_POSTGRES_PASSWORD_FILE'] = $SecretFile.Replace('\', '/')
    # No override: drop any value left by an older configure run (a bare tag) so that the digest
    # pinned in the compose file applies again.
    if ([string]::IsNullOrWhiteSpace($PostgresImage)) { $Environment.Remove('MINOS_POSTGRES_IMAGE') }
    else { $Environment['MINOS_POSTGRES_IMAGE'] = $PostgresImage }
}

if ($SemanticProvider -eq 'ollama') {
    Ensure-ManagedVolume -Name $OllamaVolume -Plane 'semantic'
    if ([string]::IsNullOrWhiteSpace($SemanticModel)) { throw 'SemanticModel must not be blank for Ollama.' }
    $Configuration['minos.semantic.model'] = $SemanticModel
    $Configuration['minos.semantic.dimensions'] = [string]$SemanticDimensions
    $Configuration['minos.semantic.endpoint'] = 'http://minos-ollama:11434/api/embed'
    $Environment['MINOS_SEMANTIC_PROVIDER'] = 'ollama'
    $Environment['MINOS_SEMANTIC_MODEL'] = $SemanticModel
    $Environment['MINOS_SEMANTIC_DIMENSIONS'] = [string]$SemanticDimensions
    $Environment['MINOS_SEMANTIC_ENDPOINT'] = 'http://minos-ollama:11434/api/embed'
    if ([string]::IsNullOrWhiteSpace($OllamaImage)) { $Environment.Remove('MINOS_OLLAMA_IMAGE') }
    else { $Environment['MINOS_OLLAMA_IMAGE'] = $OllamaImage }
} else {
    $Environment['MINOS_SEMANTIC_PROVIDER'] = $SemanticProvider
}

Write-MinosProperties -Path $PropertiesPath -Values $Configuration
Write-EnvironmentFile -Path $EnvironmentFile -Values $Environment
Invoke-Compose -Arguments @('config', '--quiet')

$Profiles = @()
if ($StorageBackend -eq 'postgresql') {
    $Profiles += 'postgresql'
    Write-SetupProgress -Step 'postgres' -State 'running'
    Invoke-Compose -Arguments @('up', '-d', '--wait', 'minos-postgres') -Profiles @('postgresql')
    Sync-ManagedPostgresPassword -SecretFile $SecretFile
    Write-SetupProgress -Step 'postgres' -State 'done'
}
if ($SemanticProvider -eq 'ollama') {
    $Profiles += 'ollama'
    Write-SetupProgress -Step 'ollama' -State 'running'
    Invoke-Compose -Arguments @('up', '-d', '--wait', 'minos-ollama') -Profiles @('ollama')
    Write-SetupProgress -Step 'ollama' -State 'done'
    if ($ProvisionOllamaModel) {
        Write-SetupProgress -Step 'ollama-model' -State 'running'
        $ComposeBase = @('compose', '--project-directory', $RuntimeRoot, '--env-file', $EnvironmentFile) +
            (Get-ComposeFileArguments) + @('--profile', 'ollama', 'ps', '-q', 'minos-ollama')
        $OllamaContainer = ((& docker @ComposeBase) | Out-String).Trim()
        if ($LASTEXITCODE -ne 0 -or [string]::IsNullOrWhiteSpace($OllamaContainer)) {
            throw 'Unable to resolve managed Ollama container.'
        }
        $EgressNetwork = New-ProvisioningEgressNetwork
        $ConnectedForProvisioning = $false
        try {
            & docker network connect $EgressNetwork $OllamaContainer
            if ($LASTEXITCODE -ne 0) { throw 'Unable to attach temporary Ollama provisioning egress.' }
            $ConnectedForProvisioning = $true
            # `ollama pull` streams its download progress on stderr even when it succeeds, and
            # Windows PowerShell 5.1 escalates native stderr to a terminating error under
            # $ErrorActionPreference='Stop'. Fold stderr into stdout for the duration and judge
            # the result solely by the exit code, which is the actual success signal.
            $PullPreference = $ErrorActionPreference
            try {
                $ErrorActionPreference = 'Continue'
                # Captured rather than discarded: this is the only place the actual reason a
                # pull failed (network, disk, unknown model) is reported, and swallowing it
                # leaves nothing but "provisioning failed" to debug from. Read record by record
                # so the download percentage Ollama prints, if any, reaches the installer.
                $PullLines = New-Object System.Collections.Generic.List[string]
                $LastPullPercent = -1
                & docker exec $OllamaContainer ollama pull $SemanticModel 2>&1 | ForEach-Object {
                    $PullText = [string]$_
                    $PullLines.Add($PullText)
                    $PullPercent = Get-OllamaPullPercent $PullText
                    if ($null -ne $PullPercent -and $PullPercent -ne $LastPullPercent) {
                        $LastPullPercent = $PullPercent
                        Write-SetupProgress -Step 'ollama-model' -State 'running' -Percent $PullPercent
                    }
                }
                $PullOutput = $PullLines -join "`n"
            }
            finally { $ErrorActionPreference = $PullPreference }
            if ($LASTEXITCODE -ne 0) {
                throw "Ollama model provisioning failed: $SemanticModel`n$($PullOutput.Trim())"
            }
            $ModelLines = @(& docker exec $OllamaContainer ollama list)
            if ($LASTEXITCODE -ne 0) { throw "Unable to list Ollama models after provisioning: $SemanticModel" }
            $ModelPresent = $ModelLines | Select-Object -Skip 1 | Where-Object { $_ -match "^$([regex]::Escape($SemanticModel))" }
            if (-not $ModelPresent) { throw "Ollama model '$SemanticModel' not found after pull - provisioning incomplete." }
            Write-SetupProgress -Step 'ollama-model' -State 'done'
        }
        finally {
            # Both are best-effort cleanup and must never mask the real failure, so they go
            # through the stderr-tolerant helper (see Invoke-DockerIgnoringFailure).
            if ($ConnectedForProvisioning) {
                Invoke-DockerIgnoringFailure @('network', 'disconnect', $EgressNetwork, $OllamaContainer)
            }
            # Remove the provisioning network unconditionally: it is created per-run, so a
            # leftover on a failed pull would be both a stray artifact and a lingering
            # egress path for the next attempt to reuse.
            Invoke-DockerIgnoringFailure @('network', 'rm', $EgressNetwork)
        }
    }
}

# Warm up the ephemeral admin plane against the freshly written connected configuration,
# before the persistent query plane is (re)created. Two things depend on it:
#   * PostgresCodeKnowledgeSnapshotStore creates MINOS_HOME/postgresql-snapshot-scratch on
#     construction. The query plane mounts MINOS data read-only and overlays a tmpfs there,
#     and runc cannot create that mountpoint inside a read-only bind -- so the directory has
#     to exist beforehand. minos-data-bootstrap creates it during the base Install; the admin
#     plane, which runs as uid 10001 with the data mount writable, checks it here.
#   * It surfaces a bad PostgreSQL/Ollama configuration here, with MINOS's own diagnostics,
#     instead of as an opaque MCP handshake timeout later.
# The base workflow's own admin runs all happen before this script rewrites the storage
# settings, so none of them can serve this purpose.
Invoke-Compose -Arguments @('run', '--rm', '--no-deps', 'minos-admin', 'tools', 'list', '--format', 'json') -Profiles $Profiles

if ($Start) {
    Invoke-Compose -Arguments @('up', '-d', '--force-recreate', 'minos-mcp') -Profiles $Profiles
}

Write-Host 'MINOS M30 managed Docker services configured.' -ForegroundColor Green
Write-Host "Storage : $StorageBackend"
Write-Host "Semantic: $SemanticProvider"
if ($SemanticProvider -eq 'ollama') { Write-Host "Model   : $SemanticModel ($SemanticDimensions dimensions)" }
