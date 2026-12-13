# HUD

[← Back to the app README](../README.md)

A text-first home-screen widget in the style of the Nothing clock face: monospace caps, outlined and filled pills,
speech-bubble weather, finger-counting countdowns. One bitmap, three to five lines (four at the default 4×2), all of it
drawn in code from a small vocabulary of tokens. The ink follows the wallpaper (light on dark, dark on light).

```
SUN (29)(NOV) 21:16▮                 line 1  the date: numeral pill, outlined month pill, time, cursor
I◂ 23°(C) ☾ ‹CLEAR NIGHT›            line 2  weather: temperature bar, unit ring, glyph, speech bubble
♫ LIT [art] POLYPHIA (❚❚)            line 3  now playing: title, album-art strip, artist, state pill
[crest] ARS (22:00) MNC [crest]      line 4  next match, with the crests drawn in
```

Round brackets stand for filled or outlined pills, `‹ ›` for the speech bubble. Which lines you get at a given moment
depends on what is relevant; see below.

## How it fits together

```
Smartspacer SDK ──► HudSmartspacerSource ──► HudSmartspacerMapper ─┐  top target, extras, weather
local signals   ──► HudSources ────────────────────────────────────┤  calls, music, streaks, tithi, chips, weather
the app's own   ──► HudNative, HudFootball, HudCalendar, HudHealth ─┤  sun, football, birthdays, bedtime, steps, air, rain, events, alarm
the remote      ──► HudTools ───────────────────────────────────────┤  compass, timer, stopwatch, park here ...
                                                                   ▼
                                                            HudComposer   ranks, places, decides line 1
                                                                   ▼
                                                              HudContent
                                                                   ▼
                      HudWidget ──► HudRenderer (FlowLayout, HudPlan, Canvas) ──► bitmap in the widget
                          └─► tap zones (one per line), sized by HudGeometry
```

Where the content comes from is a setting: **Smartspacer and the app's own sources together** (the default), the app's
own only, or Smartspacer only. With both, the app's own block wins when it says the same thing as a Smartspacer one
(sunrise and sunset, a football match).

| package / file | role |
|---|---|
| `engine/HudTokens.kt` | the vocabulary: `Text`, `NumeralPill`, `MonthPill`, `ScorePill`, `OutlinePill`, `Bubble`, `GlyphToken`, `IconPill`, `CountRing`, `Badge`, `Icon`, `Chip`, `ChipSegment`, `DotRow`, `DotGrid`, `Tally`, `ChargePill`, `LevelPill`, `TogglePill`, `HeadingArrow`, `Timer`, `ArtStrip`, `MoonPhase`, `ProgressMark`; `Block` (a group of lines); `HudGlyph` |
| `engine/HudMetrics.kt` | every measurement, in the SVG set's own design units (pill height 10.368, line pitch 11.9) |
| `engine/HudLayout.kt` | `FlowLayout` (wrap, ellipsize), `HudPlan` (which block gets which line), `LinePacker`. Pure Kotlin, unit tested |
| `engine/HudSizing.kt` | widget pixels -> unit size and line count (3 to 5) |
| `engine/HudRules.kt` | temperature-bar buckets, finger counting, weather vocabulary, countdown and greeting parsing. Pure |
| `engine/HudHeader.kt` | the date line and the weather block / temperature chip |
| `engine/HudRenderer.kt` | draws tokens to a Canvas: pills with knocked-out text, the bubble, rings, bracket, gauges, cursor, dots |
| `engine/HudText.kt`, `HudZones.kt`, `MoonGlyph.kt` | text measurement, time-zone abbreviations, the moon-phase disc |
| `engine/SvgGlyph.kt`, `GlyphRegistry.kt` | read glyph SVGs straight from `assets/glyphs/` (paths and stroked rects) |
| `engine/smartspacer/` | everything that needs the Smartspacer SDK; delete the folder to build without it |
| `HudComposer.kt` | relevance classes, headline takeover, weather placement, header badge; keeps a snapshot for the app's ranking screen |
| `HudSources.kt` | missed calls, look-away, tithi, streaks, charging, notification chips, now playing, Open-Meteo weather |
| `HudNative.kt` | the app's own complications: sunrise and sunset, birthdays, bedtime, steps, air quality, rain, next event, alarm; the step counter, air-quality maths, and the "step aside after N unlocks" rule |
| `HudFootball.kt` | the match line (ESPN, shared with the Team widget), crests, goal highlight |
| `HudCalendar.kt`, `HudHealth.kt` | next calendar event; steps from Health Connect |
| `HudTools.kt`, `HudToolTiles.kt`, `HudRemoteWidget.kt` | the remote: the tools, their output on the HUD, and the same tools as a widget and as Quick Settings tiles |
| `HudWidget.kt`, `HudGeometry.kt`, `HudActions.kt`, `HudTapActivity.kt` | the widget, tap zones, what a tap does, the invisible trampoline for Smartspacer taps |
| `HudPrefs.kt`, `HudInk.kt` | settings; the ink colour from the wallpaper |
| `HudMock.kt` | sample complications for checking a look without waiting for the real thing |
| `HudHooks.kt`, `HudSignals.kt` | notification listener hooks and signal state |
| `../widgets/GlyphMask.kt` | app icon -> clean white silhouette (monochrome layer first), shared with the streaks widget |

## What it shows, and when

Nothing is pinned. Each block has a class, and the free lines go to the most relevant ones:

| class | blocks |
|---|---|
| 0 urgent | missed calls; an event in the next ten minutes; a live football match; the remote tool just pressed |
| 1 contextual | Smartspacer's topmost target; now playing; the look-away nudge (after 20 min of screen time); streaks left (22:00 to midnight); sunrise and sunset in their window; birthdays; bedtime; high air quality; rain soon; football outside a live match; weather when it is notable (rain, snow, thunder, hail ...) |
| 2 ambient | tithi (first ten minutes after the first unlock of the day); notification chips (messaging apps, with their own monochrome icons); Smartspacer's independent complications; ordinary weather |
| 3 lowest | charging; alarm countdown; an event more than ten minutes away |
| 4 resting | steps, only when nothing live is on show (no call, music, event, alarm, charging, score) |

- Ambient and lower blocks never use the fifth line, so a tall widget shows five lines only when something really needs them.
- The app's own complications speak only inside their window ("SUNSET IN 20MIN" from half an hour before to a quarter of an hour after, bedtime a set time ahead, rain within the hour), and the ambient ones (steps, countdowns) step aside after they have been on show for the first few unlocks, coming back when what they say changes in a way that matters.
- **Weather** gets its own line under the date when there is room. When the lines are wanted by other blocks it moves up into line 1 as a temperature chip (`I◂27°(C)`), if that still fits.
- **Greeting.** If the top target is a greeting ("Good morning, ..."), it takes over line 1 for one minute per part of the day (05-12, 12-17, 17-22), starting the first time you look at the phone.
- **One target.** Only Smartspacer's topmost usable target is shown. Widget targets (Smartspacer's 4×1 pager widgets arrive as a "Widgets not supported" text) are skipped; a widget cannot be nested in a widget.
- **Pairs.** A target and its subtitle or complication are laid out together: two lines when there is room, one folded line (`TITLE — SUBTITLE [→]`) when there is only one. Only now playing and calendar-like targets may take two lines. Complications are outlined pills.
- **Times.** "in 7 min" or "at 09:50" within the hour becomes `STARTING ✌🖐 ⌊7MIN`: hands count the minutes (remainder first, then fives), the bracket carries the number.
- **Football.** Before kickoff `ARS (20:00) CHE`, live `ARS 2 (67') 1 CHE` with the minute knocked out of a pill between the scores, then `(FT)`; a goal puts the new number in a pill for two minutes. It shows from a set time before kickoff to a set time after full time. Crests can be off, colour, mono or ringed.
- **Now playing** has six styles (varying per track, title then artist, `TITLE (BY) ARTIST` with rings, `TITLE (c) [ARTIST]`, title with progress rings, title with an album-art strip); the later styles take one line when they fit. When a two-line song would push the HUD onto a fifth line, the artist is dropped first (on by default).
- **The remote's tools** (compass, timer, stopwatch, park here, flashlight, do not disturb, pomodoro, level, barometer, light, speed, ringer, coin, dice) put their output on the top of the HUD for a while, and their tile lights up while they run.

## The look

- Font: Geist Mono (`assets/fonts`, any file whose name contains "geist" and "mono"): weight 400 for body text, 650 inside pills (`WEIGHT_BODY`, `WEIGHT_PILL` in `HudWidget`).
- One text size for body text, one for text inside pills; both measured from the font at runtime.
- Filled shapes (numeral pill, bubble) knock their text out so the wallpaper shows through; outlined pills use a 0.52-unit stroke.
- Weather uses the Nothing words only: SUNNY, CLOUDY, BREEZY, RAIN, HAIL, THUNDER, TORNADO, SNOW, FLOOD, HAZE, HURRICANE, STORM, SEVERE, plus CLEAR for a clear night. Open-Meteo and Smartspacer states are folded into that set (`HudRules.weatherLook`, `HudSmartspacerMapper.weatherLook`).
- Transparent, anchored to the top. The ink is chosen by `HudInk`: automatic from the wallpaper (the same "supports dark text" hint the system uses for its own clock), or fixed to light or dark in settings.
- Optional badge between the month and the time (settings, off by default): a sun or moon (the moon drawn in its real phase) switching at 06:00 and 18:00 or at sunrise and sunset, or a time-zone burst (always, or only when you are away from your home zone).
- Streaks can be shown as dots, tally marks or finger-counting hands; steps, sunrise and sunset and air quality have a classic look and a gauge look (a pill that fills as the moment or the goal approaches).

## Glyphs

`assets/glyphs/hud_*.svg`, read at runtime (no XML conversion). All on the same 10.368-unit grid:

- the Nothing-style set drawn for this project: weather, temperature bar (five positions), hands 1-5, F/C/K rings, speak, arrow pill, eye, calendar, moon disc, USB-C, pause pill, music note
- the remote's icons (`remote_*`) and the small set for the native complications (steps shoe, thumbs-up, alarm, masks, twilight, balloon, zzz)
- Google Material icons (Apache 2.0): call (handset), music note, and the globe in the streaks widget

App icons (messaging chips, the music player) come from the app's adaptive-icon monochrome layer, falling back to its foreground as a silhouette, trimmed and optically sized by `GlyphMask`.

## Smartspacer

Optional since the app has its own sources; set the data source to "app only" to build and run without it.

- Needs `com.kieronquinn.smartspacer:sdk-client:1.2` (Kotlin 2.4 metadata, so the build's Kotlin must be 2.4.0).
- Grant access once: Settings > Smartspacer > "Grant Smartspacer access". Without it the HUD still works from local data.
- The session starts with the notification listener or the widget, reports screen on/off, and keeps its last good target list through short gaps (two minutes) so the HUD does not flicker back to local data.
- Settings > "Copy Smartspacer targets" puts a dump of every live target on the clipboard (component, feature type, texts, icons, tint flags, actions). Use it to see exactly what a plugin sends before changing the mapping.
- Smartspacer trims complication text to 12 characters before we see it.

## Permissions

Each is optional and only switches off the matching block when missing: calendar (next event, birthdays), Health Connect (steps; otherwise the phone's step counter with the activity-recognition permission), location (weather, sunrise and sunset, air quality, rain, speed, park here), notification access (chips, now playing, bedtime sync), notification policy access (do not disturb, bedtime sync).

## Taps

A widget cannot say where it was touched, so each line is a tap zone (`zone_l1` to `zone_l5`, sized in pixels by `HudGeometry` to match the bitmap). Every tap goes through `HudTapActivity`, which gives one haptic tick and calls `HudActions`: local blocks fire their own intent (call log, the match page, a tool press, dismissing a nudge or a birthday for the day), Smartspacer lines find the target again, fire its action and report the interaction.

## Widget sizes

`res/xml/hud_widget_info.xml`: `targetCellWidth="4"`, `targetCellHeight="2"`, `minResizeWidth` 250dp, `minResizeHeight` 40dp, resizable both ways, no `maxResizeWidth`. The number of lines follows the height (three to five).

The remote (`hud_remote_widget_info.xml`) is 4×1 by default, resizable down to 110dp wide and 40dp tall; the grid follows the size (2, 3, 4 or 6 columns, 1 to 3 rows), and which tools it holds, and which are double-width, is chosen in the HUD settings.

## Testing a look

- **Samples** (settings > test screen): one sample complication at a time (football live, goal, kickoff and full time, sunrise and sunset, birthdays, bedtime, steps, air quality, rain, remote tools, battery, notification chips, event, alarm) goes to the top of the HUD in the preview and on the home screen, and removes itself after ten minutes.
- **Ranking screen**: shows the last compose, each block's class and the lines it had.

## Tuning

`engine/HudMetrics.kt`: `BODY_CAP` (free text size against pill text), `LINE_PITCH`, `MIN_LINES`/`MAX_LINES`, `PAD_H`/`PAD_V`, `CURSOR_W`, bubble padding, `WIDTH_UNITS`. `HudWidget`: `WEIGHT_BODY`, `WEIGHT_PILL`, `CARD` (draws the palette surface behind the HUD instead of the wallpaper).

## Known limits

- Pixel match to the Nothing reference is by eye, not by measurement; the bracket timer is approximated from a screenshot.
- The relevance classes are fixed rules, not learned.
- Smartspacer plugin icons are not used (they rarely suit the style), and colour images from its targets are skipped. The football crests are drawn by the app itself.
- `HudGeometry` reads the launcher's reported size; the tap zones can be a few pixels off the lines if the launcher rounds.

## Credits

Geist Mono (SIL OFL), Google Material icons (Apache 2.0), Smartspacer SDK by Kieron Quinn (Apache 2.0), Open-Meteo and ESPN for data.
