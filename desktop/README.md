# Teaching Companion for PC (Windows)

Same screens and features as the tablet app, plus sync through a shared Google Drive folder.

## Getting the .exe
Download **TeachingCompanion-PC-portable.zip** from the project page (Releases), unzip it anywhere and run `TeachingCompanion.exe`.

## Setting up the sync (once)
1. Install **Google Drive for desktop** on the PC and share one Drive folder with yourself on the tablet (the tablet reaches it through the Files / Drive picker).
2. Open the PC app, press **⋮ → Shared folder (Google Drive)…** and choose that folder on the PC (any folder inside your Google Drive).
3. The PC creates `TeachingCompanion-sync.json` in the folder if it is not there yet.
4. On the tablet use **Sync with shared file…** and pick that file. From then on both devices use the same button.

**Start from the device that already has your data.** If both devices were filled separately, the same learners can appear twice. Fill one side first, create the sync file from it, then sync the other side while it is still empty.

## What happens when you sync
- The PC syncs when the app opens, every 2 minutes (can be turned off in ⋮), when you press **Sync now**, and once when you close the app.
- A value changed on only one device is taken automatically.
- A value changed **differently on both devices** is a conflict. Nothing is overwritten. The PC writes an Excel report into the shared folder (`Conflict-reports/sync-conflicts-<date>.xlsx`) listing the class, learner, item, the value on each device and the last synced value. A red **⚠ conflicts: decide** button appears at the top; press it to keep the PC value or the tablet value for each item (or for all).
- While conflicts wait for your decision, automatic syncing pauses so you are not asked twice.

## Files and folders
- App data: `%APPDATA%\TeachingCompanion\` (`data2.json`, `syncbase.json`, `pc-settings.properties`).
- PDF / Excel exports: `Documents\TeachingCompanion\` (menu: *Open exports folder*).
- Backups: ⋮ → *Backup now* saves into `<shared folder>\Backups\`. Restoring a backup (Import list → pick the .json) saves a safety copy of the current data first.

## How the PC app is built (for whoever edits it next)
The PC app **reuses the tablet's Kotlin files**, so features stay identical.
- `tools/copy_shared.py` copies them from `app/` into `desktop/src/main/kotlin/shared/` before every build (the workflow does this; the copies are generated, do not edit them).
- `src/main/kotlin/compat/` holds small stand-ins for the Android classes those files use (Context, Uri, XML parser, Toast, and Canvas/Paint/PdfDocument drawing into a PDF through Apache PDFBox).
- `src/main/kotlin/pc/` is the PC-only part: the window and menus (`Main.kt`), Drive-folder sync (`PcSync.kt`), local settings (`PcSettings.kt`).
- The merge logic itself is `Sync.kt`, the same file the tablet uses, so both sides always agree on the format.
