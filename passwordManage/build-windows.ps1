param(
    [string]$Version = "1.3.0",
    [switch]$PerUser
)

$ErrorActionPreference = "Stop"
$root = (Resolve-Path $PSScriptRoot).Path
$target = Join-Path $root "target"
$release = Join-Path $root "release"
$resourceDirName = [Text.Encoding]::Unicode.GetString([Convert]::FromBase64String("RI2Qbg=="))
$appName = [Text.Encoding]::Unicode.GetString([Convert]::FromBase64String("71NMjEaMhHbGWwF4oXsGdOVdd1E="))
$resourceDir = Join-Path $root $resourceDirName
$jarName = "password-manager-$Version.jar"

function Remove-InsideWorkspace {
    param([string]$RelativePath)

    $fullPath = Join-Path $root $RelativePath
    if (Test-Path -LiteralPath $fullPath) {
        $resolved = (Resolve-Path -LiteralPath $fullPath).Path
        if (-not ($resolved.StartsWith($root + [IO.Path]::DirectorySeparatorChar))) {
            throw "Refusing to delete outside workspace: $resolved"
        }
        Remove-Item -LiteralPath $resolved -Recurse -Force
    }
}

function New-InstallerResourceDirectory {
    param(
        [string]$DisplayName
    )

    Remove-InsideWorkspace "target/installer-resources"
    Remove-InsideWorkspace "target/jpackage-resource-source"

    $resourcesDir = Join-Path $target "installer-resources"
    $extractDir = Join-Path $target "jpackage-resource-source"
    New-Item -ItemType Directory -Force $resourcesDir | Out-Null

    $jpackagePath = (Get-Command jpackage).Source
    $jpackageHome = Split-Path (Split-Path $jpackagePath -Parent) -Parent
    $jmodPath = Join-Path $jpackageHome "jmods/jdk.jpackage.jmod"
    $jmodExe = Join-Path $jpackageHome "bin/jmod.exe"
    if (-not (Test-Path -LiteralPath $jmodPath) -or -not (Test-Path -LiteralPath $jmodExe)) {
        throw "jdk.jpackage.jmod was not found in $jpackageHome."
    }

    & $jmodExe extract --dir $extractDir $jmodPath
    if ($LASTEXITCODE -ne 0) {
        throw "Failed to extract jdk.jpackage resources."
    }

    $defaultResources = Join-Path $extractDir "classes/jdk/jpackage/internal/resources"
    $mainWxsPath = Join-Path $defaultResources "main.wxs"
    if (-not (Test-Path -LiteralPath $mainWxsPath)) {
        throw "Default jpackage main.wxs was not found."
    }

    $mainWxs = [IO.File]::ReadAllText($mainWxsPath)
    $appNameToken = 'Name="$(var.JpAppName)"'
    if (-not $mainWxs.Contains($appNameToken)) {
        throw "Default jpackage main.wxs does not contain the expected application name."
    }
    $mainWxs = $mainWxs.Replace($appNameToken, 'Name="' + $DisplayName + '"')

    $productLanguageToken = '<?define JpProductLanguage=1033 ?>'
    if (-not $mainWxs.Contains($productLanguageToken)) {
        throw "Default jpackage main.wxs does not contain the expected product language."
    }
    $mainWxs = $mainWxs.Replace($productLanguageToken, '<?define JpProductLanguage=2052 ?>')

    $mediaToken = '<Media Id="1" Cabinet="Data.cab" EmbedCab="yes" />'
    if (-not $mainWxs.Contains($mediaToken)) {
        throw "Default jpackage main.wxs does not contain the expected media entry."
    }
    $mainWxs = $mainWxs.Replace(
        $mediaToken,
        $mediaToken + "`r`n    <Property Id=`"MSIRESTARTMANAGERCONTROL`" Value=`"Disable`" />" +
        "`r`n    <Property Id=`"MSIDISABLERMRESTART`" Value=`"1`" />"
    )

    $mainWxs = [regex]::Replace(
        $mainWxs,
        '\s*<CustomAction Id="JpFindRelatedProducts" BinaryKey="JpCaDll" DllEntry="FindRelatedProductsEx" />',
        ''
    )
    $mainWxs = $mainWxs.Replace(
        '<Custom Action="JpFindRelatedProducts" After="FindRelatedProducts"/>',
        ''
    )
    $mainWxs = $mainWxs.Replace('After="JpFindRelatedProducts"', 'After="FindRelatedProducts"')
    if ($mainWxs.Contains('JpFindRelatedProducts')) {
        throw "Failed to remove jpackage's custom FindRelatedProducts action."
    }

    $uiSequencePattern = '<InstallUISequence>\s*</InstallUISequence>'
    $uiSequenceReplacement = @"
<InstallUISequence>
      <Custom Action="JpCloseRunningApp" Before="FindRelatedProducts">1</Custom>
      <?ifndef JpAllowDowngrades ?>
      <Custom Action="JpDisallowDowngrade" After="FindRelatedProducts">JP_DOWNGRADABLE_FOUND</Custom>
      <?endif?>
      <?ifndef JpAllowUpgrades ?>
      <Custom Action="JpDisallowUpgrade" After="FindRelatedProducts">JP_UPGRADABLE_FOUND</Custom>
      <?endif?>
    </InstallUISequence>
"@
    $mainWxs = [regex]::Replace($mainWxs, $uiSequencePattern, $uiSequenceReplacement)
    if (-not $mainWxs.Contains('JpDisallowDowngrade" After="FindRelatedProducts"')) {
        throw "Failed to add the downgrade check to the installer UI sequence."
    }

    $closeRunningAppAction = @'
    <CustomAction Id="JpCloseRunningApp" Script="vbscript" Execute="immediate" Return="ignore">
      <![CDATA[
Dim shell, taskkill
Set shell = CreateObject("WScript.Shell")
taskkill = shell.ExpandEnvironmentStrings("%SystemRoot%\System32\taskkill.exe")
shell.Run """" & taskkill & """ /F /T /IM KwonderPasswordManager.exe", 0, True
Set shell = Nothing
]]>
    </CustomAction>
'@
    $mainWxs = $mainWxs.Replace('    <UIRef Id="JpUI"/>',
        $closeRunningAppAction + "`r`n`r`n    <UIRef Id=`"JpUI`"/>")
    $mainWxs = $mainWxs.Replace('      <RemoveExistingProducts Before="CostInitialize"/>',
        "      <Custom Action=""JpCloseRunningApp"" After=""JpDisallowDowngrade"" />`r`n" +
        '      <RemoveExistingProducts Before="CostInitialize"/>')
    if (-not $mainWxs.Contains('JpCloseRunningApp')) {
        throw "Failed to add the close-running-app action to the installer."
    }
    if (-not $mainWxs.Contains('MSIRESTARTMANAGERCONTROL')) {
        throw "Failed to disable the Restart Manager files-in-use prompt."
    }

    $wxlPath = Join-Path $defaultResources "MsiInstallerStrings_zh_CN.wxl"
    if (-not (Test-Path -LiteralPath $wxlPath)) {
        throw "Default jpackage zh_CN installer strings were not found."
    }
    $wxl = [IO.File]::ReadAllText($wxlPath)
    $message = [Text.Encoding]::UTF8.GetString(
        [Convert]::FromBase64String("5qOA5rWL5Yiw5bey5a6J6KOF55u45ZCM5oiW5pu06auY54mI5pys55qEIFtQcm9kdWN0TmFtZV3vvIjlronoo4XljIXniYjmnKwgW1Byb2R1Y3RWZXJzaW9uXe+8ieOAguWuieijheW3suWPlua2iO+8jOivt+WFiOWNuOi9veeOsOacieeJiOacrOaIluS9v+eUqOabtOmrmOeJiOacrOeahOWuieijheWMheOAgg==")
    )
    $updatedWxl = [regex]::Replace(
        $wxl,
        '<String Id="DowngradeErrorMessage">.*?</String>',
        '<String Id="DowngradeErrorMessage">' + $message + '</String>'
    )
    if ($updatedWxl -eq $wxl) {
        throw "Failed to customize the downgrade message."
    }

    $productCode = '{' + [Guid]::NewGuid().ToString().ToUpperInvariant() + '}'
    $overrides = @"
<?xml version="1.0" encoding="utf-8"?>
<?undef JpProductCode?>
<?define JpProductCode="$productCode"?>
<?undef JpAllowDowngrades?>
<?ifndef JpAllowUpgrades?>
<?define JpAllowUpgrades="yes"?>
<?endif?>
<Include/>
"@

    $postMsiSource = Join-Path $root "packaging/installer-resources/KwonderPasswordManager-post-msi.wsf"
    if (-not (Test-Path -LiteralPath $postMsiSource)) {
        throw "Installer post-MSI resource was not found."
    }

    $utf8NoBom = New-Object System.Text.UTF8Encoding($false)
    $utf8Bom = New-Object System.Text.UTF8Encoding($true)
    [IO.File]::WriteAllText((Join-Path $resourcesDir "main.wxs"), $mainWxs, $utf8NoBom)
    [IO.File]::WriteAllText((Join-Path $resourcesDir "MsiInstallerStrings_zh_CN.wxl"), $updatedWxl, $utf8NoBom)
    [IO.File]::WriteAllText((Join-Path $resourcesDir "overrides.wxi"), $overrides, $utf8NoBom)
    [IO.File]::WriteAllText(
        (Join-Path $resourcesDir "KwonderPasswordManager-post-msi.wsf"),
        [IO.File]::ReadAllText($postMsiSource),
        $utf8Bom
    )

    Write-Host "Installer ProductCode: $productCode"
    return $resourcesDir
}

if (-not (Get-Command mvn -ErrorAction SilentlyContinue)) {
    throw "Maven is required to build the application."
}
if (-not (Get-Command jpackage -ErrorAction SilentlyContinue)) {
    throw "JDK 21 or newer is required (jpackage was not found)."
}

& mvn -f (Join-Path $root "pom.xml") clean package -DskipTests
if ($LASTEXITCODE -ne 0) {
    throw "Maven build failed."
}

Remove-InsideWorkspace "target/jlink-runtime"
Remove-InsideWorkspace "target/package-input"
Remove-InsideWorkspace "release/app-image/KwonderPasswordManager"

$runtimeDir = Join-Path $target "jlink-runtime"
$packageInput = Join-Path $target "package-input"
New-Item -ItemType Directory -Force $packageInput | Out-Null
Copy-Item (Join-Path $target $jarName) (Join-Path $packageInput $jarName) -Force

& jlink --add-modules java.base,java.desktop,java.sql,java.management,jdk.crypto.ec `
    --strip-debug --no-header-files --no-man-pages --compress zip-6 `
    --output $runtimeDir
if ($LASTEXITCODE -ne 0) {
    throw "jlink failed."
}

$installerResources = New-InstallerResourceDirectory -DisplayName $appName

$wixTools = Join-Path $root "tools/wix314/tools"
if (-not (Test-Path (Join-Path $wixTools "light.exe"))) {
    $wixPackage = Join-Path $target "wix314.1.zip"
    & curl.exe -L "https://api.nuget.org/v3-flatcontainer/wix/3.14.1/wix.3.14.1.nupkg" `
        -o $wixPackage
    if ($LASTEXITCODE -ne 0) {
        throw "Failed to download portable WiX."
    }
    Expand-Archive -LiteralPath $wixPackage -DestinationPath (Join-Path $target "wix314") -Force
    $wixTools = Join-Path $target "wix314/tools"
}

$oldPath = $env:Path
$env:Path = "$wixTools;$oldPath"
try {
    & jpackage --type app-image --name KwonderPasswordManager `
        --input $packageInput `
        --main-jar $jarName `
        --main-class com.kwonder.PasswordManagerV2 `
        --runtime-image $runtimeDir `
        --icon (Join-Path $resourceDir "logo.ico") `
        --dest (Join-Path $release "app-image") `
        --app-version $Version --vendor Kwonder `
        --java-options "-Dfile.encoding=UTF-8"
    if ($LASTEXITCODE -ne 0) {
        throw "jpackage app-image failed."
    }

    $installerOptions = @(
        "--type", "exe",
        "--app-image", (Join-Path $release "app-image/KwonderPasswordManager"),
        "--dest", (Join-Path $release "installer"),
        "--name", "KwonderPasswordManager",
        "--app-version", $Version,
        "--vendor", "Kwonder",
        "--description", $appName,
        "--win-upgrade-uuid", "1a07fca8-cfce-3eb3-8d86-2e1f60f6a317",
        "--icon", (Join-Path $resourceDir "logo.ico"),
        "--resource-dir", $installerResources,
        "--win-dir-chooser",
        "--win-shortcut",
        "--win-menu",
        "--win-menu-group", $appName
    )
    if ($PerUser) {
        $installerOptions += "--win-per-user-install"
    }

    & jpackage @installerOptions
    if ($LASTEXITCODE -ne 0) {
        throw "jpackage installer failed."
    }
}
finally {
    $env:Path = $oldPath
}

$suffix = if ($PerUser) { "-peruser" } else { "" }
$installer = Join-Path $release "installer/KwonderPasswordManager-$Version.exe"
$finalInstaller = Join-Path $release ("installer/kwonder-password-manager" + $suffix + "-" + $Version + ".exe")
if (Test-Path -LiteralPath $finalInstaller) {
    Remove-Item -LiteralPath $finalInstaller -Force
}
Rename-Item -LiteralPath $installer -NewName (Split-Path $finalInstaller -Leaf)

$size = [Math]::Round((Get-Item -LiteralPath $finalInstaller).Length / 1MB, 2)
$hash = (Get-FileHash -LiteralPath $finalInstaller -Algorithm SHA256).Hash
Write-Host "Installer: $finalInstaller"
Write-Host "Size: $size MB"
Write-Host "SHA256: $hash"
