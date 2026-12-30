[CmdletBinding()]
param()

$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest

if ($env:OS -ne 'Windows_NT') {
    throw 'MINOS Codex MCP integration verification must run on Windows.'
}

$RepoRoot = [System.IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..\..'))
$Manager = Join-Path $RepoRoot 'scripts\install\configure-codex-mcp.ps1'
if (-not (Test-Path -LiteralPath $Manager -PathType Leaf)) { throw "Codex MCP manager not found: $Manager" }

function Assert-True([bool] $Condition, [string] $Message) { if (-not $Condition) { throw $Message } }

$Root = Join-Path ([System.IO.Path]::GetTempPath()) ('minos-codex-mcp-' + [Guid]::NewGuid())
try {
    $InstallRoot = Join-Path $Root 'MINOS install with spaces'
    $App = Join-Path $InstallRoot 'app'
    $DataRoot = Join-Path $Root 'data'
    $Config = Join-Path $Root '.codex\config.toml'
    $State = Join-Path $Root 'state\codex.json'
    $Log = Join-Path $Root 'logs\mcp.log'
    $Backups = Join-Path $Root 'backups'
    New-Item -ItemType Directory -Force -Path $App, $DataRoot, (Split-Path -Parent $Config) | Out-Null
    New-Item -ItemType File -Force -Path (Join-Path $App 'minos.exe') | Out-Null
    [System.IO.File]::WriteAllText($Config, "model = `"gpt-5.6`"`r`n", [System.Text.UTF8Encoding]::new($false))

    & $Manager -InstallRoot $InstallRoot -Action Install -Mode desktop -Strict `
        -DataRoot $DataRoot -ConfigPath $Config -StatePath $State -LogPath $Log -BackupRoot $Backups

    $Text = [System.IO.File]::ReadAllText($Config, [System.Text.Encoding]::UTF8)
    Assert-True ($Text.Contains('model = "gpt-5.6"')) 'Codex unrelated TOML content was not preserved.'
    Assert-True ($Text.Contains('# BEGIN MINOS MANAGED MCP SERVER')) 'Codex managed marker is missing.'
    Assert-True ($Text.Contains('[mcp_servers.minos]')) 'Codex MINOS MCP section is missing.'
    Assert-True ($Text.Contains('[mcp_servers.minos.env]')) 'Codex MINOS environment section is missing.'
    Assert-True ($Text.Contains('MINOS_HOME')) 'Codex MINOS_HOME is missing.'
    $StateValue = Get-Content -Raw -LiteralPath $State | ConvertFrom-Json
    Assert-True ([string]$StateValue.mode -eq 'toml') 'Codex Desktop state mode should be toml.'
    Assert-True ([string]$StateValue.ownership -eq 'managed') 'Codex Desktop state should be managed.'

    $BeforeSecond = [System.IO.File]::ReadAllText($Config, [System.Text.Encoding]::UTF8)
    & $Manager -InstallRoot $InstallRoot -Action Install -Mode desktop -Strict `
        -DataRoot $DataRoot -ConfigPath $Config -StatePath $State -LogPath $Log -BackupRoot $Backups
    $AfterSecond = [System.IO.File]::ReadAllText($Config, [System.Text.Encoding]::UTF8)
    Assert-True ($BeforeSecond -eq $AfterSecond) 'Codex Desktop reinstall is not idempotent.'

    & $Manager -InstallRoot $InstallRoot -Action Uninstall -Strict `
        -DataRoot $DataRoot -ConfigPath $Config -StatePath $State -LogPath $Log -BackupRoot $Backups
    $After = [System.IO.File]::ReadAllText($Config, [System.Text.Encoding]::UTF8)
    Assert-True ($After.Contains('model = "gpt-5.6"')) 'Codex unrelated TOML content changed on uninstall.'
    Assert-True (-not $After.Contains('[mcp_servers.minos]')) 'Codex MINOS MCP section remained after uninstall.'
    Assert-True (-not (Test-Path -LiteralPath $State -PathType Leaf)) 'Codex managed state remained after uninstall.'
    Assert-True (@(Get-ChildItem -LiteralPath $Backups -File -Recurse -ErrorAction SilentlyContinue).Count -ge 2) 'Codex install/uninstall did not create configuration backups.'

    # An unmanaged MINOS section must never be overwritten.
    [System.IO.File]::WriteAllText($Config, "[mcp_servers.minos]`r`ncommand = `"other.exe`"`r`n", [System.Text.UTF8Encoding]::new($false))
    $FailedAsExpected = $false
    try {
        & $Manager -InstallRoot $InstallRoot -Action Install -Mode desktop -Strict `
            -DataRoot $DataRoot -ConfigPath $Config -StatePath $State -LogPath $Log -BackupRoot $Backups
    } catch { $FailedAsExpected = $true }
    Assert-True $FailedAsExpected 'Codex unmanaged MINOS section should block installation in strict mode.'
    Assert-True (([System.IO.File]::ReadAllText($Config, [System.Text.Encoding]::UTF8)).Contains('command = "other.exe"')) 'Codex unmanaged section was modified.'

    # Modification safety: a block MINOS itself created and manages must be
    # preserved -- not silently removed -- if the user edits it before
    # uninstall (blockHash mismatch path). Distinct from the unmanaged-section
    # case above, where MINOS never owned the section in the first place.
    $ModifiedConfig = Join-Path $Root 'modified\.codex\config.toml'
    $ModifiedState = Join-Path $Root 'modified\state\codex.json'
    $ModifiedLog = Join-Path $Root 'modified\logs\mcp.log'
    $ModifiedBackups = Join-Path $Root 'modified\backups'
    New-Item -ItemType Directory -Force -Path (Split-Path -Parent $ModifiedConfig) | Out-Null
    [System.IO.File]::WriteAllText($ModifiedConfig, "model = `"gpt-5.6`"`r`n", [System.Text.UTF8Encoding]::new($false))
    & $Manager -InstallRoot $InstallRoot -Action Install -Mode desktop -Strict `
        -DataRoot $DataRoot -ConfigPath $ModifiedConfig -StatePath $ModifiedState -LogPath $ModifiedLog -BackupRoot $ModifiedBackups

    $ManagedText = [System.IO.File]::ReadAllText($ModifiedConfig, [System.Text.Encoding]::UTF8)
    $MutatedText = $ManagedText.Replace('MINOS_HOME', 'MINOS_HOME_EDITED_BY_USER')
    Assert-True ($MutatedText -ne $ManagedText) 'Failed to mutate the managed Codex TOML block for the modification-safety test.'
    [System.IO.File]::WriteAllText($ModifiedConfig, $MutatedText, [System.Text.UTF8Encoding]::new($false))

    $ModifiedPreserveRaised = $false
    try {
        & $Manager -InstallRoot $InstallRoot -Action Uninstall -Strict `
            -DataRoot $DataRoot -ConfigPath $ModifiedConfig -StatePath $ModifiedState -LogPath $ModifiedLog -BackupRoot $ModifiedBackups
    } catch { $ModifiedPreserveRaised = $true }
    Assert-True $ModifiedPreserveRaised 'A user-modified managed Codex TOML block should have caused a strict-mode failure on uninstall.'
    $ModifiedAfter = [System.IO.File]::ReadAllText($ModifiedConfig, [System.Text.Encoding]::UTF8)
    Assert-True ($ModifiedAfter.Contains('MINOS_HOME_EDITED_BY_USER')) 'User-modified managed Codex TOML block was overwritten/removed instead of being preserved.'

    # Codex CLI resolves but fails the mcp --help capability probe: -Mode auto
    # must fall back to TOML installation rather than failing outright.
    $NoMcpCliRoot = Join-Path $Root 'no-mcp-cli'
    $NoMcpCliBin = Join-Path $NoMcpCliRoot 'bin'
    $NoMcpCliConfig = Join-Path $NoMcpCliRoot '.codex\config.toml'
    $NoMcpCliState = Join-Path $NoMcpCliRoot 'state\codex.json'
    $NoMcpCliLog = Join-Path $NoMcpCliRoot 'logs\mcp.log'
    $NoMcpCliBackups = Join-Path $NoMcpCliRoot 'backups'
    New-Item -ItemType Directory -Force -Path $NoMcpCliBin, (Split-Path -Parent $NoMcpCliConfig) | Out-Null
    [System.IO.File]::WriteAllText($NoMcpCliConfig, "model = `"gpt-5.6`"`r`n", [System.Text.UTF8Encoding]::new($false))
    @'
@echo off
exit /b 1
'@ | Set-Content -LiteralPath (Join-Path $NoMcpCliBin 'codex.cmd') -Encoding ascii

    $PreviousPath = $env:Path
    try {
        $env:Path = "$NoMcpCliBin;$PreviousPath"
        & $Manager -InstallRoot $InstallRoot -Action Install -Mode auto -Strict `
            -DataRoot $DataRoot -ConfigPath $NoMcpCliConfig -StatePath $NoMcpCliState -LogPath $NoMcpCliLog -BackupRoot $NoMcpCliBackups
    } finally {
        $env:Path = $PreviousPath
    }
    $NoMcpCliStateValue = Get-Content -Raw -LiteralPath $NoMcpCliState | ConvertFrom-Json
    Assert-True ([string]$NoMcpCliStateValue.mode -eq 'toml') 'Codex auto mode did not fall back to TOML when the resolved CLI lacks MCP support.'
    $NoMcpCliText = [System.IO.File]::ReadAllText($NoMcpCliConfig, [System.Text.Encoding]::UTF8)
    Assert-True ($NoMcpCliText.Contains('[mcp_servers.minos]')) 'Codex auto-mode TOML fallback did not write the managed block.'

    # Adopted block: a TOML block matching exactly what MINOS would generate
    # exists, with no state file (a purge deleted the state and left the
    # block) -- it is adopted as ownership=preexisting rather than duplicated
    # or rewritten. Only MINOS writes the BEGIN/END MINOS markers, so the
    # block bounded by them is removed on uninstall like any managed block.
    $PreexistingConfig = Join-Path $Root 'preexisting\.codex\config.toml'
    $PreexistingState = Join-Path $Root 'preexisting\state\codex.json'
    $PreexistingLog = Join-Path $Root 'preexisting\logs\mcp.log'
    $PreexistingBackups = Join-Path $Root 'preexisting\backups'
    New-Item -ItemType Directory -Force -Path (Split-Path -Parent $PreexistingConfig) | Out-Null
    [System.IO.File]::WriteAllText($PreexistingConfig, "model = `"gpt-5.6`"`r`n", [System.Text.UTF8Encoding]::new($false))
    & $Manager -InstallRoot $InstallRoot -Action Install -Mode desktop -Strict `
        -DataRoot $DataRoot -ConfigPath $PreexistingConfig -StatePath $PreexistingState -LogPath $PreexistingLog -BackupRoot $PreexistingBackups
    Assert-True (Test-Path -LiteralPath $PreexistingState -PathType Leaf) 'State file missing after normal install (preexisting-fixture setup).'
    Remove-Item -LiteralPath $PreexistingState -Force
    $PreexistingTextBefore = [System.IO.File]::ReadAllText($PreexistingConfig, [System.Text.Encoding]::UTF8)

    & $Manager -InstallRoot $InstallRoot -Action Install -Mode desktop -Strict `
        -DataRoot $DataRoot -ConfigPath $PreexistingConfig -StatePath $PreexistingState -LogPath $PreexistingLog -BackupRoot $PreexistingBackups

    $PreexistingTextAfter = [System.IO.File]::ReadAllText($PreexistingConfig, [System.Text.Encoding]::UTF8)
    Assert-True ($PreexistingTextAfter -eq $PreexistingTextBefore) 'Preexisting-compatible Codex TOML block was rewritten instead of being adopted as-is.'
    $PreexistingStateValue = Get-Content -Raw -LiteralPath $PreexistingState | ConvertFrom-Json
    Assert-True ([string]$PreexistingStateValue.ownership -eq 'preexisting') 'Preexisting-compatible Codex TOML block was not tracked with ownership=preexisting.'

    & $Manager -InstallRoot $InstallRoot -Action Uninstall -Strict `
        -DataRoot $DataRoot -ConfigPath $PreexistingConfig -StatePath $PreexistingState -LogPath $PreexistingLog -BackupRoot $PreexistingBackups
    $PreexistingAfterUninstall = [System.IO.File]::ReadAllText($PreexistingConfig, [System.Text.Encoding]::UTF8)
    Assert-True (-not $PreexistingAfterUninstall.Contains('# BEGIN MINOS MANAGED MCP SERVER')) 'Adopted Codex TOML block bounded by the MINOS markers remained after uninstall.'
    Assert-True (-not $PreexistingAfterUninstall.Contains('[mcp_servers.minos]')) 'Adopted Codex MINOS MCP section remained after uninstall.'
    Assert-True ($PreexistingAfterUninstall.Contains('model = "gpt-5.6"')) 'Uninstall of an adopted Codex block changed unrelated TOML content.'
    Assert-True (-not (Test-Path -LiteralPath $PreexistingState -PathType Leaf)) 'Preexisting integration tracking state remained after uninstall.'

    # Orphan block: the state file is missing at uninstall (deleted by a purge,
    # or never written). The block bounded by the MINOS markers still points to
    # the minos.exe being removed: it is removed, after a backup, and nothing
    # outside the markers changes.
    $OrphanConfig = Join-Path $Root 'orphan\.codex\config.toml'
    $OrphanState = Join-Path $Root 'orphan\state\codex.json'
    $OrphanLog = Join-Path $Root 'orphan\logs\mcp.log'
    $OrphanBackups = Join-Path $Root 'orphan\backups'
    New-Item -ItemType Directory -Force -Path (Split-Path -Parent $OrphanConfig) | Out-Null
    [System.IO.File]::WriteAllText($OrphanConfig, "model = `"gpt-5.6`"`r`n`r`n[mcp_servers.other]`r`ncommand = `"other.exe`"`r`n", [System.Text.UTF8Encoding]::new($false))
    & $Manager -InstallRoot $InstallRoot -Action Install -Mode desktop -Strict `
        -DataRoot $DataRoot -ConfigPath $OrphanConfig -StatePath $OrphanState -LogPath $OrphanLog -BackupRoot $OrphanBackups
    Add-Content -LiteralPath $OrphanConfig -Value "`r`n[profiles.after]`r`nmodel = `"o4`"" -Encoding UTF8
    Remove-Item -LiteralPath $OrphanState -Force
    & $Manager -InstallRoot $InstallRoot -Action Uninstall -Strict `
        -DataRoot $DataRoot -ConfigPath $OrphanConfig -StatePath $OrphanState -LogPath $OrphanLog -BackupRoot $OrphanBackups
    $OrphanAfter = [System.IO.File]::ReadAllText($OrphanConfig, [System.Text.Encoding]::UTF8)
    Assert-True (-not $OrphanAfter.Contains('# BEGIN MINOS MANAGED MCP SERVER')) 'Codex block bounded by the MINOS markers remained after an uninstall without state file.'
    Assert-True (-not $OrphanAfter.Contains('[mcp_servers.minos]')) 'Codex MINOS MCP section remained after an uninstall without state file.'
    Assert-True ($OrphanAfter.Contains('[mcp_servers.other]') -and $OrphanAfter.Contains('command = "other.exe"')) 'Uninstall without state file changed another MCP server.'
    Assert-True ($OrphanAfter.Contains('[profiles.after]') -and $OrphanAfter.Contains('model = "o4"')) 'Uninstall without state file changed the content after the MINOS block.'
    Assert-True (@(Get-ChildItem -LiteralPath $OrphanBackups -File -Recurse -ErrorAction SilentlyContinue).Count -ge 2) 'Uninstall without state file did not back up the Codex configuration first.'

    # Unmanaged section without markers and no state file: never touched.
    $UnmanagedConfig = Join-Path $Root 'unmanaged\.codex\config.toml'
    $UnmanagedState = Join-Path $Root 'unmanaged\state\codex.json'
    $UnmanagedLog = Join-Path $Root 'unmanaged\logs\mcp.log'
    $UnmanagedBackups = Join-Path $Root 'unmanaged\backups'
    New-Item -ItemType Directory -Force -Path (Split-Path -Parent $UnmanagedConfig) | Out-Null
    $UnmanagedText = "[mcp_servers.minos]`r`ncommand = `"C:\\tools\\minos.exe`"`r`nargs = [`"mcp`"]`r`n"
    [System.IO.File]::WriteAllText($UnmanagedConfig, $UnmanagedText, [System.Text.UTF8Encoding]::new($false))
    & $Manager -InstallRoot $InstallRoot -Action Uninstall -Strict `
        -DataRoot $DataRoot -ConfigPath $UnmanagedConfig -StatePath $UnmanagedState -LogPath $UnmanagedLog -BackupRoot $UnmanagedBackups
    Assert-True (([System.IO.File]::ReadAllText($UnmanagedConfig, [System.Text.Encoding]::UTF8)) -eq $UnmanagedText) 'Uninstall changed an unmanaged [mcp_servers.minos] section.'

    # Malformed TOML outside the managed markers: configure-codex-mcp.ps1 never
    # parses TOML, it only regex-matches its own marker pair, so genuinely
    # broken syntax elsewhere in the file is intentionally left untouched
    # rather than rejected -- lock that in as a tested contract instead of an
    # untested accident.
    $MalformedConfig = Join-Path $Root 'malformed\.codex\config.toml'
    $MalformedState = Join-Path $Root 'malformed\state\codex.json'
    $MalformedLog = Join-Path $Root 'malformed\logs\mcp.log'
    $MalformedBackups = Join-Path $Root 'malformed\backups'
    New-Item -ItemType Directory -Force -Path (Split-Path -Parent $MalformedConfig) | Out-Null
    $MalformedText = "model = `"unterminated string`r`n[not closed`r`n"
    [System.IO.File]::WriteAllText($MalformedConfig, $MalformedText, [System.Text.UTF8Encoding]::new($false))
    & $Manager -InstallRoot $InstallRoot -Action Install -Mode desktop -Strict `
        -DataRoot $DataRoot -ConfigPath $MalformedConfig -StatePath $MalformedState -LogPath $MalformedLog -BackupRoot $MalformedBackups
    $MalformedAfter = [System.IO.File]::ReadAllText($MalformedConfig, [System.Text.Encoding]::UTF8)
    Assert-True ($MalformedAfter.Contains('unterminated string') -and $MalformedAfter.Contains('[not closed')) 'Pre-existing malformed TOML content outside the managed markers was altered.'
    Assert-True ($MalformedAfter.Contains('[mcp_servers.minos]')) 'Managed Codex block was not appended alongside malformed TOML content.'

    # Selecting Codex with a tracked state that names another mode, or none:
    # the setup verifies the recorded mode after the configuration, so the
    # state must be corrected even when config.toml already holds the block.
    $StaleRoot = Join-Path $Root 'stale-mode'
    $StaleConfig = Join-Path $StaleRoot '.codex\config.toml'
    $StaleState = Join-Path $StaleRoot 'state\codex.json'
    $StaleParameters = @{
        InstallRoot = $InstallRoot
        Strict = $true
        DataRoot = $DataRoot
        ConfigPath = $StaleConfig
        StatePath = $StaleState
        LogPath = (Join-Path $StaleRoot 'logs\mcp.log')
        BackupRoot = (Join-Path $StaleRoot 'backups')
        NativeCommandTimeoutSeconds = 60
    }
    New-Item -ItemType Directory -Force -Path (Split-Path -Parent $StaleConfig), (Split-Path -Parent $StaleState) | Out-Null
    [System.IO.File]::WriteAllText($StaleConfig, "model = `"gpt-5.6`"`r`n", [System.Text.UTF8Encoding]::new($false))
    & $Manager @StaleParameters -Action Install -Mode desktop
    $CompatibleText = [System.IO.File]::ReadAllText($StaleConfig, [System.Text.Encoding]::UTF8)
    $StaleStates = [ordered]@{
        'cli mode' = (ConvertTo-Json ([ordered]@{ mode = 'cli'; ownership = 'managed'; command = 'minos.exe'; dataRoot = $DataRoot }))
        'no mode' = (ConvertTo-Json ([ordered]@{ ownership = 'managed'; command = 'minos.exe'; dataRoot = $DataRoot }))
    }
    foreach ($StaleName in $StaleStates.Keys) {
        # Compatible block: only the state is rewritten.
        [System.IO.File]::WriteAllText($StaleState, $StaleStates[$StaleName], [System.Text.UTF8Encoding]::new($false))
        & $Manager @StaleParameters -Action Install -Mode desktop
        $StaleStateValue = Get-Content -Raw -LiteralPath $StaleState | ConvertFrom-Json
        Assert-True ($null -ne $StaleStateValue.PSObject.Properties['mode'] -and [string]$StaleStateValue.mode -ceq 'toml') "A compatible Codex block with a state of $StaleName did not record the toml mode."
        Assert-True (-not [string]::IsNullOrWhiteSpace([string]$StaleStateValue.blockHash)) "The state rewritten from $StaleName does not identify the managed block."
        Assert-True (([System.IO.File]::ReadAllText($StaleConfig, [System.Text.Encoding]::UTF8)) -ceq $CompatibleText) "A compatible Codex block with a state of $StaleName was rewritten."

        # Outdated block bounded by the markers: repaired like any managed block.
        [System.IO.File]::WriteAllText($StaleConfig, $CompatibleText.Replace('enabled = true', 'enabled = false'), [System.Text.UTF8Encoding]::new($false))
        [System.IO.File]::WriteAllText($StaleState, $StaleStates[$StaleName], [System.Text.UTF8Encoding]::new($false))
        & $Manager @StaleParameters -Action Install -Mode desktop
        Assert-True (([System.IO.File]::ReadAllText($StaleConfig, [System.Text.Encoding]::UTF8)) -ceq $CompatibleText) "An outdated Codex block with a state of $StaleName was not repaired."

        # Section without markers: still refused, state and configuration unchanged.
        $UnmarkedText = "[mcp_servers.minos]`r`ncommand = `"other.exe`"`r`n"
        [System.IO.File]::WriteAllText($StaleConfig, $UnmarkedText, [System.Text.UTF8Encoding]::new($false))
        [System.IO.File]::WriteAllText($StaleState, $StaleStates[$StaleName], [System.Text.UTF8Encoding]::new($false))
        $UnmarkedError = ''
        try { & $Manager @StaleParameters -Action Install -Mode desktop } catch { $UnmarkedError = $_.Exception.Message }
        Assert-True ($UnmarkedError.Contains('unmanaged [mcp_servers.minos] section')) "An unmarked Codex section with a state of $StaleName was not refused: '$UnmarkedError'."
        Assert-True (([System.IO.File]::ReadAllText($StaleConfig, [System.Text.Encoding]::UTF8)) -ceq $UnmarkedText) "An unmarked Codex section with a state of $StaleName was modified."
        Assert-True (([System.IO.File]::ReadAllText($StaleState, [System.Text.Encoding]::UTF8)) -ceq $StaleStates[$StaleName]) "The refusal of an unmarked Codex section changed a state of $StaleName."
        [System.IO.File]::WriteAllText($StaleConfig, $CompatibleText, [System.Text.UTF8Encoding]::new($false))
    }

    # Uninstall with a state that names no known mode: the block bounded by the
    # markers is removed as without a state file, and the warning stays because
    # a Codex CLI entry may remain. A recorded hash still protects a block the
    # user modified, and an unmarked section is never touched.
    $UnknownStates = [ordered]@{
        'no mode' = $StaleStates['no mode']
        'unknown mode' = (ConvertTo-Json ([ordered]@{ mode = 'other'; ownership = 'managed'; command = 'minos.exe'; dataRoot = $DataRoot }))
    }
    $ModifiedText = $CompatibleText.Replace('enabled = true', 'enabled = false')
    $HashedState = ConvertTo-Json ([ordered]@{ ownership = 'managed'; blockHash = [string]$StaleStateValue.blockHash; command = 'minos.exe'; dataRoot = $DataRoot })
    foreach ($Case in @(
        [pscustomobject]@{ Name = 'no mode'; State = $UnknownStates['no mode']; Before = $CompatibleText; After = "model = `"gpt-5.6`"`r`n"; Expected = 'Unknown Codex MCP integration mode' },
        [pscustomobject]@{ Name = 'unknown mode'; State = $UnknownStates['unknown mode']; Before = $CompatibleText; After = "model = `"gpt-5.6`"`r`n"; Expected = 'Unknown Codex MCP integration mode' },
        [pscustomobject]@{ Name = 'no mode, modified block'; State = $HashedState; Before = $ModifiedText; After = $ModifiedText; Expected = 'was modified after installation' },
        [pscustomobject]@{ Name = 'no mode, unmarked section'; State = $UnknownStates['no mode']; Before = $UnmarkedText; After = $UnmarkedText; Expected = 'Unknown Codex MCP integration mode' }
    )) {
        [System.IO.File]::WriteAllText($StaleConfig, $Case.Before, [System.Text.UTF8Encoding]::new($false))
        [System.IO.File]::WriteAllText($StaleState, $Case.State, [System.Text.UTF8Encoding]::new($false))
        $UnknownModeError = ''
        try { & $Manager @StaleParameters -Action Uninstall } catch { $UnknownModeError = $_.Exception.Message }
        Assert-True ($UnknownModeError.Contains($Case.Expected)) "Uninstall ($($Case.Name)) did not report '$($Case.Expected)': '$UnknownModeError'."
        Assert-True (([System.IO.File]::ReadAllText($StaleConfig, [System.Text.Encoding]::UTF8)) -ceq $Case.After) "Uninstall ($($Case.Name)) left an unexpected Codex configuration."
    }
    [System.IO.File]::WriteAllText($StaleConfig, $CompatibleText, [System.Text.UTF8Encoding]::new($false))
    [System.IO.File]::WriteAllText($StaleState, $StaleStates['no mode'], [System.Text.UTF8Encoding]::new($false))
    # Selecting Codex CLI records the cli mode when its entry already matches.
    $StaleBin = Join-Path $StaleRoot 'bin'
    New-Item -ItemType Directory -Force -Path $StaleBin | Out-Null
    @"
@echo off
if /I "%~2"=="--help" exit /b 0
if /I "%~2"=="get" (
  echo $InstallRoot\app\minos.exe mcp MINOS_HOME=$DataRoot
  exit /b 0
)
exit /b 1
"@ | Set-Content -LiteralPath (Join-Path $StaleBin 'codex.cmd') -Encoding ascii
    try {
        $env:Path = "$StaleBin;$PreviousPath"
        & $Manager @StaleParameters -Action Install -Mode cli
    } finally {
        $env:Path = $PreviousPath
    }
    $StaleCliState = Get-Content -Raw -LiteralPath $StaleState | ConvertFrom-Json
    Assert-True ([string]$StaleCliState.mode -ceq 'cli') 'Selecting Codex CLI with a state without mode did not record the cli mode.'

    # Custom MCP server name (Advanced Setup): invoke-named-mcp-script.ps1
    # rewrites the server key in the manager. Both tables of the block and the
    # detection of an unmarked user section must follow the name.
    $NamedInvoker = Join-Path $RepoRoot 'scripts\install\invoke-named-mcp-script.ps1'
    foreach ($ServerName in @('perso', 'per-so', 'minos')) {
        $NamedRoot = Join-Path $Root "named-$ServerName"
        $NamedConfig = Join-Path $NamedRoot '.codex\config.toml'
        $NamedParameters = @{
            InstallRoot = $InstallRoot
            Action = 'Install'
            Mode = 'desktop'
            Strict = $true
            DataRoot = $DataRoot
            ConfigPath = $NamedConfig
            StatePath = (Join-Path $NamedRoot 'state\codex.json')
            LogPath = (Join-Path $NamedRoot 'logs\mcp.log')
            BackupRoot = (Join-Path $NamedRoot 'backups')
        }
        New-Item -ItemType Directory -Force -Path (Split-Path -Parent $NamedConfig) | Out-Null

        $UserText = "[mcp_servers.$ServerName]`r`ncommand = `"other.exe`"`r`n"
        [System.IO.File]::WriteAllText($NamedConfig, $UserText, [System.Text.UTF8Encoding]::new($false))
        $NamedError = ''
        try { & $NamedInvoker -SourcePath $Manager -McpServerName $ServerName -Parameters $NamedParameters -CodexScript } catch { $NamedError = $_.Exception.Message }
        Assert-True ($NamedError.Contains("unmanaged [mcp_servers.$ServerName] section")) "An unmarked [mcp_servers.$ServerName] section was not refused: '$NamedError'."
        Assert-True (([System.IO.File]::ReadAllText($NamedConfig, [System.Text.Encoding]::UTF8)) -ceq $UserText) "An unmarked [mcp_servers.$ServerName] section was modified."

        # A user section of another name does not block the installation.
        $OtherText = "[mcp_servers.$ServerName-other]`r`ncommand = `"other.exe`"`r`n"
        [System.IO.File]::WriteAllText($NamedConfig, $OtherText, [System.Text.UTF8Encoding]::new($false))
        & $NamedInvoker -SourcePath $Manager -McpServerName $ServerName -Parameters $NamedParameters -CodexScript
        $NamedText = [System.IO.File]::ReadAllText($NamedConfig, [System.Text.Encoding]::UTF8)
        $Tables = @([regex]::Matches($NamedText, '(?m)^\[[^\]\r\n]+\]') | ForEach-Object { $_.Value }) -join ' '
        Assert-True ($Tables -ceq "[mcp_servers.$ServerName-other] [mcp_servers.$ServerName] [mcp_servers.$ServerName.env]") "Unexpected Codex tables for the server name ${ServerName}: $Tables."

        # A block written before the fix, with its environment table under the default name, is repaired.
        [System.IO.File]::WriteAllText($NamedConfig, $NamedText.Replace("[mcp_servers.$ServerName.env]", '[mcp_servers.minos.env]'), [System.Text.UTF8Encoding]::new($false))
        & $NamedInvoker -SourcePath $Manager -McpServerName $ServerName -Parameters $NamedParameters -CodexScript
        Assert-True (([System.IO.File]::ReadAllText($NamedConfig, [System.Text.Encoding]::UTF8)) -ceq $NamedText) "The Codex block for the server name $ServerName was not repaired."

        $NamedParameters['Action'] = 'Uninstall'
        & $NamedInvoker -SourcePath $Manager -McpServerName $ServerName -Parameters $NamedParameters -CodexScript
        Assert-True (([System.IO.File]::ReadAllText($NamedConfig, [System.Text.Encoding]::UTF8)) -ceq $OtherText) "Uninstall for the server name $ServerName did not restore the user configuration."
    }
    Write-Host 'MINOS CODEX MCP INTEGRATION VERIFICATION SUCCESS' -ForegroundColor Green
}
finally {
    Remove-Item -LiteralPath $Root -Recurse -Force -ErrorAction SilentlyContinue
}
