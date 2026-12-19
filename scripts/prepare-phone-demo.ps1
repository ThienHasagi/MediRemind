param(
    [string]$DeviceSerial,
    [switch]$BuildOnly
)

$ErrorActionPreference = 'Stop'
$projectDir = Split-Path -Parent $PSScriptRoot
Push-Location $projectDir
try {
    # The two copies use the existing Firestore project; configuration stays ignored by Git.
    $firebaseFile = Join-Path $projectDir 'app/google-services.json'
    if (-not (Test-Path -LiteralPath $firebaseFile)) {
        throw 'Missing app/google-services.json for the demo Firebase project.'
    }
    foreach ($role in @('Parent', 'Child')) {
        $config = Get-Content -LiteralPath $firebaseFile -Raw | ConvertFrom-Json
        $client = @($config.client | Where-Object {
            $_.client_info.android_client_info.package_name -eq 'com.example.mediremind'
        })
        if ($client.Count -ne 1) { throw 'Expected one MediRemind Firebase client.' }
        $client[0].client_info.android_client_info.package_name = 'com.example.mediremind.demo.' + $role.ToLowerInvariant()
        $config.client = @($client[0])
        $sourceDir = Join-Path $projectDir "app/src/demo$role"
        New-Item -ItemType Directory -Path $sourceDir -Force | Out-Null
        $json = $config | ConvertTo-Json -Depth 100
        [System.IO.File]::WriteAllText((Join-Path $sourceDir 'google-services.json'), $json, (New-Object System.Text.UTF8Encoding($false)))
    }

    if (-not $env:JAVA_HOME -and (Test-Path -LiteralPath 'D:/android/jbr/bin/java.exe')) {
        $env:JAVA_HOME = 'D:/android/jbr'
    }
    & .\gradlew.bat :app:assembleDemoParent :app:assembleDemoChild --offline --max-workers=2
    if ($LASTEXITCODE -ne 0) { throw 'Demo APK build failed.' }

    $parentApk = Join-Path $projectDir 'app/build/outputs/apk/demoParent/app-demoParent.apk'
    $childApk = Join-Path $projectDir 'app/build/outputs/apk/demoChild/app-demoChild.apk'
    Write-Host "Parent APK: $parentApk"
    Write-Host "Child APK:  $childApk"
    if ($BuildOnly) { return }

    $sdkLine = Get-Content -LiteralPath (Join-Path $projectDir 'local.properties') |
        Where-Object { $_ -match '^sdk\.dir=' } | Select-Object -First 1
    if (-not $sdkLine) { throw 'Missing sdk.dir in local.properties.' }
    $sdkDir = $sdkLine.Substring('sdk.dir='.Length).Replace('\:', ':').Replace('\\', '\')
    $adb = Join-Path $sdkDir 'platform-tools/adb.exe'
    $deviceList = & $adb devices
    if ($LASTEXITCODE -ne 0) { throw 'Could not list ADB devices.' }
    $phones = @($deviceList | Where-Object { $_ -match '^([^\s]+)\s+device\s*$' } |
        ForEach-Object { ($_.Trim() -split '\s+')[0] } |
        Where-Object { $_ -notlike 'emulator-*' })
    if ($DeviceSerial) {
        if ($DeviceSerial -notin $phones) { throw "Phone $DeviceSerial is not connected and authorized." }
    } elseif ($phones.Count -eq 1) {
        $DeviceSerial = $phones[0]
    } elseif ($phones.Count -eq 0) {
        Write-Host 'APKs are ready. Enable USB debugging, authorize this laptop, and run this script again to install.'
        return
    } else {
        throw 'Multiple phones connected. Run again with -DeviceSerial <serial>.'
    }
    foreach ($apk in @($parentApk, $childApk)) {
        & $adb -s $DeviceSerial install -r $apk
        if ($LASTEXITCODE -ne 0) { throw "Install failed: $apk" }
    }
    & $adb -s $DeviceSerial shell am start -n com.example.mediremind.demo.parent/com.example.mediremind.MainActivity
    if ($LASTEXITCODE -ne 0) { throw 'Could not open the parent demo app.' }
    Write-Host 'Both demo apps are installed. Choose the parent role in the Parent app, then pair the Child app with its code.'
} finally {
    Pop-Location
}
