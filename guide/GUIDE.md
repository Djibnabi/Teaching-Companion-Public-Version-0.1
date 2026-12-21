# Teaching Companion – the complete guide

**For Algerian primary-school English teachers (3PS, 4PS, 5PS).** Free to use, not for commercial use in any way.

> Every name in this guide is **invented** (pupils, school, directorate). The screenshots were made with a made-up class of 30 pupils. Your own screen shows your own classes.

This guide covers three programs:

| Program | Where it runs | What it is for |
|---|---|---|
| **Teaching Companion** | Windows PC, Android phone, Android tablet | Marks, grids, attendance, seating, timetable, class statistics |
| **Teacher Tools** | Windows PC | Exam Papers (a name band on every paper), Name Slips (cursive slips), Name Corrector (fix spelling once) |

---

## Contents

1. [Install](#1-install)
2. [First steps (PC, phone and tablet)](#2-first-steps)
3. [Teaching Companion on the PC](#3-teaching-companion-on-the-pc)
4. [Teaching Companion on the phone](#4-teaching-companion-on-the-phone)
5. [Teaching Companion on the tablet](#5-teaching-companion-on-the-tablet)
6. [Keeping your data safe: backup and sync](#6-keeping-your-data-safe)
7. [Teacher Tools – Exam Papers](#7-exam-papers)
8. [Teacher Tools – Name Slips](#8-name-slips)
9. [Teacher Tools – Name Corrector](#9-name-corrector)
10. [Questions and problems](#10-questions-and-problems)

---

## 1. Install

Go to the **Releases** page of the project:
`https://github.com/Djibnabi/Teaching-Companion-Public-Version-0.1/releases`

| File | For | How |
|---|---|---|
| `TeachingCompanion-….apk` | Android phone or tablet | Download it, open it, and allow "install from this source" if Android asks. |
| `TeachingCompanion-PC-portable-….zip` | Windows PC | Unzip anywhere (for example your Documents). Open `TeachingCompanion.exe`. Nothing is installed. |
| `TeacherTools-Setup.exe` | Windows PC | Run it. It installs Teacher Tools. |
| `TeacherTools-portable.exe` | Windows PC | Same program, nothing to install. |

**Windows warning.** The Windows files are free and not digitally signed (a signature costs money), so Windows shows "Windows protected your PC" the first time.

1. Click **More info**.
2. Click **Run anyway**.

Or, before opening: right-click the downloaded file → **Properties** → tick **Unblock** at the bottom → **OK**.

**Update or reinstall:** use the same Releases page. Inside each app, **About** opens it for you.
An Android update installs over the old one and keeps your data.

---

## 2. First steps

These steps are the same on the PC, the phone and the tablet.

### 2.1 Write your school on the printouts ("Header")
Menu **⋮** → **Header**. Write the directorate, the school, the school year and (if you like) your name. They appear on every grid and printout.

![The Header box](images/pc-18-header-dialog.png)

### 2.2 Choose the level, the class and the term
At the top:

- **1st / 2nd / 3rd Term** – the term you are working on.
- **3PS · 4PS · 5PS** – the level.
- **Group A · Group B** – the class. **+ Class** adds Group C, D, E and F if you have more than two classes in a level.

### 2.3 Add your pupils
Three ways:

- **+ Learners** – type or paste the full names, one per line, then **Add**.
- **Import list** – choose a class list, an Excel file, or a backup file.
- (Phone, menu) **Import classes (Arabic file)** – reads the Ministry marks file.

![Adding names, one per line](images/pc-10-add-learners.png)

Pupils get a class number (01, 02, …). The number stays the same all year, even if a pupil is removed, and it is the number printed on exam papers.

> **Tip – boys and girls.** Open the **Learner card**, choose the pupil, and tick **Boy** or **Girl**. The charts and the seating plan use it.

---

## 3. Teaching Companion on the PC

Open `TeachingCompanion.exe`. Only one copy can be open at a time.

![The grid entry screen](images/pc-01-grid.png)

The top bar has the terms, **A− / A+** (make the text smaller or bigger), **Sync now**, **Timetable**, the light/dark switch and the **⋮** menu. Under it you choose the level and the class, then the tab you want. Press **Ctrl+S** to jump to the search box.

### 3.1 Grid entry – the A, B, C, D evaluation grid
The grid has the Ministry's three skills: **Oral Interaction**, **Written Comprehension** and **Written Production**. Choose a skill, then give each pupil a letter for each criterion.

- Click a box to go **A → B → C → D → empty**. Or click a box and press the letter on your keyboard.
- **→ next criterion / ↓ next learner** decides where the cursor goes after you type a letter.
- The **stars** next to the name (1 to 5) are for your own follow-up.
- A wrong letter? **Ctrl+Z** (or the **Undo** bar at the bottom) takes it back.

**5PS – A.L.O exam.** On 5PS there is an extra button, **🅰 A.L.O exam**. It is a separate grid for the A.L.O exam criteria, with letters only. It does not change the normal grid or any mark.

![5PS grid with the A.L.O exam button](images/pc-15-5ps-grid-alo.png)

![The A.L.O exam grid, with a summary row for the class](images/pc-16-alo-exam.png)

### 3.2 Learner card
Choose a pupil in the list to see their whole year at a glance: the three skills, term by term, and the overall percentage. Use **All terms**, **Term 1**, **Term 2**, **Term 3** or **End of year**.

![A learner card](images/pc-03-learner-card.png)

### 3.3 Marks notebook
The notebook is the Ministry's marks table. For each pupil type **Oral**, **Reading**, **Writing** and **Exam**, each out of 10.

![Marks notebook for 4PS A](images/pc-04-notebook-4ps.png)

- **Result** = ((Oral + Reading + Writing) ÷ 3 + Exam) ÷ 2. A result below 5 is shown in red.
- **Bonus** (−1 / +1): press the red or blue circle, then choose which mark gets it (**O**, **R** or **W**; never the exam). A mark never goes below 0 or above 10.
- **Remark**: the app writes one from the result ("A good pupil.", "Average.", "Not enough.", and so on) with a small *auto* tag. You can choose a different one from the list.
- **Exam absence**: in the Exam box type **j** (justified) or **u** (unjustified). The box shows "Justified absence". The pupil has no exam mark, no result, and is not counted as a failure. **Delete** removes it.
- **Keyboard**: **Ctrl+O** oral, **Ctrl+R** reading, **Ctrl+W** writing, **Ctrl+E** exam jump to that box. Without clicking anything: **Ctrl+S**, type a name, **Enter**, then Ctrl+O/R/W/E.
- **Marks table / Suggested marks**: the grey numbers in an empty box are *suggestions* worked out from your A–D grid (A = 10, B = 7.5, C = 5, D = 2.5, averaged per skill; the exam is never suggested). The **Suggested marks** tab shows them all. **Fill empty marks** copies them into the empty boxes only; **Overwrite all marks** replaces every mark and asks first. Type your own mark over a grey number at any time.
- **Export notebook PDF** prints the table.

![3PS notebook: the grey numbers are suggestions from the grid](images/pc-02-notebook.png)

### 3.4 Class insights
Charts for the whole class, for the exam and for the final result.

![Class insights](images/pc-05-class-insights.png)

- Four tiles: number of learners (girls and boys), exam average, final-result average, percentage of success.
- A **pie chart** of marks by whole number, for the exam and for the final result.
- The green/red bar shows success (5 or more) and failure (under 5). Press **Success** or **Failures** to see the names, ages and marks.
- Pupils absent from the exam are listed apart, with **Justified** / **Unjustified** buttons.
- **Teacher's remark** – write your own, or press **Write a draft for me** and the app writes one from the figures (it also lists pupils under 5).
- At the bottom, **Girls and boys, other classes and levels** compares groups.

![Success, failures and the teacher's remark](images/pc-05b-insights-scroll.png)

**Excel.** **Excel – this class** and **Excel – all classes** each save **two** Excel files: one in English, one in Arabic (right-to-left, with the pupils' Arabic names when you have them). They are ready to print.

### 3.5 Participation
Tap **+1** each time a pupil answers, reads, or comes to the board. **−** takes one back. Badges appear at 5, 10 and 20. It is for your own follow-up and never changes a mark.

![Participation](images/pc-06-participation.png)

### 3.6 Attendance
![Attendance](images/pc-07-attendance.png)

- **Tap a name** to mark the pupil absent today. Tap again to undo.
- The **orange clock** means "arrived late now". Tap an absent pupil who arrives: the app records the time.
- **✓ Done** saves the day (only the absent and late pupils are stored).
- **📋 Report** shows the pupils' absences and late arrivals with their dates.
- The date and time are filled in for you. If today's lesson is in your timetable, the right class opens by itself shortly before the lesson. At the end of the lesson the app asks you to confirm today's absences.
- **Menu → Monthly attendance sheet** prints a month of absences and lates for a class.

### 3.7 Quick oral
For marking oral work fast. Choose a pupil and give A, B, C or D to each criterion.

![Quick oral](images/pc-08-quick-oral.png)

At the top, the three skill boxes show the pupil's score out of 10 and a short remark (for example "Not enough" or "Average"). **Next learner ►** moves on. The marks are the same as in Grid entry.

### 3.8 Pick a learner and Timer

- **🎲 Pick a learner** chooses a pupil at random among the pupils who are **present today**. Nobody is picked twice until everyone has had a turn. **+1 participation** gives a point at once.
- **⏱ Timer** is a big countdown for activities, with a beep at the end.

![Pick a learner](images/pc-11-pick-learner.png)

### 3.9 Timetable
Press **Timetable** at the top.

**Main timetable** – enter your weekly lessons once (Sunday to Thursday: school, level, class, time). It repeats every week.

![Main timetable](images/pc-12-timetable-main.png)

**Week by week** – the same lessons with the dates. **Press and hold a lesson and drag it to another day** to move it for this week only (it turns amber). The built-in calendar already shows national days and school holidays in green ("No school · Winter holiday").

![Week by week](images/pc-13-timetable-week.png)

Also in the timetable: **🖨 Print this week**, **Calendar** (add your own days off and events), **School hours**, and the **Ramadan timetable** (shorter school hours; lessons shrink to fit).

### 3.10 Search and recent pupils
Type in the search box (or press **Ctrl+S**). Other classes with the same name are shown under "Also found in". The last pupils you opened appear as buttons next to **Recent**.

![Searching](images/pc-17-search.png)

### 3.11 The ⋮ menu

![The menu](images/pc-14-menu.png)

- **Shared folder (Google Drive)…**, **Auto-sync**, **Open shared folder** – see [section 6](#6-keeping-your-data-safe).
- **Header** – school, directorate, year, your name.
- **Backup now** – a safety copy.
- **Missing marks (all classes)** – lists who still has no mark.
- **Monthly attendance sheet** – a month of absences.
- **Theme** – follow the system, light or dark.
- **Export Excel workbook / Export grid PDF / Export end-of-year cards** – for this class, or for all classes.
- **Fill the Ministry marks file (Arabic Excel)** – puts your marks into the Ministry's file.
- **Open exports folder** – where all your Excel and PDF files are saved.
- **ⓘ About** – licence and the link to the project page.

![About](images/pc-19-about.png)

---

## 4. Teaching Companion on the phone

On a narrow screen (a phone) the app uses a simpler layout with four tabs at the bottom: **Today**, **Attendance**, **Marks** and **Insights**. Everything else is in the **⋮** menu at the top right.

Everything you can do on the PC you can do on the phone: the same data, the same marks.

### 4.1 Today
Your lessons for today (from the timetable), with quick buttons for **Timetable**, **Pick** (a random pupil) and **Timer**. Tap a lesson to open that class on Attendance.

![Today](images/phone-02-today.png)

### 4.2 Choose the class
Tap the class button at the top left (for example "3PS A · Term 1"). Choose the school, the level, the group (the **+** adds another class) and the term, then **Show 3PS A**.

![Choose class](images/phone-03-class-sheet.png)

### 4.3 Marks
Under **Marks** there are three views: **Notebook**, **Grid entry** and **Quick oral**.

**Notebook.** Tap a box (Oral, Read, Write or Exam). A number pad opens: type the mark (the buttons **.25**, **.5**, **.75** help with decimals; **Abs.** marks an exam absence). **Next ►** goes to the next box, then the next pupil. The result appears at the top right of each pupil.

![Notebook](images/phone-04-notebook.png)

![The number pad](images/phone-05-keypad.png)

**Grid entry.** Choose the skill, then the criterion with the arrows. Each pupil has A, B, C and D buttons.

![Grid entry](images/phone-09-grid.png)

**Quick oral.** One pupil at a time: A to D for every criterion, **Next ►** for the next pupil. The three boxes at the top show the pupil's score for each skill.

![Quick oral](images/phone-07-quick-oral.png)

### 4.4 Attendance
Tap a name to mark the pupil absent. The orange clock marks "arrived late". **✓ Done** saves, **📋 Report** shows the list.

![Attendance](images/phone-06-attendance.png)

### 4.5 Insights
The same class statistics as on the PC (tiles, pie charts, success and failures, remark draft, Excel files).

![Insights](images/phone-08-insights.png)

### 4.6 The ⋮ menu: Seating, Participation, Timetable, backups
![The menu](images/phone-10-menu.png)

**Seating.** Press and hold a name, then drag it to a desk. Girls are pink, boys are blue. Pupils with no gender set are listed under "Boys / not set". Use **−** / **+** and the bin on a row to change the number of desks in it. **Add a row at the back** gives extra rows for a large class.

![Seating](images/phone-12-seating.png)

**Participation.** The same +1 counter as on the PC.

![Participation](images/phone-13-participation.png)

**Timetable.** Same as on the PC: main timetable, week by week (press and hold to move a lesson), calendar, school hours, Ramadan.

![Timetable](images/phone-11-timetable.png)

### 4.7 A new school year
Menu → **Start a new school year…**. A backup is saved first, then the marks, notes and notebook are cleared. The pupils and the seating plans stay, and the classes are numbered again.

### 4.8 Weekly backup message
About once a week the app saves a safety copy in your **Downloads/TeachingCompanion** folder and tells you. **Send to Drive** lets you keep a copy on Google Drive. **Later** closes the message.

![Weekly backup](images/phone-01-backup-dialog.png)

### 4.9 Searching by voice
On the phone and the tablet there is a microphone in the search box. Say a pupil's name (English or French recogniser); the app finds the closest names in your current school and opens a clear match, or offers up to four choices. The first time, Android asks permission to use the microphone.

---

## 5. Teaching Companion on the tablet

A wide screen (tablet) shows the same tabs as the PC. The tablet works best held sideways (landscape).

![Grid entry on the tablet](images/tab-01-grid.png)

The features are the ones described in [section 3](#3-teaching-companion-on-the-pc), plus the phone's menu items (**Start a new school year**, **Trash**, **Seating**; see [section 4.6](#46-the--menu-seating-participation-timetable-backups)). What is different:

- Tap the boxes instead of clicking. The marks notebook uses a number pad.
- The tablet has the **🎤 microphone** in the search box and **🪑 Seating** as a tab.
- Press and hold a pupil's name in Participation, Attendance, Quick oral or the learner card to give **+1 participation**.

![Learner card](images/tab-02-learner-card.png)

![Marks notebook](images/tab-03-notebook.png)

![Class insights](images/tab-04-insights.png)

![Participation](images/tab-05-participation.png)

![Quick oral](images/tab-06-quick-oral.png)

![Attendance](images/tab-07-attendance.png)

![Seating plan: girls on the left, boys and "not set" on the right](images/tab-08-seating.png)

![Timetable](images/tab-09-timetable.png)

![The menu](images/tab-10-menu.png)

---

## 6. Keeping your data safe

Your marks live **on your device** (and in your own Google Drive if you use sync). Nothing is sent anywhere else.

### 6.1 Backups

- **Menu → Backup now** saves a copy. Do it often, and always before changing phone or computer.
- The Android app also makes a weekly copy by itself in **Downloads/TeachingCompanion**.
- To restore: **Import list** (PC) or the import option (phone) and choose a backup file.

### 6.2 Sync between the PC, the phone and the tablet
All devices use **one shared file** in a Google Drive folder.

1. **On the PC:** menu → **Shared folder (Google Drive)…** and choose a folder on your Google Drive (the Google Drive program for Windows must be installed). Keep **Auto-sync every 2 min** ON. **Sync now** forces it.
2. **On the phone or tablet:** menu → **Save sync file (first time)…** and choose the same Drive folder. After that, **Sync now** (menu or the round arrows at the top) does everything.
3. Start from the device that already has your pupils. The first sync copies them to the others.

How it protects you:

- If two devices changed **different** things, both changes are kept.
- If two devices changed the **same** mark, the **later** change wins.
- A missing value in the shared file is never taken as a deletion. Before each sync that changes something, a copy is saved first.
- **Undo** (**Ctrl+Z** on the PC, the bar at the bottom on Android) takes back your last change.

> The round arrows show a dot: grey = no sync file chosen, orange = changes not sent yet, green = up to date.

---

## 7. Exam Papers

**Teacher Tools → Exam Papers.** It puts a **name band** on top of your exam (or worksheet) for every pupil: the name in joined-up cursive, a line to copy it, the level, the class, the pupil's number and the school.

![Exam Papers](images/tt-01-start.png)

### 7.1 Make the papers

1. **The paper** – press **Open the exam or assessment…** and choose your file: Word (`.docx`), PDF, or a picture of the paper (`.jpg`, `.png`; choose all the pages at once). You can also drop the file onto the window.
2. **The class** – choose a class. The classes come from Teaching Companion (read only). If you do not use it, create your own list in **My classes** (section 7.3).
3. **School on the papers** – the name of the school written on every band.
4. **The type**
   - **Exam**: one A4 paper per pupil.
   - **Assessment / worksheet**: two A5 copies side by side on one landscape A4 sheet, with a dashed cutting line. The number of sheets is half the number of pupils.
5. **The pupils** – everyone is ticked. Untick pupils who are away, or add **spare copies without a name**.
6. Look at the preview on the right, then **Print** (to the printer you choose) or **Export as PDF**.

![Exam: one A4 paper for each pupil](images/tt-02-papers-preview.png)

![Assessment: two A5 copies on one A4 sheet](images/tt-03-papers-a5.png)

Good to know:

- If your file has several pages, each page gets a tick. A page that repeats page 1 starts unticked (some files hold two versions of the same exam).
- A page that is not A4 is fitted to the paper.
- Word files are converted with ONLYOFFICE, Microsoft Word or LibreOffice, whichever is installed.
- Your original file is only read, never changed.

### 7.2 A code on every copy
Every copy (and every spare) has a **code of 4 signs** in its band, next to the school. It is different on every copy and changes every time you make the papers. It is saved when you print or export.

**Check a code** tab: type the code from a paper. The app tells you whose copy it is (name, class, number, which paper, which date), or **never printed on this PC**. Use it when a paper looks prepared in advance, or when a paper got out. The list stays on this PC only.

![Check a code](images/tt-05-check-code.png)

### 7.3 My classes (when you do not use Teaching Companion)
**My classes** lets you keep your own class lists.

![My classes](images/tt-04-my-classes.png)

1. Type the **level** and the **class number**, then **Add the class**.
2. Put the names in: paste them (one per line), or import an Excel / CSV / text file. For an Excel file the app guesses the name column and the first row; you can change both.
3. You can rename, move up and down, delete (numbers never shift), **Sort A–Z**, or **Number again 1, 2, 3…**.

### 7.4 About
The **ⓘ** at the top right shows the version, the licences and the font credit. Nothing is sent anywhere.

![About](images/tt-06-about.png)

---

## 8. Name Slips

**Teacher Tools → Name Slips.** It prints cursive **name slips**: the name in black and a grey copy underneath for the pupil to trace. **16 slips per A4 page.** If one to three names would be left alone on a last page, they are shared out between the pages (33 names → 17 + 16).

![Name Slips](images/tt-10-slips-start.png)

### 8.1 Choose the names
Three ways:

- **From Teaching Companion…** – choose a class from the list.
- **Open a list (Excel, CSV, text)…** – an Excel file (all sheets), CSV, or text. The Ministry marks file works too: choose the class sheet.
- **Type or paste names** – one name per line.

![A class from Teaching Companion: 8 names, one page](images/tt-11-slips-class.png)

Put a **small label** on each slip (for example "4PS A"), and tick or untick **Grey copy to trace**.

### 8.2 Names written in Arabic
Choose **Arabic → English** and the app writes the names in Latin letters, Algerian style (ch, dj, ou…). If your names are already in English letters, choose **English → English** ("Tidy capitals" fixes things like `BEN ALI ahmed`).

![Pasting Arabic names](images/tt-12-slips-paste.png)

![Arabic names written in Latin letters](images/tt-13-slips-arabic.png)

### 8.3 Check and fix every name
The table shows **From the list** and **On the slip (you can change it)**. Click a name on the right, type the spelling you want and press Tab. **The app remembers your spelling next time.** Untick the pupils you do not want.

![Correcting a spelling: "Hedad" became "Haddad"](images/tt-14-slips-edit.png)

### 8.4 Print
Choose your printer and press **Print**, or **Save as PDF**. The preview on the right shows exactly what will be printed.

---

## 9. Name Corrector

**Teacher Tools → Name Corrector.** It fixes how a pupil's name is written **in Teaching Companion itself**. Fix a name once, and Teaching Companion, Exam Papers and Name Slips all use the new spelling.

![Name Corrector](images/tt-20-corrector.png)

**Fix one word in all names** – for a spelling that is wrong in many pupils: write the wrong word, the right word and press **Change it**. The changed names are shown (tick **only changed**).

![Bouzid → Bouzidi](images/tt-21-corrector-change.png)

**Or edit one name** directly in the table (the Arabic name too). You can search a name, choose one class, and press **↶** on a row to undo it, or **Undo all**.

**Save.**

- **Close Teaching Companion on the PC first.** The Save button works only when it is closed (two programs saving the same file would lose changes).
- A **safety copy** of your data is made before saving (the last 20 are kept: **Safety copies**).
- Only the names you changed are touched; marks are not.
- On the phone or tablet, the new spellings arrive at the next **Sync**.

![Saved](images/tt-22-corrector-saved.png)

---

## 10. Questions and problems

**"Windows protected your PC".** See [section 1](#1-install): More info → Run anyway.

**"Teaching Companion is already open".** Only one copy can run at a time. Look for the open window, or close it from the Task Manager.

**My phone does not show the PC marks.** Check that both use the **same Drive folder**, that the Google Drive program/app finished uploading, and press **Sync now** on both. If the phone keeps an old copy, open the folder in the Google Drive app once to refresh it.

**I deleted a pupil.** On the phone or tablet: menu → **Trash (deleted learners)…** restores them with their marks.

**Name Slips / Exam Papers do not show my classes.** They read Teaching Companion's data on the same PC. Open Teaching Companion once and add your pupils, or use **My classes**.

**Name Corrector will not save.** Close Teaching Companion on the PC, then press **Save**.

**An Android update will not install.** Never uninstall the app (that deletes its data). Make a **Backup now** first, then install the new file over the old one.

**Bug or idea.** Open an **Issue** on the project page: `https://github.com/Djibnabi/Teaching-Companion-Public-Version-0.1/issues`
**Please do not write pupils' names or marks in an issue.** Anyone can read it.

---

*Teaching Companion is free to use for teaching and may not be used commercially in any way. Licences and credits for everything it is built with are in `THIRD-PARTY-LICENSES.md`.*
