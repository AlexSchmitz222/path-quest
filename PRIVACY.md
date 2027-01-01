<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Privacy policy of Path Quest

As of 31 December 2026, for version 0.1.7. [Deutsche Fassung](PRIVACY.de.md)

**In short:** What you collect stays on your device. There is no account, no advertising and no analytics, and the app sends nothing
to its developer. It goes online for three things only: road data and the online map, if you want them, and the check for updates, unless
you switch it off.

Path Quest is a hobby project by Alex Schmitz. Questions are welcome as an [issue on GitHub](https://github.com/AlexSchmitz222/path-quest/issues).
Issues are public, so leave out anything personal.

## What the app stores on your device

| What | What is in it | How long |
|---|---|---|
| Collected roads | Which roads, per district. No time, no order, no means of travel | Until you remove them |
| Totals | Number and length of your recordings, the longest one, active days and day streak with the last active day, whether you travelled at night or across the border, stickers | Until you reset the app |
| Running recording | Your positions with their times | Until it ends and its roads are collected. One that a crash interrupted can be resumed; after a day at the latest the app finishes it |
| Last recording | Its new roads, length and day, when it ended, the stickers it brought and the numbers of its districts | Apart from the rest until the next recording starts or a day is over, so that you can discard it. Then its roads and numbers join the first two rows, and the time it ended is deleted |
| Points waiting for road data | Positions with the day and the seconds since the start, but no time of day | Until the road data is there, at most 30 days |
| Saved tracks | Positions with their times, means of travel, a name if there is one | Only if you turn on "Save tracks" or say yes in an import; until you delete them |
| Road data | The files of the districts that were loaded | Until you delete them; the app clears away some that it loaded by itself |
| Searches of automatic recording | How many there were and how long they took in all, for the last day with one and the day before. No time of day, no place | Until later days replace them or you reset the app |
| Settings | Your choices, and what the app has to remember, such as districts whose road data you deleted | Until you reset the app |
| Crash reports | See [below](#crash-reports) | The last five |

The app checks these deadlines when you open it or a recording starts. A damaged running recording that you set aside is deleted after
30 days too; other damaged files that you set aside stay until you reset the app.
What you type into the search and which part of the map you look at is not stored.

## Your location

- The app uses your location while a recording runs, while the map is open and shows your position, and with automatic recording after
  something suggested that you are setting off, each time for three minutes at most, to find out whether you are really travelling. These
  positions, and where the phone last lay, are only in memory. They are stored only if a recording begins with them.
- What suggests that you are setting off: the motion sensor noticed movement, the Wi-Fi is gone, or Bluetooth headphones, a car or a charger
  connected. The app only learns that there is a connection or that it ended, never its name or address, and stores nothing of it. About
  every 30 minutes it looks whether this still works, without using your location.
- It uses the location in the background only for automatic recording. That is off until you turn it on, and Android asks you for "Allow
  all the time" first.
- What automatic recording did today, with the times but without places, is shown on its page. It is only in memory and gone when the app ends.
- A notification shows that a recording runs or that the app waits for you to set off. You can hide the second one alone, and automatic
  recording goes on. If you block all notifications, it does not start at all, and a recording that you start yourself runs without one.
- The app never sends your position to anyone. If you look at your surroundings on the *online* map, its server does see which area that is.

## When the app goes online

Nothing goes online before you have finished or skipped the introduction. After that:

| What for | When | Who learns what |
|---|---|---|
| Road data | When you load or update it, or by itself if "Load road data automatically" is on. The introduction suggests turning that on | GitHub: your IP address and which districts you load. With automatic loading these are districts you travelled through |
| Online map | While "Online maps" is on and a map is open | The map server of VersaTiles: your IP address and which area you look at |
| Check for updates | While it is on, when you open the app or turn it on, but not again within an hour after GitHub answered; also when you tap "Check for updates now". It is on by default, but only after the introduction has shown the switch; if you skip the introduction before that, it stays off | GitHub: your IP address |

- The connections are encrypted. The requests name the app or its map library, but hold nothing that identifies you or your device.
- What the operators do with this is explained in the [privacy statement of GitHub](https://docs.github.com/en/site-policy/privacy-policies/github-general-privacy-statement)
  (GitHub, Inc., USA) and the [privacy policy of VersaTiles](https://versatiles.org/privacy/) (Michael Kreil, Berlin).
- GitHub tells the developer only how often each file was downloaded, not by whom.
- Should the road data move to another server, the app asks you before it loads anything from there.
- Links, such as the one to the source code, open in your browser. The rules of the website apply there.

## What you pass on yourself

- **A track as GPX** holds positions, times, the means of travel and its name. Everything within 200 m of the start and the end is left
  out unless you turn that off.
- **A backup** holds your collected roads, totals and stickers, and your saved tracks only if you choose so. You decide where it is stored.
- **Your progress as a picture** shows kilometres, number of recordings, rank, countries and stickers, but no map and no smaller places.

For sharing, the app makes a copy of the track or picture. It deletes that copy the next time you share something or the app starts.

## Crash reports

After a crash the app keeps a report on your device: time, app version, Android version, device model, the last steps in the app and the
technical error text. It sends nothing by itself. You can read the report and then decide:

- **Report on GitHub** opens GitHub in your browser with the report filled in. GitHub receives it when the page opens; it becomes public
  only when you submit it.
- **Share** or **copy** hands it to an app you choose.

In all three cases the messages of the errors, which could quote stored data, and the time of day are left out. "Report a problem or suggest
something" in the settings also opens GitHub, with the app version, Android version and device model filled in.

## Cloud and new device

The app keeps its data out of the cloud backup of Android. When you set up a new device and transfer your data directly from the old
one, Android takes your collection, recordings, saved tracks and settings along, but no road data and no crash reports.

## Your control

- Remove single roads on the map, delete single tracks, or all of them when you turn off "Save tracks".
- "Reset app" in the settings, or uninstalling, deletes everything the app stored on this device. Files you exported or shared stay where they are.
- You can take back every permission in the settings of Android.
- The developer has none of your data and therefore cannot look it up, change it or delete it for you.

## Permissions

| Permission | What for |
|---|---|
| Location, precise and approximate | To record and to show your position. Only the precise one is used; Android always asks for both together |
| Location all the time | Only for automatic recording |
| Notifications | To show that a recording runs or began by itself |
| Foreground service, start after a restart | To record with the screen off, and to wait for you again after a restart if automatic recording is on |
| Keep the phone awake | Only while automatic recording looks for your position, three minutes at most each time, so that it stops looking in time, and for ten seconds after the Wi-Fi is gone, to see whether it comes back |
| Internet | For the three things above |
| Network state | To see whether there is a connection for them, and with automatic recording whether the Wi-Fi is gone |

## Changes

If a new version handles your data differently, this page changes with it. All earlier versions are in the
[history of this file](https://github.com/AlexSchmitz222/path-quest/commits/main/PRIVACY.md).
