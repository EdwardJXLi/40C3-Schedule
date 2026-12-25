# 40C3 Schedule

40C3 Schedule is an Android app for the [40th Chaos Communication Congress](https://events.ccc.de/congress/2026/hub/en/schedule/mode:list/kind:all/).

<img src="docs/schedule.png" alt="40C3 Schedule showing Day 1 events with times, rooms, speakers, languages, and tracks" width="360">

## Features

- Browse events in chronological order or compare rooms side by side in the calendar.
- Search titles, speakers, and descriptions. Filter by day, event type, community, room, language, track, tag, or recording status.
- Jump to the current session with **Now**. All times use Berlin time.
- Expand descriptions in the list, share event links, or add individual events to your calendar.
- Save favorites on your device in **My Schedule** and export them as an iCalendar file.
- Pull down to refresh when online. The last saved schedule remains available offline.
- Switch between English and German and choose from six themes, including the 40C3 theme.

## Install and run

```sh
./gradlew :app:installDebug
adb shell am start -n de.cccschedule/.MainActivity
```
