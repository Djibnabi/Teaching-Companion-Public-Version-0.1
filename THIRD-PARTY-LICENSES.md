# Third-party licences and credits

Teaching Companion is built on the work of many open-source projects. Thank you to everyone who made them.
Each one keeps its own licence, listed below. These licences apply to those parts only; the Teaching Companion code itself is under the
[PolyForm Noncommercial 1.0.0](LICENSE) licence (free, not for commercial use).
Copies of the licence texts are in the folder [`third-party-licenses/`](third-party-licenses/).

## Teacher Tools (Windows, Electron)

| Component | Used for | Licence | Credit |
|---|---|---|---|
| **Electron** 45 | the app window and Windows packaging | MIT | Copyright (c) Electron contributors; (c) 2013-2020 GitHub Inc. (`Electron-MIT.txt`) |
| **Chromium** (inside Electron) | showing pages, drawing and printing to PDF | BSD-style and others | The Chromium Authors. The full list of its parts is in `LICENSES.chromium.html`, installed with the app |
| **Node.js** (inside Electron) | running the app's code | MIT | Node.js contributors |
| **PDF.js** 6.5 | previewing and drawing PDF pages | Apache License 2.0 | Mozilla and PDF.js contributors (`Apache-2.0-PDF.js.txt`) |
| **pdf-lib** 1.17 | putting each pupil's name band on the pages | MIT | Copyright (c) 2019 Andrew Dillon (`pdf-lib-MIT.txt`) |
| pdf-lib's own parts: @pdf-lib/standard-fonts, @pdf-lib/upng | PDF fonts and PNG pictures | MIT | Andrew Dillon |
| pako | compression inside pdf-lib | MIT and Zlib | Vitaly Puzrin, Andrei Tuputcyn |
| tslib | helper code inside pdf-lib | 0BSD | Microsoft Corporation |
| **electron-builder** 25 (build tool only) | making the installer | MIT | electron-userland (`electron-builder-MIT.txt`) |
| **Playwrite FR Trad** (font) | the cursive writing on name slips and papers | SIL Open Font License 1.1 | Copyright 2023 The Playwrite Project Authors (https://github.com/TypeTogether/Playwrite), Type Together (`Playwrite-FR-Trad-OFL.txt`) |

Optional, not included: if **ONLYOFFICE**, **Microsoft Word** or **LibreOffice** is already installed on the computer, Exam Papers can use it to read Word files. They are the user's own programs and are not part of this download.

## Teaching Companion for PC (Windows, Kotlin / Compose)

| Component | Used for | Licence |
|---|---|---|
| **Kotlin** (JetBrains) and the Kotlin standard library | the programming language | Apache License 2.0 |
| **Compose Multiplatform** 1.7 (JetBrains) incl. Material 3 | screens | Apache License 2.0 |
| **Skia / Skiko** (inside Compose Desktop) | drawing | BSD 3-Clause (Skia, Google) / Apache 2.0 (Skiko) |
| **Apache PDFBox** 2.0 | making PDF files | Apache License 2.0 |
| **org.json** (JSON-java) | reading and writing data files | Public domain (JSON-java project) |
| **kXML2** and **XmlPull** | reading Excel / Word files | BSD-style (kXML) / public domain (XmlPull) |
| **JDK 17** runtime that comes with the PC app | running the app | GPL v2 with the Classpath Exception (OpenJDK) |

## Teaching Companion for Android

| Component | Used for | Licence |
|---|---|---|
| **Kotlin** and the Kotlin standard library | the programming language | Apache License 2.0 |
| **Jetpack Compose** (UI, Foundation, Material 3) and the Compose BOM | screens | Apache License 2.0 (Google / AndroidX) |
| **AndroidX** Activity-Compose, Core-KTX | basic Android support | Apache License 2.0 (Google / AndroidX) |
| **Android Gradle Plugin** (build tool only) | building the APK | Apache License 2.0 |

## The Apache License 2.0

Many parts above use the Apache License 2.0. Its full text is in
[`third-party-licenses/Apache-2.0-PDF.js.txt`](third-party-licenses/Apache-2.0-PDF.js.txt) (the standard text, unchanged).
You may obtain the same text at https://www.apache.org/licenses/LICENSE-2.0 .

## The SIL Open Font License

The cursive font is used and shipped under the SIL Open Font License 1.1 (text in `third-party-licenses/Playwrite-FR-Trad-OFL.txt`).
The font is not sold on its own and keeps its original name and notice.

## Something missing?

If you wrote something used here and it is not credited correctly, please open an Issue on the project page and it will be fixed.
