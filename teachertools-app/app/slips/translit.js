// Name Slips – Arabic names to the Algerian French-style Latin spelling the teacher uses (ch for ش, dj for ج, ou for و, ...).
// Order of trust: the teacher's own corrections > his corrected class lists (names-dict.json) > common names below > letter rules.
(function (root) {
  'use strict';

  // common Algerian first names, as they are usually written on Algerian school lists
  const COMMON = {
    'محمد': 'Mohamed', 'أحمد': 'Ahmed', 'احمد': 'Ahmed', 'علي': 'Ali', 'عمر': 'Omar', 'يوسف': 'Youcef', 'ابراهيم': 'Ibrahim', 'إبراهيم': 'Ibrahim',
    'اسماعيل': 'Ismail', 'إسماعيل': 'Ismail', 'إسحاق': 'Ishaq', 'اسحاق': 'Ishaq', 'يعقوب': 'Yaakoub', 'آدم': 'Adem', 'ادم': 'Adem', 'أدم': 'Adem',
    'أمين': 'Amine', 'امين': 'Amine', 'ياسين': 'Yacine', 'رياض': 'Riad', 'سفيان': 'Sofiane', 'أنس': 'Anes', 'انس': 'Anes', 'أيوب': 'Ayoub', 'ايوب': 'Ayoub',
    'إلياس': 'Ilyes', 'الياس': 'Ilyas', 'هشام': 'Hichem', 'وليد': 'Walid', 'خالد': 'Khaled', 'مصطفى': 'Mustapha', 'مراد': 'Mourad', 'كريم': 'Karim',
    'رضا': 'Rida', 'حمزة': 'Hamza', 'زكرياء': 'Zakaria', 'زكريا': 'Zakaria', 'بلال': 'Bilal', 'نبيل': 'Nabil', 'سمير': 'Samir', 'فارس': 'Fares',
    'جمال': 'Djamel', 'نور': 'Nour', 'نورالدين': 'Noureddine', 'صلاح': 'Salah', 'عادل': 'Adel', 'طارق': 'Tarek', 'منير': 'Mounir', 'رشيد': 'Rachid',
    'عبدالله': 'Abdellah', 'عبد الله': 'Abdellah', 'عبد القادر': 'Abdelkader', 'عبد الرحمن': 'Abderrahmane', 'عبد الرحيم': 'Abderrahim',
    'عبد المالك': 'Abdelmalek', 'عبد الحق': 'Abdelhak', 'عبد النور': 'Abdennour', 'عبد الباسط': 'Abdelbasset', 'عبد الصمد': 'Abdessamad',
    'عبد الرزاق': 'Abderrazak', 'عبد الكريم': 'Abdelkrim', 'عبد العزيز': 'Abdelaziz', 'عبد الجليل': 'Abdeldjalil', 'عبد السميع': 'Abdessamie',
    'معاذ': 'Mouad', 'أسامة': 'Oussama', 'اسامة': 'Oussama', 'عماد': 'Imad', 'الدين': 'Eddine', 'سيف': 'Seif', 'ريان': 'Rayane', 'وسيم': 'Wassim',
    'فاطمة': 'Fatima', 'عائشة': 'Aicha', 'عيشة': 'Aicha', 'خديجة': 'Khadidja', 'مريم': 'Meriem', 'زينب': 'Zineb', 'أسماء': 'Asma', 'اسماء': 'Asma',
    'سارة': 'Sara', 'ساره': 'Sara', 'إيمان': 'Imane', 'ايمان': 'Imane', 'أمينة': 'Amina', 'امينة': 'Amina', 'آية': 'Aya', 'اية': 'Aya', 'هبة': 'Hiba',
    'نسرين': 'Nesrine', 'ياسمين': 'Yasmine', 'لينا': 'Lina', 'رانيا': 'Rania', 'ملاك': 'Malak', 'ميسم': 'Maissem', 'هاجر': 'Hadjer', 'شيماء': 'Chaimaa',
    'رحمة': 'Rahma', 'نسيمة': 'Nassima', 'سلمى': 'Salma', 'إسراء': 'Israa', 'اسراء': 'Israa', 'إسرا': 'Isra', 'رميساء': 'Roumaissa', 'وئام': 'Wiam',
    'دعاء': 'Douaa', 'أميرة': 'Amira', 'اميرة': 'Amira', 'نهى': 'Noha', 'منال': 'Manel', 'صفاء': 'Safaa', 'نادية': 'Nadia', 'كوثر': 'Kaouther',
    'أسيل': 'Assil', 'اسيل': 'Assil', 'جنات': 'Djenat', 'تسنيم': 'Tasnim', 'إناس': 'Inas', 'ايناس': 'Inas', 'إيناس': 'Inas', 'نورهان': 'Nourhane',
    'سندس': 'Soundous', 'وفاء': 'Wafaa', 'هديل': 'Hadil', 'غفران': 'Ghofrane', 'بشرى': 'Bouchra', 'حنان': 'Hanane', 'سعاد': 'Souad', 'زهرة': 'Zahra',
    'الزهراء': 'Ezzahra', 'أيمن': 'Aymen', 'ايمن': 'Aymen', 'حمادي': 'Hamadi', 'حمدي': 'Hamdi', 'الهدى': 'Elhouda', 'عصام': 'Issam', 'سنوسي': 'Snoussi', 'حياة': 'Hayat', 'سعد': 'Saad', 'إكرام': 'Ikram', 'اكرام': 'Ikram',
    'فريال': 'Ferial', 'سيرين': 'Cirine', 'ياسر': 'Yasser', 'صبري': 'Sabri', 'إسلام': 'Islam', 'اسلام': 'Islam', 'براء': 'Baraa', 'جمانة': 'Djoumana',
    'سجود': 'Sojoud', 'أنفال': 'Anfal', 'انفال': 'Anfal', 'رنيم': 'Ranim', 'رؤية': 'Rouya', 'قطر الندى': 'Katr Ennada', 'سلاف': 'Sellaf', 'عفيف': 'Afif',
    'إياد': 'Iyad', 'اياد': 'Iyad', 'حذيفة': 'Houdaifa', 'أميمة': 'Oumaima', 'اميمة': 'Omaima', 'معمر': 'Maamar', 'خيرة': 'Kheira', 'ربيعة': 'Rabiaa',
    'جيلالي': 'Djilali', 'تنهينان': 'Tinhinan', 'رحاب': 'Rihab', 'أنيس': 'Anis', 'انيس': 'Anis', 'مهدي': 'Mehdi', 'عبد الرؤوف': 'Abderraouf', 'نور الهدى': 'Nour Elhouda', 'نورالهدى': 'Nour Elhouda', 'شهد': 'Chahd', 'جود': 'Djoud', 'ريم': 'Rim', 'أسيا': 'Assia', 'آسيا': 'Assia'
  };

  const LETTERS = {
    'ا': 'a', 'أ': 'a', 'إ': 'i', 'آ': 'a', 'ء': '', 'ؤ': 'ou', 'ئ': 'i', 'ب': 'b', 'ت': 't', 'ث': 't', 'ج': 'dj', 'ح': 'h', 'خ': 'kh',
    'د': 'd', 'ذ': 'd', 'ر': 'r', 'ز': 'z', 'س': 's', 'ش': 'ch', 'ص': 's', 'ض': 'd', 'ط': 't', 'ظ': 'd', 'ع': 'a', 'غ': 'gh', 'ف': 'f',
    'ق': 'k', 'ك': 'k', 'ل': 'l', 'م': 'm', 'ن': 'n', 'ه': 'h', 'ة': 'a', 'و': 'ou', 'ي': 'i', 'ى': 'a'
  };
  const LONG = new Set(['ا', 'أ', 'إ', 'آ', 'و', 'ي', 'ى', 'ة', 'ع', 'ؤ', 'ئ']);
  const isArabic = s => /[؀-ۿ]/.test(s);
  const clean = s => String(s || '').replace(/[ً-ِْـ]/g, '').replace(/\s+/g, ' ').trim();   // short vowel marks, tatweel (shadda kept)

  /** "عبد X" / "أبو X" are one name. */
  function tokens(s) {
    const out = [];
    for (const w of clean(s).split(' ').filter(Boolean)) {
      if (out.length && /^(عبد|ابو|أبو)$/.test(out[out.length - 1])) out[out.length - 1] += ' ' + w;
      else out.push(w);
    }
    return out;
  }

  const cap = w => w ? w.charAt(0).toUpperCase() + w.slice(1) : w;

  /** Letter rules for a word nobody has spelt yet: consonants get an "a"/"e" between them, French-style (ss between vowels, ou, ch, dj). */
  function rules(word, fam) {
    let w = word, pre = '';
    if (/^عبد /.test(w)) { pre = 'Abd'; w = w.slice(4); if (w.startsWith('ال')) { pre += 'el'; w = w.slice(2); } return cap(pre + rules(w, fam).toLowerCase()); }
    if (w.startsWith('ال') && w.length > 3) { pre = 'El '; w = w.slice(2); }
    else if (/^بو./.test(w) && w.length > 3) { pre = 'Bou'; w = w.slice(2); }
    else if (/^بل./.test(w) && w.length > 4) { pre = 'Bel'; w = w.slice(2); }
    else if (/^بن$/.test(w)) return 'Ben';
    const ch = [...w];
    let out = '';
    for (let i = 0; i < ch.length; i++) {
      const c = ch[i], nx = ch[i + 1];
      if (c === 'ّ') { const m = out.match(/(ch|dj|kh|gh|[a-z])$/); if (m && !/[aeiou]$/.test(out)) out += m[1].slice(-1); continue; }
      let l = LETTERS[c]; if (l == null) { out += c; continue; }
      const cons = x => x && !LONG.has(x) && x !== 'ّ';
      if (c === 'و') l = (i === 0) ? 'ou' : (nx === 'ا' && /[aeiou]$/.test(out) ? 'w' : 'ou');
      if (c === 'ي') l = (i === 0 || nx === 'ا' || nx === 'و') ? 'y' : 'i';
      if (c === 'ع') l = (i === 0 || /[aeiou]$/.test(out)) ? (i === 0 ? 'a' : '') : (cons(nx) ? '\u0001' : 'a');   // Saad, Maamar
      if (c === 'ة') l = (ch[i - 1] === 'ا') ? 't' : 'a';                                                         // Hayat, Nadjat; Fatima
      if (c === 'ق') l = fam ? 'g' : (i === ch.length - 1 ? 'q' : 'k');                                          // Ishaq, Katr
      out += l;
      // Arabic does not write short vowels: "e" after the first consonant (for example Salma, Hamza) and before a last consonant pair
      if (cons(c) && cons(nx) && (i === 0 || i === ch.length - 2)) out += 'e';
    }
    out = out.replace(/([aeiou])s([aeiou])/g, '$1ss$2').replace(/aa+/g, 'a').replace(/\u0001/g, 'aa').replace(/ii+/g, 'i').replace(/eou/g, 'ou').replace(/iy/g, 'i').replace(/e$/, '').replace(/ch$/, 'che');
    return (pre === 'El ' ? 'El ' : pre) + (pre && pre !== 'El ' ? out : cap(out));
  }

  /** dict = {family, given, words} (from the teacher's lists) + mine = the teacher's own fixes {arabic: english}. */
  function make(dict, mine) {
    dict = dict || {}; mine = mine || {};
    const fam = dict.family || {}, giv = dict.given || {}, wds = dict.words || {};
    const word = (w, isFam) => mine[w] || wds[w] || COMMON[w] || COMMON[w.replace(/ /g, '')] || rules(w, isFam);
    /** One part (family OR given name): whole part first, else word by word. */
    function part(s, isFamily) {
      const c = clean(s); if (!c) return '';
      if (mine[c]) return mine[c];
      const whole = isFamily ? fam[c] : giv[c];
      if (whole) return whole;
      if (!isFamily && COMMON[c]) return COMMON[c];
      return tokens(c).map(w => word(w, isFamily)).join(' ');
    }
    /** family + given (two columns) -> "Family Given"; a single cell: the first word is taken as the family name only if it is known as one. */
    function name(family, given) {
      if (given != null && String(given).trim()) {
        const whole = clean(family + ' ' + given);
        return mine[whole] || (part(family, true) + ' ' + part(given, false)).trim();
      }
      const c = clean(family); if (!c) return '';
      if (mine[c]) return mine[c];
      const t = tokens(c);
      for (let k = Math.min(3, t.length - 1); k >= 1; k--) {         // longest known family name at the start
        const f = t.slice(0, k).join(' ');
        if (fam[f] || mine[f]) return (part(f, true) + ' ' + part(t.slice(k).join(' '), false)).trim();
      }
      return t.map(word).join(' ');
    }
    return { name, part, word, rules };
  }

  /** English list tidied: spaces, capitals (also after - and '), particles kept as written by Algerian lists (Ben, El, Bou...). */
  function tidy(s) {
    return String(s || '').replace(/\s+/g, ' ').trim().toLowerCase()
      .replace(/(^|[\s\-'])([a-zà-ÿ])/g, (m, a, b) => a + b.toUpperCase());
  }

  /** The teacher corrected a name: remember the whole name, and each word too when the words line up one to one. */
  function learn(mine, family, given, english) {
    const ar = clean((family || '') + ' ' + (given || '')), en = String(english || '').replace(/\s+/g, ' ').trim();
    if (!ar || !en) return mine;
    mine[ar] = en;
    const aw = [...tokens(family || ''), ...tokens(given || '')], ew = en.split(' ');
    if (aw.length === ew.length) aw.forEach((a, i) => { mine[a] = ew[i]; });
    return mine;
  }

  const api = { make, tidy, learn, isArabic, tokens, clean, COMMON };
  if (typeof module !== 'undefined' && module.exports) module.exports = api; else root.Translit = api;
})(this);
