<p align="center">
  <img alt="Ghaima · غيمة — Material 3 Expressive Weather for Android" src="docs/assets/ghaima-banner.png" width="100%">
</p>

<p align="center">
  <a href="https://github.com/biZenX/Ghaima/releases/latest"><img alt="Download for Android" src="https://ziadoua.github.io/m3-Markdown-Badges/badges/Android/android2.svg" height="36"></a>
  <a href="https://kotlinlang.org/"><img alt="Kotlin" src="https://ziadoua.github.io/m3-Markdown-Badges/badges/Kotlin/kotlin2.svg" height="36"></a>
  <a href="https://github.com/biZenX/Ghaima"><img alt="GitHub" src="https://ziadoua.github.io/m3-Markdown-Badges/badges/Github/github2.svg" height="36"></a>
  <a href="LICENSE"><img alt="MIT License" src="https://ziadoua.github.io/m3-Markdown-Badges/badges/LicenceMIT/licencemit2.svg" height="36"></a>
  <a href="https://t.me/inxjet"><img alt="Telegram" src="https://ziadoua.github.io/m3-Markdown-Badges/badges/Telegram/telegram2.svg" height="36"></a>
  <a href="mailto:abdelrhmanbit@proton.me"><img alt="Contact" src="https://ziadoua.github.io/m3-Markdown-Badges/badges/Mail/mail2.svg" height="36"></a>
</p>

<p align="center">
  <b>غيمة (Ghaima)</b> — Arabic for <i>cloud</i> — is a Material 3 Expressive weather app for Android.<br/>
  Built with <b>Jetpack Compose</b>, real-time <b>AGSL Liquid Glass</b>, <b>Dynamic Liquid Glass icons</b>, <b>120Hz</b> motion, and <b>Material You</b> Glance widgets.<br/>
  <a href="https://github.com/biZenX/Ghaima/releases/latest"><b>Download v1.0.0</b></a> ·
  <a href="https://github.com/biZenX/Ghaima/issues/new?template=bug_report.yml">Report a bug</a> ·
  <a href="https://github.com/biZenX/Ghaima/issues/new?template=feature_request.yml">Request a feature</a>
</p>

<br/>

## Highlights

<table>
  <tr>
    <td width="50%" valign="top">
      <h3>Material 3 Expressive &amp; 120Hz</h3>
      Organic Material 3 Expressive geometry, spring-driven collapsing hero typography, progressive top/bottom blur, and zero-allocation Canvas loops built to stay smooth at <b>60 / 90 / 120fps</b>.
    </td>
    <td width="50%" valign="top">
      <h3>Real-Time AGSL Physical Glass</h3>
      Custom Android 13+ <code>RuntimeShader</code> effects — directional bevel highlights, chromatic refraction, metaball rain droplets on glass, micro-crystalline frost lifecycle, and volumetric storm flashes with full accessibility overrides.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h3>Dynamic Liquid Glass Icons</h3>
      Frosted Liquid Glass adaptive launcher icon that automatically shifts between <b>Day</b>, <b>Cloudy</b>, <b>Rain</b>, and <b>Night</b> with live weather, paired with the custom 24-icon <a href="https://github.com/biZenX/ghaima-glass-icons"><b>Ghaima Liquid Glass Icons</b></a> pack.
    </td>
    <td width="50%" valign="top">
      <h3>Native Arabic RTL &amp; English</h3>
      100% localized Arabic &amp; English UI — including Settings, providers, forecast models, licenses, and developer tools — with bundled <b>IBM Plex Sans Arabic</b> &amp; <b>Google Sans Flex</b> typography and dedicated Heatwave &amp; Dust Storm alerts.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h3>Live Radar &amp; ECMWF IFS 0.1°</h3>
      Interactive radar with animated wind flow particles, precipitation, cloud cover, and temperature layers, backed by <b>10 weather providers</b> including Open-Meteo's high-resolution <code>ECMWF IFS HRES 0.1°</code>.
    </td>
    <td width="50%" valign="top">
      <h3>Built-in In-App Updater</h3>
      Checks GitHub Releases automatically or on demand, displays bilingual Arabic/English release notes matching your app language, and downloads &amp; installs updates directly inside Ghaima.
    </td>
  </tr>
</table>

<br/>

## Dynamic Liquid Glass App Icon

Ghaima's frosted Liquid Glass launcher icon adapts automatically to your current sky and time of day — or pick your favorite manually in *Settings → Display → App icon*:

<p align="center">
  <img alt="Ghaima Dynamic Liquid Glass Icons — Day, Cloudy, Rain, Night" src="docs/assets/dynamic-icons-strip.png" width="88%">
</p>

<br/>

## Home-Screen Widgets

All widgets follow your chosen app language (Arabic RTL / English LTR), render with bundled custom typography, and adapt to **Material You** dynamic wallpaper colors:

| Widget | Description |
| :--- | :--- |
| **Expressive Shape** | Material 3 Expressive `Cookie9Sided` shape with chunky `Google Sans Flex` temperature, weather glyph, and daily high/low. |
| **Expressive Clock &amp; Weather** | Bold 12-hour clock paired with a live Material You weather pill. |
| **Expressive Details Grid** | 2×2 tonal Material You cards for Feels Like, Wind, Humidity, and UV Index. |
| **Expressive Sun &amp; Moon** | Live daylight solar arc with sunrise &amp; sunset times. |
| **Expressive Forecast Stack** | Current conditions paired with 4 upcoming hourly capsules. |
| **7-Day Glass** | Frosted glass dashboard with sunrise/sunset daylight pill, rain chance, and 7 daily capsules. |
| **Dot-Matrix OLED** | Pure-black high-density halftone cloud art with 2-hour rain outlook and hourly columns. |
| **ASCII OLED** | Minimalist monospace terminal weather art on true OLED black. |
| **Classic Weather / Hourly / Daily** | Resizable translucent, ambient, or Material You Glance widgets. |

<br/>

## Extras &amp; Integrations

- **AI Weather Advisor** — Optional 4-line daily briefing (what to wear, umbrella, best time to go out, health tip) in your app language via **On-Device Gemini Nano**, **Gemini AI Studio (`gemini-2.5-flash-lite`)**, **OpenRouter**, or **OpenAI** (configure in *Settings → AI*).
- **Live Wallpaper &amp; Screensaver** — Bring Ghaima's dynamic sky gradients, stars, rain, and timeline mode to your home screen or Dream screensaver.
- **Weather Simulator** — Long-press the avatar in *Settings → About* to unlock Developer Options and test Rain, Heavy Rain, Snow, Thunderstorm, Fog, or Time-of-Day anytime.

<br/>

## Technical Details

<details>
<summary><b>Weather Providers (10 sources)</b></summary>
<br/>

All API keys stay strictly on-device.

| Source | API Key | Notes |
| :--- | :---: | :--- |
| **Open-Meteo** | Free (No key) | Default. Pin `ECMWF IFS HRES 0.1°`, `GFS`, `ICON`, `UK Met Office`, and more. |
| **MET Norway (Yr)** | Free (No key) | Nordic &amp; global forecasts. |
| **US National Weather Service** | Free (No key) | United States forecasts &amp; alerts. |
| **Pirate Weather** | Key | Dark Sky-compatible hyperlocal forecasts. |
| **Tomorrow.io** | Key | Minute-by-minute precipitation &amp; indices. |
| **Visual Crossing** | Key | Global forecast &amp; historical weather. |
| **OpenWeatherMap** | Key | Global conditions &amp; alerts. |
| **WeatherAPI.com** | Key | Fast global forecasts &amp; astronomy. |
| **AccuWeather** | Key | Global conditions, hourly &amp; daily forecasts. |
| **Yandex Weather** | Key | Free personal key (30 req/day, today &amp; tomorrow). |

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
- **Widgets &amp; Background:** Jetpack Glance AppWidget, `androidx.graphics.shapes`, WorkManager, Coroutines &amp; StateFlow
- **Typography:** Google Sans Flex &amp; IBM Plex Sans Arabic

</details>

<br/>

## Credits &amp; License

- **Ghaima Liquid Glass Icons** — Custom frosted Liquid Glass weather &amp; adaptive app icon pack by **Abdulrhman (biZenX)** under the [MIT License](https://github.com/biZenX/ghaima-glass-icons).
- Weather &amp; geocoding defaults powered by [Open-Meteo](https://open-meteo.com).
- Licensed under [MIT](LICENSE) — Copyright © 2026 **Abdulrhman (biZenX)**.
