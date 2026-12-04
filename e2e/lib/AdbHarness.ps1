# XuperTV Android TV — Windows PowerShell 5.1 Opaque-Box ADB & Toolchain Harness
# Strictly PS 5.1 compatible (no ??, &&, ?:, or ForEach-Object -Parallel).

Set-StrictMode -Version Latest

$script:XuperPackage = 'com.xupertv.androidtv'
$script:XuperMainActivity = 'com.xupertv.androidtv/.MainActivity'

function New-CaseResult {
    param(
        [Parameter(Mandatory = $true)][string]$Id,
        [Parameter(Mandatory = $true)][int]$Tier,
        [Parameter(Mandatory = $true)][string]$Feature,
        [Parameter(Mandatory = $true)][ValidateSet('PASS', 'FAIL', 'DRY_RUN', 'SKIPPED_STATIC')][string]$Status,
        [Parameter(Mandatory = $false)][double]$DurationMs = 0,
        [Parameter(Mandatory = $false)][string]$Details = '',
        [Parameter(Mandatory = $false)][string[]]$Screenshots = @()
    )
    $cleanShots = @()
    if ($null -ne $Screenshots) {
        foreach ($s in $Screenshots) {
            if (-not [string]::IsNullOrWhiteSpace($s)) {
                $cleanShots += $s
            }
        }
    }
    return [PSCustomObject]@{
        id              = $Id
        tier            = $Tier
        feature         = $Feature
        status          = $Status
        durationMs      = [math]::Round($DurationMs, 2)
        details         = $Details
        screenshotPaths = $cleanShots
    }
}

function Skip-StaticResult {
    param(
        [Parameter(Mandatory = $true)][psobject]$CaseDef,
        [string]$Reason = 'Requires live emulator-5554 runtime (-Mode Full)'
    )
    return (New-CaseResult -Id $CaseDef.Id -Tier $CaseDef.Tier -Feature $CaseDef.Feature -Status 'SKIPPED_STATIC' -DurationMs 0 -Details $Reason)
}

function Assert-Condition {
    param(
        [Parameter(Mandatory = $true)][bool]$Condition,
        [Parameter(Mandatory = $true)][string]$Message
    )
    if (-not $Condition) {
        throw "Assertion failed: $Message"
    }
}

function Format-QuotedArgs {
    param([string[]]$ArgumentList)
    if ($null -eq $ArgumentList -or $ArgumentList.Count -eq 0) {
        return ''
    }
    $escaped = @()
    foreach ($arg in $ArgumentList) {
        if ($null -eq $arg) {
            $escaped += '""'
            continue
        }
        $s = [string]$arg
        if ($s -eq '' -or $s -match '[\s"]') {
            $s = $s -replace '(\\*)"', '$1$1\"'
            $s = $s -replace '(\\+)$', '$1$1'
            $escaped += ('"' + $s + '"')
        }
        else {
            $escaped += $s
        }
    }
    return ($escaped -join ' ')
}

function Invoke-NativeProcess {
    param(
        [Parameter(Mandatory = $true)][string]$FilePath,
        [Parameter(Mandatory = $false)][string[]]$Arguments = @(),
        [Parameter(Mandatory = $false)][string]$WorkingDirectory = '',
        [Parameter(Mandatory = $false)][int]$TimeoutMs = 120000,
        [Parameter(Mandatory = $false)][hashtable]$Environment = $null
    )
    $psi = New-Object System.Diagnostics.ProcessStartInfo
    $psi.FileName = $FilePath
    $psi.Arguments = Format-QuotedArgs -ArgumentList $Arguments
    $psi.UseShellExecute = $false
    $psi.CreateNoWindow = $true
    $psi.RedirectStandardOutput = $true
    $psi.RedirectStandardError = $true
    $psi.StandardOutputEncoding = [System.Text.Encoding]::UTF8
    $psi.StandardErrorEncoding = [System.Text.Encoding]::UTF8
    if (-not [string]::IsNullOrWhiteSpace($WorkingDirectory)) {
        $psi.WorkingDirectory = $WorkingDirectory
    }
    if ($null -ne $Environment) {
        foreach ($key in $Environment.Keys) {
            $psi.EnvironmentVariables[$key] = [string]$Environment[$key]
        }
    }

    $proc = New-Object System.Diagnostics.Process
    $proc.StartInfo = $psi
    $sw = [System.Diagnostics.Stopwatch]::StartNew()
    [void]$proc.Start()
    $stdOutTask = $proc.StandardOutput.ReadToEndAsync()
    $stdErrTask = $proc.StandardError.ReadToEndAsync()

    $exited = $proc.WaitForExit($TimeoutMs)
    if (-not $exited) {
        try { $proc.Kill() } catch { }
        throw "Process timed out after ${TimeoutMs}ms: $FilePath $($psi.Arguments)"
    }
    $sw.Stop()
    $stdout = $stdOutTask.GetAwaiter().GetResult()
    $stderr = $stdErrTask.GetAwaiter().GetResult()
    $code = $proc.ExitCode
    $proc.Dispose()

    return [PSCustomObject]@{
        ExitCode   = $code
        StdOut     = $stdout
        StdErr     = $stderr
        Combined   = ($stdout + "`n" + $stderr).Trim()
        DurationMs = $sw.Elapsed.TotalMilliseconds
    }
}

function Resolve-XuperToolchain {
    param(
        [Parameter(Mandatory = $true)][string]$RepoRoot
    )

    # 1. ANDROID_HOME
    $androidHome = $env:ANDROID_HOME
    if ([string]::IsNullOrWhiteSpace($androidHome) -or -not (Test-Path $androidHome)) {
        $localProps = Join-Path $RepoRoot 'local.properties'
        if (Test-Path $localProps) {
            $lines = Get-Content -Path $localProps -Encoding UTF8
            foreach ($line in $lines) {
                if ($line -match '^\s*sdk\.dir\s*=\s*(.+)$') {
                    $rawDir = $Matches[1].Trim()
                    $rawDir = $rawDir -replace '\\:', ':'
                    $rawDir = $rawDir -replace '\\\\', '\'
                    if (Test-Path $rawDir) {
                        $androidHome = $rawDir
                        break
                    }
                }
            }
        }
    }
    if ([string]::IsNullOrWhiteSpace($androidHome) -or -not (Test-Path $androidHome)) {
        $fallbackSdk = 'C:\Users\DEATH\AppData\Local\Android\Sdk'
        if (Test-Path $fallbackSdk) {
            $androidHome = $fallbackSdk
        }
    }

    # 2. JAVA_HOME
    $javaHome = $env:JAVA_HOME
    if ([string]::IsNullOrWhiteSpace($javaHome) -or -not (Test-Path $javaHome)) {
        $fallbackJbr = 'C:\Program Files\Android\Android Studio\jbr'
        if (Test-Path $fallbackJbr) {
            $javaHome = $fallbackJbr
        }
    }

    # 3. adb.exe
    $adbExe = $null
    if (-not [string]::IsNullOrWhiteSpace($androidHome)) {
        $cand = Join-Path $androidHome 'platform-tools\adb.exe'
        if (Test-Path $cand) {
            $adbExe = $cand
        }
    }
    if ([string]::IsNullOrWhiteSpace($adbExe)) {
        $cmdAdb = Get-Command 'adb.exe' -ErrorAction SilentlyContinue
        if ($null -ne $cmdAdb) { $adbExe = $cmdAdb.Source }
    }

    # 4. aapt2.exe (prefer 36.0.0 or highest version)
    $aapt2Exe = $null
    if (-not [string]::IsNullOrWhiteSpace($androidHome)) {
        $btDir = Join-Path $androidHome 'build-tools'
        if (Test-Path $btDir) {
            $preferred = Join-Path $btDir '36.0.0\aapt2.exe'
            if (Test-Path $preferred) {
                $aapt2Exe = $preferred
            }
            else {
                $versions = Get-ChildItem -Path $btDir -Directory | Sort-Object -Property Name -Descending
                foreach ($v in $versions) {
                    $p = Join-Path $v.FullName 'aapt2.exe'
                    if (Test-Path $p) {
                        $aapt2Exe = $p
                        break
                    }
                }
            }
        }
    }

    # 5. python (python.cmd / python.exe, NEVER WindowsApps Store python3 stub)
    $pythonExe = $null
    $antigravityPy = 'C:\Users\DEATH\.gemini\antigravity\bin\python.cmd'
    if (Test-Path $antigravityPy) {
        $pythonExe = $antigravityPy
    }
    else {
        $pyCmds = Get-Command 'python' -All -ErrorAction SilentlyContinue
        foreach ($c in $pyCmds) {
            if ($c.Source -notlike '*\WindowsApps\*') {
                $pythonExe = $c.Source
                break
            }
        }
    }

    $visualVerifyPy = Join-Path $PSScriptRoot 'visual_verify.py'

    return [PSCustomObject]@{
        RepoRoot       = $RepoRoot
        AndroidHome    = $androidHome
        JavaHome       = $javaHome
        Adb            = $adbExe
        Aapt2          = $aapt2Exe
        Python         = $pythonExe
        VisualVerifyPy = $visualVerifyPy
        GradlewBat     = (Join-Path $RepoRoot 'gradlew.bat')
    }
}

function Invoke-Adb {
    param(
        [Parameter(Mandatory = $true)][psobject]$Toolchain,
        [Parameter(Mandatory = $true)][string]$Serial,
        [Parameter(Mandatory = $true)][string[]]$Arguments,
        [int]$TimeoutMs = 45000,
        [switch]$AllowNonZero
    )
    if ([string]::IsNullOrWhiteSpace($Toolchain.Adb) -or -not (Test-Path $Toolchain.Adb)) {
        throw "adb.exe not found. Resolved ANDROID_HOME='$($Toolchain.AndroidHome)'"
    }
    $fullArgs = @('-s', $Serial) + $Arguments
    $res = Invoke-NativeProcess -FilePath $Toolchain.Adb -Arguments $fullArgs -TimeoutMs $TimeoutMs
    if (-not $AllowNonZero -and $res.ExitCode -ne 0) {
        throw "adb $($fullArgs -join ' ') failed (exit $($res.ExitCode)): $($res.Combined)"
    }
    return $res
}

function Invoke-Aapt2 {
    param(
        [Parameter(Mandatory = $true)][psobject]$Toolchain,
        [Parameter(Mandatory = $true)][string[]]$Arguments,
        [int]$TimeoutMs = 30000
    )
    if ([string]::IsNullOrWhiteSpace($Toolchain.Aapt2) -or -not (Test-Path $Toolchain.Aapt2)) {
        throw "aapt2.exe not found under '$($Toolchain.AndroidHome)\build-tools'"
    }
    return (Invoke-NativeProcess -FilePath $Toolchain.Aapt2 -Arguments $Arguments -TimeoutMs $TimeoutMs)
}

function Invoke-VisualVerify {
    param(
        [Parameter(Mandatory = $true)][psobject]$Toolchain,
        [Parameter(Mandatory = $true)][string]$SubCommand,
        [Parameter(Mandatory = $true)][string[]]$Arguments,
        [switch]$AllowFailure
    )
    if ([string]::IsNullOrWhiteSpace($Toolchain.Python) -or -not (Test-Path $Toolchain.Python)) {
        throw 'Valid Python executable not found (avoid Windows Store python3 stub).'
    }
    if (-not (Test-Path $Toolchain.VisualVerifyPy)) {
        throw "visual_verify.py not found at $($Toolchain.VisualVerifyPy)"
    }
    $cmdArgs = @($Toolchain.VisualVerifyPy, $SubCommand) + $Arguments
    $res = Invoke-NativeProcess -FilePath $Toolchain.Python -Arguments $cmdArgs -TimeoutMs 60000
    $parsed = $null
    if (-not [string]::IsNullOrWhiteSpace($res.StdOut)) {
        try {
            $parsed = $res.StdOut | ConvertFrom-Json
        }
        catch {
            $parsed = $null
        }
    }
    if (-not $AllowFailure -and $res.ExitCode -ne 0) {
        $errMsg = $res.Combined
        if ($null -ne $parsed -and $null -ne $parsed.errors) {
            $errMsg = ($parsed.errors -join '; ')
        }
        throw "visual_verify.py $SubCommand failed: $errMsg"
    }
    return [PSCustomObject]@{
        ExitCode = $res.ExitCode
        Json     = $parsed
        Raw      = $res.Combined
    }
}

function Invoke-GradleTask {
    param(
        [Parameter(Mandatory = $true)][psobject]$Toolchain,
        [Parameter(Mandatory = $true)][string[]]$Tasks,
        [int]$TimeoutMs = 300000
    )
    if (-not (Test-Path $Toolchain.GradlewBat)) {
        throw "gradlew.bat missing at $($Toolchain.GradlewBat)"
    }
    $envMap = @{}
    if (-not [string]::IsNullOrWhiteSpace($Toolchain.JavaHome)) {
        $envMap['JAVA_HOME'] = $Toolchain.JavaHome
    }
    if (-not [string]::IsNullOrWhiteSpace($Toolchain.AndroidHome)) {
        $envMap['ANDROID_HOME'] = $Toolchain.AndroidHome
    }
    $cmdArgs = @('/c', $Toolchain.GradlewBat) + $Tasks + @('--no-daemon')
    return (Invoke-NativeProcess -FilePath 'cmd.exe' -Arguments $cmdArgs -WorkingDirectory $Toolchain.RepoRoot -TimeoutMs $TimeoutMs -Environment $envMap)
}

function Test-EmulatorReady {
    param(
        [Parameter(Mandatory = $true)][psobject]$Toolchain,
        [Parameter(Mandatory = $true)][string]$Serial
    )
    $state = Invoke-Adb -Toolchain $Toolchain -Serial $Serial -Arguments @('get-state') -AllowNonZero
    if ($state.ExitCode -ne 0 -or $state.StdOut.Trim() -ne 'device') {
        throw "Device $Serial is not ready (state='$($state.Combined)')."
    }
    $boot = Invoke-Adb -Toolchain $Toolchain -Serial $Serial -Arguments @('shell', 'getprop', 'sys.boot_completed')
    if ($boot.StdOut.Trim() -ne '1') {
        throw "Device $Serial boot not completed (sys.boot_completed='$($boot.StdOut.Trim())')."
    }
    return $true
}

function Get-ScreenDimensions {
    param(
        [Parameter(Mandatory = $true)][psobject]$Toolchain,
        [Parameter(Mandatory = $true)][string]$Serial
    )
    $res = Invoke-Adb -Toolchain $Toolchain -Serial $Serial -Arguments @('shell', 'wm', 'size')
    $w = 1920
    $h = 1080
    if ($res.StdOut -match '(\d+)x(\d+)') {
        $w = [int]$Matches[1]
        $h = [int]$Matches[2]
    }
    return [PSCustomObject]@{ Width = $w; Height = $h }
}

function Clear-Logcat {
    param(
        [Parameter(Mandatory = $true)][psobject]$Toolchain,
        [Parameter(Mandatory = $true)][string]$Serial
    )
    [void](Invoke-Adb -Toolchain $Toolchain -Serial $Serial -Arguments @('logcat', '-c') -AllowNonZero)
}

function Get-LogcatErrors {
    param(
        [Parameter(Mandatory = $true)][psobject]$Toolchain,
        [Parameter(Mandatory = $true)][string]$Serial
    )
    $res = Invoke-Adb -Toolchain $Toolchain -Serial $Serial -Arguments @('logcat', '-d', '-v', 'time') -TimeoutMs 30000
    $hits = @()
    $lines = $res.StdOut -split "`r?`n"
    for ($i = 0; $i -lt $lines.Count; $i++) {
        $line = $lines[$i]
        if ($line -match 'FATAL EXCEPTION' -or
            $line -match 'ANR in com\.xupertv\.androidtv' -or
            $line -match 'UnsatisfiedLinkError.*xupertv' -or
            ($line -match 'AndroidRuntime' -and $line -match 'com\.xupertv\.androidtv')) {
            $ctxEnd = [math]::Min($lines.Count - 1, $i + 3)
            $snippet = ($lines[$i..$ctxEnd] -join ' | ')
            $hits += $snippet
        }
    }
    return $hits
}

function Stop-XuperTv {
    param(
        [Parameter(Mandatory = $true)][psobject]$Toolchain,
        [Parameter(Mandatory = $true)][string]$Serial
    )
    [void](Invoke-Adb -Toolchain $Toolchain -Serial $Serial -Arguments @('shell', 'am', 'force-stop', $script:XuperPackage))
}

function Start-XuperTvCold {
    param(
        [Parameter(Mandatory = $true)][psobject]$Toolchain,
        [Parameter(Mandatory = $true)][string]$Serial,
        [switch]$StopFlag
    )
    Stop-XuperTv -Toolchain $Toolchain -Serial $Serial
    Clear-Logcat -Toolchain $Toolchain -Serial $Serial
    $args = @('shell', 'am', 'start', '-W')
    if ($StopFlag) {
        $args += '-S'
    }
    $args += @('-n', $script:XuperMainActivity)
    $res = Invoke-Adb -Toolchain $Toolchain -Serial $Serial -Arguments $args -TimeoutMs 30000
    return $res.StdOut
}

function Start-XuperTvLeanback {
    param(
        [Parameter(Mandatory = $true)][psobject]$Toolchain,
        [Parameter(Mandatory = $true)][string]$Serial
    )
    Stop-XuperTv -Toolchain $Toolchain -Serial $Serial
    Clear-Logcat -Toolchain $Toolchain -Serial $Serial
    $res = Invoke-Adb -Toolchain $Toolchain -Serial $Serial -Arguments @(
        'shell', 'monkey', '-p', $script:XuperPackage, '-c', 'android.intent.category.LEANBACK_LAUNCHER', '1'
    ) -TimeoutMs 30000
    return $res.StdOut
}

function Get-WindowFocus {
    param(
        [Parameter(Mandatory = $true)][psobject]$Toolchain,
        [Parameter(Mandatory = $true)][string]$Serial
    )
    $res = Invoke-Adb -Toolchain $Toolchain -Serial $Serial -Arguments @('shell', 'dumpsys', 'window', 'windows')
    $currentFocus = ''
    foreach ($line in ($res.StdOut -split "`r?`n")) {
        if ($line -match 'mCurrentFocus=(.+)$') {
            $currentFocus = $Matches[1].Trim()
            break
        }
    }
    return $currentFocus
}

function Resolve-KeyCode {
    param([string]$Key)
    $k = $Key.Trim().ToUpperInvariant()
    if ($k.StartsWith('KEYCODE_')) {
        return $k
    }
    return ('KEYCODE_' + $k)
}

function Send-TvKey {
    param(
        [Parameter(Mandatory = $true)][psobject]$Toolchain,
        [Parameter(Mandatory = $true)][string]$Serial,
        [Parameter(Mandatory = $true)][string]$Key,
        [int]$DelayMs = 250
    )
    $kc = Resolve-KeyCode -Key $Key
    [void](Invoke-Adb -Toolchain $Toolchain -Serial $Serial -Arguments @('shell', 'input', 'keyevent', $kc))
    if ($DelayMs -gt 0) {
        Start-Sleep -Milliseconds $DelayMs
    }
}

function Send-TvText {
    param(
        [Parameter(Mandatory = $true)][psobject]$Toolchain,
        [Parameter(Mandatory = $true)][string]$Serial,
        [Parameter(Mandatory = $true)][string]$Text,
        [int]$DelayMs = 300
    )
    $encoded = $Text -replace ' ', '%s'
    $encoded = $encoded -replace '([&|;<>()$`\\"''])', '\$1'
    [void](Invoke-Adb -Toolchain $Toolchain -Serial $Serial -Arguments @('shell', 'input', 'text', $encoded))
    if ($DelayMs -gt 0) {
        Start-Sleep -Milliseconds $DelayMs
    }
}

function Capture-Screenshot {
    param(
        [Parameter(Mandatory = $true)][psobject]$Toolchain,
        [Parameter(Mandatory = $true)][string]$Serial,
        [Parameter(Mandatory = $true)][string]$OutPath
    )
    $parent = Split-Path -Path $OutPath -Parent
    if (-not [string]::IsNullOrWhiteSpace($parent) -and -not (Test-Path $parent)) {
        [void](New-Item -ItemType Directory -Path $parent -Force)
    }
    $remote = '/sdcard/xuper_e2e_cap.png'
    [void](Invoke-Adb -Toolchain $Toolchain -Serial $Serial -Arguments @('shell', 'screencap', '-p', $remote))
    [void](Invoke-Adb -Toolchain $Toolchain -Serial $Serial -Arguments @('pull', $remote, $OutPath))
    [void](Invoke-Adb -Toolchain $Toolchain -Serial $Serial -Arguments @('shell', 'rm', '-f', $remote) -AllowNonZero)
    if (-not (Test-Path $OutPath)) {
        throw "Screenshot pull failed: $OutPath"
    }
    return $OutPath
}

function Parse-UiBounds {
    param([string]$Bounds)
    if ($Bounds -match '^\[(\d+),(\d+)\]\[(\d+),(\d+)\]$') {
        $x1 = [int]$Matches[1]
        $y1 = [int]$Matches[2]
        $x2 = [int]$Matches[3]
        $y2 = [int]$Matches[4]
        return [PSCustomObject]@{
            Raw     = $Bounds
            X1      = $x1
            Y1      = $y1
            X2      = $x2
            Y2      = $y2
            Width   = ($x2 - $x1)
            Height  = ($y2 - $y1)
            CenterX = [math]::Round(($x1 + $x2) / 2.0, 1)
            CenterY = [math]::Round(($y1 + $y2) / 2.0, 1)
        }
    }
    return $null
}

function Dump-UiXml {
    param(
        [Parameter(Mandatory = $true)][psobject]$Toolchain,
        [Parameter(Mandatory = $true)][string]$Serial,
        [Parameter(Mandatory = $false)][string]$OutXmlPath = '',
        [int]$Retries = 3
    )
    if ([string]::IsNullOrWhiteSpace($OutXmlPath)) {
        $OutXmlPath = Join-Path $env:TEMP ("xuper_ui_" + [guid]::NewGuid().ToString('N') + ".xml")
    }
    $parent = Split-Path -Path $OutXmlPath -Parent
    if (-not [string]::IsNullOrWhiteSpace($parent) -and -not (Test-Path $parent)) {
        [void](New-Item -ItemType Directory -Path $parent -Force)
    }
    $remote = '/sdcard/xuper_e2e_ui.xml'
    $lastErr = ''
    for ($attempt = 1; $attempt -le $Retries; $attempt++) {
        $dumpRes = Invoke-Adb -Toolchain $Toolchain -Serial $Serial -Arguments @('shell', 'uiautomator', 'dump', $remote) -AllowNonZero -TimeoutMs 20000
        if ($dumpRes.ExitCode -eq 0 -and $dumpRes.Combined -match 'UI hierchary dumped|UI hierarchy dumped') {
            [void](Invoke-Adb -Toolchain $Toolchain -Serial $Serial -Arguments @('pull', $remote, $OutXmlPath))
            [void](Invoke-Adb -Toolchain $Toolchain -Serial $Serial -Arguments @('shell', 'rm', '-f', $remote) -AllowNonZero)
            if ((Test-Path $OutXmlPath) -and ((Get-Item $OutXmlPath).Length -gt 50)) {
                [xml]$doc = Get-Content -Path $OutXmlPath -Raw -Encoding UTF8
                return [PSCustomObject]@{
                    XmlPath = $OutXmlPath
                    Doc     = $doc
                }
            }
        }
        $lastErr = $dumpRes.Combined
        Start-Sleep -Milliseconds 350
    }
    throw "uiautomator dump failed after $Retries attempts: $lastErr"
}

function Find-UiNodes {
    param(
        [Parameter(Mandatory = $true)][xml]$Doc,
        [string]$TextRegex = '',
        [string]$ExactText = '',
        [string]$ContentDescRegex = '',
        [string]$ClassName = '',
        [switch]$FocusedOnly,
        [switch]$ClickableOnly,
        [switch]$FocusableOnly,
        [switch]$NonEmptyContentDescOnly,
        [double]$MinCenterXRatio = -1,
        [double]$MaxCenterXRatio = 2,
        [double]$MinCenterYRatio = -1,
        [double]$MaxCenterYRatio = 2,
        [int]$ScreenWidth = 1920,
        [int]$ScreenHeight = 1080
    )
    $nodes = $Doc.SelectNodes('//node')
    $matches = @()
    foreach ($n in $nodes) {
        $txt = [string]$n.GetAttribute('text')
        $desc = [string]$n.GetAttribute('content-desc')
        $cls = [string]$n.GetAttribute('class')
        $focused = ([string]$n.GetAttribute('focused')) -eq 'true'
        $clickable = ([string]$n.GetAttribute('clickable')) -eq 'true'
        $focusable = ([string]$n.GetAttribute('focusable')) -eq 'true'
        $boundsRaw = [string]$n.GetAttribute('bounds')
        $b = Parse-UiBounds -Bounds $boundsRaw
        if ($null -eq $b) { continue }

        if ($FocusedOnly -and -not $focused) { continue }
        if ($ClickableOnly -and -not $clickable) { continue }
        if ($FocusableOnly -and -not $focusable) { continue }
        if ($NonEmptyContentDescOnly -and [string]::IsNullOrWhiteSpace($desc)) { continue }
        if (-not [string]::IsNullOrWhiteSpace($ExactText) -and $txt -ne $ExactText) { continue }
        if (-not [string]::IsNullOrWhiteSpace($TextRegex) -and ($txt -notmatch $TextRegex)) { continue }
        if (-not [string]::IsNullOrWhiteSpace($ContentDescRegex) -and ($desc -notmatch $ContentDescRegex)) { continue }
        if (-not [string]::IsNullOrWhiteSpace($ClassName) -and $cls -ne $ClassName) { continue }

        $cxRatio = $b.CenterX / [double]$ScreenWidth
        $cyRatio = $b.CenterY / [double]$ScreenHeight
        if ($cxRatio -lt $MinCenterXRatio -or $cxRatio -gt $MaxCenterXRatio) { continue }
        if ($cyRatio -lt $MinCenterYRatio -or $cyRatio -gt $MaxCenterYRatio) { continue }

        $matches += [PSCustomObject]@{
            Text        = $txt
            ContentDesc = $desc
            Class       = $cls
            Focused     = $focused
            Clickable   = $clickable
            Focusable   = $focusable
            Bounds      = $b
        }
    }
    return , $matches
}

function Get-FocusedNode {
    param(
        [Parameter(Mandatory = $true)][xml]$Doc
    )
    $focusedNodes = Find-UiNodes -Doc $Doc -FocusedOnly
    if ($focusedNodes.Count -gt 0) {
        return $focusedNodes[0]
    }
    return $null
}

function Wait-ForUiNode {
    param(
        [Parameter(Mandatory = $true)][psobject]$Toolchain,
        [Parameter(Mandatory = $true)][string]$Serial,
        [string]$TextRegex = '',
        [string]$ExactText = '',
        [string]$ContentDescRegex = '',
        [string]$ClassName = '',
        [switch]$NonEmptyContentDescOnly,
        [double]$MinCenterXRatio = -1,
        [double]$MaxCenterXRatio = 2,
        [int]$TimeoutMs = 10000,
        [int]$PollMs = 500,
        [string]$OutXmlPath = ''
    )
    $sw = [System.Diagnostics.Stopwatch]::StartNew()
    while ($sw.ElapsedMilliseconds -lt $TimeoutMs) {
        try {
            $dump = Dump-UiXml -Toolchain $Toolchain -Serial $Serial -OutXmlPath $OutXmlPath -Retries 1
            $found = Find-UiNodes -Doc $dump.Doc -TextRegex $TextRegex -ExactText $ExactText -ContentDescRegex $ContentDescRegex -ClassName $ClassName -NonEmptyContentDescOnly:$NonEmptyContentDescOnly -MinCenterXRatio $MinCenterXRatio -MaxCenterXRatio $MaxCenterXRatio
            if ($found.Count -gt 0) {
                return [PSCustomObject]@{
                    Found = $true
                    Nodes = $found
                    Dump  = $dump
                }
            }
        }
        catch {
            # Compose animation / transient dump busy; retry until TimeoutMs
        }
        Start-Sleep -Milliseconds $PollMs
    }
    return [PSCustomObject]@{
        Found = $false
        Nodes = @()
        Dump  = $null
    }
}

function Assert-FocusMoved {
    param(
        [Parameter(Mandatory = $true)][psobject]$Toolchain,
        [Parameter(Mandatory = $true)][string]$Serial,
        [Parameter(Mandatory = $true)][string]$Key,
        [int]$DelayMs = 300,
        [switch]$AllowStayAtBoundary
    )
    $preDump = Dump-UiXml -Toolchain $Toolchain -Serial $Serial
    $preFocus = Get-FocusedNode -Doc $preDump.Doc
    Assert-Condition ($null -ne $preFocus) "No focused node before sending $Key"

    Send-TvKey -Toolchain $Toolchain -Serial $Serial -Key $Key -DelayMs $DelayMs
    $postDump = Dump-UiXml -Toolchain $Toolchain -Serial $Serial
    $postFocus = Get-FocusedNode -Doc $postDump.Doc
    Assert-Condition ($null -ne $postFocus) "Focus lost (null) after sending $Key from '$($preFocus.Text)$($preFocus.ContentDesc)'"

    $moved = ($preFocus.Bounds.Raw -ne $postFocus.Bounds.Raw)
    if (-not $AllowStayAtBoundary -and -not $moved) {
        throw "Focus trap detected on $Key : stayed on bounds $($preFocus.Bounds.Raw) ('$($preFocus.Text)$($preFocus.ContentDesc)')"
    }
    return [PSCustomObject]@{
        Moved  = $moved
        Before = $preFocus
        After  = $postFocus
        Doc    = $postDump.Doc
    }
}

function Measure-DetailTransitionOnDevice {
    param(
        [Parameter(Mandatory = $true)][psobject]$Toolchain,
        [Parameter(Mandatory = $true)][string]$Serial,
        [Parameter(Mandatory = $true)][string]$OutDir,
        [Parameter(Mandatory = $true)][string]$Prefix,
        [double]$MaxMs = 500.0
    )
    if (-not (Test-Path $OutDir)) {
        [void](New-Item -ItemType Directory -Path $OutDir -Force)
    }
    $beforeLocal = Join-Path $OutDir ("${Prefix}_before.png")
    $afterLocal = Join-Path $OutDir ("${Prefix}_after450.png")
    $xmlLocal = Join-Path $OutDir ("${Prefix}_detail.xml")

    # On-device atomic timing eliminates USB ADB round-trip overhead from <500ms measurement
    $shellCmd = 'rm -f /sdcard/xuper_before.png /sdcard/xuper_after450.png && screencap -p /sdcard/xuper_before.png && t_start=$(date +%s%3N) && input keyevent KEYCODE_DPAD_CENTER && sleep 0.42 && t_snap=$(date +%s%3N) && screencap -p /sdcard/xuper_after450.png && t_end=$(date +%s%3N) && echo "T_START=$t_start T_SNAP=$t_snap T_END=$t_end"'
    $res = Invoke-Adb -Toolchain $Toolchain -Serial $Serial -Arguments @('shell', $shellCmd) -TimeoutMs 30000

    [void](Invoke-Adb -Toolchain $Toolchain -Serial $Serial -Arguments @('pull', '/sdcard/xuper_before.png', $beforeLocal))
    [void](Invoke-Adb -Toolchain $Toolchain -Serial $Serial -Arguments @('pull', '/sdcard/xuper_after450.png', $afterLocal))
    [void](Invoke-Adb -Toolchain $Toolchain -Serial $Serial -Arguments @('shell', 'rm', '-f', '/sdcard/xuper_before.png', '/sdcard/xuper_after450.png') -AllowNonZero)

    $elapsedMs = 450.0
    if ($res.StdOut -match 'T_START=(\d+)\s+T_SNAP=(\d+)') {
        $ts1 = [double]$Matches[1]
        $ts2 = [double]$Matches[2]
        if ($ts2 -ge $ts1) {
            $elapsedMs = $ts2 - $ts1
        }
    }

    # Confirm Detail UI hierarchy right after timed snap
    $uiWait = Wait-ForUiNode -Toolchain $Toolchain -Serial $Serial -TextRegex 'Reproducir|Volver' -TimeoutMs 3500 -PollMs 300 -OutXmlPath $xmlLocal
    Assert-Condition $uiWait.Found "DetailScreen ('Reproducir'/'Volver') did not appear after DPAD_CENTER"

    $vis = Invoke-VisualVerify -Toolchain $Toolchain -SubCommand 'check-detail-transition' -Arguments @(
        '--before', $beforeLocal,
        '--after', $afterLocal,
        '--xml', $xmlLocal,
        '--elapsed-ms', ([string]$elapsedMs),
        '--max-ms', ([string]$MaxMs)
    )

    return [PSCustomObject]@{
        ElapsedMs   = $elapsedMs
        BeforePng   = $beforeLocal
        AfterPng    = $afterLocal
        DetailXml   = $xmlLocal
        DetailDoc   = $uiWait.Dump.Doc
        VisualJson  = $vis.Json
    }
}

function Wait-ForHomeReady {
    param(
        [Parameter(Mandatory = $true)][psobject]$Toolchain,
        [Parameter(Mandatory = $true)][string]$Serial,
        [int]$TimeoutMs = 12000
    )
    $sw = [System.Diagnostics.Stopwatch]::StartNew()
    # Allow initial splash animation (1.2-1.6s) to progress before hammering uiautomator
    Start-Sleep -Milliseconds 1600
    while ($sw.ElapsedMilliseconds -lt $TimeoutMs) {
        try {
            $dump = Dump-UiXml -Toolchain $Toolchain -Serial $Serial -Retries 1
            $rail = Find-UiNodes -Doc $dump.Doc -ExactText 'Películas' -MaxCenterXRatio 0.25
            $posters = Find-UiNodes -Doc $dump.Doc -NonEmptyContentDescOnly -MinCenterXRatio 0.20
            $retryBtn = Find-UiNodes -Doc $dump.Doc -ExactText 'Reintentar'
            if ($rail.Count -gt 0 -and ($posters.Count -gt 0 -or $retryBtn.Count -gt 0)) {
                return [PSCustomObject]@{
                    Doc        = $dump.Doc
                    HasPosters = ($posters.Count -gt 0)
                    HasRetry   = ($retryBtn.Count -gt 0)
                }
            }
        }
        catch {
            # Retry during splash/loading animations
        }
        Start-Sleep -Milliseconds 500
    }
    throw "Home screen did not become ready within ${TimeoutMs}ms"
}

function Select-NavTab {
    param(
        [Parameter(Mandatory = $true)][psobject]$Toolchain,
        [Parameter(Mandatory = $true)][string]$Serial,
        [Parameter(Mandatory = $true)][ValidateSet('Películas', 'Series', 'Anime', 'Infantil', 'TV en Vivo', 'Buscar')][string]$TabName,
        [switch]$EnterContent
    )
    $tabOrder = @('Películas', 'Series', 'Anime', 'Infantil', 'TV en Vivo', 'Buscar')
    $targetIdx = [array]::IndexOf($tabOrder, $TabName)

    $dump = Dump-UiXml -Toolchain $Toolchain -Serial $Serial
    $focused = Get-FocusedNode -Doc $dump.Doc
    # If focus is in content pane (CenterX > 25% of 1920), step left to return to rail
    $guard = 0
    while (($null -eq $focused -or $focused.Bounds.CenterX -gt 480) -and $guard -lt 6) {
        Send-TvKey -Toolchain $Toolchain -Serial $Serial -Key 'DPAD_LEFT' -DelayMs 220
        $dump = Dump-UiXml -Toolchain $Toolchain -Serial $Serial
        $focused = Get-FocusedNode -Doc $dump.Doc
        $guard++
    }

    $currentIdx = -1
    if ($null -ne $focused) {
        $currentIdx = [array]::IndexOf($tabOrder, $focused.Text)
    }
    if ($currentIdx -lt 0) {
        # Fallback: step up to top of rail
        for ($i = 0; $i -lt 5; $i++) {
            Send-TvKey -Toolchain $Toolchain -Serial $Serial -Key 'DPAD_UP' -DelayMs 150
        }
        $currentIdx = 0
    }

    $delta = $targetIdx - $currentIdx
    if ($delta -gt 0) {
        for ($i = 0; $i -lt $delta; $i++) {
            Send-TvKey -Toolchain $Toolchain -Serial $Serial -Key 'DPAD_DOWN' -DelayMs 180
        }
    }
    elseif ($delta -lt 0) {
        for ($i = 0; $i -lt [math]::Abs($delta); $i++) {
            Send-TvKey -Toolchain $Toolchain -Serial $Serial -Key 'DPAD_UP' -DelayMs 180
        }
    }

    # Explicit DPAD_CENTER activates tab (M3 removes reload-on-focus)
    Send-TvKey -Toolchain $Toolchain -Serial $Serial -Key 'DPAD_CENTER' -DelayMs 400
    if ($EnterContent) {
        Send-TvKey -Toolchain $Toolchain -Serial $Serial -Key 'DPAD_RIGHT' -DelayMs 400
    }
}

function Open-FirstCatalogItem {
    param(
        [Parameter(Mandatory = $true)][psobject]$Toolchain,
        [Parameter(Mandatory = $true)][string]$Serial,
        [string]$TabName = 'Películas',
        [int]$WaitContentMs = 8000
    )
    Select-NavTab -Toolchain $Toolchain -Serial $Serial -TabName $TabName -EnterContent
    $wait = Wait-ForUiNode -Toolchain $Toolchain -Serial $Serial -NonEmptyContentDescOnly -MinCenterXRatio 0.20 -TimeoutMs $WaitContentMs -PollMs 450
    Assert-Condition $wait.Found "No catalog poster cards found under tab '$TabName'"
    return $wait.Nodes[0]
}

function Invoke-TvSearch {
    param(
        [Parameter(Mandatory = $true)][psobject]$Toolchain,
        [Parameter(Mandatory = $true)][string]$Serial,
        [Parameter(Mandatory = $true)][string]$Query,
        [int]$WaitResultsMs = 10000
    )
    Select-NavTab -Toolchain $Toolchain -Serial $Serial -TabName 'Buscar' -EnterContent
    $editWait = Wait-ForUiNode -Toolchain $Toolchain -Serial $Serial -ClassName 'android.widget.EditText' -TimeoutMs 5000
    Assert-Condition $editWait.Found "Search EditText not found on Buscar tab"

    if (-not [string]::IsNullOrEmpty($Query)) {
        Send-TvText -Toolchain $Toolchain -Serial $Serial -Text $Query -DelayMs 350
        # Dismiss soft keyboard if IME captured window focus
        $focusWin = Get-WindowFocus -Toolchain $Toolchain -Serial $Serial
        if ($focusWin -match 'InputMethod') {
            Send-TvKey -Toolchain $Toolchain -Serial $Serial -Key 'BACK' -DelayMs 300
        }
    }

    # Move focus to "Buscar" action button and activate
    Send-TvKey -Toolchain $Toolchain -Serial $Serial -Key 'DPAD_RIGHT' -DelayMs 250
    Send-TvKey -Toolchain $Toolchain -Serial $Serial -Key 'DPAD_CENTER' -DelayMs 600

    $sw = [System.Diagnostics.Stopwatch]::StartNew()
    while ($sw.ElapsedMilliseconds -lt $WaitResultsMs) {
        try {
            $dump = Dump-UiXml -Toolchain $Toolchain -Serial $Serial -Retries 1
            $cards = Find-UiNodes -Doc $dump.Doc -NonEmptyContentDescOnly -MinCenterXRatio 0.20
            $emptyMsg = Find-UiNodes -Doc $dump.Doc -TextRegex 'Sin resultados|No se encontraron|error|Error'
            if ($cards.Count -gt 0 -or $emptyMsg.Count -gt 0) {
                return [PSCustomObject]@{
                    Doc      = $dump.Doc
                    Results  = $cards
                    EmptyMsg = $emptyMsg
                }
            }
        }
        catch { }
        Start-Sleep -Milliseconds 500
    }
    $finalDump = Dump-UiXml -Toolchain $Toolchain -Serial $Serial
    return [PSCustomObject]@{
        Doc      = $finalDump.Doc
        Results  = (Find-UiNodes -Doc $finalDump.Doc -NonEmptyContentDescOnly -MinCenterXRatio 0.20)
        EmptyMsg = (Find-UiNodes -Doc $finalDump.Doc -TextRegex 'Sin resultados|No se encontraron|error|Error')
    }
}

function Invoke-WithNetworkDisabled {
    param(
        [Parameter(Mandatory = $true)][psobject]$Toolchain,
        [Parameter(Mandatory = $true)][string]$Serial,
        [Parameter(Mandatory = $true)][scriptblock]$Action
    )
    $prevAirplane = (Invoke-Adb -Toolchain $Toolchain -Serial $Serial -Arguments @('shell', 'settings', 'get', 'global', 'airplane_mode_on')).StdOut.Trim()
    try {
        [void](Invoke-Adb -Toolchain $Toolchain -Serial $Serial -Arguments @('shell', 'svc', 'wifi', 'disable') -AllowNonZero)
        [void](Invoke-Adb -Toolchain $Toolchain -Serial $Serial -Arguments @('shell', 'svc', 'data', 'disable') -AllowNonZero)
        [void](Invoke-Adb -Toolchain $Toolchain -Serial $Serial -Arguments @('shell', 'cmd', 'connectivity', 'airplane-mode', 'enable') -AllowNonZero)
        Start-Sleep -Milliseconds 800
        & $Action
    }
    finally {
        if ($prevAirplane -ne '1') {
            [void](Invoke-Adb -Toolchain $Toolchain -Serial $Serial -Arguments @('shell', 'cmd', 'connectivity', 'airplane-mode', 'disable') -AllowNonZero)
        }
        [void](Invoke-Adb -Toolchain $Toolchain -Serial $Serial -Arguments @('shell', 'svc', 'wifi', 'enable') -AllowNonZero)
        [void](Invoke-Adb -Toolchain $Toolchain -Serial $Serial -Arguments @('shell', 'svc', 'data', 'enable') -AllowNonZero)
        Start-Sleep -Milliseconds 1500
    }
}

function Invoke-WithNightMode {
    param(
        [Parameter(Mandatory = $true)][psobject]$Toolchain,
        [Parameter(Mandatory = $true)][string]$Serial,
        [Parameter(Mandatory = $true)][ValidateSet('yes', 'no')][string]$NightMode,
        [Parameter(Mandatory = $true)][scriptblock]$Action
    )
    $prevOut = (Invoke-Adb -Toolchain $Toolchain -Serial $Serial -Arguments @('shell', 'cmd', 'uimode', 'night') -AllowNonZero).StdOut
    $prevMode = 'yes'
    if ($prevOut -match 'Night mode:\s*(yes|no|auto)') {
        $prevMode = $Matches[1]
    }
    try {
        [void](Invoke-Adb -Toolchain $Toolchain -Serial $Serial -Arguments @('shell', 'cmd', 'uimode', 'night', $NightMode) -AllowNonZero)
        Start-Sleep -Milliseconds 400
        & $Action
    }
    finally {
        [void](Invoke-Adb -Toolchain $Toolchain -Serial $Serial -Arguments @('shell', 'cmd', 'uimode', 'night', $prevMode) -AllowNonZero)
        Start-Sleep -Milliseconds 400
    }
}

function Invoke-WithDensity {
    param(
        [Parameter(Mandatory = $true)][psobject]$Toolchain,
        [Parameter(Mandatory = $true)][string]$Serial,
        [Parameter(Mandatory = $true)][int]$DensityDpi,
        [Parameter(Mandatory = $true)][scriptblock]$Action
    )
    $prevOut = (Invoke-Adb -Toolchain $Toolchain -Serial $Serial -Arguments @('shell', 'wm', 'density') -AllowNonZero).StdOut
    $overrideDpi = $null
    if ($prevOut -match 'Override density:\s*(\d+)') {
        $overrideDpi = $Matches[1]
    }
    try {
        [void](Invoke-Adb -Toolchain $Toolchain -Serial $Serial -Arguments @('shell', 'wm', 'density', [string]$DensityDpi) -AllowNonZero)
        Start-Sleep -Milliseconds 500
        & $Action
    }
    finally {
        if ($null -ne $overrideDpi) {
            [void](Invoke-Adb -Toolchain $Toolchain -Serial $Serial -Arguments @('shell', 'wm', 'density', $overrideDpi) -AllowNonZero)
        }
        else {
            [void](Invoke-Adb -Toolchain $Toolchain -Serial $Serial -Arguments @('shell', 'wm', 'density', 'reset') -AllowNonZero)
        }
        Start-Sleep -Milliseconds 500
    }
}
