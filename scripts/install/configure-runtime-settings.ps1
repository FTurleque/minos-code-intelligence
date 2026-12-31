[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)]
    [string] $DataRoot,

    [ValidateSet('standard', 'advanced')]
    [string] $SetupMode = 'standard',

    [ValidateSet('native', 'docker', 'none')]
    [string] $McpBackend = 'native',

    [ValidatePattern('^[A-Za-z][A-Za-z0-9_-]{0,63}$')]
    [string] $McpServerName = 'minos',

    # Empty: the user chose nothing, the storage recorded in minos.properties is kept (local without one).
    [ValidateSet('', 'local', 'postgresql')]
    [string] $StorageBackend = '',

    [string] $PostgresUrl = '',
    [string] $PostgresUser = '',
    [string] $PostgresPasswordSourcePath = '',
    [string] $PostgresSchema = 'minos',

    [ValidateSet('disabled', 'local-hash', 'ollama')]
    [string] $SemanticProvider = 'disabled',

    [string] $SemanticModel = 'nomic-embed-text',

    [ValidateRange(32, 16384)]
    [int] $SemanticDimensions = 768,

    [string] $SemanticEndpoint = 'http://127.0.0.1:11434/api/embed',

    [ValidateRange(1, 300)]
    [int] $SemanticTimeoutSeconds = 30,

    [ValidatePattern('^[A-Za-z0-9][A-Za-z0-9_.-]+$')]
    [string] $DockerInstanceName = 'minos-mcp-prod',

    [string] $DockerDataRoot = '',

    [switch] $ManagedDockerPostgres,

    [switch] $ProvisionOllamaModel,

    [string] $InstallerStatePath = '',

    [string] $FailureLogPath = ''
)

$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest

# The installer runs this script through Exec, which keeps no output: the message of the error that
# stops it is written to -FailureLogPath, which the installer copies to its log and shows the user.
trap {
    if (-not [string]::IsNullOrWhiteSpace($FailureLogPath)) {
        try {
            [System.IO.File]::WriteAllText($FailureLogPath, $_.Exception.Message, [System.Text.UTF8Encoding]::new($true))
        }
        catch {
            Write-Warning "Unable to write the failure message to $FailureLogPath"
        }
    }
    break
}

if ($env:OS -ne 'Windows_NT') {
    throw 'MINOS installer runtime settings currently target Windows hosts.'
}

function Require-Identifier([string] $Value, [string] $Name) {
    if ([string]::IsNullOrWhiteSpace($Value) -or $Value -notmatch '^[A-Za-z_][A-Za-z0-9_]{0,62}$') {
        throw "$Name must be a safe identifier (letter/underscore first, then letters/digits/underscore)."
    }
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

function Write-Properties([string] $Path, [System.Collections.IDictionary] $Values, [string[]] $ManagedKeys) {
    $Preserved = Get-PreservedPropertiesLines -Path $Path -ManagedKeys $ManagedKeys
    New-Item -ItemType Directory -Force -Path (Split-Path -Parent $Path) | Out-Null
    $Lines = @('# MINOS runtime configuration managed by installer')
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

function Write-Json([string] $Path, [object] $Value) {
    New-Item -ItemType Directory -Force -Path (Split-Path -Parent $Path) | Out-Null
    $Json = $Value | ConvertTo-Json -Depth 8
    [System.IO.File]::WriteAllText($Path, $Json + [Environment]::NewLine, [System.Text.UTF8Encoding]::new($false))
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

function Test-LoopbackHost([string] $HostValue) {
    if ([string]::IsNullOrWhiteSpace($HostValue)) { return $false }
    $Normalized = $HostValue.ToLowerInvariant()
    if ($Normalized -in @('localhost', '::1', '0:0:0:0:0:0:0:1')) { return $true }
    $Address = $null
    if ([System.Net.IPAddress]::TryParse($Normalized, [ref]$Address)) {
        return [System.Net.IPAddress]::IsLoopback($Address)
    }
    return $false
}

function Assert-ExternalPostgresUrl([string] $JdbcUrl) {
    if ([string]::IsNullOrWhiteSpace($JdbcUrl) -or -not $JdbcUrl.StartsWith('jdbc:postgresql://')) {
        throw 'PostgresUrl must use jdbc:postgresql:// when PostgreSQL storage is selected.'
    }
    try { $Uri = [Uri]$JdbcUrl.Substring(5) }
    catch { throw 'PostgresUrl is not a valid PostgreSQL JDBC URL.' }
    if ($Uri.Scheme -ne 'postgresql' -or [string]::IsNullOrWhiteSpace($Uri.DnsSafeHost)) {
        throw 'PostgresUrl must contain a valid PostgreSQL host.'
    }
    if ([string]::IsNullOrWhiteSpace($Uri.AbsolutePath) -or $Uri.AbsolutePath -eq '/') {
        throw 'PostgresUrl must contain a database name.'
    }
    if (-not [string]::IsNullOrWhiteSpace($Uri.UserInfo)) {
        throw 'PostgresUrl must not contain credentials in user-info.'
    }
    if (-not [string]::IsNullOrWhiteSpace($Uri.Fragment)) {
        throw 'PostgresUrl must not contain a URI fragment.'
    }

    $Parameters = @{}
    # The query is read from the URL as given: System.Uri normalizes the query (it decodes an unnecessarily escaped
    # unreserved character, so 'ssl%6Dode' would come back as 'sslmode'), which would hide exactly the difference
    # between this check and the driver.
    $RawQuery = ''
    $QueryStart = $JdbcUrl.IndexOf('?')
    if ($QueryStart -ge 0) { $RawQuery = $JdbcUrl.Substring($QueryStart + 1) }
    if (-not [string]::IsNullOrWhiteSpace($RawQuery)) {
        foreach ($Pair in $RawQuery.Split('&')) {
            if ([string]::IsNullOrEmpty($Pair)) {
                throw 'PostgresUrl contains an empty query parameter name.'
            }
            $Parts = $Pair.Split('=', 2)
            if ($Parts[0] -match '%(?![0-9A-Fa-f]{2})' -or
                    ($Parts.Length -gt 1 -and $Parts[1] -match '%(?![0-9A-Fa-f]{2})')) {
                throw 'PostgresUrl contains invalid query encoding.'
            }
            # MINOS-AUD-B07: the parameter NAME is kept raw, exactly as the pgjdbc driver reads it. The driver only
            # recognizes the exact key 'sslmode' (it ignores 'SSLMODE' and 'ssl%6Dode' and falls back to 'prefer',
            # without certificate verification), so decoding or lower-casing the name here would accept a URL whose
            # TLS mode the driver never applies. The VALUE is decoded, as the driver decodes it.
            $Key = $Parts[0]
            $Value = if ($Parts.Length -gt 1) { [Uri]::UnescapeDataString($Parts[1].Replace('+', ' ')) } else { '' }
            if ([string]::IsNullOrWhiteSpace($Key)) { throw 'PostgresUrl contains an empty query parameter name.' }
            if ($Parameters.ContainsKey($Key)) { throw "PostgresUrl contains duplicate parameter: $Key" }
            $Parameters[$Key] = $Value
        }
    }
    foreach ($Parameter in $Parameters.Keys) {
        if ($Parameter -cne 'sslmode') {
            throw "PostgresUrl contains unsupported parameter: $Parameter"
        }
    }
    if ($Parameters.ContainsKey('sslmode') -and
            $Parameters['sslmode'].ToLowerInvariant() -notin @('disable', 'allow', 'prefer', 'require', 'verify-ca', 'verify-full')) {
        throw 'PostgresUrl contains an unsupported sslmode.'
    }
    if (-not (Test-LoopbackHost $Uri.DnsSafeHost)) {
        if (-not $Parameters.ContainsKey('sslmode') -or $Parameters['sslmode'] -ine 'verify-full') {
            throw 'External PostgreSQL requires sslmode=verify-full.'
        }
    }
}

function Test-LoopbackOllamaEndpoint([string] $Endpoint) {
    try { $Uri = [Uri]$Endpoint } catch { return $false }
    if ($Uri.Scheme -notin @('http', 'https') -or [string]::IsNullOrWhiteSpace($Uri.AbsolutePath)) { return $false }
    return Test-LoopbackHost $Uri.DnsSafeHost
}

$DataRoot = [System.IO.Path]::GetFullPath($DataRoot)
if ([string]::IsNullOrWhiteSpace($InstallerStatePath)) {
    $InstallerStatePath = Join-Path ([Environment]::GetFolderPath('LocalApplicationData')) 'MINOS\installer-state.json'
}
$InstallerStatePath = [System.IO.Path]::GetFullPath($InstallerStatePath)
New-Item -ItemType Directory -Force -Path $DataRoot | Out-Null

$ConfigurationPath = Join-Path $DataRoot 'config\minos.properties'
$StorageKeys = @('minos.storage.backend', 'minos.postgres.managed', 'minos.postgres.url', 'minos.postgres.user',
    'minos.postgres.password', 'minos.postgres.passwordFile', 'minos.postgres.schema')
$ManagedKeys = @('minos.semantic.provider', 'minos.semantic.model', 'minos.semantic.dimensions', 'minos.semantic.endpoint')
if ($PSBoundParameters.ContainsKey('SemanticTimeoutSeconds')) { $ManagedKeys += 'minos.semantic.timeoutSeconds' }
# Read first, and refused here if MINOS could not read it: nothing is written for such a file.
$null = Read-PropertiesEntries $ConfigurationPath
$KeptStorage = ''
if ($StorageBackend -eq '') {
    $KeptStorage = Get-PropertiesEntryValue $ConfigurationPath 'minos.storage.backend'
    # The database managed by Docker answers on the Docker network only: it never stays in the native home.
    if ((Get-PropertiesEntryValue $ConfigurationPath 'minos.postgres.managed') -eq 'true' -or
            (Get-PropertiesEntryValue $ConfigurationPath 'minos.postgres.url') -match '//minos-postgres[:/]') {
        $KeptStorage = ''
    }
}
if ($KeptStorage -eq '') { $ManagedKeys += $StorageKeys }

# Seed backend.properties before any AI client can invoke minos.exe mcp and trigger
# McpBackendConfigurationStore.loadOrMigrate(), which would create a native default.
# switch-mcp-backend.ps1 unconditionally overwrites this seed with the committed backend.
$RuntimeDirectory = Join-Path $DataRoot 'runtime'
$SeedBackendFile = Join-Path $RuntimeDirectory 'backend.properties'
if (-not (Test-Path -LiteralPath $SeedBackendFile -PathType Leaf)) {
    New-Item -ItemType Directory -Force -Path $RuntimeDirectory | Out-Null
    [System.IO.File]::WriteAllLines(
        $SeedBackendFile,
        [string[]]@('# MINOS MCP backend configuration v1', 'formatVersion=1',
            'backend=native', "docker.containerName=$DockerInstanceName",
            'docker.probeTimeoutMillis=20000'),
        [System.Text.UTF8Encoding]::new($false))
}

$Configuration = [ordered]@{}
# A kept storage stays as written, among the preserved lines.
$RecordedStorage = if ($KeptStorage -ne '') { $KeptStorage.ToLowerInvariant() } elseif ($StorageBackend -ne '') { $StorageBackend } else { 'local' }
if ($KeptStorage -eq '') { $Configuration['minos.storage.backend'] = if ($StorageBackend -ne '') { $StorageBackend } else { 'local' } }
$Configuration['minos.semantic.provider'] = $SemanticProvider
$SecretPath = $null

if ($StorageBackend -eq 'postgresql') {
    if ($ManagedDockerPostgres.IsPresent) {
        # Managed Docker PostgreSQL is reachable only from the Docker runtime: its settings, written by
        # configure-m30-docker-services.ps1 into the Docker data folder, name a host of the managed Docker
        # network and no port is published on the host. The native MINOS home keeps local storage; the
        # installer state below records the PostgreSQL choice.
        $Configuration['minos.storage.backend'] = 'local'
    } else {
        Assert-ExternalPostgresUrl $PostgresUrl
        Require-Identifier $PostgresUser 'PostgreSQL user'
        Require-Identifier $PostgresSchema 'PostgreSQL schema'
        if ([string]::IsNullOrWhiteSpace($PostgresPasswordSourcePath)) {
            throw 'PostgresPasswordSourcePath is required when PostgreSQL storage is selected.'
        }
        $SourceSecret = [System.IO.Path]::GetFullPath($PostgresPasswordSourcePath)
        if (-not (Test-Path -LiteralPath $SourceSecret -PathType Leaf)) {
            throw "PostgreSQL password source file does not exist: $SourceSecret"
        }
        $Secret = (Read-BoundedUtf8 -Path $SourceSecret -MaximumBytes 65536 -Label 'PostgreSQL password source').Trim()
        if ([string]::IsNullOrWhiteSpace($Secret)) { throw 'PostgreSQL password must not be blank.' }
        $SecretPath = Join-Path $DataRoot 'secrets\postgres.password'
        New-Item -ItemType Directory -Force -Path (Split-Path -Parent $SecretPath) | Out-Null
        Write-PrivateSecretFile $SecretPath ($Secret + [Environment]::NewLine)
        $Configuration['minos.postgres.managed'] = 'false'
        $Configuration['minos.postgres.url'] = $PostgresUrl
        $Configuration['minos.postgres.user'] = $PostgresUser
        $Configuration['minos.postgres.passwordFile'] = 'secrets/postgres.password'
        $Configuration['minos.postgres.schema'] = $PostgresSchema
    }
}

if ($SemanticProvider -eq 'ollama') {
    if ([string]::IsNullOrWhiteSpace($SemanticModel)) { throw 'SemanticModel must not be blank for Ollama.' }
    if ($McpBackend -eq 'docker') {
        $SemanticEndpoint = 'http://minos-ollama:11434/api/embed'
    } elseif (-not (Test-LoopbackOllamaEndpoint $SemanticEndpoint)) {
        throw 'Native Ollama endpoint must be loopback-only (localhost/127.0.0.0/8/::1).'
    }
    $Configuration['minos.semantic.model'] = $SemanticModel
    $Configuration['minos.semantic.dimensions'] = [string]$SemanticDimensions
    $Configuration['minos.semantic.endpoint'] = $SemanticEndpoint
    if ($ManagedKeys -contains 'minos.semantic.timeoutSeconds' -or
            (Get-PropertiesEntryValue $ConfigurationPath 'minos.semantic.timeoutSeconds') -eq '') {
        $Configuration['minos.semantic.timeoutSeconds'] = [string]$SemanticTimeoutSeconds
    }
}

Write-Properties -Path $ConfigurationPath -Values $Configuration -ManagedKeys $ManagedKeys

$State = [ordered]@{
    formatVersion = 1
    updatedAt = [DateTime]::UtcNow.ToString('yyyy-MM-ddTHH:mm:ssZ')
    setupMode = $SetupMode
    dataRoot = $DataRoot
    dockerDataRoot = if (-not [string]::IsNullOrWhiteSpace($DockerDataRoot)) { [System.IO.Path]::GetFullPath($DockerDataRoot) } else { $null }
    mcpServerName = $McpServerName
    mcpBackend = $McpBackend
    storageBackend = $RecordedStorage
    managedDockerPostgres = $ManagedDockerPostgres.IsPresent
    provisionOllamaModel = $ProvisionOllamaModel.IsPresent
    postgres = [ordered]@{
        url = if ($StorageBackend -eq 'postgresql' -and -not $ManagedDockerPostgres.IsPresent) { $PostgresUrl } else { $null }
        user = if ($StorageBackend -eq 'postgresql' -and -not $ManagedDockerPostgres.IsPresent) { $PostgresUser } else { $null }
        schema = if ($StorageBackend -eq 'postgresql' -and -not $ManagedDockerPostgres.IsPresent) { $PostgresSchema } else { $null }
        passwordFile = if ($StorageBackend -eq 'postgresql' -and -not $ManagedDockerPostgres.IsPresent) { $SecretPath } else { $null }
    }
    semantic = [ordered]@{
        provider = $SemanticProvider
        model = if ($SemanticProvider -eq 'ollama') { $SemanticModel } else { $null }
        dimensions = if ($SemanticProvider -eq 'ollama') { $SemanticDimensions } else { $null }
        endpoint = if ($SemanticProvider -eq 'ollama') { $SemanticEndpoint } else { $null }
        timeoutSeconds = if ($SemanticProvider -eq 'ollama') { $SemanticTimeoutSeconds } else { $null }
    }
    dockerInstanceName = $DockerInstanceName
    configurationFile = $ConfigurationPath
}
Write-Json -Path $InstallerStatePath -Value $State

Write-Host 'MINOS runtime settings configured.' -ForegroundColor Green
Write-Host "Mode     : $SetupMode"
Write-Host "Data     : $DataRoot"
if (-not [string]::IsNullOrWhiteSpace($DockerDataRoot)) { Write-Host "Docker   : $DockerDataRoot" }
Write-Host "MCP      : $McpBackend / $McpServerName"
Write-Host "Storage  : $RecordedStorage$(if ($ManagedDockerPostgres.IsPresent) { ' (managed Docker)' })"
Write-Host "Semantic : $SemanticProvider$(if ($ProvisionOllamaModel.IsPresent) { ' (provision model)' })"
