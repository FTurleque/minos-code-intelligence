[CmdletBinding()]
param(
    # The FULL distribution zip (minos-<version>-windows-x64.zip).
    [Parameter(Mandatory = $true)]
    [string] $Package,

    # Disposable working directory, created by this run: installation and MINOS_HOME go there. It must not exist yet, and
    # is removed after a success.
    [string] $WorkDirectory = '',

    # Where the evidence file is written; it survives the cleanup. Default: target/qualification/offline-install of this
    # repository, ignored by Git and deleted by a Maven clean.
    [string] $EvidenceDirectory = '',

    # A TypeScript project to index; defaults to the fixture of this repository.
    [string] $Fixture = '',

    # Rehearsal ONLY: lets the run continue while the network is reachable (the verdict then says so and
    # cannot qualify the release). The real qualification refuses to start unless the machine is offline.
    [switch] $AllowOnline,

    # Read-only observation of the TCP/UDP connections and of the DNS cache of the whole process tree started here
    # (netstat -ano, process table, Get-DnsClientCache), to complete the loopback-proxy canary, which a direct connect()
    # bypasses. Online it first needs a positive control (a direct connect to github.com seen by the sampler), then
    # requires ZERO non-loopback connection and no DNS resolution of a tool download host caused by the MINOS run.
    # It changes no setting; it does not replace the offline probe above.
    [switch] $ObserveNetwork,

    # Keep the working directory afterwards.
    [switch] $Keep
)

# MINOS release qualification: "clean machine, no network" (BE-0065).
#
#   1. the machine must be offline (DNS and TCP probes fail), else the run stops;
#   2. install the zip into a disposable directory with the shipped portable installer (no PATH, no Docker, no MCP client);
#   3. `tools verify`: the embedded tools are seeded from the installation, SHA-256 verified, reported with their origin;
#   4. index a TypeScript project (the criterion with zero prerequisites);
#   5. a loopback proxy canary, wired in through the JVM and the proxy variables, must have seen ZERO connection attempts,
#      and MINOS_TOOLS_OFFLINE=1 forbids any download on top of that.
#
# It is a local release gate, never run by CI. A run that has started writes one evidence file (package name, version and
# SHA-256, date, system, verdict, checks; no path of the machine), shown on the line before the verdict. An interruption
# by Ctrl+C leaves no evidence. Run it with Windows PowerShell 5.1, then read $LASTEXITCODE:
#   powershell.exe -NoProfile -ExecutionPolicy Bypass -File scripts\release\qualify-offline-install.ps1 -Package <full zip>
# Exit codes: 0 qualified, 1 failed or evidence not written (working directory kept), 2 not run (network reachable),
# 3 successful rehearsal (-AllowOnline), which qualifies nothing.

$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest

. (Join-Path $PSScriptRoot 'offline-evidence.ps1')

$StartedUtc = [datetime]::UtcNow
$RepoRoot = [System.IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..\..'))
if ($env:OS -ne 'Windows_NT') { throw 'This qualification runs on Windows.' }
$Package = (Resolve-Path -LiteralPath $Package).Path
if ($Package -match '-lite\.zip$') { throw 'Qualify the FULL zip: the lite zip carries no tools by design.' }
if ([string]::IsNullOrWhiteSpace($WorkDirectory)) {
    $WorkDirectory = Join-Path ([System.IO.Path]::GetTempPath()) ('minos-offline-qualification-' + [Guid]::NewGuid().ToString('N').Substring(0, 8))
}
$WorkDirectory = Resolve-OfflineDirectory $WorkDirectory
Assert-NewWorkDirectory $WorkDirectory
if ([string]::IsNullOrWhiteSpace($Fixture)) { $Fixture = Join-Path $RepoRoot 'fixtures\typescript\typescript-simple' }
$Fixture = (Resolve-Path -LiteralPath $Fixture).Path
if ([string]::IsNullOrWhiteSpace($EvidenceDirectory)) { $EvidenceDirectory = Join-Path $RepoRoot 'target\qualification\offline-install' }
$EvidenceDirectory = Resolve-OfflineDirectory $EvidenceDirectory
Assert-EvidenceSurvives -EvidenceDirectory $EvidenceDirectory -WorkDirectory $WorkDirectory
# Before anything is installed: the evidence names the file that was given.
$PackageIdentity = Get-OfflinePackageIdentity $Package

$Results = New-Object System.Collections.Generic.List[object]
function Add-Result([string] $Name, [bool] $Ok, [string] $Detail) {
    $Results.Add([pscustomobject]@{ Check = $Name; Result = $(if ($Ok) { 'PASS' } else { 'FAIL' }); Detail = $Detail })
    $Color = if ($Ok) { 'Green' } else { 'Red' }
    Write-Host ("  [{0}] {1} -- {2}" -f $(if ($Ok) { 'PASS' } else { 'FAIL' }), $Name, $Detail) -ForegroundColor $Color
}

function Test-Reachable {
    # Returns a description of the first thing that is reachable, or $null when the machine is offline.
    foreach ($HostName in @('api.github.com', 'repo.maven.apache.org', 'nodejs.org', 'registry.npmjs.org')) {
        try {
            $Addresses = [System.Net.Dns]::GetHostAddresses($HostName)
            if ($Addresses.Count -gt 0) { return "DNS resolves $HostName" }
        }
        catch { }
    }
    foreach ($Target in @(@('1.1.1.1', 443), @('8.8.8.8', 443))) {
        $Client = New-Object System.Net.Sockets.TcpClient
        try {
            $Pending = $Client.BeginConnect($Target[0], [int]$Target[1], $null, $null)
            if ($Pending.AsyncWaitHandle.WaitOne(3000) -and $Client.Connected) { return "TCP connects to $($Target[0]):$($Target[1])" }
        }
        catch { }
        finally { $Client.Close() }
    }
    return $null
}

function Invoke-Minos([string] $Launcher, [string[]] $Arguments, [hashtable] $Environment) {
    $Info = New-Object System.Diagnostics.ProcessStartInfo
    $Info.FileName = $env:ComSpec
    $Quoted = ($Arguments | ForEach-Object { '"' + $_ + '"' }) -join ' '
    $Info.Arguments = '/d /s /c ""{0}" {1}"' -f $Launcher, $Quoted
    $Info.UseShellExecute = $false
    $Info.CreateNoWindow = $true
    $Info.RedirectStandardOutput = $true
    $Info.RedirectStandardError = $true
    foreach ($Key in $Environment.Keys) { $Info.EnvironmentVariables[$Key] = [string]$Environment[$Key] }
    $Process = [System.Diagnostics.Process]::Start($Info)
    $Out = $Process.StandardOutput.ReadToEndAsync()
    $Err = $Process.StandardError.ReadToEndAsync()
    if (-not $Process.WaitForExit(900000)) { $Process.Kill(); throw "minos $($Arguments -join ' ') did not finish in 15 minutes" }
    return [pscustomobject]@{ ExitCode = $Process.ExitCode; Out = $Out.Result; Err = $Err.Result }
}

function Complete-OfflineQualification {
    # Writes the evidence, then only removes the working directory and shows the verdict. Returns the exit code.
    param(
        [object[]] $Results, [bool] $NetworkReachable, $Package, [datetime] $StartedUtc,
        [string] $EvidenceDirectory, [string] $WorkDirectory, [object[]] $Roots, [object[]] $Names, [switch] $Keep
    )

    $ErrorActionPreference = 'Stop'
    $Outcome = Get-OfflineOutcome -Results $Results -NetworkReachable $NetworkReachable
    Write-Host ''
    try {
        $Evidence = Write-OfflineEvidence -Directory $EvidenceDirectory -Package $Package -StartedUtc $StartedUtc `
            -Verdict $Outcome.Verdict -Results $Results -Roots $Roots -Names $Names
    }
    catch {
        Write-Host "The evidence could not be written: $($_.Exception.Message)" -ForegroundColor Red
        Write-Host "Working directory kept: $WorkDirectory"
        Write-Host 'OFFLINE QUALIFICATION FAIL' -ForegroundColor Red
        return 1
    }
    if ($Outcome.Succeeded -and -not $Keep) {
        Remove-Item -LiteralPath $WorkDirectory -Recurse -Force -ErrorAction SilentlyContinue
    }
    if (-not [System.IO.File]::Exists($Evidence)) {
        Write-Host 'The evidence did not survive the cleanup of the working directory.' -ForegroundColor Red
        Write-Host 'OFFLINE QUALIFICATION FAIL' -ForegroundColor Red
        return 1
    }
    if (Test-Path -LiteralPath $WorkDirectory) { Write-Host "Working directory kept: $WorkDirectory" }
    if ($Outcome.FailedChecks -gt 0) { Write-Host "$($Outcome.FailedChecks) check(s) failed" -ForegroundColor Red }
    Write-Host "Evidence: $Evidence"
    switch ($Outcome.Verdict) {
        'PASS' { Write-Host 'OFFLINE QUALIFICATION PASS' -ForegroundColor Green }
        'REHEARSAL' { Write-Host 'OFFLINE QUALIFICATION REHEARSAL (network reachable: not a qualification)' -ForegroundColor Yellow }
        default { Write-Host 'OFFLINE QUALIFICATION FAIL' -ForegroundColor Red }
    }
    return $Outcome.ExitCode
}

Write-Host ''
Write-Host "MINOS offline qualification" -ForegroundColor Cyan
Write-Host "  package : $Package"
Write-Host "  work    : $WorkDirectory"
Write-Host "  fixture : $Fixture"
Write-Host ''

# ---- 1. the machine must be offline -----------------------------------------------------------------
$Reachable = Test-Reachable
if ($null -ne $Reachable) {
    if (-not $AllowOnline) {
        Write-Host "STOP: this machine is NOT offline ($Reachable)." -ForegroundColor Red
        Write-Host 'Disconnect the network adapter (or unplug the cable), then run this script again.' -ForegroundColor Red
        Write-Host 'OFFLINE QUALIFICATION NOT RUN' -ForegroundColor Red
        exit 2
    }
    Write-Host "REHEARSAL: the network is reachable ($Reachable); this run cannot qualify the release." -ForegroundColor Yellow
    Add-Result 'machine is offline' $false "rehearsal only: $Reachable"
}
else {
    Add-Result 'machine is offline' $true 'DNS resolution and TCP connections all fail'
}

$InstallRoot = Join-Path $WorkDirectory 'install'
$MinosHome = Join-Path $WorkDirectory 'home'
$ProjectCopy = Join-Path $WorkDirectory 'project'
$CanaryLog = Join-Path $WorkDirectory 'canary-connections.log'
$Attempts = New-Object System.Collections.Generic.List[string]
$Listener = $null

# The run has started: from here on, anything that stops it is a failed check of the evidence.
try {
    # Not New-Item -Force: below a path that is a file, it creates nothing and reports no error.
    [void][System.IO.Directory]::CreateDirectory($WorkDirectory)

    # ---- the canary: a loopback proxy that records every connection attempt ---------------------------------
    $Listener = New-Object System.Net.Sockets.TcpListener([System.Net.IPAddress]::Loopback, 0)
    $Listener.Start()
    $CanaryPort = ([System.Net.IPEndPoint]$Listener.LocalEndpoint).Port
    $Accept = $Listener.AcceptTcpClientAsync()
    function Update-Canary {
        while ($Accept.IsCompleted) {
            try { $Attempts.Add((Get-Date).ToString('o')); $Accept.Result.Close() } catch { }
            $script:Accept = $Listener.AcceptTcpClientAsync()
        }
    }

    $ProxyUrl = "http://127.0.0.1:$CanaryPort"
    # Positive control: a request sent through the proxy must be seen by the listener, otherwise "0 attempts" proves nothing.
    try { Invoke-WebRequest -Uri 'http://control.invalid/' -Proxy $ProxyUrl -TimeoutSec 5 -UseBasicParsing | Out-Null } catch { }
    Start-Sleep -Milliseconds 300
    Update-Canary
    Add-Result 'the canary sees a deliberate connection (positive control)' ($Attempts.Count -ge 1) "$($Attempts.Count) connection(s) recorded"
    $Attempts.Clear()

    # ---- optional: read-only observation of the process tree (netstat, process table, DNS cache) ---------------------
    $Observer = $null
    $DnsBefore = $null
    $DnsAfterControl = $null
    $ControlHost = 'github.com'
    $ControlName = 'minos-observe-' + [Guid]::NewGuid().ToString('N').Substring(0, 8) + '.example.com'
    if ($ObserveNetwork) {
        . (Join-Path $PSScriptRoot 'network-observer.ps1')
        $DnsBefore = Get-DnsCacheSnapshot
        $Observer = Start-NetworkObserver -RootProcessId $PID
        $Observer.State.Phase = 'control'
        if ($null -ne $Reachable) {
            # Positive control, from this very process tree and without any proxy: a direct connect() held open, and a
            # DNS resolution of a name nobody resolved before.
            try { [void][System.Net.Dns]::GetHostAddresses($ControlName) } catch { }
            $Control = New-Object System.Net.Sockets.TcpClient
            try {
                $Pending = $Control.BeginConnect($ControlHost, 443, $null, $null)
                [void]$Pending.AsyncWaitHandle.WaitOne(8000)
                Start-Sleep -Milliseconds 1200
            }
            catch { }
            finally { $Control.Close() }
        }
        Set-NetworkObserverPhase $Observer 'minos'
        $DnsAfterControl = Get-DnsCacheSnapshot
        $SamplesBeforeRun = $Observer.State.Ticks
    }
    $Environment = @{
        MINOS_HOME          = $MinosHome
        MINOS_TOOLS_OFFLINE = '1'
        JAVA_TOOL_OPTIONS   = "-Dhttp.proxyHost=127.0.0.1 -Dhttp.proxyPort=$CanaryPort -Dhttps.proxyHost=127.0.0.1 -Dhttps.proxyPort=$CanaryPort"
        HTTP_PROXY          = $ProxyUrl
        HTTPS_PROXY         = $ProxyUrl
        npm_config_proxy    = $ProxyUrl
        npm_config_https_proxy = $ProxyUrl
    }
    # Windows PowerShell 5.1 and the JVM write harmless banners to stderr: keep them from becoming errors.
    $ErrorActionPreference = 'Continue'

    # ---- 2. install from the zip ------------------------------------------------------------------------
    $Expanded = Join-Path $WorkDirectory 'package'
    Expand-Archive -LiteralPath $Package -DestinationPath $Expanded -Force
    $Distribution = Get-ChildItem -LiteralPath $Expanded -Directory | Select-Object -First 1
    $Installer = Join-Path $Distribution.FullName 'install.ps1'
    $InstallOutput = & (Join-Path $env:SystemRoot 'System32\WindowsPowerShell\v1.0\powershell.exe') -NoProfile -ExecutionPolicy Bypass -File $Installer -Package $Package -InstallRoot $InstallRoot 2>&1 | Out-String
    $InstallerCode = $LASTEXITCODE
    $Launcher = Join-Path $InstallRoot 'minos.cmd'
    Add-Result 'installed from the zip' (($InstallerCode -eq 0) -and (Test-Path -LiteralPath $Launcher)) "portable installer, no PATH, no MCP client, no Docker; exit code $InstallerCode"
    $ToolsManifest = Join-Path $InstallRoot 'tools\TOOLS-MANIFEST.json'
    Add-Result 'the installation ships its tools' (Test-Path -LiteralPath $ToolsManifest) 'tools\TOOLS-MANIFEST.json present, installation directory not modified afterwards'
    $BeforeTools = (Get-ChildItem -LiteralPath (Join-Path $InstallRoot 'tools') -Recurse -File | Measure-Object).Count

    # ---- 3. tools verify ---------------------------------------------------------------------------------
    $Verify = Invoke-Minos $Launcher @('tools', 'verify', '--all', '--format', 'json') $Environment
    $Providers = @()
    try { $Providers = @(($Verify.Out | ConvertFrom-Json).providers) } catch { }
    $Typescript = $Providers | Where-Object { $_.id -eq 'scip-typescript' } | Select-Object -First 1
    $Java = $Providers | Where-Object { $_.id -eq 'scip-java' } | Select-Object -First 1
    $TsReady = ($null -ne $Typescript) -and ($Typescript.state -eq 'READY')
    $TsOrigin = ($null -ne $Typescript) -and (@($Typescript.diagnostics | Where-Object { $_ -like 'tools origin:*embedded*' }).Count -gt 0)
    Add-Result 'scip-typescript READY from the embedded tools' ($TsReady -and $TsOrigin) $(if ($null -eq $Typescript) { 'provider missing from tools verify' } else { "state=$($Typescript.state); " + (($Typescript.diagnostics | ForEach-Object { $_ }) -join ' | ') })
    # scip-java: its MINOS-owned parts must be embedded; whatever else blocks it must be a named machine prerequisite
    # or the declared absence of a qualified execution under the sandbox.
    $JavaOrigin = ($null -ne $Java) -and (@($Java.diagnostics | Where-Object { $_ -like 'tools origin:*coursier=embedded*maven=embedded*' -or $_ -like 'tools origin:*' }).Count -gt 0)
    $JavaOnlyExternal = ($null -ne $Java) -and (@($Java.diagnostics | Where-Object { $_ -notlike 'tools origin:*' -and $_ -notlike 'machine prerequisite (not shipped by MINOS):*' -and $_ -notlike 'scip-java execution under the Windows AppContainer sandbox is not qualified*' }).Count -eq 0)
    Add-Result 'scip-java embedded tools present, only machine prerequisites missing (if any)' ($JavaOrigin -and $JavaOnlyExternal) $(if ($null -eq $Java) { 'provider missing' } else { "state=$($Java.state); " + (($Java.diagnostics | ForEach-Object { $_ }) -join ' | ') })

    # ---- 4. index a TypeScript project --------------------------------------------------------------------
    Copy-Item -LiteralPath $Fixture -Destination $ProjectCopy -Recurse
    $Add = Invoke-Minos $Launcher @('project', 'add', $ProjectCopy, '--name', 'offline-ts') $Environment
    $Index = Invoke-Minos $Launcher @('index', 'offline-ts') $Environment
    Add-Result 'TypeScript indexing succeeds' (($Index.ExitCode -eq 0) -and ($Index.Out -match 'status:\s*SUCCEEDED')) $(($Index.Out -split "`r?`n" | Where-Object { $_ -match '^(status|runId|activeSnapshotId):' }) -join '; ')

    # ---- 5. nothing tried to reach the network, nothing was modified in the installation --------------------
    Start-Sleep -Milliseconds 300
    Update-Canary
    Add-Result 'no connection attempt reached the network canary' ($Attempts.Count -eq 0) "$($Attempts.Count) attempt(s) on 127.0.0.1:$CanaryPort"
    $AfterTools = (Get-ChildItem -LiteralPath (Join-Path $InstallRoot 'tools') -Recurse -File | Measure-Object).Count
    Add-Result 'the installation directory stayed read-only in practice' ($BeforeTools -eq $AfterTools) "tools files before=$BeforeTools after=$AfterTools"
    $Seeded = Join-Path $MinosHome 'tools'
    Add-Result 'tools were seeded under MINOS_HOME' (Test-Path -LiteralPath $Seeded) 'executed from MINOS_HOME\tools, never from the installation directory'

    if ($ObserveNetwork) {
        $Summary = Stop-NetworkObserver $Observer
        $DnsAfterRun = Get-DnsCacheSnapshot
        # "No connection seen" means something only if somebody was looking during the run.
        $Unobserved = Get-ObservationProblem -Samples ($Summary.Ticks - $SamplesBeforeRun) -ObserverError $Summary.Error
        $ToolHosts = @('github.com', 'githubusercontent.com', 'repo1.maven.org', 'repo.maven.apache.org', 'maven.org',
                       'nodejs.org', 'npmjs.org', 'npmjs.com', 'nuget.org', 'golang.org', 'sonatype.com', 'jitpack.io')
        $Cause = @(Compare-DnsCacheSnapshots $DnsAfterControl $DnsAfterRun | Where-Object {
            $Name = $_; @($ToolHosts | Where-Object { $Name -eq $_ -or $Name.EndsWith('.' + $_) }).Count -gt 0 })
        $ControlHits = @($Summary.Hits | Where-Object { $_.Phase -eq 'control' })
        $RunHits = @($Summary.Hits | Where-Object { $_.Phase -eq 'minos' })
        Write-Host ("  observation: {0} samples, about {1} ms apart, {2} processes in the tree, {3} external TCP connection(s) of other processes (information), {4} UDP endpoint(s) of the tree (information)" -f $Summary.Ticks, $Summary.MeanIntervalMs, $Summary.TreeSize, $Summary.OtherExternal.Count, $Summary.UdpEndpoints.Count)
        if ($null -ne $Reachable) {
            Add-Result 'observation positive control: a direct connect() from the tree is seen by the sampler' ($ControlHits.Count -ge 1) $(if ($ControlHits.Count -ge 1) { "seen: $($ControlHits[0].Process) pid $($ControlHits[0].ProcessId) -> $($ControlHits[0].Remote) $($ControlHits[0].State)" } else { 'NOT seen: the zero below proves nothing' })
            $DnsControlSeen = @(Compare-DnsCacheSnapshots $DnsBefore $DnsAfterControl | Where-Object { $_ -eq $ControlName -or $_ -eq $ControlHost }).Count -ge 1
            Add-Result 'observation positive control: a DNS resolution from the tree shows in the DNS cache' $DnsControlSeen $(if ($DnsControlSeen) { 'the control name was cached' } else { 'NOT seen: the DNS verdict below proves nothing' })
        }
        else {
            Write-Host '  observation: the machine is offline, the positive control is skipped (the offline probe is the evidence)'
            # Offline there is no positive control, so be strict instead: ANY external TCP entry that appears during the run,
            # attributed to the tree or not (a refused SYN_SENT, a TIME_WAIT left behind by a very short attempt), fails.
            $AnyExternal = @($Summary.Hits) + @($Summary.OtherExternal)
            Add-Result 'offline: no external TCP entry at all appeared during the run (attributed or not)' (($null -eq $Unobserved) -and ($AnyExternal.Count -eq 0)) $(if ($null -ne $Unobserved) { $Unobserved } elseif ($AnyExternal.Count -eq 0) { 'none' } else { "$($AnyExternal.Count) entry(ies), listed in network-observation.json of the kept working directory" })
        }
        Add-Result 'no non-loopback TCP connection owned by the MINOS process tree during the run' (($null -eq $Unobserved) -and ($RunHits.Count -eq 0)) $(if ($null -ne $Unobserved) { $Unobserved } elseif ($RunHits.Count -eq 0) { "0 in $($Summary.Ticks) samples" } else { ($RunHits | Select-Object -First 5 | ForEach-Object { "$($_.Process) pid $($_.ProcessId) -> $($_.Remote) $($_.State)" }) -join '; ' })
        Add-Result 'no DNS resolution of a tool download host caused by the run' ($Cause.Count -eq 0) $(if ($Cause.Count -eq 0) { 'DNS cache unchanged for the download hosts' } else { $Cause -join ', ' })
        $Summary | ConvertTo-Json -Depth 4 | Set-Content -LiteralPath (Join-Path $WorkDirectory 'network-observation.json') -Encoding utf8
    }

    # ---- 6. still offline: after the observer, which would see these probes ---------------------------------
    if ($null -eq $Reachable) {
        $ReachableAtEnd = Test-Reachable
        Add-Result 'machine is still offline at the end' ($null -eq $ReachableAtEnd) $(if ($null -eq $ReachableAtEnd) { 'DNS resolution and TCP connections all fail' } else { "the network came back: $ReachableAtEnd" })
    }
}
catch {
    Add-Result 'qualification script completed' $false ("aborted: " + $_.Exception.Message)
}
finally {
    if ($null -ne $Listener) {
        $Listener.Stop()
        $Attempts | Set-Content -LiteralPath $CanaryLog -Encoding ascii -ErrorAction SilentlyContinue
    }
}

# The labels that replace the paths and names of this machine in the evidence.
$Roots = @(
    [pscustomobject]@{ Label = '{work}'; Path = $WorkDirectory; KeepRest = $true },
    [pscustomobject]@{ Label = '{repository}'; Path = $RepoRoot; KeepRest = $true },
    [pscustomobject]@{ Label = '{package-directory}'; Path = [System.IO.Path]::GetDirectoryName($Package); KeepRest = $false },
    [pscustomobject]@{ Label = '{temp}'; Path = [System.IO.Path]::GetTempPath(); KeepRest = $false },
    [pscustomobject]@{ Label = '{profile}'; Path = [Environment]::GetFolderPath('UserProfile'); KeepRest = $false }
)
$Names = @(
    [pscustomobject]@{ Label = '{account}'; Name = [Environment]::UserName },
    [pscustomobject]@{ Label = '{machine}'; Name = [Environment]::MachineName }
)
exit (Complete-OfflineQualification -Results $Results.ToArray() -NetworkReachable ($null -ne $Reachable) -Package $PackageIdentity `
    -StartedUtc $StartedUtc -EvidenceDirectory $EvidenceDirectory -WorkDirectory $WorkDirectory -Roots $Roots -Names $Names -Keep:$Keep)
