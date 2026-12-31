[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)]
    [string] $InstallRoot,

    # Ignored with a warning: the Docker runtime mounts no projects root (see mcp-lifecycle.ps1 -Action AddProject).
    [string] $ProjectsRoot = '',
    [switch] $Start,
    [switch] $Stop,
    [switch] $Strict,

    [string] $LogPath = '',
    [string] $DockerInstallRoot = '',
    [string] $DockerDataRoot = '',
    [string] $DockerImageTag = '',

    [ValidatePattern('^[A-Za-z0-9][A-Za-z0-9_.-]+$')]
    [string] $DockerContainerName = 'minos-mcp-prod',

    [ValidatePattern('^[A-Za-z0-9][A-Za-z0-9_.-]+$')]
    [string] $DockerComposeProject = 'minos-mcp-prod',

    [ValidateSet('', 'local', 'postgresql')]
    [string] $StorageBackend = '',

    [ValidateSet('disabled', 'local-hash', 'ollama')]
    [string] $SemanticProvider = 'disabled',

    [string] $SemanticModel = 'nomic-embed-text',

    [ValidateRange(32, 16384)]
    [int] $SemanticDimensions = 768,

    [switch] $ProvisionOllamaModel,

    # Ignored with a warning: there is no projects root to replace.
    [switch] $ReplaceProjectsRoot,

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

function Fail-Or-Warn([string] $Message) {
    if ($Strict) { throw $Message }
    Write-Warning $Message
}

function Read-KeyValueFile([string] $Path) {
    $Values = @{}
    if (Test-Path -LiteralPath $Path -PathType Leaf) {
        foreach ($Line in Get-Content -LiteralPath $Path) {
            if ($Line -match '^([^=]+)=(.*)$') { $Values[$Matches[1].Trim()] = $Matches[2].Trim() }
        }
    }
    return $Values
}

# The trimmed value of $Key in the lines of a Java properties file, '' when it is absent: the last definition wins, the
# key is case-sensitive, the separator is '=', ':' or a blank. A key or a value that is escaped or continued on the
# next line is not decoded.
function Get-PropertiesLineValue([string[]] $Lines, [string] $Key) {
    $Pattern = '^[ \t\f]*' + [regex]::Escape($Key) + '(?:[ \t\f]*[=:][ \t\f]*|[ \t\f]+|$)(.*)$'
    $Value = ''
    $Continued = $false
    foreach ($Line in $Lines) {
        $IsContinuation = $Continued
        $IsComment = -not $IsContinuation -and $Line -match '^[ \t\f]*[#!]'
        $Continued = -not $IsComment -and $Line -match '(?<!\\)(?:\\\\)*\\$'
        if (-not $IsContinuation -and $Line -cmatch $Pattern) { $Value = $Matches[1].Trim() }
    }
    return $Value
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

function Get-PropertiesEntryValue([string] $Path, [string] $Key) {
    # The value MINOS reads for a key (the last one wins), '' when the file does not set it.
    $Value = ''
    foreach ($Entry in (Read-PropertiesEntries $Path)) { if ($Entry.Key -ceq $Key) { $Value = $Entry.Value } }
    return $Value
}

function Restrict-FileToCurrentUser([string] $Path) {
    $Identity = [System.Security.Principal.WindowsIdentity]::GetCurrent()
    $Sid = $Identity.User.Value
    & icacls.exe $Path /inheritance:r /grant:r "*${Sid}:F" | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "Unable to restrict file ACL: $Path" }
}

# The settings found before a run are kept beside the file while the base workflow neutralises them, so that a run
# that dies half way (power cut, killed process) is repaired by the next one.
function Save-SettingsBackup([string] $Path) {
    $Partial = "$Path.before-update.tmp"
    New-Item -ItemType File -Path $Partial -Force | Out-Null
    try {
        # The copy may hold a password: it is restricted before anything is written into it.
        if ($env:OS -eq 'Windows_NT') { Restrict-FileToCurrentUser $Partial }
        [System.IO.File]::WriteAllBytes($Partial, [System.IO.File]::ReadAllBytes($Path))
        Move-Item -LiteralPath $Partial -Destination "$Path.before-update" -Force
    }
    finally { Remove-Item -LiteralPath $Partial -Force -ErrorAction SilentlyContinue }
}

function Restore-SettingsBackup([string] $Path) {
    $Backup = "$Path.before-update"
    if (-not (Test-Path -LiteralPath $Backup -PathType Leaf)) { return }
    # Written in place: the access list of the settings file is kept.
    [System.IO.File]::WriteAllBytes($Path, [System.IO.File]::ReadAllBytes($Backup))
    Remove-Item -LiteralPath $Backup -Force
}

$InstallRoot = [System.IO.Path]::GetFullPath($InstallRoot)
$LocalAppData = [Environment]::GetFolderPath('LocalApplicationData')
if ([string]::IsNullOrWhiteSpace($DockerInstallRoot)) { $DockerInstallRoot = Join-Path $LocalAppData 'MINOS\docker' }
if ([string]::IsNullOrWhiteSpace($DockerDataRoot)) { $DockerDataRoot = Join-Path $LocalAppData 'MINOS\docker-data' }
$DockerInstallRoot = [System.IO.Path]::GetFullPath($DockerInstallRoot)
$DockerDataRoot = [System.IO.Path]::GetFullPath($DockerDataRoot)
$ManagedMarker = Join-Path $InstallRoot '.docker-mcp-managed'

if ([string]::IsNullOrWhiteSpace($LogPath)) { $LogPath = Join-Path $LocalAppData 'MINOS\docker-setup.log' }
$LogPath = [System.IO.Path]::GetFullPath($LogPath)
New-Item -ItemType Directory -Force -Path (Split-Path -Parent $LogPath) | Out-Null

$TranscriptStarted = $false
# True while the neutralised settings are on disk and the new configuration is not committed yet.
$RestorePending = $false
try {
    try { Start-Transcript -LiteralPath $LogPath -Append | Out-Null; $TranscriptStarted = $true } catch { }

    $DockerScript = Join-Path $InstallRoot 'docker\scripts\prod-mcp-release.ps1'
    $M30Services = Join-Path $InstallRoot 'docker\scripts\configure-m30-docker-services.ps1'
    if (-not (Test-Path -LiteralPath $DockerScript -PathType Leaf)) {
        Fail-Or-Warn "MINOS Docker MCP helper is missing: $DockerScript"; return
    }

    function Invoke-DockerWorkflow([string] $Action, [hashtable] $AdditionalParameters = @{}) {
        $Parameters = @{
            Action = $Action
            ContainerName = $DockerContainerName
            ComposeProject = $DockerComposeProject
            InstallRoot = $DockerInstallRoot
            DataRoot = $DockerDataRoot
        }
        if (-not [string]::IsNullOrWhiteSpace($DockerImageTag)) { $Parameters['ImageTag'] = $DockerImageTag }
        foreach ($Key in $AdditionalParameters.Keys) { $Parameters[$Key] = $AdditionalParameters[$Key] }
        & $DockerScript @Parameters
    }

    $Docker = Get-Command docker -ErrorAction SilentlyContinue
    if (-not $Docker) {
        Fail-Or-Warn 'Docker Desktop is not installed or docker.exe is not in PATH. MINOS native installation is unaffected.'; return
    }
    & $Docker.Source version --format '{{.Server.Version}}' | Out-Null
    if ($LASTEXITCODE -ne 0) {
        Fail-Or-Warn 'Docker Desktop is installed but its daemon does not respond. MINOS native installation is unaffected.'; return
    }

    if ($Stop) {
        if (-not (Test-Path -LiteralPath $ManagedMarker -PathType Leaf)) {
            Write-Host 'MINOS Docker MCP was not managed by this setup; nothing to remove.'; return
        }
        $Managed = Read-KeyValueFile -Path $ManagedMarker
        if (-not [string]::IsNullOrWhiteSpace($Managed['dockerInstallRoot'])) { $DockerInstallRoot = $Managed['dockerInstallRoot'] }
        if (-not [string]::IsNullOrWhiteSpace($Managed['dockerDataRoot'])) { $DockerDataRoot = $Managed['dockerDataRoot'] }
        if (-not [string]::IsNullOrWhiteSpace($Managed['containerName'])) { $DockerContainerName = $Managed['containerName'] }
        if (-not [string]::IsNullOrWhiteSpace($Managed['composeProject'])) { $DockerComposeProject = $Managed['composeProject'] }
        Invoke-DockerWorkflow -Action Uninstall
        Remove-Item -LiteralPath $ManagedMarker -Force
        Write-Host 'MINOS Docker MCP removed before uninstall.' -ForegroundColor Green
        return
    }

    if (-not [string]::IsNullOrWhiteSpace($ProjectsRoot) -or $ReplaceProjectsRoot) {
        Write-Warning 'The projects root is ignored: the MINOS Docker runtime mounts no projects root, only the projects exposed with prod-mcp-release.ps1 -Action AddProject -ProjectPath <folder>.'
    }

    $VersionFile = Join-Path $InstallRoot 'VERSION'
    $Jar = Join-Path $InstallRoot 'lib\minos.jar'
    foreach ($Required in @($VersionFile, $Jar)) {
        if (-not (Test-Path -LiteralPath $Required -PathType Leaf)) {
            Fail-Or-Warn "MINOS Docker MCP cannot be configured: missing $Required"; return
        }
    }

    $Metadata = Read-KeyValueFile -Path $VersionFile
    $Version = $Metadata['version']
    $Commit = $Metadata['commit']
    if ([string]::IsNullOrWhiteSpace($Version)) { Fail-Or-Warn "MINOS VERSION file does not contain a version: $VersionFile"; return }
    if ([string]::IsNullOrWhiteSpace($Commit)) { $Commit = 'unknown' }

    # M29's base workflow installs and qualifies the image/provider payload first.
    # M30 then upgrades the runtime compose to the connected internal-service profile
    # only when PostgreSQL and/or Ollama is selected.
    $BaseSemanticProvider = if ($SemanticProvider -eq 'local-hash') { 'local-hash' } else { 'disabled' }

    # The base profile has no PostgreSQL/Ollama service, yet its Install runs real minos-admin
    # commands against the persisted MINOS configuration in the Docker data root. A leftover
    # `minos.storage.backend=postgresql` there -- from a previous successful run, or from a run
    # whose managed services were later torn down -- makes those commands fail with "unable to
    # initialize MINOS PostgreSQL backend" before M30 ever gets a chance to bring PostgreSQL up.
    # Neutralise the persisted storage/semantic selection to what the base profile can actually
    # serve; M30 rewrites the full connected configuration immediately afterwards when needed.
    # This mirrors the existing $BaseSemanticProvider handling, which already does exactly this
    # for the semantic side when passing SemanticProvider to the base workflow.
    $BaseProperties = Join-Path $DockerDataRoot 'config\minos.properties'
    # A runtime that still mounts one projects root migrates to one mount per registered project during the base
    # Install, which reads the registry. With PostgreSQL storage, the registry is only reachable once the connected
    # services run, after that Install: this migration is a declared limit, refused before anything changes.
    $MappingFile = Join-Path $DockerDataRoot 'runtime\project-paths.properties'
    Restore-SettingsBackup $BaseProperties
    $PreviousPostgresql = (Get-PropertiesEntryValue $BaseProperties 'minos.storage.backend') -eq 'postgresql'
    $SingleRootMapping = (Test-Path -LiteralPath $MappingFile -PathType Leaf) -and
        (Get-PropertiesLineValue (Get-Content -LiteralPath $MappingFile) 'formatVersion') -match '^\+?0*1$'
    if ($PreviousPostgresql -and $SingleRootMapping) {
        Fail-Or-Warn ('This MINOS Docker runtime stores its projects in PostgreSQL and still mounts one projects root: ' +
            'its migration to one mount per registered project is not supported. Nothing was changed and the installed ' +
            'runtime is kept. Remedy: uninstall the MINOS Docker runtime together with its data, install this release ' +
            'again, then expose each project with prod-mcp-release.ps1 -Action AddProject -ProjectPath <folder>.')
        return
    }
    $Preserved = Get-PreservedPropertiesLines -Path $BaseProperties -ManagedKeys @('minos.storage.backend',
        'minos.postgres.managed', 'minos.postgres.url', 'minos.postgres.user', 'minos.postgres.password',
        'minos.postgres.passwordFile', 'minos.postgres.schema', 'minos.semantic.provider', 'minos.semantic.model', 'minos.semantic.dimensions',
        'minos.semantic.endpoint')
    # The names of the managed database already in use: the configurator of the services would write its defaults.
    $ManagedNames = @{}
    if ($PreviousPostgresql -and (Get-PropertiesEntryValue $BaseProperties 'minos.postgres.managed') -eq 'true') {
        $ManagedNames['PostgresUser'] = Get-PropertiesEntryValue $BaseProperties 'minos.postgres.user'
        $ManagedNames['PostgresSchema'] = Get-PropertiesEntryValue $BaseProperties 'minos.postgres.schema'
        if ((Get-PropertiesEntryValue $BaseProperties 'minos.postgres.url') -match '^jdbc:postgresql://minos-postgres:5432/([^?]+)') {
            $ManagedNames['PostgresDatabase'] = $Matches[1]
        }
    }
    if ([string]::IsNullOrWhiteSpace($StorageBackend)) {
        # No explicit choice: the storage recorded for this runtime is kept, never returned to local.
        $StorageBackend = 'local'
        if ($PreviousPostgresql) {
            if ((Get-PropertiesEntryValue $BaseProperties 'minos.postgres.managed') -ne 'true') {
                Fail-Or-Warn ('This MINOS Docker runtime uses a PostgreSQL database that MINOS does not manage, and no ' +
                    'storage was chosen: nothing was changed. Run this configuration again with -StorageBackend local ' +
                    'or -StorageBackend postgresql (managed database).')
                return
            }
            $StorageBackend = 'postgresql'
        }
    }
    New-Item -ItemType Directory -Force -Path (Split-Path -Parent $BaseProperties) | Out-Null
    if (Test-Path -LiteralPath $BaseProperties -PathType Leaf) {
        Save-SettingsBackup $BaseProperties
        $RestorePending = $true
    }
    [System.IO.File]::WriteAllLines($BaseProperties, [string[]](@(
        '# MINOS runtime configuration managed by the Windows installer',
        'minos.storage.backend=local',
        "minos.semantic.provider=$BaseSemanticProvider"
    ) + $Preserved), [System.Text.UTF8Encoding]::new($false))

    Write-SetupProgress -Step 'docker-image' -State 'running'
    $InstallParameters = @{
        Jar = $Jar
        Version = $Version
        Commit = $Commit
        SemanticProvider = $BaseSemanticProvider
    }
    Invoke-DockerWorkflow -Action Install -AdditionalParameters $InstallParameters
    Write-SetupProgress -Step 'docker-image' -State 'done'

    $NeedsM30Services = $StorageBackend -eq 'postgresql' -or $SemanticProvider -eq 'ollama'
    if ($NeedsM30Services) {
        if (-not (Test-Path -LiteralPath $M30Services -PathType Leaf)) {
            throw "MINOS M30 Docker service configurator is missing: $M30Services"
        }
        $ServiceParameters = @{
            InstallRoot = $DockerInstallRoot
            DataRoot = $DockerDataRoot
            StorageBackend = $StorageBackend
            SemanticProvider = $SemanticProvider
            SemanticModel = $SemanticModel
            SemanticDimensions = $SemanticDimensions
            Start = $Start
        }
        if ($StorageBackend -eq 'postgresql') {
            foreach ($Name in $ManagedNames.Keys) {
                if ($ManagedNames[$Name] -ne '') { $ServiceParameters[$Name] = $ManagedNames[$Name] }
            }
        }
        if ($ProvisionOllamaModel) { $ServiceParameters['ProvisionOllamaModel'] = $true }
        if (-not [string]::IsNullOrWhiteSpace($ProgressPath)) { $ServiceParameters['ProgressPath'] = $ProgressPath }
        & $M30Services @ServiceParameters
    }

    @"
version=$Version
commit=$Commit
dockerInstallRoot=$DockerInstallRoot
dockerDataRoot=$DockerDataRoot
containerName=$DockerContainerName
composeProject=$DockerComposeProject
storageBackend=$StorageBackend
semanticProvider=$SemanticProvider
semanticModel=$SemanticModel
semanticDimensions=$SemanticDimensions
configuredAt=$([DateTime]::UtcNow.ToString('yyyy-MM-ddTHH:mm:ssZ'))
"@ | Set-Content -LiteralPath $ManagedMarker -Encoding ascii
    # Committed: a later failure (the start of the query plane) keeps the settings that the marker now describes.
    $RestorePending = $false
    Remove-Item -LiteralPath "$BaseProperties.before-update" -Force -ErrorAction SilentlyContinue

    if ($Start -and -not $NeedsM30Services) {
        # Validate re-runs the exact same data/tools/admin sequence Install just ran
        # against the same unchanged image and volume (see prod-mcp-release.ps1's
        # 'Install' and 'Validate' actions) -- calling it here would just repeat ~8
        # ephemeral container create/run/remove cycles for zero new information.
        # The persistent query container Start just (re)created is proven for real
        # by switch-mcp-backend.ps1's MCP protocol handshake that always follows.
        Invoke-DockerWorkflow -Action Start
    }

    Write-Host 'MINOS Docker MCP setup SUCCESS' -ForegroundColor Green
    Write-Host 'Projects : none mounted until exposed with prod-mcp-release.ps1 -Action AddProject -ProjectPath <folder>'
    Write-Host "Storage  : $StorageBackend"
    Write-Host "Semantic : $SemanticProvider"
    Write-Host "Log      : $LogPath"
}
catch {
    if ($Strict) { throw }
    Write-Warning "MINOS native installation is valid, but Docker MCP management failed: $($_.Exception.Message)"
    Write-Warning "See $LogPath"
}
finally {
    if ($RestorePending) { Restore-SettingsBackup $BaseProperties }
    if ($TranscriptStarted) { try { Stop-Transcript | Out-Null } catch { } }
}
