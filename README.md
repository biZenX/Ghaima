<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/assets/ghaima-hero-dark.svg">
    <source media="(prefers-color-scheme: light)" srcset="docs/assets/ghaima-hero-light.svg">
    <img alt="Ghaima · غيمة — Material 3 Expressive Weather for Android" src="docs/assets/ghaima-hero-dark.svg" width="100%">
  </picture>
</p>

<p align="center">
  <a href="https://github.com/biZenX/Ghaima/releases/latest">
    <picture>
      <source media="(prefers-color-scheme: dark)" srcset="docs/assets/ghaima-cta-dark.svg">
      <source media="(prefers-color-scheme: light)" srcset="docs/assets/ghaima-cta-light.svg">
      <img alt="Download Ghaima v1.0.0 for Android" src="docs/assets/ghaima-cta-dark.svg" width="680">
    </picture>
  </a>
</p>

<p align="center">
  <a href="https://developer.android.com/"><img alt="Android" src="https://ziadoua.github.io/m3-Markdown-Badges/badges/Android/android2.svg" height="34"></a>
  <a href="https://kotlinlang.org/"><img alt="Kotlin" src="https://ziadoua.github.io/m3-Markdown-Badges/badges/Kotlin/kotlin2.svg" height="34"></a>
  <a href="https://developer.android.com/studio"><img alt="Android Studio" src="https://ziadoua.github.io/m3-Markdown-Badges/badges/AndroidStudio/androidstudio2.svg" height="34"></a>
  <a href="https://github.com/biZenX/Ghaima"><img alt="GitHub" src="https://ziadoua.github.io/m3-Markdown-Badges/badges/Github/github2.svg" height="34"></a>
  <a href="LICENSE"><img alt="MIT License" src="https://ziadoua.github.io/m3-Markdown-Badges/badges/LicenceMIT/licencemit2.svg" height="34"></a>
  <a href="https://t.me/inxjet"><img alt="Telegram" src="https://ziadoua.github.io/m3-Markdown-Badges/badges/Telegram/telegram2.svg" height="34"></a>
  <a href="mailto:abdelrhmanbit@proton.me"><img alt="Contact" src="https://ziadoua.github.io/m3-Markdown-Badges/badges/Mail/mail2.svg" height="34"></a>
</p>

<p align="center">
  <b>غيمة (Ghaima)</b> — Arabic for <i>cloud</i> — is an expressive, physics-driven weather app for Android.<br/>
  Built with <b>Jetpack Compose</b>, <b>Material 3 Expressive</b>, real-time <b>AGSL shaders</b>, and a suite of custom <b>Glance</b> home-screen widgets.
</p>

<br/>

## What makes Ghaima different

<table>
  <tr>
    <td width="50%" valign="top">
      <h3>Material 3 Expressive &amp; 120Hz Motion</h3>
      Organic expressive geometry, spring-driven collapsing hero typography, progressive top/bottom blur, and zero-allocation Canvas loops engineered to stay locked at <b>60/120fps</b>.
    </td>
    <td width="50%" valign="top">
      <h3>Real-Time AGSL Physical Glass</h3>
      Custom <code>RuntimeShader</code> materials on Android 13+: directional bevel speculars, chromatic refraction, metaball rain droplets on glass, micro-crystalline frost lifecycle, and volumetric lightning scatter — with full accessibility overrides.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h3>Live Radar, Wind &amp; ECMWF IFS 0.1°</h3>
      Interactive radar map with wind particle flow, precipitation, clouds, and temperature layers, backed by <b>10 weather providers</b> including Open-Meteo's high-resolution <code>ECMWF IFS HRES 0.1°</code>.
    </td>
    <td width="50%" valign="top">
      <h3>Native Arabic &amp; English (RTL/LTR)</h3>
      First-class bilingual typography bundling <b>IBM Plex Sans Arabic</b> and <b>Google Sans Flex</b>, clean white Arabic copy, scientific units by default, 12-hour clocks, and dedicated Heatwave &amp; Dust Storm alerts.
    </td>
  </tr>
</table>

<br/>

## Home-Screen Widgets

Every widget renders with bundled custom typography, distinct launcher picker previews, and automatic background refresh:

<p align="center">
  <img alt="Ghaima Home-Screen Widgets Showcase" src="docs/assets/ghaima-widgets-strip.svg" width="100%">
</p>

| Widget | Style &amp; Details |
| :--- | :--- |
| **Landmark Glass** | Resolves your governorate from GPS and pairs a progressive Gaussian-blurred telemetry panel with your region's iconic landmark (via **Unsplash API** + smart-filtered **Wikimedia Commons**). |
| **Bento Split** | Two-tone sky/charcoal layout combining current conditions, hourly strip, and a 4-day outlook. |
| **7-Day Glass** | Frosted glass dashboard with sunrise/sunset daylight pill, rain probability badge, and 7 vertical day capsules. |
| **Dot-Matrix OLED** | Pure-black high-density halftone cloud art with 2-hour rain summary and upcoming hourly columns. |
| **ASCII OLED** | Minimalist monospace terminal weather art on true OLED black. |
| **Frosted Glass &amp; Classic** | Translucent frosted pill/card plus resizable classic temperature, hourly, and daily Glance widgets. |

<br/>

## Beyond the Main Screen

- **Essentials Dynamic Island** — Acts as a live provider (`com.sameerasw.island.PROVIDER`) for [Essentials](https://github.com/sameerasw/essentials), pushing compact weather pills, alert peeks, and an expanded weather view.
- **Live Wallpaper &amp; Screensaver** — Bring Ghaima's dynamic sky gradients, stars, rain, and timeline mode directly to your home screen or Dream screensaver.
- **Built-in Weather Simulator** — Long-press the avatar in **Settings → About** to unlock Developer Options and preview Rain, Heavy Rain, Snow, Thunderstorm, Fog, or Time-of-Day live anywhere in the world.

<br/>

## Technical Details

<details>
<summary><b>Forecast &amp; Map Providers (10 sources)</b></summary>
<br/>

API keys stay strictly on-device.

| Source | API Key | Highlights |
| :--- | :---: | :--- |
| **Open-Meteo** | Free (No key) | Default. Supports pinning `ECMWF IFS HRES 0.1°`, `GFS`, `ICON`, `UK Met Office`, and more. |
| **MET Norway (Yr)** | Free (No key) | Nordic &amp; global high-accuracy forecasts. |
| **US National Weather Service** | Free (No key) | Official US forecasts &amp; alerts. |
| **Pirate Weather** | Key | Dark Sky-compatible hyperlocal forecasts. |
| **Tomorrow.io** | Key | Minute-by-minute precipitation &amp; indices. |
| **Visual Crossing** | Key | Global forecast &amp; historical weather. |
| **OpenWeatherMap** | Key | Global conditions &amp; alerts. |
| **WeatherAPI.com** | Key | Fast global forecasts &amp; astronomy. |
| **Yandex Weather** | Key | Free personal key (30 req/day, today &amp; tomorrow). |
| **Unsplash / Wikimedia Commons** | Optional | Powers the **Landmark Glass** widget (Wikimedia works automatically with zero key; optional Unsplash key in *Advanced Settings*). |

</details>

<details>
<summary><b>Build from Source</b></summary>
<br/>

Requires **JDK 21** and Android SDK **API 37.1** (minSdk **26** / Android 8.0+).

```bash
git clone https://github.com/biZenX/Ghaima.git
cd Ghaima
./gradlew assembleGithubDebug
```

Optional: add `UNSPLASH_ACCESS_KEY=your_access_key` to `local.properties` to bundle HD Unsplash landmark photos into your build without committing any secret.

Release signing uses `keystore.properties` in the project root (or `GHAIMA_KEYSTORE_*` secrets in CI):

```properties
storeFile=path/to/keystore.jks
storePassword=...
keyAlias=...
keyPassword=...
```

</details>

<details>
<summary><b>Tech Stack</b></summary>
<br/>

- **Language &amp; UI:** Kotlin, Jetpack Compose, Material 3 Expressive (`ExperimentalMaterial3ExpressiveApi`)
- **Graphics &amp; Effects:** Android AGSL (`RuntimeShader`), Compose `Canvas`, `RenderEffect` blur
- **Widgets &amp; Background:** Jetpack Glance AppWidget, WorkManager, Coroutines &amp; StateFlow
- **Typography:** Google Sans Flex &amp; IBM Plex Sans Arabic

</details>

<br/>

## Credits &amp; License

Ghaima is forked from [Overcast](https://github.com/sameerasw/Overcast) by **Sameera Wijerathna** under the MIT License, and evolved with its own visual identity, AGSL glass shaders, widget suite, Arabic localization, and alert system.

- Weather &amp; geocoding defaults powered by [Open-Meteo](https://open-meteo.com).
- Landmark photography powered by [Wikimedia Commons](https://commons.wikimedia.org) and [Unsplash](https://unsplash.com).
- Licensed under [MIT](LICENSE) — Copyright © Sameera Wijerathna and **Abdulrhman (biZenX)**.
