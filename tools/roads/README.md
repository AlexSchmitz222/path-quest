<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Renewing the road data

Every three months the road data of Germany is built anew from OpenStreetMap and published in the repository
[path-quest-roads](https://github.com/AlexSchmitz222/path-quest-roads/releases). The app itself needs no update for that. All commands are
run in the root folder of this repository, on Linux.

| Step | Time | Disk |
|---|---|---|
| 1. Get the extract | 5 min | 4.9 GB |
| 2. Build | 27 min | 5 GB while it runs, 0.3 GB of results |
| 3. Check | 10 s | – |
| 4. Publish | 4 min | – |

Measured on 29 December 2026 with 16 processor threads (`--jobs 6`), 30 GB of memory and a fast line. Building needs 8 GB of free
memory; with less, take `--jobs 2`. Have 11 GB free on the disk.

## Once, on a new computer

```
python3 -m venv ~/.cache/path-quest/venv
~/.cache/path-quest/venv/bin/pip install osmium shapely numpy
gh auth login
```

Used so far: Python 3.14, osmium 4.4, shapely 2.2, numpy 2.5. The check also needs what the app is built with: a JDK 21 and the Android
SDK (`~/Android/Sdk`). `gh` is the command line tool of GitHub; the account must be allowed to write to `path-quest-roads`.

## 1. Get the extract

```
mkdir -p ~/.cache/path-quest/osm && cd ~/.cache/path-quest/osm
curl -LO https://download.geofabrik.de/europe/germany-latest.osm.pbf
curl -LO https://download.geofabrik.de/europe/germany-latest.osm.pbf.md5
md5sum germany-latest.osm.pbf && cat germany-latest.osm.pbf.md5
cd -
```

The two sums must be the same (the second line may name the file differently). If not, a new extract came out in between: do
both downloads again.

## 2. Build

Into a new folder, so that nothing of the last run is left in it:

```
~/.cache/path-quest/venv/bin/python tools/roads/build.py ~/.cache/path-quest/osm/germany-latest.osm.pbf ~/.cache/path-quest/new --jobs 6
```

It first says how many districts it found and of which day the data is, and nothing more for some minutes. Then every district
gets a line. If it breaks off, delete the folder and start again.

## 3. Check

```
~/.cache/path-quest/venv/bin/python tools/roads/release.py ~/.cache/path-quest/new
```

Nothing is published by this. It is fine if the last line ends with `all checks passed`. Checked are:

- **Districts and files:** all districts the app knows are there, no others, and every file has the hash of the index.
- **The app:** this version of the app and the oldest released one read the index and all files and find in them what the index says.
- **Changes:** in every district the length of streets, tracks, paths and railways is at most 5 % off the latest release.

| It says | Do |
|---|---|
| `missing:` or `gone` | The outline of the district is broken in OpenStreetMap at the moment. Look at it there, take an extract from a few days later. |
| `not the file of the index`, `no file`, `not in the index` | The folder is damaged or mixed with another run. Build into a new one. |
| `the app cannot use …` | Do not publish. Something in `tools/roads` changed that the app does not know. |
| `LOOK 09172 …: paths 1366 -> 1293 km` | See below. |

A district with `LOOK` is not wrong as such. In a whole year one of 23 districts in Upper Bavaria got there, with 5.6 % more paths. Ask
yourself:

- **One district, a few percent:** usually somebody mapped a lot. The [history of the area](https://www.openstreetmap.org/history) shows it. That is fine.
- **One district, much less of one kind, or nothing at all:** probably vandalism or a mistake in OpenStreetMap. Wait until it is repaired there.
- **Many districts, the same kind:** a mistake in `tools/roads`, or OpenStreetMap changed how it describes such roads. Do not publish.

Districts that are right are named when the check is repeated, as it says itself: `--seen 09172,09182`.

## 4. Publish

The same command, with the same `--seen`, and `--publish`:

```
~/.cache/path-quest/venv/bin/python tools/roads/release.py ~/.cache/path-quest/new --publish
```

This makes the data public at once. It checks everything again, uploads the files to a draft and publishes that at the very end. If it
breaks off, run it again: it goes on where it stopped, and until then the app keeps getting the old data.

Then look whether it arrived. This must show the new date:

```
curl -sL https://github.com/AlexSchmitz222/path-quest-roads/releases/latest/download/index-DE-1.json | head -c 40
```

In the app: "Regions", the button at the top right looks for new road data. The page names the day of the data, and a loaded district offers
"Update". What was collected stays: over a year of changes, 95 to 100 % of it. Afterwards the extract and the folder can be
deleted; the next check gets what it compares with from the latest release.

## Taking it back

Every release stays complete, so the one before only has to become the latest again:

```
gh release list -R AlexSchmitz222/path-quest-roads
gh release edit DE-2026-12-27 -R AlexSchmitz222/path-quest-roads --latest
```

Take the tag of the last good release. Apps get the old data the next time they look for new data; who had loaded a bad district is offered
the good one as "Update". Leave the bad release where it is: apps that know its index still load from it until they look again. A
published release is never changed. The next one needs an extract of another day.

As soon as there is more than one country, this also takes back the indexes of the others to that day. Then publish the good data
of the country again instead, from an extract of another day.
