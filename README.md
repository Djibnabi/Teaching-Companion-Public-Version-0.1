# Teaching Companion – public version 0.1

A free set of tools for primary-school English teachers.

> **Made for Algerian teachers only.** It follows the Algerian primary-school system (levels 3PS, 4PS, 5PS, the Ministry's grids, marks and remarks, the school calendar, Arabic names). It is not designed for other countries and may not fit them.

> **Free to use. Not for commercial use – in any way.**
> You may use, copy and share it for teaching and other non-commercial purposes. You may not sell it, charge for it,
> put ads in it, or use it in a paid product or service. Full terms: see [LICENSE](LICENSE) (PolyForm Noncommercial 1.0.0).

**📖 Full guide with screenshots and examples:** [guide/GUIDE.md](guide/GUIDE.md) (every name in it is invented).

## What is in it

| Part | What it is | Where |
|---|---|---|
| **Teaching Companion for Android** | The teacher's marks, grids, notebook, attendance, seating, timetable and class statistics. Works on phones and tablets. | `app/` |
| **Teaching Companion for PC** (Windows) | The same screens on the computer, with sync through a Google Drive folder. | `desktop/` |
| **Teacher Tools for PC** (Windows) | Three small tools in one window: **Exam Papers** (each pupil's name on a printed paper), **Name Slips** (cursive name slips to trace) and **Name Corrector** (fix a spelling everywhere). | `teachertools-app/` |

It has **no learner games**, no ads, no accounts and no tracking. Your pupils' names and marks stay on your own devices (and your own Google Drive if you choose to sync).

## Get it / update it / install it again

> The Windows files are free and unsigned, so Windows shows an "unknown publisher" warning the first time: click **More info → Run anyway**. Details in [HOW-TO-USE.txt](HOW-TO-USE.txt).

Downloads are on the project page, under **Releases**:

**https://github.com/Djibnabi/Teaching-Companion-Public-Version-0.1/releases**

The same link is inside each app (the **ⓘ About / Get the latest version** button), so you can always find the newest version or reinstall.
The apps do not update themselves; you download a new version and install it over the old one (your data stays).

## How to use it

Read [HOW-TO-USE.txt](HOW-TO-USE.txt) – a short, plain guide.

## Build it yourself (optional)

- Android: JDK 17 and the Android SDK, then `gradle assembleTeacherRelease`. To sign with your own key, copy nothing from anyone else:
  create `keystore.properties` next to `settings.gradle.kts` (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`). Never share that file.
- PC app: `py -3 desktop/tools/copy_shared.py`, then in `desktop/`: `gradle createDistributable`.
- Teacher Tools: in `teachertools-app/`: `npm install`, then `npx electron-builder --win nsis portable --publish never`.

## Credits and other licences

This project stands on open-source work. **Every component, its author and its licence are listed in [THIRD-PARTY-LICENSES.md](THIRD-PARTY-LICENSES.md)**,
with copies of the licence texts in [`third-party-licenses/`](third-party-licenses/). In short:

- Cursive font *Playwrite FR Trad* – SIL Open Font License 1.1.
- Teacher Tools: Electron (MIT) with Chromium, PDF.js (Apache 2.0), pdf-lib (MIT).
- PC app: Kotlin and Compose Multiplatform (Apache 2.0), Apache PDFBox (Apache 2.0), org.json, kXML2, XmlPull.
- Android app: Kotlin, Jetpack Compose and AndroidX (Apache 2.0).
- Country/Ministry headings on printed grids follow the Algerian primary-school format.

Versions: 0.1 is the first public version. Bugs? Open an *Issue* on the project page.
