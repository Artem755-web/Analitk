$ErrorActionPreference = "Stop"

$ProjectRoot = Split-Path -Parent $PSScriptRoot
$StaticRoot = Join-Path $ProjectRoot "src/main/resources/static"
$FontsDirectory = Join-Path $StaticRoot "fonts"
$CssDirectory = Join-Path $StaticRoot "css"
$FontsCssPath = Join-Path $CssDirectory "fonts.css"

New-Item -ItemType Directory -Force -Path $FontsDirectory, $CssDirectory | Out-Null

$GoogleFontsCssUrl = "https://fonts.googleapis.com/css2?family=DM+Sans:wght@400;500;600;700&family=Manrope:wght@400;500;600;700;800&display=swap"
$Headers = @{
    "User-Agent" = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
}

Write-Host "Downloading font CSS from Google Fonts..."
$Response = Invoke-WebRequest -Uri $GoogleFontsCssUrl -Headers $Headers -UseBasicParsing
$FontCss = [string]$Response.Content

$Matches = [regex]::Matches($FontCss, 'url\((https://fonts\.gstatic\.com/[^)]+)\)')
if ($Matches.Count -eq 0) {
    throw "Google Fonts returned no downloadable font files. Check the internet connection and try again."
}

$Downloaded = @{}
foreach ($Match in $Matches) {
    $Url = $Match.Groups[1].Value
    if ($Downloaded.ContainsKey($Url)) { continue }

    $Sha256 = [System.Security.Cryptography.SHA256]::Create()
    try {
        $HashBytes = $Sha256.ComputeHash([System.Text.Encoding]::UTF8.GetBytes($Url))
    } finally {
        $Sha256.Dispose()
    }
    $Hash = ([System.BitConverter]::ToString($HashBytes)).Replace("-", "").Substring(0, 16).ToLowerInvariant()
    $FileName = "google-font-$Hash.woff2"
    $Destination = Join-Path $FontsDirectory $FileName

    if (-not (Test-Path $Destination)) {
        Write-Host "Downloading $FileName"
        Invoke-WebRequest -Uri $Url -OutFile $Destination -UseBasicParsing
    }

    $Downloaded[$Url] = $FileName
    $FontCss = $FontCss.Replace("url($Url)", "url('/fonts/$FileName')")
}

if ($FontCss -match 'https://fonts\.gstatic\.com') {
    throw "Some external font URLs could not be localized. No external font requests should remain."
}

[System.IO.File]::WriteAllText($FontsCssPath, $FontCss, [System.Text.UTF8Encoding]::new($false))

$LicenseFiles = @{
    "DM-Sans-OFL.txt" = "https://raw.githubusercontent.com/google/fonts/main/ofl/dmsans/OFL.txt"
    "Manrope-OFL.txt" = "https://raw.githubusercontent.com/google/fonts/main/ofl/manrope/OFL.txt"
}
foreach ($LicenseName in $LicenseFiles.Keys) {
    $LicensePath = Join-Path $FontsDirectory $LicenseName
    if (-not (Test-Path $LicensePath)) {
        Invoke-WebRequest -Uri $LicenseFiles[$LicenseName] -OutFile $LicensePath -UseBasicParsing
    }
}

Write-Host "Done. Downloaded $($Downloaded.Count) WOFF2 font files into src/main/resources/static/fonts."
Write-Host "No Windows or browser font installation is required."
