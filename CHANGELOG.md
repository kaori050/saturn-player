# Changelog

## Unreleased — global theme system

- Root design tokens for all six styles, independent light/dark/system colors and artwork-adaptive Material 3 and Vinyl Sleeve palettes.
- Theme gallery, themed navigation, library and streaming rows, album cards, mini player, dialogs, controls and equalizer.
- Theme switching retains the shared MediaSession, playback queue and library state.
- Added contrast and locale checks; Android smoke workflow captures four screens per style.
## 0.4-beta — Saturn Player

- Add five optional Now Playing styles alongside Saturn, a persistent appearance picker and mini-player seek controls.
- Index additional local metadata, add categories, search, sorting and library statistics.
- Add audio quality options, request deadlines and optional OAuth account connections.
- Introduce English as the default and eight additional selectable interface languages.
- Preserve the original application ID, playlists, URI grants and signing identity.

## 0.3-beta — Saturn Player

- Show embedded covers and online thumbnails in the library, favorites, playlists, queue, mini player and Now Playing.
- Share artwork with Media3 for notifications and lock screen controls.
- Sample images off the main thread, cache results and show the Saturn mark for unavailable or damaged pictures.
- Keep text white in dark mode, including input hints and secondary labels. Make playback controls visible on dark surfaces. Darken the lower part of bright covers.
- Clear the previous image when switching tracks and fade in the new cover.

## 0.2-beta — Saturn Player

- Switch to the Saturn Player name and icon while keeping the original app ID, signing certificate and libraries.

- Expand the mini player into a full-height cover with a semicircular seek control, elapsed time and streaming buffer progress.
- Reorder the queue, save it to a local album or streaming playlist, and access favorites, track details, repeat and a sleep timer from the player.
- Follow the system theme or choose light or dark in Settings.
- Add a ten-band PCM equalizer with 25 presets, custom JSON profiles, A/B bypass, parametric filters, stereo controls and peak limiting.
- Keep audio processing in the existing playback service. Hardware passthrough does not run PCM effects.
- Add synthetic signal tests and Android 10 emulator screenshots.

## 0.1-beta

First Android beta.

- Browse local music and create albums from folders or individual tracks.
- Search YouTube Music and SoundCloud, keep favorites and build streaming playlists.
- Control playback from the app, notification or lock screen.
- View the installed version in Settings.
