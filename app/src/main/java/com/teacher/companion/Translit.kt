package com.teacher.companion

// Arabic names to the Algerian French-style Latin spelling (ch, dj, ou, g ...), ported from the Name Slips app.
// Order of trust: the teacher's own corrections > common first names > letter rules. No pupils' name list is shipped.

private val COMMON_NAMES = mapOf(
    "محمد" to "Mohamed", "أحمد" to "Ahmed", "احمد" to "Ahmed", "علي" to "Ali", "عمر" to "Omar", "يوسف" to "Youcef",
    "ابراهيم" to "Ibrahim", "إبراهيم" to "Ibrahim", "اسماعيل" to "Ismail", "إسماعيل" to "Ismail", "إسحاق" to "Ishaq", "اسحاق" to "Ishaq",
    "يعقوب" to "Yaakoub", "آدم" to "Adem", "ادم" to "Adem", "أدم" to "Adem", "أمين" to "Amine", "امين" to "Amine",
    "ياسين" to "Yacine", "رياض" to "Riad", "سفيان" to "Sofiane", "أنس" to "Anes", "انس" to "Anes", "أيوب" to "Ayoub",
    "ايوب" to "Ayoub", "إلياس" to "Ilyes", "الياس" to "Ilyas", "هشام" to "Hichem", "وليد" to "Walid", "خالد" to "Khaled",
    "مصطفى" to "Mustapha", "مراد" to "Mourad", "كريم" to "Karim", "رضا" to "Rida", "حمزة" to "Hamza", "زكرياء" to "Zakaria",
    "زكريا" to "Zakaria", "بلال" to "Bilal", "نبيل" to "Nabil", "سمير" to "Samir", "فارس" to "Fares", "جمال" to "Djamel",
    "نور" to "Nour", "نورالدين" to "Noureddine", "صلاح" to "Salah", "عادل" to "Adel", "طارق" to "Tarek", "منير" to "Mounir",
    "رشيد" to "Rachid", "عبدالله" to "Abdellah", "عبد الله" to "Abdellah", "عبد القادر" to "Abdelkader", "عبد الرحمن" to "Abderrahmane", "عبد الرحيم" to "Abderrahim",
    "عبد المالك" to "Abdelmalek", "عبد الحق" to "Abdelhak", "عبد النور" to "Abdennour", "عبد الباسط" to "Abdelbasset", "عبد الصمد" to "Abdessamad", "عبد الرزاق" to "Abderrazak",
    "عبد الكريم" to "Abdelkrim", "عبد العزيز" to "Abdelaziz", "عبد الجليل" to "Abdeldjalil", "عبد السميع" to "Abdessamie", "معاذ" to "Mouad", "أسامة" to "Oussama",
    "اسامة" to "Oussama", "عماد" to "Imad", "الدين" to "Eddine", "سيف" to "Seif", "ريان" to "Rayane", "وسيم" to "Wassim",
    "فاطمة" to "Fatima", "عائشة" to "Aicha", "عيشة" to "Aicha", "خديجة" to "Khadidja", "مريم" to "Meriem", "زينب" to "Zineb",
    "أسماء" to "Asma", "اسماء" to "Asma", "سارة" to "Sara", "ساره" to "Sara", "إيمان" to "Imane", "ايمان" to "Imane",
    "أمينة" to "Amina", "امينة" to "Amina", "آية" to "Aya", "اية" to "Aya", "هبة" to "Hiba", "نسرين" to "Nesrine",
    "ياسمين" to "Yasmine", "لينا" to "Lina", "رانيا" to "Rania", "ملاك" to "Malak", "ميسم" to "Maissem", "هاجر" to "Hadjer",
    "شيماء" to "Chaimaa", "رحمة" to "Rahma", "نسيمة" to "Nassima", "سلمى" to "Salma", "إسراء" to "Israa", "اسراء" to "Israa",
    "إسرا" to "Isra", "رميساء" to "Roumaissa", "وئام" to "Wiam", "دعاء" to "Douaa", "أميرة" to "Amira", "اميرة" to "Amira",
    "نهى" to "Noha", "منال" to "Manel", "صفاء" to "Safaa", "نادية" to "Nadia", "كوثر" to "Kaouther", "أسيل" to "Assil",
    "اسيل" to "Assil", "جنات" to "Djenat", "تسنيم" to "Tasnim", "إناس" to "Inas", "ايناس" to "Inas", "إيناس" to "Inas",
    "نورهان" to "Nourhane", "سندس" to "Soundous", "وفاء" to "Wafaa", "هديل" to "Hadil", "غفران" to "Ghofrane", "بشرى" to "Bouchra",
    "حنان" to "Hanane", "سعاد" to "Souad", "زهرة" to "Zahra", "الزهراء" to "Ezzahra", "أيمن" to "Aymen", "ايمن" to "Aymen",
    "حمادي" to "Hamadi", "حمدي" to "Hamdi", "الهدى" to "Elhouda", "عصام" to "Issam", "سنوسي" to "Snoussi", "حياة" to "Hayat",
    "سعد" to "Saad", "إكرام" to "Ikram", "اكرام" to "Ikram", "فريال" to "Ferial", "سيرين" to "Cirine", "ياسر" to "Yasser",
    "صبري" to "Sabri", "إسلام" to "Islam", "اسلام" to "Islam", "براء" to "Baraa", "جمانة" to "Djoumana", "سجود" to "Sojoud",
    "أنفال" to "Anfal", "انفال" to "Anfal", "رنيم" to "Ranim", "رؤية" to "Rouya", "قطر الندى" to "Katr Ennada", "سلاف" to "Sellaf",
    "عفيف" to "Afif", "إياد" to "Iyad", "اياد" to "Iyad", "حذيفة" to "Houdaifa", "أميمة" to "Oumaima", "اميمة" to "Omaima",
    "معمر" to "Maamar", "خيرة" to "Kheira", "ربيعة" to "Rabiaa", "جيلالي" to "Djilali", "تنهينان" to "Tinhinan", "رحاب" to "Rihab",
    "أنيس" to "Anis", "انيس" to "Anis", "مهدي" to "Mehdi", "عبد الرؤوف" to "Abderraouf", "نور الهدى" to "Nour Elhouda", "نورالهدى" to "Nour Elhouda",
    "شهد" to "Chahd", "جود" to "Djoud", "ريم" to "Rim", "أسيا" to "Assia", "آسيا" to "Assia")

private val LETTERS = mapOf('ا' to "a", 'أ' to "a", 'إ' to "i", 'آ' to "a", 'ء' to "", 'ؤ' to "ou", 'ئ' to "i", 'ب' to "b", 'ت' to "t", 'ث' to "t", 'ج' to "dj", 'ح' to "h", 'خ' to "kh",
    'د' to "d", 'ذ' to "d", 'ر' to "r", 'ز' to "z", 'س' to "s", 'ش' to "ch", 'ص' to "s", 'ض' to "d", 'ط' to "t", 'ظ' to "d", 'ع' to "a", 'غ' to "gh", 'ف' to "f",
    'ق' to "k", 'ك' to "k", 'ل' to "l", 'م' to "m", 'ن' to "n", 'ه' to "h", 'ة' to "a", 'و' to "ou", 'ي' to "i", 'ى' to "a")
private const val SHADDA = 'ّ'
private val LONG_LETTERS = setOf('ا', 'أ', 'إ', 'آ', 'و', 'ي', 'ى', 'ة', 'ع', 'ؤ', 'ئ')

/** Removes short vowel marks and tatweel (the shadda is kept: it doubles the letter). */
fun cleanArabic(s: String) = s.replace(Regex("[\\u064B-\\u0650\\u0652\\u0640]"), "").replace(Regex("\\s+"), " ").trim()

/** "عبد X" / "أبو X" are one name. */
fun arabicWords(s: String): List<String> {
    val out = mutableListOf<String>()
    for (w in cleanArabic(s).split(' ').filter { it.isNotEmpty() }) {
        if (out.isNotEmpty() && out.last() in listOf("عبد", "ابو", "أبو")) out[out.lastIndex] = out.last() + " " + w else out.add(w)
    }
    return out
}

private fun cap(w: String) = w.replaceFirstChar { it.uppercase() }
private fun vowelEnd(s: String) = s.isNotEmpty() && s.last() in "aeiou"

private fun rules(word: String, family: Boolean): String {
    var w = word
    var pre = ""
    if (w.startsWith("عبد ")) {
        pre = "Abd"; w = w.drop(4)
        if (w.startsWith("ال")) { pre += "el"; w = w.drop(2) }
        return cap(pre + rules(w, family).lowercase())
    }
    if (w.startsWith("ال") && w.length > 3) { pre = "El "; w = w.drop(2) }
    else if (w.startsWith("بو") && w.length > 3) { pre = "Bou"; w = w.drop(2) }
    else if (w.startsWith("بل") && w.length > 4) { pre = "Bel"; w = w.drop(2) }
    else if (w == "بن") return "Ben"
    var out = ""
    fun cons(x: Char?) = x != null && x !in LONG_LETTERS && x != SHADDA
    for (i in w.indices) {
        val c = w[i]
        val nx = w.getOrNull(i + 1)
        if (c == SHADDA) {
            val m = Regex("(ch|dj|kh|gh|[a-z])$").find(out)
            if (m != null && !vowelEnd(out)) out += m.value.takeLast(1)
            continue
        }
        var l = LETTERS[c]
        if (l == null) { out += c; continue }
        if (c == 'و') l = if (i == 0) "ou" else if (nx == 'ا' && vowelEnd(out)) "w" else "ou"
        if (c == 'ي') l = if (i == 0 || nx == 'ا' || nx == 'و') "y" else "i"
        if (c == 'ع') l = if (i == 0) "a" else if (vowelEnd(out)) "" else if (cons(nx)) "\u0001" else "a"
        if (c == 'ة') l = if (w.getOrNull(i - 1) == 'ا') "t" else "a"
        if (c == 'ق') l = if (family) "g" else if (i == w.lastIndex) "q" else "k"
        out += l
        // Arabic does not write short vowels: "e" after the first consonant and before a last consonant pair
        if (cons(c) && cons(nx) && (i == 0 || i == w.length - 2)) out += "e"
    }
    out = out.replace(Regex("([aeiou])s([aeiou])"), "$1ss$2").replace(Regex("aa+"), "a").replace("\u0001", "aa").replace(Regex("ii+"), "i")
        .replace("eou", "ou").replace("iy", "i").replace(Regex("e$"), "").replace(Regex("ch$"), "che")
    return if (pre.isNotEmpty() && pre != "El ") pre + out else pre + cap(out)
}

/** One word, with [mine] = the teacher's own corrections {arabic: latin}. The flag says whether the app is sure. */
fun spellWord(w: String, family: Boolean, mine: Map<String, String>): Pair<String, Boolean> {
    val known = mine[w] ?: COMMON_NAMES[w] ?: COMMON_NAMES[w.replace(" ", "")]
    return if (known != null) known to true else rules(w, family) to false
}
