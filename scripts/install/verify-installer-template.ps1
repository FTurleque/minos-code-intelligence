[CmdletBinding()]
param()

$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest

$RepoRoot = [System.IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..\..'))
$Template = Join-Path $RepoRoot 'packaging\windows\minos-installer.iss.template'
$Builder = Join-Path $RepoRoot 'scripts\release\build-windows-installer.ps1'
if (-not (Test-Path -LiteralPath $Template -PathType Leaf)) { throw "Installer template not found: $Template" }
if (-not (Test-Path -LiteralPath $Builder -PathType Leaf)) { throw "Installer builder not found: $Builder" }

$Engine = Join-Path $RepoRoot 'scripts\install\update-installation.ps1'
if (-not (Test-Path -LiteralPath $Engine -PathType Leaf)) { throw "Transactional updater not found: $Engine" }

$Text = [System.IO.File]::ReadAllText($Template, [System.Text.Encoding]::UTF8).Replace("`r`n", "`n").Replace("`r", "`n")
$BuilderText = [System.IO.File]::ReadAllText($Builder, [System.Text.Encoding]::UTF8).Replace("`r`n", "`n").Replace("`r", "`n")
$EngineText = [System.IO.File]::ReadAllText($Engine, [System.Text.Encoding]::UTF8).Replace("`r`n", "`n").Replace("`r", "`n")

function Require([string] $Needle, [string] $Message) {
    if ($Text.IndexOf($Needle, [StringComparison]::Ordinal) -lt 0) { throw $Message }
}
function Forbid([string] $Needle, [string] $Message) {
    if ($Text.IndexOf($Needle, [StringComparison]::Ordinal) -ge 0) { throw $Message }
}
function Require-Builder([string] $Needle, [string] $Message) {
    if ($BuilderText.IndexOf($Needle, [StringComparison]::Ordinal) -lt 0) { throw $Message }
}

# Keep this verifier ASCII-only so Windows PowerShell 5.1 parses it correctly
# when repository .ps1 files are UTF-8 without BOM. Human-facing French labels
# are validated by the Python documentation/release-contract gate, which reads
# the template explicitly as UTF-8.
Require 'McpModePage := CreateInputOptionPage(' 'Installer is missing the explicit MCP mode selection page.'
Require 'wpSelectTasks,' 'MCP mode selection must be placed after the standard Windows tasks page.'
Require "    True,`n    True);" 'MCP mode selection must be exclusive and require exactly one choice.'
Require 'McpModePage.Values[2]' 'Installer is missing the explicit no-MCP selection.'
Require 'function NoMcpSelected(): Boolean;' 'Installer does not model the no-MCP selection.'
Require 'function McpBackendSelected(): Boolean;' 'Installer does not model a shared backend-selected state.'
Require 'function ExistingMcpBackend(): String;' 'Installer upgrade does not preserve the existing backend selection.'
Require 'LoadStringFromFile(ConfigPath, ConfigText)' 'Installer does not inspect persisted backend.properties during upgrade.'
Require "ExpandConstant('{localappdata}\MINOS\data\runtime\backend.properties')" 'Installer does not read the canonical backend configuration.'
Require "Result := 'docker'" 'Installer cannot restore a persisted Docker selection during upgrade.'
Require 'McpClientsPage := CreateCustomPage(' 'Installer is missing the shared MCP client integration page.'
Require 'DockerProjectsPage := CreateCustomPage(' 'Installer is missing the Docker projects page.'
Require 'McpClientsPage.ID,' 'Docker projects page must follow client integration.'
Require 'Result := NoMcpSelected()' 'Shared MCP client page must be skipped only when MCP configuration is disabled.'
Require 'Result := not DockerMcpSelected()' 'Docker projects page is not conditional on Docker MCP mode.'
# The Docker runtime mounts no projects root: each project is exposed by the user with
# prod-mcp-release.ps1 -Action AddProject. The Docker page asks for no root, names that command, and
# the installer forwards no root, no replacement and no root refusal to the backend switcher.
Forbid 'Racine des projets' 'The Docker page still asks for a projects root; the Docker runtime mounts only the projects exposed with -Action AddProject.'
Forbid '-ProjectsRoot' 'Installer still forwards a Docker projects root to the backend switcher.'
Forbid '-ReplaceDockerProjectsRoot' 'Installer still forwards a Docker projects root replacement to the backend switcher.'
Forbid 'UnsafeDockerProjectsRootReason' 'Installer still checks a Docker projects root that is no longer mounted.'
Forbid 'RecordedDockerProjectsRoot' 'Installer still compares a Docker projects root that is no longer mounted.'
Forbid "ReadInstallerValue('ProjectsRoot'" 'Installer still proposes the Docker projects root saved in the Windows registry.'
Forbid "RegWriteStringValue(HKCU, InstallerRegistryPath(), 'ProjectsRoot'" 'Installer still saves a Docker projects root in the Windows registry.'
Require 'prod-mcp-release.ps1 -Action AddProject -ProjectPath' 'The Docker page does not name the command that exposes a project.'
# Legacy settings are ignored, never refused: each one present reaches the setup log as a warning,
# and the value saved by earlier installers is removed from the Windows registry.
Require 'procedure LogIgnoredDockerProjectsRootSettings;' 'Installer does not report the ignored legacy Docker projects root settings.'
Require "{param:DOCKERPROJECTSROOT|}" 'Installer does not detect a legacy /DOCKERPROJECTSROOT parameter.'
Require "{param:REPLACEDOCKERPROJECTSROOT|}" 'Installer does not detect a legacy /REPLACEDOCKERPROJECTSROOT parameter.'
Require "Log('Warning: /DOCKERPROJECTSROOT" 'A legacy /DOCKERPROJECTSROOT parameter does not reach the setup log as a warning.'
Require "RegDeleteValue(HKCU, InstallerRegistryPath(), 'ProjectsRoot');" 'Installer does not remove the Docker projects root saved in the Windows registry.'
Require "    LogIgnoredDockerProjectsRootSettings;`n    if not ConfigureRuntimeSettings() then" 'Legacy Docker projects root settings must be reported before any post-install configuration step.'
Require 'McpCopilotJetBrains := TNewCheckBox.Create(McpClientsPage)' 'Installer is missing the Copilot JetBrains MCP row.'
Require 'McpCopilotCli := TNewCheckBox.Create(McpClientsPage)' 'Installer is missing the Copilot CLI MCP row.'
Require 'McpClaudeCode := TNewCheckBox.Create(McpClientsPage)' 'Installer is missing the Claude CLI / Code MCP row.'
Require 'McpClaudeDesktop := TNewCheckBox.Create(McpClientsPage)' 'Installer is missing the Claude Desktop MCP row.'
Require 'McpCodexCli := TNewCheckBox.Create(McpClientsPage)' 'Installer is missing the explicit Codex CLI MCP row.'
Require 'McpCodexDesktop := TNewCheckBox.Create(McpClientsPage)' 'Installer is missing the explicit Codex Desktop MCP row.'
Require 'Claude CLI / Claude Code' 'Installer does not expose Claude CLI / Code explicitly.'
Require 'OpenAI Codex CLI' 'Installer does not expose Codex CLI explicitly.'
Require 'OpenAI Codex Desktop' 'Installer does not expose Codex Desktop explicitly.'
Require "ExtractTemporaryFile('detect-mcp-clients.ps1')" 'Installer does not run the packaged MCP client detector.'
Require "GetIniString(Section, 'Available'" 'Installer does not consume preflight availability.'
Require "'CodexCli'" 'Installer does not consume the explicit Codex CLI preflight section.'
Require "'CodexDesktop'" 'Installer does not consume the explicit Codex Desktop preflight section.'
Require 'McpCodexCli.Checked and McpCodexDesktop.Checked' 'Installer does not reject an ambiguous dual Codex selection.'
# A configured client row is checked and locked: with one Codex row in that state, the other one must be
# unchecked and disabled right after the preflight, or the dual-selection refusal could never be cleared.
Require "`nbegin`n  if not ConfiguredRow.Checked then exit;`n  if OtherRow.Enabled or OtherRow.Checked then OtherStatus.Caption := Reason;`n  OtherRow.Checked := False;`n  OtherRow.Enabled := False;`nend;" 'Installer does not uncheck and disable the other Codex row when, and only when, one is already configured.'
Require "'CodexDesktop');`n  ReserveCodexRow(McpCodexCli, McpCodexDesktop, McpCodexDesktopStatus, " 'Installer does not reserve Codex for the configured CLI row after the preflight.'
Require "`n  ReserveCodexRow(McpCodexDesktop, McpCodexCli, McpCodexCliStatus, " 'Installer does not reserve Codex for the configured Desktop row after the preflight.'
Require '-Codex -CodexMode cli' 'Installer does not configure explicit Codex CLI mode.'
Require '-Codex -CodexMode desktop' 'Installer does not configure explicit Codex Desktop mode.'

# NEXUS-aligned review page: the user must see exactly what MINOS manages before
# installation, including managed PostgreSQL/pgvector and Ollama provisioning.
# Unicode labels are checked by scripts/docs/check-current-docs.py; keep the
# Windows PowerShell 5.1 verifier on ASCII structural invariants only.
Require 'SummaryPage := CreateCustomPage(' 'Installer is missing the pre-install summary page.'
Require "ManagedComponents := 'runtime MINOS';" 'Installer summary does not initialize its managed-components inventory.'
Require 'PostgreSQL/pgvector Docker' 'Installer summary does not identify managed PostgreSQL/pgvector.'
Require 'Ollama Docker' 'Installer summary does not identify managed Ollama.'
Require 'if OllamaProvisionCheck.Checked then ManagedComponents := ManagedComponents +' 'Installer summary does not disclose requested Ollama model provisioning.'
Require 'Ollama : instance locale/externe existante' 'Installer does not distinguish native external Ollama from managed Docker Ollama.'
Require 'SummaryMemo.Text := Text;' 'Installer summary is not rendered to the review page.'

# S7 backend lifecycle: a selected backend is prepared/validated/handshaken by
# one transactional helper before client integration is attempted. Docker is
# fail-closed when explicitly selected and unavailable.
Require 'function ConfigureSelectedMcpBackend(): Boolean;' 'Installer is missing the transactional backend setup function.'
Require 'integration\switch-mcp-backend.ps1' 'Installer does not invoke the canonical backend switcher.'
Require '-TargetBackend ' 'Installer does not pass the selected backend to the switcher.'
Require 'if ConfigureSelectedMcpBackend() then' 'Installer does not gate client setup on backend validation success.'
Require 'ConfigureMcpClients;' 'Installer does not configure shared clients after backend activation.'
# A backend-switch failure must never leave the user unsure whether the update actually happened:
# the program files are already installed by the time this can fire (ssPostInstall runs after
# ssInstall), so the dialog must say so explicitly instead of a bare "gate de
# validation/handshake" message that reads as if nothing happened at all.
Require 'DiagnosticLine' 'Backend-switch failure dialog does not clarify that the MINOS program files were already installed successfully.'
Require 'function LastBackendSwitchLogLine' 'Installer does not surface the actual backend-switch failure reason inline instead of only pointing at a log file.'
# A failed switch ends its log with ROLLBACK lines; the cause is the FAIL line of the same run.
Require 'function BackendSwitchFailureCause(LogPath: String): String;' 'Installer does not read the FAIL line of the last backend switch run.'
Require "DiagnosticLine := 'Cause : ' + Cause" 'Backend-switch failure dialog does not show the FAIL message as the cause.'
# Inno's own progress bar reflects file-copy progress only; the long-running Docker/MCP [Code]
# steps that follow it give no visual feedback at all unless the script explicitly updates the
# status text, which otherwise reads as a frozen/hung installer during a multi-minute Docker build.
Require 'WizardForm.StatusLabel.Caption :=' 'Installer gives no textual progress feedback during its long-running post-install configuration steps.'
# One progress row per selected post-install step. The configuration scripts append protocol lines
# to -ProgressPath and a timer reads that file while Exec waits: the scripts' own stdout/stderr
# (docker build progress included) are never piped through the installer.
Require 'procedure BuildSetupStepRows;' 'Installer does not create one progress row per selected post-install step.'
Require "external 'SetTimer@user32.dll stdcall'" 'Installer does not read the progress file while a configuration script runs.'
Require 'CreateCallback(@SetupProgressTick)' 'Installer progress timer is not wired to the progress-file reader.'
Require "KillTimer(0, SetupProgressTimer);" 'Installer does not stop the progress timer after a configuration script.'
Require "' -ProgressPath `"' + SetupProgressPath + '`"'" 'Installer does not pass the progress file to its configuration scripts.'
Require 'procedure FinishSetupStepGroup(Group: String; Succeeded: Boolean);' 'Installer does not derive the final row state from the exit code.'
Forbid 'ExecAndLogOutput' 'Installer must not pipe configuration-script output (docker build writes megabytes to stderr) through ExecAndLogOutput.'
Require 'if not DockerReady() then' 'Installer does not block an explicitly selected unavailable Docker backend.'
Require 'Result := False;' 'Installer Docker prerequisite failure does not block wizard progression.'
Require 'aucun fallback silencieux' 'Installer does not explain fail-closed backend selection.'
Require 'MessagesFile: "compiler:Languages\French.isl"' 'Installer runs with the English Inno Setup messages next to French pages.'
Require "'Cause : ' + ReadRuntimeSettingsFailure('ConfigureRuntimeSettings')" 'Installer does not show the cause of a configure-runtime-settings.ps1 failure.'
# An update never returns the storage to local without a choice: the storage is passed only from a page the user saw,
# and that page preselects what the native settings record.
Require 'Result := AdvancedSetupSelected() and not WizardSilent();' 'Installer passes a storage that no user chose.'
Require "if StorageChosen() then Result := ' -StorageBackend ' + EffectiveStorageBackend();" 'Installer does not limit the storage argument to an explicit choice.'
Require "if StorageChosen() then RevertedStorage := ' -StorageBackend local';" 'Installer resets the storage to local after a failed switch without a choice.'
Require 'if RecordedStorageIsPostgreSql(' 'Installer does not preselect the storage recorded in minos.properties.'
Forbid "'`" -StorageBackend '" 'Installer passes the storage unconditionally.'
Forbid "'-StorageBackend local -SemanticProvider" 'Installer resets the storage unconditionally.'
Forbid 'configuration du MCP Docker sera ignoree' 'Installer must not silently ignore an explicitly selected Docker backend.'
Forbid 'configuration du MCP Docker sera ignor' 'Installer must not silently ignore an explicitly selected Docker backend.'
Forbid 'ConfigureDockerMcp;' 'Installer still owns a non-transactional direct Docker configuration path.'
Forbid 'ConfigureNativeMcpClients;' 'Installer still treats MCP client integration as native-only.'

Require 'ShouldRunGlobalCleanup' 'Installer smoke isolation does not guard global uninstall hooks.'
Require 'if IsSmokeBuild() then' 'Installer smoke mode does not guard global mutations.'
Require 'integration\uninstall-mcp-clients.ps1' 'Installer does not use the canonical MCP uninstall wrapper.'
Require 'Flags: dontcopy' 'Installer detector is not embedded for pre-install extraction.'

# Transactional program-payload upgrade: {app} is never overwritten directly.
# PrepareToInstall runs update-installation.ps1 (staging/journal/rollback/
# crash-recovery) against the embedded payload zip before Inno commits any of
# its own setup metadata, and blocks the install by returning a non-empty
# Result on failure -- Inno's own contract for aborting before ssInstall.
Forbid 'DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs' 'Installer must not copy the payload directly into {app} -- upgrades must go through the transactional updater.'
Require 'Source: "{#MinosPayloadZip}"; Flags: dontcopy noencryption' 'Installer does not embed the transactional payload zip.'
Require 'function PrepareToInstall(var NeedsRestart: Boolean): String;' 'Installer is missing the transactional PrepareToInstall hook.'
Require "ExtractTemporaryFile('update-installation.ps1')" 'Installer does not extract the transactional updater before installing.'
Require '-PackageRoot "' 'Installer does not point the transactional updater at the extracted payload.'
Require 'minos-payload' 'Installer does not reference the extracted payload directory.'
Require "'`" -LogPath `"' + UpdaterLog + '`"'" 'Installer does not give the transactional updater a file for the cause of a failure.'
Require 'LogScriptOutput(UpdaterLog);' 'The cause of a transactional update failure does not reach the installer log.'
Require 'UsePreviousAppDir=yes' 'Installer does not reuse the previous install directory on upgrade.'
Require 'UninstallLogMode=overwrite' 'Installer does not keep the uninstall log consistent with updater-owned payload files.'
Require 'procedure RemoveMinosProgramPayload;' 'Uninstaller is missing the managed-directory payload cleanup.'
# dontcopy + ExtractTemporaryFile is not reliably available during uninstall
# (unlike during install, where it is required below), so cleanup must run as
# an inline script block instead of extracting a helper file.
Forbid "ExtractTemporaryFile('uninstall-program-payload.ps1')" 'Uninstall payload cleanup must not depend on extracting a dontcopy resource during uninstall.'
Require 'SaveStringToFile(ScriptPath, ScriptText, False)' 'Uninstall payload cleanup does not write its script directly via SaveStringToFile.'
Require 'SaveStringToFile(ExpandScriptPath, ExpandScriptText, False)' 'Payload extraction does not write its Expand-Archive script directly via SaveStringToFile.'
# -Command re-parses everything after the command text as PowerShell script
# syntax rather than binding trailing tokens as literal argv-style arguments
# the way -File does -- a path built from {app} or {tmp} can legitimately
# contain an apostrophe (a user-chosen install directory, or a Windows
# username), which would corrupt the reconstructed script text. Enforced as a
# positive invariant across the WHOLE template, not just this one call site:
# every PowerShell invocation here must use -File.
Forbid '-ExecutionPolicy Bypass -Command' 'Every PowerShell invocation in this template must use -File, not -Command -- -Command re-parses trailing arguments as script text and corrupts on a path containing an apostrophe.'
Require '''''app'''',''''lib'''',''''docker'''',''''integration'''',''''supply-chain''''' 'Uninstall payload cleanup does not enumerate the managed program directories.'
Require '''''supply-chain'''',''''tools''''' 'Uninstall payload cleanup does not remove the embedded tools payload directory.'
# Inno's own "remove {app} if empty" pass runs during usUninstall, before
# this usPostUninstall cleanup has emptied it -- without an explicit final
# removal here, the (now genuinely empty) install root is left behind.
Require 'Remove-Item -LiteralPath $InstallRoot -Force -ErrorAction SilentlyContinue' 'Uninstall payload cleanup does not remove the install root itself once it is empty.'
Require 'RemoveMinosProgramPayload;' 'Uninstaller does not invoke managed-directory payload cleanup at usPostUninstall.'

# update-installation.ps1's $StagedDirectoryRelativePaths/$StagedFileRelativePaths
# is the single canonical source of what this installer owns; the uninstall
# cleanup script's $Names array above is a second, necessarily hand-written
# copy (Inno Setup Script cannot read a sibling PowerShell file at compile
# time). Rather than trust the two stay in sync by inspection, forward-check
# every canonical name is actually present (Pascal-escaped) in the template.
function Get-QuotedListItems([string] $SourceText, [string] $Pattern, [string] $What) {
    $Match = [regex]::Match($SourceText, $Pattern)
    if (-not $Match.Success) { throw "update-installation.ps1: could not locate $What." }
    return @([regex]::Matches($Match.Groups[1].Value, "'([^']*)'") | ForEach-Object { $_.Groups[1].Value })
}
$EngineDirs = Get-QuotedListItems $EngineText '\$StagedDirectoryRelativePaths\s*=\s*@\(([^)]*)\)' 'the staged-directory list'
$EngineFiles = Get-QuotedListItems $EngineText '\$StagedFileRelativePaths\s*=\s*@\(([^)]*)\)' 'the staged-file list'
$EngineManaged = @($EngineDirs + $EngineFiles + @('.install-staging', '.install-rollback', '.minos-installation.json'))
foreach ($Name in $EngineManaged) {
    $Needle = "''" + $Name + "''"
    if ($Text.IndexOf($Needle, [StringComparison]::Ordinal) -lt 0) {
        throw "Uninstall payload cleanup's managed-names list is missing '$Name' (staged by update-installation.ps1) -- the two lists have drifted out of sync."
    }
}

# Uninstall must preserve user data by default, offer an explicit destructive
# choice in interactive mode, avoid prompts/mutations in silent/smoke runs, and
# only purge %LOCALAPPDATA%\MINOS after normal uninstall cleanup has completed.
Require 'DeleteUserDataOnUninstall: Boolean;' 'Installer does not track the optional user-data purge decision.'
Require 'procedure PromptForUserDataRemoval;' 'Uninstaller does not offer an explicit user-data purge choice.'
Require "ExpandConstant('{localappdata}\MINOS')" 'Uninstaller does not target the canonical MINOS user-data directory.'
Require 'UninstallSilent' 'Silent uninstall is not guarded against an interactive data-purge prompt.'
Require 'MB_YESNO or MB_DEFBUTTON2' 'User-data purge prompt must default to preserving data.'
Require 'procedure DeleteMinosUserData;' 'Uninstaller is missing the guarded user-data purge implementation.'
Require 'DelTree(UserDataRoot, True, True, True)' 'User-data purge does not remove the full MINOS local-data tree.'
Require 'CurUninstallStep = usPostUninstall' 'User-data purge must run only after normal uninstall cleanup.'
Require 'RegDeleteKeyIncludingSubkeys' 'Full user-data purge must also remove the MINOS per-user registry state.'
# The Docker instance is removed by label, profile services included, before {app}\docker goes;
# volumes only on purge; every outcome reaches the uninstall log, which is always written.
Require 'UninstallLogging=yes' 'The uninstaller must always write its log.'
Require 'procedure RemoveManagedDockerInstance;' 'Uninstaller does not remove the Docker Compose project of the instance.'
Require 'docker\scripts\remove-docker-instance.ps1' 'Uninstaller does not call the shipped Docker instance removal script.'
Require "    RemoveManagedDockerInstance;`n    RemoveMinosProgramPayload;" 'Docker instance removal must run before the program files (and its script) are deleted.'
Require "if DeleteUserDataOnUninstall then`n      Parameters := Parameters + ' -Purge -RemoveImages';" 'Docker volumes and unused MINOS images must only be removed when the user chose the purge.'
Require 'procedure LogScriptOutput(LogFile: String);' 'Cleanup script output does not reach the uninstall log.'
Require 'System.Management.Automation.WarningRecord' 'MCP client removal warnings are swallowed instead of being logged.'
Require 'Type: dirifempty; Name: "{userprograms}\MINOS"' 'The empty Start menu group folder is left behind.'
Forbid 'docker volume rm' 'Docker volumes must not be removed by a bare call while containers still mount them.'
Forbid 'PurgeManagedDockerVolumes' 'Docker volumes must be removed by the removal script, which checks every exit code.'

Forbid 'Name: "docker"' 'Docker MCP must be selected on the explicit MCP mode page, not as a generic Inno task.'
Forbid 'Name: "mcp_copilot_jetbrains"' 'MCP clients must not be static Inno [Tasks] entries.'
Forbid 'Name: "mcp_copilot_cli"' 'MCP clients must not be static Inno [Tasks] entries.'
Forbid 'Name: "mcp_claude_code"' 'MCP clients must not be static Inno [Tasks] entries.'
Forbid 'Name: "mcp_claude_desktop"' 'MCP clients must not be static Inno [Tasks] entries.'
Forbid 'Name: "mcp_codex"' 'MCP clients must not be static Inno [Tasks] entries.'
Forbid "WizardIsTaskSelected('docker')" 'Docker MCP must not depend on the legacy generic task contract.'
Forbid 'Type: filesandordirs; Name: "{localappdata}\MINOS"' 'User data must never be deleted unconditionally by [UninstallDelete].'

foreach ($Token in @('@@VERSION@@','@@APP_VERSION@@','@@APP_ID@@','@@SMOKE_MODE@@','@@SOURCE_DIR@@','@@PAYLOAD_ZIP@@','@@OUTPUT_DIR@@','@@OUTPUT_BASENAME@@')) {
    if ($Text.IndexOf($Token, [StringComparison]::Ordinal) -lt 0) { throw "Installer template token missing: $Token" }
}
Require-Builder "[switch] `$Smoke" 'Installer builder does not expose smoke mode.'
Require-Builder 'MINOS-Release-Smoke-' 'Installer builder does not expose the isolated smoke AppId contract.'
Require-Builder 'integration\probe-mcp-backend.ps1' 'Installer builder does not require the packaged backend handshake probe.'
Require-Builder 'integration\switch-mcp-backend.ps1' 'Installer builder does not require the packaged backend switcher.'
Require-Builder 'integration\update-installation.ps1' 'Installer builder does not require the packaged transactional updater.'
Require-Builder 'Compress-Archive' 'Installer builder does not produce the transactional payload zip.'
Require-Builder '@@PAYLOAD_ZIP@@' 'Installer builder does not substitute the payload zip token.'
# ExtractTemporaryFile resolves a dontcopy resource by its exact source leaf
# filename, not by the -PackageRoot/-InstallerWork path it was built under --
# a version-suffixed zip filename here would silently break PrepareToInstall
# at real-install time (caught only by a compiled-EXE-level test, not by any
# static or PS1-level check).
Require-Builder "'minos-payload.zip'" 'Installer builder does not use the fixed payload zip filename PrepareToInstall expects.'

# The payload extraction script exists only as Pascal string literals: rebuild the real script from
# the template and run it under Windows PowerShell 5.1. A setup started from a PowerShell 7 terminal
# hands PowerShell 7's PSModulePath down to that child, whose module lookup then resolves cmdlets of
# script modules (Expand-Archive) to PowerShell 7 copies that Windows PowerShell 5.1 cannot run. The
# extraction must succeed with that inherited path, and a payload it cannot extract must fail the
# script and name the cause in -LogPath.
function Get-PayloadExpandScriptText {
    $Block = [regex]::Match($Text, '(?s)ExpandScriptText :=\n(.*?)\n\s*ExpandScriptPath :=')
    if (-not $Block.Success) { throw 'Installer template: could not locate the payload extraction script.' }
    $ScriptLines = New-Object System.Collections.Generic.List[string]
    foreach ($Line in $Block.Groups[1].Value.Split("`n")) {
        $Literal = [regex]::Match($Line, "^\s*'(.*)' \+ #13#10(?: \+|;)\s*$")
        if (-not $Literal.Success) { throw "Installer template: unexpected line in the payload extraction script: $Line" }
        $ScriptLines.Add($Literal.Groups[1].Value.Replace("''", "'"))
    }
    return ($ScriptLines -join "`r`n") + "`r`n"
}

function Invoke-PayloadExpandScript([string] $ScriptPath, [string] $Zip, [string] $Destination, [string] $LogPath) {
    $StartInfo = New-Object System.Diagnostics.ProcessStartInfo
    $StartInfo.FileName = Join-Path $env:SystemRoot 'System32\WindowsPowerShell\v1.0\powershell.exe'
    $StartInfo.Arguments =
        '-NoProfile -ExecutionPolicy Bypass -File "' + $ScriptPath +
        '" -PayloadZip "' + $Zip + '" -PayloadDir "' + $Destination + '" -LogPath "' + $LogPath + '"'
    $StartInfo.UseShellExecute = $false
    $StartInfo.CreateNoWindow = $true
    $PowerShell7Modules = Join-Path $env:ProgramFiles 'PowerShell\7\Modules'
    $StartInfo.EnvironmentVariables['PSModulePath'] = $PowerShell7Modules + ';' + $env:PSModulePath
    $Process = [System.Diagnostics.Process]::Start($StartInfo)
    $Process.WaitForExit()
    return $Process.ExitCode
}

# Without a PowerShell 7 installation the run below only proves the plain Windows PowerShell 5.1
# path: say so, and refuse that weaker proof where the qualification is expected to be complete.
if (-not (Test-Path -LiteralPath (Join-Path $env:ProgramFiles 'PowerShell\7\Modules\Microsoft.PowerShell.Archive'))) {
    if ($env:GITHUB_ACTIONS -eq 'true') {
        throw 'PowerShell 7 Archive module not found: the inherited-PSModulePath case cannot be qualified on this runner.'
    }
    Write-Warning 'PowerShell 7 Archive module not found: the inherited-PSModulePath case is not exercised on this host.'
}

$ExpandSandbox = Join-Path ([System.IO.Path]::GetTempPath()) ('minos-expand-verify-' + [Guid]::NewGuid().ToString('N') + " O'Brien tst")
New-Item -ItemType Directory -Force -Path (Join-Path $ExpandSandbox 'source\app') | Out-Null
try {
    $ExpandScript = Join-Path $ExpandSandbox 'expand-minos-payload.ps1'
    [System.IO.File]::WriteAllText($ExpandScript, (Get-PayloadExpandScriptText), [System.Text.Encoding]::ASCII)
    'payload' | Set-Content -LiteralPath (Join-Path $ExpandSandbox 'source\app\minos.exe') -Encoding ascii
    'version' | Set-Content -LiteralPath (Join-Path $ExpandSandbox 'source\VERSION') -Encoding ascii
    $ExpandZip = Join-Path $ExpandSandbox 'minos-payload.zip'
    Compress-Archive -Path (Join-Path $ExpandSandbox 'source\*') -DestinationPath $ExpandZip
    $ExpandLog = Join-Path $ExpandSandbox 'expand.log'

    $ExpandTarget = Join-Path $ExpandSandbox 'minos-payload'
    $ExpandExit = Invoke-PayloadExpandScript $ExpandScript $ExpandZip $ExpandTarget $ExpandLog
    if ($ExpandExit -ne 0) {
        throw "Payload extraction failed under Windows PowerShell 5.1 with an inherited PowerShell 7 module path (exit=$ExpandExit)."
    }
    foreach ($Expected in @('app\minos.exe', 'VERSION')) {
        if (-not (Test-Path -LiteralPath (Join-Path $ExpandTarget $Expected) -PathType Leaf)) {
            throw "Payload extraction exited 0 without extracting $Expected."
        }
    }
    if (Test-Path -LiteralPath $ExpandLog) { throw 'A successful payload extraction wrote a failure log.' }

    $BrokenZip = Join-Path $ExpandSandbox 'broken.zip'
    'not a zip archive' | Set-Content -LiteralPath $BrokenZip -Encoding ascii
    $BrokenExit = Invoke-PayloadExpandScript $ExpandScript $BrokenZip (Join-Path $ExpandSandbox 'broken-out') $ExpandLog
    if ($BrokenExit -eq 0) { throw 'Payload extraction exited 0 for an archive it cannot read.' }
    if (-not (Test-Path -LiteralPath $ExpandLog -PathType Leaf)) {
        throw 'A failed payload extraction did not write its cause to -LogPath.'
    }
    $ExpandLogText = [System.IO.File]::ReadAllText($ExpandLog, [System.Text.Encoding]::UTF8)
    if ($ExpandLogText.IndexOf('MINOS_PAYLOAD_EXPAND_FAILED: ', [StringComparison]::Ordinal) -lt 0) {
        throw "Payload extraction failure log does not carry the cause: $ExpandLogText"
    }
}
finally {
    Remove-Item -LiteralPath $ExpandSandbox -Recurse -Force -ErrorAction SilentlyContinue
}
Require 'LogScriptOutput(ExpandLog);' 'The cause of a payload extraction failure does not reach the installer log.'

Write-Host 'MINOS INSTALLER TEMPLATE VERIFICATION SUCCESS' -ForegroundColor Green
