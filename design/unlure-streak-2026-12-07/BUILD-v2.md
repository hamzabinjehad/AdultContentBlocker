# Streak fire: build spec v2, "the rest" (7 Dec 2026)

Owner said "Yes, build the rest" after v1 (BUILD.md). Unlure (Unrot) edition only, Android + iPhone, English only,
nothing committed. Same privacy rule everywhere: only the number, the fire and "days strong"; never what is blocked,
never adult wording. Mockup: index.html screens 2, 5, 6, 12, 13.

## 1. Sound
`sound/streak_chime.wav` (made by `sound/make_chime.py`, our own: rising whoosh then a two-note chime, 1.15 s).
Plays with the day / celebration / comeback moments (not rest or out) and when the fire is tapped on the streak page.
Respects silent / ringer mode (iOS: `.ambient` audio session category; Android: SoundPool on USAGE_GAME-like
sonification attributes, skip when ringer is not normal). One switch "Streak sounds" (default on) in the streak page's
new settings rows (see 5).

## 2. Quick look
Tapping the fire pill on Today opens a small bottom sheet instead of the page: fire + run + tier line
("Flame · Gold in 7 days"), the Mon–Sun row (clean ✓, rest day ❄-blue dot, out grey, today ringed), one line
"Today counts at midnight · 14 h left", "N rest days" on the left and "See streak ›" on the right (opens the page).
Run 0: "Light your fire" line instead.

## 3. Story card (share image)
A 9:16 image (1080 x 1920) drawn in code: night background tinted by the tier colour, soft radial glow, the fire
(tier palette, crown at 365+), the number big, "days strong" (1: "day strong"), "unlure.app" at the bottom.
Celebration "Share" and a new "Share" button on the streak page share this image (Android: PNG in cache dir via
the existing FileProvider + ACTION_SEND image/png; iPhone: ImageRenderer + ShareLink with a Transferable image).
Keep the plain text as the share text/subject: "23 days strong. unlure.app". Disabled when run is 0.

## 4. Widgets
- Android: new AppWidgetProvider `StreakFireWidget` (1x1 / 2x2 small): fire bitmap drawn with the same paths +
  the number, tap opens the app. Updates when the app writes the day (where DayWidget is updated) and at midnight.
- iPhone: new widget kind "UnlureFire" in the existing UnrotWidget extension: systemSmall (fire + number + tier),
  accessoryCircular (small fire + number), accessoryInline ("🔥" is NOT allowed: use "23 days strong").
  Reads the same snapshot the app writes; add run/tier fields to the snapshot if they are not there.

## 5. Evening line and the fire at night
Two switches under a small "Reminders" heading at the bottom of the streak page: "Evening reminder" (default off,
asks notification permission when turned on) and "Fire at night" (default off).
- Evening reminder: once a day at 21:30 local: title "Unlure", body "23 days! Keep your fire burning tonight."
  (run 0: "Light your fire tonight."). Not sent if the app was opened after 21:00 that day (Android: checked in the
  receiver; iPhone: reschedule on each open: today's with the number, next days "Keep your fire burning tonight.").
- Fire at night: Android an ongoing low-priority notification from 21:30 to midnight: fire icon, "23 days",
  "Day 24 counts in 2 h 30 m" (chronometer countdown on API 24+, plain text on 23), timeoutAfter midnight.
  iPhone a Live Activity (ActivityKit, iOS 16.1+ guarded, `NSSupportsLiveActivities` in the app Info.plist):
  lock screen = fire + "23 days" + "Day 24 counts in" + Text(timerInterval: now...midnight); Dynamic Island
  compact = fire + number, minimal = fire, expanded = number + countdown. Started when the app comes to the
  foreground between 20:00 and midnight with the switch on; ends at midnight (dismissal policy .after(midnight)).

## Not in v2
Friend fire: needs a server so two phones can see each other's numbers. There is no partner sync in Unlure today,
so it is left for the owner to decide.
