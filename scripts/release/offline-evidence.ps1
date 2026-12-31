# Evidence of the offline installation qualification.
#
# Dot-source this file. It defines functions only and touches neither the network nor the installation, so its rules are
# exercised directly by scripts/release/test-offline-evidence.ps1. Used by qualify-offline-install.ps1.
#
# The evidence may be attached to a public repository: no path of the machine and no account name is written to it.

Set-StrictMode -Version Latest

# The one check that a rehearsal is allowed to fail.
$script:OfflineProbeCheck = 'machine is offline'

function Get-OfflinePackageIdentity {
    <#
    .SYNOPSIS
        Name, version and SHA-256 of the full Windows zip; a file with another name form is refused.
    #>
    param([Parameter(Mandatory = $true)][string] $Path)

    $Name = [System.IO.Path]::GetFileName($Path)
    if ($Name -cnotmatch '^minos-(?<version>[0-9]+\.[0-9]+\.[0-9]+(?:[-+.][0-9A-Za-z.+-]+)?)-windows-x64\.zip$') {
        throw "Not a full MINOS Windows package: '$Name' (expected minos-<version>-windows-x64.zip)."
    }
    $Version = $Matches['version']
    $Sha256 = [System.Security.Cryptography.SHA256]::Create()
    try {
        $Stream = [System.IO.File]::OpenRead($Path)
        try { $Digest = $Sha256.ComputeHash($Stream) }
        finally { $Stream.Dispose() }
    }
    finally { $Sha256.Dispose() }
    return [pscustomobject]@{
        name    = $Name
        version = $Version
        sha256  = [System.BitConverter]::ToString($Digest).Replace('-', '').ToLowerInvariant()
    }
}

function Get-OfflineOutcome {
    <#
    .SYNOPSIS
        Verdict and exit code of a run that has started: PASS 0, FAIL 1, REHEARSAL 3, or 1 when another check failed.
    .DESCRIPTION
        Code 2 (not run) belongs to the script: such a run writes no evidence. The offline probe alone proves nothing, so
        a run that checked nothing else has failed.
    #>
    param(
        [Parameter(Mandatory = $true)][AllowEmptyCollection()][object[]] $Results,
        [Parameter(Mandatory = $true)][bool] $NetworkReachable
    )

    $Others = @($Results | Where-Object { $_.Check -ne $script:OfflineProbeCheck })
    # Online the probe fails by construction; offline it counts like any other check.
    $Counted = if ($NetworkReachable) { $Others } else { @($Results) }
    $FailedChecks = @($Counted | Where-Object { $_.Result -ne 'PASS' }).Count
    $Succeeded = ($Others.Count -gt 0) -and ($FailedChecks -eq 0)
    if ($NetworkReachable) {
        $Verdict = 'REHEARSAL'
        $ExitCode = if ($Succeeded) { 3 } else { 1 }
    }
    else {
        $Verdict = if ($Succeeded) { 'PASS' } else { 'FAIL' }
        $ExitCode = if ($Succeeded) { 0 } else { 1 }
    }
    return [pscustomobject]@{ Verdict = $Verdict; ExitCode = $ExitCode; Succeeded = $Succeeded; FailedChecks = $FailedChecks }
}

function ConvertTo-PublicDetail {
    <#
    .SYNOPSIS
        Replaces the known roots by their label, any other absolute Windows path by {path}, then the given names.
    .DESCRIPTION
        Case and slash direction do not matter. What follows a root goes with it, unless the root has KeepRest: only the
        folders of the qualification itself hold nothing personal. A path may contain spaces, so everything up to the
        next separator of the message goes: losing the end of a sentence is better than publishing a path. Network shares
        and the drives of Windows seen from WSL are paths too.
    #>
    param(
        [Parameter(Mandatory = $true)][AllowEmptyString()][string] $Text,
        [Parameter(Mandatory = $true)][AllowEmptyCollection()][object[]] $Roots,
        [Parameter(Mandatory = $true)][AllowEmptyCollection()][object[]] $Names
    )

    $Options = [System.Text.RegularExpressions.RegexOptions]'IgnoreCase, CultureInvariant'
    $Known = @($Roots | ForEach-Object { [pscustomobject]@{ Label = $_.Label; KeepRest = [bool]$_.KeepRest; Path = ([string]$_.Path).TrimEnd('\', '/') } } |
        Where-Object { $_.Path.Length -gt 2 } | Sort-Object -Property { $_.Path.Length } -Descending)
    $Rest = '[^"|;<>\r\n]*'
    foreach ($Root in $Known) {
        $Segments = @($Root.Path -split '[\\/]+' | ForEach-Object { [regex]::Escape($_) })
        $Tail = if ($Root.KeepRest) { '(?!\w|~\d)' } else { "(?!\w|~\d)(?:[\\/]$Rest)?" }
        $Text = [regex]::Replace($Text, '(?<![A-Za-z0-9])' + ($Segments -join '[\\/]+') + $Tail, $Root.Label, $Options)
    }
    $Text = [regex]::Replace($Text, '(?<![A-Za-z0-9])[A-Za-z]:[\\/]' + $Rest, '{path}', $Options)
    $Text = [regex]::Replace($Text, '(?<![\w}])[\\/]+mnt[\\/]+[a-z](?!\w)(?:[\\/]' + $Rest + ')?', '{path}', $Options)
    # \\server\share, also with its backslashes doubled by JSON; //server/share, but not the host of a URL (file: excepted).
    $Text = [regex]::Replace($Text, '(?<![\w}\\])\\{2,}[^\\/\s"|;<>{]+[\\/]' + $Rest, '{path}', $Options)
    $Text = [regex]::Replace($Text, '(?:(?<![\w}:/\\])|(?<=\bfile:))/{2,}[^\\/\s"|;<>{]+/' + $Rest, '{path}', $Options)
    foreach ($Entry in $Names) {
        if ([string]::IsNullOrWhiteSpace($Entry.Name)) { continue }
        $Text = [regex]::Replace($Text, '(?<!\w)' + [regex]::Escape($Entry.Name) + '(?!\w)', $Entry.Label, $Options)
    }
    return $Text
}

function Resolve-OfflineDirectory {
    <#
    .SYNOPSIS
        Full path of a directory that may not exist yet, relative to the location of the caller, not of the process.
    #>
    [OutputType([string])]
    param([Parameter(Mandatory = $true)][string] $Path)

    return [System.IO.Path]::GetFullPath($ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($Path))
}

function Assert-NewWorkDirectory {
    <#
    .SYNOPSIS
        Refuses a working directory that already exists, whatever it is, even empty, a file or a link.
    .DESCRIPTION
        The directory is deleted with all it holds after a success, and what a previous run left in it could pass for the
        result of this one.
    #>
    param([Parameter(Mandatory = $true)][string] $Path)

    if ($null -ne (Get-Item -LiteralPath $Path -Force -ErrorAction SilentlyContinue)) {
        throw 'The working directory already exists: name a directory that does not exist yet.'
    }
}

function Get-ObservationProblem {
    <#
    .SYNOPSIS
        Why an observation proves nothing: no sample during the run, or an error of the sampler. $null when it holds.
    #>
    param([Parameter(Mandatory = $true)][int] $Samples, [AllowNull()][AllowEmptyString()][string] $ObserverError)

    if (-not [string]::IsNullOrEmpty($ObserverError)) { return "not observed, the sampler failed: $ObserverError" }
    if ($Samples -le 0) { return 'not observed: no sample during the run' }
    return $null
}

function Assert-EvidenceSurvives {
    <#
    .SYNOPSIS
        Refuses an evidence directory that the cleanup of the disposable directory would delete.
    #>
    param(
        [Parameter(Mandatory = $true)][string] $EvidenceDirectory,
        [Parameter(Mandatory = $true)][string] $WorkDirectory
    )

    $Separator = [System.IO.Path]::DirectorySeparatorChar
    $Evidence = [System.IO.Path]::GetFullPath($EvidenceDirectory).TrimEnd('\', '/') + $Separator
    $Work = [System.IO.Path]::GetFullPath($WorkDirectory).TrimEnd('\', '/') + $Separator
    if ($Evidence.StartsWith($Work, [System.StringComparison]::OrdinalIgnoreCase)) {
        throw 'The evidence directory is inside the disposable working directory: it would be deleted with it.'
    }
}

function Write-OfflineEvidence {
    <#
    .SYNOPSIS
        Writes one evidence file and returns its path; any failure throws and leaves no partial file.
    .DESCRIPTION
        Written next to its final name, then renamed. An existing file is never replaced. -Suffix is set by tests only.
    #>
    [OutputType([string])]
    param(
        [Parameter(Mandatory = $true)][string] $Directory,
        [Parameter(Mandatory = $true)] $Package,
        [Parameter(Mandatory = $true)][datetime] $StartedUtc,
        [Parameter(Mandatory = $true)][ValidateSet('PASS', 'FAIL', 'REHEARSAL')][string] $Verdict,
        [Parameter(Mandatory = $true)][AllowEmptyCollection()][object[]] $Results,
        [Parameter(Mandatory = $true)][AllowEmptyCollection()][object[]] $Roots,
        [Parameter(Mandatory = $true)][AllowEmptyCollection()][object[]] $Names,
        [string] $Suffix = [guid]::NewGuid().ToString('N').Substring(0, 8)
    )

    $Invariant = [System.Globalization.CultureInfo]::InvariantCulture
    $Checks = @($Results | ForEach-Object {
        [pscustomobject][ordered]@{
            name   = $_.Check
            result = $_.Result
            detail = ConvertTo-PublicDetail -Text ([string]$_.Detail) -Roots $Roots -Names $Names
        }
    })
    $Evidence = [pscustomobject][ordered]@{
        formatVersion = 1
        package       = [pscustomobject][ordered]@{ name = $Package.name; version = $Package.version; sha256 = $Package.sha256 }
        date          = $StartedUtc.ToString("yyyy-MM-dd'T'HH:mm:ss'Z'", $Invariant)
        system        = [pscustomobject][ordered]@{
            windows    = [Environment]::OSVersion.VersionString
            powershell = $PSVersionTable.PSVersion.ToString()
        }
        verdict       = $Verdict
        checks        = $Checks
    }
    $Json = $Evidence | ConvertTo-Json -Depth 5

    [void][System.IO.Directory]::CreateDirectory($Directory)
    $Stamp = $StartedUtc.ToString("yyyyMMdd'T'HHmmss'Z'", $Invariant)
    $Path = Join-Path $Directory "offline-$($Package.version)-$Stamp-$Suffix.json"
    $Temporary = "$Path.$([guid]::NewGuid().ToString('N')).tmp"
    try {
        [System.IO.File]::WriteAllText($Temporary, $Json + "`n", (New-Object System.Text.UTF8Encoding($false)))
        # The two-argument Move fails when the destination exists.
        [System.IO.File]::Move($Temporary, $Path)
    }
    finally {
        if ([System.IO.File]::Exists($Temporary)) { [System.IO.File]::Delete($Temporary) }
    }
    return $Path
}
