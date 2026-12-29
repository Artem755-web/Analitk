# Local Google Fonts for Analitik

Analitik uses **DM Sans** and **Manrope** in its existing dashboard design.

The project serves fonts locally from `src/main/resources/static/fonts/`; the browser does not contact Google Fonts after setup. The font files are distributed under the SIL Open Font License (OFL). The downloader also stores the matching license texts beside the font assets.

## One-time setup (Windows)

Open PowerShell in the project root and run:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\Download-WebFonts.ps1
```

This downloads the WOFF2 subsets required for the selected font families and weights, rewrites `static/css/fonts.css` to use local `/fonts/...` paths, and saves the license notices.

**You do not install fonts in Windows or in your browser.** The script only adds web font files to the Analitik project. Run it once on a computer with internet access before building/running the app. If the font files are already present, it skips re-downloading them.

If the script cannot reach Google Fonts, the dashboard still loads with its normal system sans-serif fallback; run the script again when internet access is available.
