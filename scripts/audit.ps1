# Local guardrails for RupeePulse. Exits 0 when every check passes, 1 otherwise.
$ErrorActionPreference = "Stop"
$Root = Split-Path -Parent $PSScriptRoot
Set-Location $Root

$PassCount = 0
$FailCount = 0
$Findings = New-Object System.Collections.Generic.List[string]

function Add-Finding([string]$Text) {
    $script:Findings.Add($Text) | Out-Null
}

function Write-Result([string]$Name, [bool]$Ok, [string]$Detail) {
    if ($Ok) {
        $status = "PASS"
        $color = "Green"
        $script:PassCount++
    } else {
        $status = "FAIL"
        $color = "Red"
        $script:FailCount++
    }
    Write-Host ("{0,-32} " -f $Name) -NoNewline
    if ($env:NO_COLOR) {
        Write-Host ("{0,-6} " -f $status) -NoNewline
    } else {
        Write-Host ("{0,-6} " -f $status) -NoNewline -ForegroundColor $color
    }
    Write-Host $Detail
}

function Test-PermissionGranted([string]$Permission, [string]$ManifestPath) {
    $granted = @()
    foreach ($line in Get-Content -LiteralPath $ManifestPath -Encoding UTF8) {
        if ($line -like "*android.permission.$Permission*" -and $line -notlike '*tools:node="remove"*') {
            $granted += $line.Trim()
        }
    }
    return $granted
}

function Test-MonetaryFloat([string]$RelativePath, [string]$Line) {
    if ($Line -notmatch '(^|[^A-Za-z0-9_])(Double|Float)([^A-Za-z0-9_]|$)|[.]toDouble[(][)]|[.]toFloat[(][)]') {
        return $false
    }
    # 0..1 drawing ratio of two Long cent values. The result is not an amount.
    if ($Line -match 'goalRingFraction|drawing ratio|savedAmountCents[.]toFloat[(][)]') {
        return $false
    }
    # Bitmap longest-edge scale, not money.
    if ($Line -match 'MAX_EDGE[.]toFloat[(][)]|longest[.]toFloat[(][)]') {
        return $false
    }
    if ($RelativePath -like "*ShakeDetector.kt") {
        if ($Line -match '(?i)(^|[^A-Za-z0-9_])(amount|cents|balance|lkr|rupee|budget|price|currency)([^A-Za-z0-9_]|$)') {
            return $true
        }
        return $false
    }
    return $true
}

function Test-PlaceholderComment([string]$Line) {
    $word = '(^|[^A-Za-z0-9_])(TODO|FIXME)([^A-Za-z0-9_]|$)'
    $slash = $Line.IndexOf("//")
    if ($slash -ge 0 -and $Line.Substring($slash + 2) -match $word) {
        return $true
    }
    if (($Line -match '/\*' -or $Line -match '<!--') -and $Line -match $word) {
        return $true
    }
    if ($Line -match '^\s+\*' -and $Line -notmatch '\*/' -and $Line -match $word) {
        return $true
    }
    return $false
}

function Get-RelativePath([string]$FullName) {
    $prefix = $Root.TrimEnd('\', '/')
    if ($FullName.StartsWith($prefix, [System.StringComparison]::OrdinalIgnoreCase)) {
        return $FullName.Substring($prefix.Length).TrimStart('\', '/').Replace('\', '/')
    }
    return $FullName.Replace('\', '/')
}

function Get-TextFiles([string[]]$Extensions) {
    if (-not (Test-Path -LiteralPath "app/src")) {
        return @()
    }
    Get-ChildItem -LiteralPath "app/src" -Recurse -File | Where-Object {
        $Extensions -contains $_.Extension.ToLowerInvariant()
    }
}

function Invoke-PermissionCheck {
    $manifest = "app/src/main/AndroidManifest.xml"
    if (-not (Test-Path -LiteralPath $manifest)) {
        Add-Finding "missing $manifest"
        Write-Result "Network & permissions" $false "manifest not found"
        return
    }
    $problems = @()
    $internetGranted = @(Test-PermissionGranted "INTERNET" $manifest)
    if ($internetGranted.Count -eq 0) {
        $problems += "INTERNET"
        Add-Finding "${manifest}: android.permission.INTERNET must be granted for the daily NTB rate fetch"
    }
    foreach ($name in @("ACCESS_NETWORK_STATE", "READ_SMS", "RECEIVE_SMS")) {
        $granted = @(Test-PermissionGranted $name $manifest)
        if ($granted.Count -gt 0) {
            $problems += $name
            foreach ($line in $granted) {
                Add-Finding "${manifest}: granted android.permission.${name}: $line"
            }
        }
    }
    $body = Get-Content -LiteralPath $manifest -Encoding UTF8 -Raw
    if ($body -match 'android:allowBackup="true"') {
        $problems += "allowBackup"
        Add-Finding "${manifest}: allowBackup must be false"
    }
    if ($body -notmatch 'android:allowBackup="false"') {
        $problems += "allowBackup"
        Add-Finding "${manifest}: allowBackup=`"false`" is missing"
    }
    if ($problems.Count -gt 0) {
        Write-Result "Network & permissions" $false ("permission or backup problem: " + ($problems -join " "))
    } else {
        Write-Result "Network & permissions" $true "allowBackup=false; INTERNET granted; ACCESS_NETWORK_STATE stripped; SMS permissions absent"
    }
}

function Invoke-PureKotlinCheck {
    if (-not (Test-Path -LiteralPath "app/src")) {
        Add-Finding "missing app/src"
        Write-Result "Pure-Kotlin boundary" $false "app/src not found"
        return
    }
    $hits = 0
    $files = @(Get-TextFiles @(".kt", ".kts", ".java"))
    foreach ($file in $files) {
        $rel = Get-RelativePath $file.FullName
        if ($rel -notlike "*/core/parser/*" -and $rel -notlike "*/core/domain/search/*") {
            continue
        }
        $lines = @(Get-Content -LiteralPath $file.FullName -Encoding UTF8)
        for ($n = 0; $n -lt $lines.Count; $n++) {
            if ($lines[$n] -match '^\s*import\s+android(x)?\.') {
                $hits++
                Add-Finding ("{0}:{1}: {2}" -f $rel, ($n + 1), $lines[$n].Trim())
            }
        }
    }
    if ($hits -eq 0) {
        Write-Result "Pure-Kotlin boundary" $true "no android or androidx imports in parser or search"
    } else {
        Write-Result "Pure-Kotlin boundary" $false "$hits forbidden import(s) in parser or search"
    }
}

function Invoke-PrecisionCheck {
    if (-not (Test-Path -LiteralPath "app/src")) {
        Write-Result "Financial precision" $false "app/src not found"
        return
    }
    $hits = 0
    $files = @(Get-TextFiles @(".kt", ".kts", ".java"))
    foreach ($file in $files) {
        $rel = Get-RelativePath $file.FullName
        if ($rel -notlike "*/core/*") {
            continue
        }
        $lines = @(Get-Content -LiteralPath $file.FullName -Encoding UTF8)
        for ($n = 0; $n -lt $lines.Count; $n++) {
            if (Test-MonetaryFloat $rel $lines[$n]) {
                $hits++
                Add-Finding ("{0}:{1}: {2}" -f $rel, ($n + 1), $lines[$n].Trim())
            }
        }
    }
    if ($hits -eq 0) {
        Write-Result "Financial precision" $true "no monetary Double or Float in core/"
    } else {
        Write-Result "Financial precision" $false "$hits monetary Double/Float hit(s) in core/"
    }
}

function Invoke-PlaceholderCheck {
    if (-not (Test-Path -LiteralPath "app/src")) {
        Write-Result "Placeholder comments" $false "app/src not found"
        return
    }
    $hits = 0
    $files = @(Get-TextFiles @(".kt", ".kts", ".java", ".xml", ".json", ".txt", ".md", ".properties", ".pro"))
    foreach ($file in $files) {
        $rel = Get-RelativePath $file.FullName
        $lines = @(Get-Content -LiteralPath $file.FullName -Encoding UTF8)
        for ($n = 0; $n -lt $lines.Count; $n++) {
            if (Test-PlaceholderComment $lines[$n]) {
                $hits++
                Add-Finding ("{0}:{1}: {2}" -f $rel, ($n + 1), $lines[$n].Trim())
            }
        }
    }
    if ($hits -eq 0) {
        Write-Result "Placeholder comments" $true "no TODO or FIXME comments under app/src/"
    } else {
        Write-Result "Placeholder comments" $false "$hits TODO/FIXME comment(s) under app/src/"
    }
}

Write-Host "RupeePulse audit"
Write-Host ""
if ($env:NO_COLOR) {
    Write-Host ("{0,-32} {1,-6} {2}" -f "Check", "Status", "Detail")
} else {
    Write-Host ("{0,-32} {1,-6} {2}" -f "Check", "Status", "Detail") -ForegroundColor DarkGray
}
Write-Host ("{0,-32} {1,-6} {2}" -f "------------------------------", "------", "------")

Invoke-PermissionCheck
Invoke-PureKotlinCheck
Invoke-PrecisionCheck
Invoke-PlaceholderCheck

if ($Findings.Count -gt 0) {
    Write-Host ""
    foreach ($finding in $Findings) {
        if ($env:NO_COLOR) {
            Write-Host $finding
        } else {
            Write-Host $finding -ForegroundColor Red
        }
    }
}

Write-Host ""
Write-Host "$PassCount passed, $FailCount failed"
if ($FailCount -ne 0) {
    exit 1
}
exit 0
