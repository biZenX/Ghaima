# غيمة · Ghaima

An immersive weather app for Android, built with Material 3 Expressive. Ghaima is Arabic for "cloud".

<p align="center">
  <a href="https://github.com/biZenX/Ghaima/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/biZenX/Ghaima?style=for-the-badge&logo=android&logoColor=%23fff&labelColor=%2348C&color=%2348C"></a>
  <a href="https://github.com/biZenX/Ghaima/issues/new?template=bug_report.yml"><img alt="Report a bug" src="https://img.shields.io/badge/Report-a%20bug-2a6?style=for-the-badge&logo=openbugbounty&logoColor=%23fff&labelColor=%232a6"></a>
  <a href="https://github.com/biZenX/Ghaima/issues/new?template=feature_request.yml"><img alt="Request a feature" src="https://img.shields.io/badge/Request-a%20feature-a26?style=for-the-badge&logo=apachespark&logoColor=%23fff&labelColor=%23a26"></a>
</p>

---

## Navigation

- [Languages](#languages)
- [Forecast sources](#forecast-sources)
- [Units](#units)
- [Essentials integration](#essentials-integration)
- [Installation](#installation)
- [Building](#building)
- [Contributing](#contributing)
- [Credits](#credits)

## Languages

Ghaima ships in English and Arabic, with an Egyptian Arabic locale. Every string exists in `values`, `values-ar` and `values-ar-rEG`, and the app follows the system language or the per-app language setting.

The Arabic is written the way people speak it, not in formal register.

## Forecast sources

Ghaima reads from the source you choose in settings. API keys are kept on the device.

| Source | API key | Notes |
| --- | --- | --- |
| Open-Meteo | No | Default. Forecast model can be pinned (ECMWF, GFS, ICON, UK Met Office and others). |
| MET Norway (Yr) | No | |
| US National Weather Service | No | United States only. |
| Pirate Weather | Yes | |
| Tomorrow.io | Yes | |
| Visual Crossing | Yes | |
| OpenWeatherMap | Yes | |
| WeatherAPI.com | Yes | |
| Yandex Weather | Yes | Free key for personal, non-commercial use. Today and tomorrow only, 30 requests a day. No humidity or pressure. Yandex requires its attribution. |

Alert coverage depends on the source. Not every provider returns alerts for every region.

## Units

Units default to the scientific set: Celsius, centimetres for precipitation, atmospheres for pressure, kilometres for visibility and distance. Every unit has its own picker, and temperature decimals can be set from zero to two places.

## Essentials integration

Ghaima is a Dynamic Island provider for [Essentials](https://github.com/sameerasw/essentials). Essentials binds to Ghaima's island service once the user enables it there, and Ghaima pushes its own icons, text and the expanded view.

- The service is declared with the `com.sameerasw.island.PROVIDER` action and only accepts the Essentials package.
- The compact pill and line are sent as data; the expanded view is rendered by Ghaima and embedded by Essentials.
- Island options (when to show, alert peeks, effects) live in Ghaima's settings.

## Installation

Download the latest APK from the [releases page](https://github.com/biZenX/Ghaima/releases/latest) and install it.

Requires Android 8.0 (API 26) or newer.

## Building

You need a recent Android SDK (the project compiles against API 37.1) and JDK 21.

```bash
git clone https://github.com/biZenX/Ghaima.git
cd Ghaima
./gradlew assembleGithubDebug
```

The debug APK is written to `app/build/outputs/apk/github/debug/`.

Release builds need `keystore.properties` in the project root:

```properties
storeFile=path/to/keystore.jks
storePassword=…
keyAlias=…
keyPassword=…
```

CI does the same through the `GHAIMA_KEYSTORE_BASE64`, `GHAIMA_KEYSTORE_PASSWORD`, `GHAIMA_KEY_ALIAS` and `GHAIMA_KEY_PASSWORD` secrets.

## Contributing

Bug reports, feature requests and pull requests are welcome. Use the [issue templates](https://github.com/biZenX/Ghaima/issues/new/choose) to report a problem or suggest something.

Please read the [code of conduct](CODE_OF_CONDUCT.md) and the [security policy](SECURITY.md) before contributing.

## Credits

Ghaima is a fork of [Overcast](https://github.com/sameerasw/Overcast) by Sameera Wijerathna, used under the MIT licence. The fork keeps Overcast's history and MIT notice; the interface, branding, Arabic translation and unit handling are Ghaima's own.

- [Open-Meteo](https://open-meteo.com) for the default forecast and geocoding data
- Everyone behind the other forecast sources listed above.

## License

[MIT](LICENSE). Copyright (c) Sameera Wijerathna, biZenX and Abdulrhman.
