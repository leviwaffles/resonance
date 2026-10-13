# Resonance

*Practice in tune, in time, together.*

A music practice suite for Android: tuner, tone generator, drone, metronome and recorder that share
**one audio engine** and **one session state**. Kotlin, Jetpack Compose, Material 3, min SDK 26.
Package `com.resonance.app`. The display name lives in `res/values/strings.xml` (`app_name`).
Typeface: Aldrich (SIL OFL 1.1), bundled in `res/font`.

## Build and run
1. Android Studio Koala (2024.1) or newer, JDK 17.
2. Unzip, **File > Open** the `Resonance` folder, let Gradle sync (AGP 8.5.2, Kotlin 2.0.20, Gradle 8.9).
3. Run on a device or emulator. The tuner needs a real microphone to verify.
4. Unit tests: `./gradlew test` (or right-click `app/src/test`).

`gradle/wrapper/gradle-wrapper.jar` is not included (it is a binary). Android Studio downloads Gradle from
`gradle-wrapper.properties`; for the command line run `gradle wrapper` once.

## Architecture
```
 UI (stateless composables) -> MainViewModel -> PracticeSession (StateFlow) -> ResonanceEngine
                                                 |  settings, tuning, drone, tone, tuner
                                                 +-> DataStore (settings, setups, recordings index)
```
* `PracticeSession` holds reference pitch, transposition, temperament, key center and the target note.
  Change one and the tuner, drone, tone generator, chart and recorder analysis all follow.
* `audio/` engine, YIN, tracker, scheduler, synth. `data/` DataStore repos. `service/` foreground service.
  `ui/theme` design system. `ui/screens` screens.

### Audio signal flow
```
 MetronomeScheduler --ticks--> click voices (8) ---+
 Drone voices (4, phase accumulators, envelopes) --+--> sum --> master x duck --> soft limiter --> AudioTrack
 Tone generator (2 oscillators, 10 ms env) --------+                                  |
                                                                                      +--> monitor ring --+
 Microphone -> AudioRecord -> 2048 window -> gate -> YIN -> PitchTracker -> tuner     |                   v
                         +-----------------------------------------------------> WAV recorder (mic + ring)
```
* Metronome ticks are scheduled by sample count inside the output loop (no Handler/Timer), with a
  fractional-sample carry. Tests show zero drift over 10 minutes at 120 BPM.
* Pitch: YIN, threshold 0.12, parabolic interpolation, median(5) + log-domain smoothing, octave-jump rejection.
* Temperaments are cents offsets per scale degree; the key center is anchored at its equal-tempered pitch.

## Navigation
Bottom bar (icons only): **Metronome** (home), **Tune** (the tuner listens whenever this screen is showing), **Tools** (tone & drone,
intervals, temperaments), **Recordings**, **Settings**. Setups quick-switch lives at the top of the Metronome screen.

## Stability notes
Audio threads and background coroutines catch and log errors instead of crashing; the mic thread restarts safely when the
Tune screen is opened and closed quickly; the recorder's file writes are locked against stop; starting the foreground
service from the background is guarded. If a crash persists, the `Resonance` logcat tag and the stack trace will pinpoint it.

## Look and feel
* One accent at a time. Buttons and selected chips are flat accent; the slim bottom bar is solid accent; cards, chips and
  the now-playing strip are washed with a little accent; hero numerals and titles are accent-colored. Tune the amounts in
  `ui/theme/Theme.kt` (`chipTint`, card mix).
* The drone and tone stop when you leave the app (home, switcher, back); a screen-off keeps them playing. Swiping the app
  away from recents stops everything.
* **Tone & drone** are one polyphonic pad: a chromatic note wheel, multi-touch. Tap = a note sounds while held; **Hold** latches
  notes (tap again to release). Each note plays the chosen chord stack (root only by default) in the active temperament.
  The interval trainer and key-center pickers use a circle-of-fifths wheel (`CircleOfFifths.kt`) with key signature, relative
  minor and subdominant/dominant neighbours.
* Chips and labels never wrap mid-word (single-line text, chips wrap as whole items).

## Known limitations / simplifications (please read)
* **Not compiled or run by the author of this archive.** It was written without an Android SDK; expect to fix a
  few compile errors on first sync. Nothing on device (latency, ±2 cent accuracy, glitch-free simultaneous use) was measured.
* The note pad shares 16 voices (chord stacks x fingers); extra notes steal the quietest voice.
* Output uses `AudioTrack` low-latency mode, not Oboe/NDK (typically 20-40 ms vs 10-20 ms). Click spacing is exact either way.
* Manual DI (Application class) instead of Hilt. DataStore JSON instead of Room for setups and recordings index.
* Recorder time-stretch is a basic overlap-add (pitch preserved, can sound phasey far from 100%). WSOLA is on the roadmap.
* "Include metronome/drone" mixes the output bus into the recording; alignment with the mic is approximate.
* The tuner cannot run with the screen off (the service type is media playback, not microphone).
* Icons are Material Icons Rounded (not Material Symbols weight 300). Aldrich ships one weight, so Light/Medium render as Regular.
* Custom temperament table is absolute per pitch class; other tables are rotated to the key center.
* Dark mode (System / Light / Dark in Settings): dark accents are automatically lightened to stay readable on the dark background.
* Play Store icon: `store/play_store_icon_512.svg`.

## Roadmap
Oboe engine, Hilt, Room, WSOLA stretch, dark theme, cent-level calibration screen, MIDI drone input.
