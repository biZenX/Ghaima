# Changelog

## 1.0.5

### Fixed

- **The glass no longer disappears.** Three separate gates could switch the card backdrop off, and
  all three are gone:
  - a frame-time watchdog walked the effect quality down to zero on a slow device, and the glass was
    tied to that level, so three slow seconds removed it until the process restarted;
  - compatibility mode was switched on automatically by a low-memory reading, and that reading was
    written into the same preference the user's own choice lives in, so one reading could pin the app
    into a cheap mode until its data was cleared;
  - the card backdrop answered to compatibility mode's own "no glass" switch, which is meant for the
    rain running down the screen.

  The backdrop now depends only on power save and on the platform being able to blur, and the effect
  level recovers after fast frames instead of staying downgraded for the life of the process.
- The forecast model's "Auto" entry is translated instead of being a hardcoded English label.
- The inherited "Support Atmo, get the app from Google Play" banner is removed. It pointed at a Play
  listing that does not exist.
- The About card carries no flag and no country: the credit ends at the developer's name, in every
  language.

### Changed

- Card fill is white at 9%, and the header band feathers 40 dp, matching the app this is built on.
- No black band or seam between the sky and the content, and the page gradient no longer stops short.
- Place names follow the language of the page, and digits are Western in both languages.

## 1.0

First release.
