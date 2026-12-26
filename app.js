/* ============================================================
   Бонусные карты — вся логика приложения
   ============================================================ */
(function () {
  'use strict';

  // ---------- Константы ----------
  const STORAGE_KEY = 'bonus-cards-v1';
  const STORAGE_BACKUP_PREFIX = 'bonus-cards-v1-backup-';
  const COLORS = [
    { name: 'Фиолетовый', value: '#6d5efc' },
    { name: 'Синий', value: '#2563eb' },
    { name: 'Зелёный', value: '#16a34a' },
    { name: 'Красный', value: '#dc2626' },
    { name: 'Оранжевый', value: '#ea580c' },
    { name: 'Розовый', value: '#db2777' },
    { name: 'Бирюзовый', value: '#0d9488' },
    { name: 'Графит', value: '#334155' },
    { name: 'Золотой', value: '#b45309' }
  ];
  const FORMATS = ['auto', 'CODE128', 'EAN13', 'EAN8', 'UPC', 'CODE39', 'ITF14', 'QR'];
  const FORMAT_NAMES = {
    CODE128: 'Code 128', EAN13: 'EAN-13', EAN8: 'EAN-8', UPC: 'UPC-A', UPCE: 'UPC-E', 'UPC-E': 'UPC-E',
    CODE39: 'Code 39', ITF14: 'ITF-14', QR: 'QR-код'
  };
  // Подпись формата: 6 цифр в формате UPC — это сокращённый UPC-E
  function formatLabel(format, value) {
    if (format === 'UPC' && /^\d{6}$/.test(String(value || ''))) return 'UPC-E';
    return FORMAT_NAMES[format] || format;
  }
  const FORMAT_HINTS = {
    CODE128: 'Подойдёт любой номер: цифры, латинские буквы, знаки.',
    EAN13: 'Нужны 13 цифр с верной контрольной или ровно 12 — контрольная добавится сама.',
    EAN8: 'Нужны 8 цифр с верной контрольной или ровно 7 — контрольная добавится сама.',
    UPC: 'Нужны 12 цифр с верной контрольной, ровно 11 или 6 для сокращённого UPC-E.',
    CODE39: 'Цифры, заглавные латинские буквы и знаки - . $ / + %.',
    ITF14: 'Нужны 14 цифр с верной контрольной или ровно 13 — контрольная добавится сама.',
    QR: 'Подойдёт любой текст или ссылка. Если в штрихкоде магазина зашит URL — вставьте его сюда.'
  };

  // ---------- Умный поиск: раскладка, алфавит, похожие буквы ----------
  // Дублирует SmartSearch.kt в Android-приложении — меняйте обе реализации вместе.
  const SMART_LAYOUT = {
    q: 'й', w: 'ц', e: 'у', r: 'к', t: 'е', y: 'н', u: 'г', i: 'ш', o: 'щ', p: 'з',
    '[': 'х', ']': 'ъ', a: 'ф', s: 'ы', d: 'в', f: 'а', g: 'п', h: 'р', j: 'о', k: 'л',
    l: 'д', ';': 'ж', "'": 'э', z: 'я', x: 'ч', c: 'с', v: 'м', b: 'и', n: 'т', m: 'ь',
    ',': 'б', '.': 'ю'
  };
  const SMART_VISUAL = {
    a: 'а', b: 'в', c: 'с', e: 'е', h: 'н', k: 'к', m: 'м', o: 'о', p: 'р', t: 'т',
    x: 'х', y: 'у', '0': 'о', '3': 'з'
  };
  const SMART_TRANSLIT = {
    а: 'a', б: 'b', в: 'v', г: 'g', д: 'd', е: 'e', ё: 'e', ж: 'zh', з: 'z', и: 'i',
    й: 'y', к: 'k', л: 'l', м: 'm', н: 'n', о: 'o', п: 'p', р: 'r', с: 's', т: 't',
    у: 'u', ф: 'f', х: 'kh', ц: 'ts', ч: 'ch', ш: 'sh', щ: 'shch', ъ: '', ы: 'y',
    ь: '', э: 'e', ю: 'yu', я: 'ya'
  };

  function smartFold(s) {
    return s
      .replace(/shch/g, 'sch')
      .replace(/kh/g, 'h')
      .replace(/ts/g, 'c')
      .replace(/ks/g, 'x')
      .replace(/zz/g, 'cc')
      .replace(/([aeiou])y/g, '$1i');
  }

  function smartBase(raw) {
    return String(raw == null ? '' : raw).toLowerCase().replace(/ё/g, 'е');
  }

  function smartNormalize(raw, map) {
    const base = smartBase(raw);
    let s = '';
    for (const ch of base) {
      s += map && Object.prototype.hasOwnProperty.call(map, ch) ? map[ch] : ch;
    }
    let out = '';
    for (const ch of s) {
      out += Object.prototype.hasOwnProperty.call(SMART_TRANSLIT, ch) ? SMART_TRANSLIT[ch] : ch;
    }
    return smartFold(out);
  }

  // Три варианта: транслит, визуальные двойники, ошибочная раскладка
  function smartVariants(raw) {
    return [
      smartNormalize(raw, null),
      smartNormalize(raw, SMART_VISUAL),
      smartNormalize(raw, SMART_LAYOUT)
    ];
  }

  function smartKeys(raw) {
    return Array.from(new Set(smartVariants(raw).filter(Boolean)));
  }

  function smartMatches(text, query) {
    const q = String(query == null ? '' : query).trim();
    if (!q) return true;
    const qKeys = smartKeys(q);
    if (!qKeys.length) return true;
    const tKeys = smartKeys(text);
    if (qKeys.some(qk => tKeys.some(tk => tk.includes(qk)))) return true;
    const tokens = q.split(/\s+/).filter(Boolean);
    if (tokens.length <= 1) return false;
    return tokens.every(token => {
      const kk = smartKeys(token);
      return !kk.length || kk.some(qk => tKeys.some(tk => tk.includes(qk)));
    });
  }

  function smartStartsWith(text, query) {
    const qKeys = smartKeys(String(query == null ? '' : query).trim());
    if (!qKeys.length) return true;
    const tKeys = smartKeys(text);
    return qKeys.some(qk => tKeys.some(tk => tk.startsWith(qk)));
  }

  function smartExact(a, b) {
    const ka = smartKeys(a);
    const kb = smartKeys(b);
    if (!ka.length || !kb.length) return false;
    return ka.some(k => kb.includes(k));
  }

  // Возвращает { start, length } в исходной строке для подсветки или null
  function smartSpan(text, query) {
    const q = String(query == null ? '' : query).trim();
    if (!q) return null;
    const qKeys = smartKeys(q);
    if (!qKeys.length) return null;
    const tVars = smartVariants(text);
    const maps = [null, SMART_VISUAL, SMART_LAYOUT];
    for (const qk of qKeys) {
      for (let mode = 0; mode < tVars.length; mode++) {
        if (!tVars[mode].includes(qk)) continue;
        for (let start = 0; start < text.length; start++) {
          for (let end = start + 1; end <= text.length; end++) {
            const part = smartNormalize(text.slice(start, end), maps[mode]);
            if (part.startsWith(qk)) return { start, length: end - start };
          }
        }
        return { start: 0, length: text.length };
      }
    }
    return null;
  }

  // ---------- Состояние ----------
  let cards = [];
  let filter = 'all';
  let query = '';
  let currentId = null;      // карта, открытая в просмотре
  let editingId = null;      // карта, редактируемая в форме
  let formFromViewer = false;
  let currentColor = COLORS[0].value;
  let currentPresetName = null;
  let toastTimer = null;
  let wakeLock = null;
  let installPrompt = null;
  let storageOk = true;
  let storageCorrupt = false;
  let storageCorruptBackupKey = null;
  let invalidCardsCount = 0;

  // ---------- DOM ----------
  const $ = (id) => document.getElementById(id);
  const el = {
    list: $('list'), empty: $('empty'), emptyTitle: $('emptyTitle'), emptyText: $('emptyText'),
    search: $('search'), subtitle: $('subtitle'), filters: document.querySelector('.filters'),
    addBtn: $('addBtn'), emptyAddBtn: $('emptyAddBtn'), menuBtn: $('menuBtn'), installBtn: $('installBtn'),
    viewer: $('viewer'), viewerStore: $('viewerStore'), viewerCode: $('viewerCode'),
    viewerNumber: $('viewerNumber'), viewerNote: $('viewerNote'), viewerClose: $('viewerClose'),
    viewerFav: $('viewerFav'), viewerEdit: $('viewerEdit'), viewerDelete: $('viewerDelete'),
    sheet: $('sheet'), sheetTitle: $('sheetTitle'), sheetClose: $('sheetClose'), form: $('cardForm'),
    cardSaveBtn: $('cardSaveBtn'),
    fId: $('fId'), fName: $('fName'), fNumber: $('fNumber'), fFormat: $('fFormat'), fNote: $('fNote'),
    fFav: $('fFav'), storeCombo: $('storeCombo'), storeToggle: $('storeToggle'), storeList: $('storeList'),
    preview: $('preview'), previewCaption: $('previewCaption'),
    colors: $('colors'), scanBtn: $('scanBtn'), cancelBtn: $('cancelBtn'),
    menu: $('menu'), menuClose: $('menuClose'), menuStats: $('menuStats'), menuInstall: $('menuInstall'),
    menuInstallSub: $('menuInstallSub'), exportBtn: $('exportBtn'), importBtn: $('importBtn'),
    importFile: $('importFile'), menuVersion: $('menuVersion'),
    scanner: $('scanner'), scanClose: $('scanClose'), scanVideo: $('scanVideo'),
    scanHint: $('scanHint'), storageNotice: $('storageNotice'),
    toast: $('toast')
  };

  // ============================================================
  //  Хранилище
  // ============================================================
  function normalizeCard(c) {
    return {
      id: String(c.id),
      name: String(c.name).trim().slice(0, 40),
      number: cleanNumber(c.number).slice(0, 64),
      format: FORMATS.includes(c.format) ? c.format : 'auto',
      note: String(c.note || '').trim().slice(0, 80),
      color: /^#[0-9a-f]{6}$/i.test(c.color || '') ? c.color : COLORS[0].value,
      fav: !!c.fav,
      createdAt: Number(c.createdAt) || Date.now(),
      updatedAt: Number(c.updatedAt) || 0
    };
  }

  function backupRawStorage(raw, kind) {
    try {
      const d = new Date();
      const pad = n => String(n).padStart(2, '0');
      const stamp = d.getFullYear() + pad(d.getMonth() + 1) + pad(d.getDate()) +
        '-' + pad(d.getHours()) + pad(d.getMinutes()) + pad(d.getSeconds());
      let key = STORAGE_BACKUP_PREFIX + kind + '-' + stamp;
      let i = 1;
      while (localStorage.getItem(key) !== null) {
        key = STORAGE_BACKUP_PREFIX + kind + '-' + stamp + '-' + (i++);
      }
      localStorage.setItem(key, raw);
      return key;
    } catch (e) {
      return null;
    }
  }

  function loadCards() {
    storageCorrupt = false;
    storageCorruptBackupKey = null;
    invalidCardsCount = 0;
    let raw;
    try {
      raw = localStorage.getItem(STORAGE_KEY);
    } catch (e) {
      storageCorrupt = true;
      return [];
    }
    if (raw === null) return [];
    let parsed;
    try {
      parsed = JSON.parse(raw);
    } catch (e) {
      storageCorrupt = true;
      storageCorruptBackupKey = backupRawStorage(raw, 'corrupt');
      return [];
    }
    if (!Array.isArray(parsed)) {
      storageCorrupt = true;
      storageCorruptBackupKey = backupRawStorage(raw, 'corrupt');
      return [];
    }
    const valid = [];
    let invalid = 0;
    parsed.forEach(c => {
      if (c && typeof c === 'object' && String(c.id || '') && String(c.name || '').trim() && cleanNumber(c.number)) {
        valid.push(normalizeCard(c));
      } else {
        invalid++;
      }
    });
    if (invalid > 0) {
      invalidCardsCount = invalid;
      storageCorruptBackupKey = backupRawStorage(raw, 'invalid');
    }
    return valid;
  }

  function updateStorageNotice() {
    if (!el.storageNotice) return;
    let text = '';
    if (storageCorrupt) {
      text = 'Не удалось прочитать сохранённые карты: данные повреждены.';
      if (storageCorruptBackupKey) {
        text += ' Копия повреждённых данных сохранена в браузере (' + storageCorruptBackupKey + ').';
      } else {
        text += ' Сохранить копию повреждённых данных не удалось.';
      }
      text += ' Сохранение новых изменений остановлено, чтобы не затереть старые данные.';
    } else if (invalidCardsCount > 0) {
      text = 'Не удалось прочитать часть карт: ' + invalidCardsCount + ' ' +
        plural(invalidCardsCount, ['запись', 'записи', 'записей']) + '.';
      if (storageCorruptBackupKey) {
        text += ' Исходные данные сохранены в браузере (' + storageCorruptBackupKey + ').';
      } else {
        text += ' Сохранить копию исходных данных не удалось.';
      }
    }
    el.storageNotice.textContent = text;
    el.storageNotice.classList.toggle('hidden', !text);
  }

  function saveCards() {
    if (storageCorrupt) {
      toast('Хранилище повреждено — сохранение остановлено, чтобы не потерять данные');
      return false;
    }
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(cards));
      storageOk = true;
      return true;
    } catch (e) {
      if (storageOk) toast('Не удалось сохранить: в браузере отключено хранилище');
      storageOk = false;
      return false;
    }
  }

  function uid() {
    return 'c' + Date.now().toString(36) + Math.random().toString(36).slice(2, 8);
  }

  function getCard(id) {
    return cards.find(c => c.id === id) || null;
  }

  function plural(n, forms) {
    n = Math.abs(n) % 100;
    const n1 = n % 10;
    if (n > 10 && n < 20) return forms[2];
    if (n1 > 1 && n1 < 5) return forms[1];
    if (n1 === 1) return forms[0];
    return forms[2];
  }

  function cleanNumber(raw) {
    return String(raw == null ? '' : raw)
      .replace(/[\u200B-\u200D\uFEFF\u2060]/g, '')
      .replace(/\u00A0/g, ' ')
      .replace(/\s+/g, ' ')
      .trim();
  }

  // ============================================================
  //  Штрихкоды
  // ============================================================

  // Контрольная цифра EAN/UPC для последовательности без последней цифры
  function eanCheck(digits) {
    let sum = 0;
    for (let i = 0; i < digits.length; i++) {
      const d = digits.charCodeAt(i) - 48;
      // справа налево веса 3,1,3,1… — для 12 цифр: индексы 0,2,4… (чётные) вес 1, нечётные вес 3
      // для 7 цифр (EAN-8): индексы 0,2,4,6 вес 3
      const weight3 = digits.length % 2 === 0 ? (i % 2 === 1) : (i % 2 === 0);
      sum += d * (weight3 ? 3 : 1);
    }
    return (10 - (sum % 10)) % 10;
  }

  function eanValid(code) {
    return /^\d+$/.test(code) && +code[code.length - 1] === eanCheck(code.slice(0, -1));
  }

  function itf14Check(digits) {
    let sum = 0;
    for (let i = 0; i < 13; i++) {
      sum += (digits.charCodeAt(i) - 48) * (i % 2 ? 1 : 3);
    }
    return (10 - (sum % 10)) % 10;
  }

  /**
   * Подбирает реальный формат и данные для кодирования.
   * Возвращает { format, value, warn } или { error }.
   */
  function resolveCode(raw, selected) {
    const number = cleanNumber(raw);
    if (!number) return { error: 'Введите номер карты' };
    if (selected === 'QR') return { format: 'QR', value: number };

    const digits = number.replace(/\s+/g, '');
    const isDigits = /^\d+$/.test(digits);
    const enc = isDigits ? digits : number;
    const len = enc.length;
    const warned = { format: null, value: null, warn: 'Контрольная цифра добавлена автоматически' };

    if (selected === 'CODE39') {
      const up = enc.toUpperCase();
      if (/^[0-9A-Z\-.\s$\/+%]+$/.test(up) && up.replace(/\s/g, '').length) return { format: 'CODE39', value: up };
      return { error: 'Для Code 39 подходят цифры, заглавные латинские буквы и знаки - . $ / + %' };
    }
    if (selected === 'CODE128') {
      if (/^[\x20-\x7E]+$/.test(enc)) return { format: 'CODE128', value: enc };
      return { error: 'Для Code 128 подходят цифры, латинские буквы и обычные знаки' };
    }

    if (selected === 'EAN13') {
      if (isDigits && len === 12) { warned.format = 'EAN13'; warned.value = enc + eanCheck(enc); return warned; }
      if (eanValid(enc) && len === 13) return { format: 'EAN13', value: enc };
      return { error: 'Номер не подходит для EAN-13: нужно 13 цифр (12 + контрольная) или ровно 12' };
    }
    if (selected === 'EAN8') {
      if (isDigits && len === 7) { warned.format = 'EAN8'; warned.value = enc + eanCheck(enc); return warned; }
      if (eanValid(enc) && len === 8) return { format: 'EAN8', value: enc };
      return { error: 'Номер не подходит для EAN-8: нужно 8 цифр (7 + контрольная) или ровно 7' };
    }
    if (selected === 'UPC') {
      if (isDigits && len === 11) { warned.format = 'UPC'; warned.value = enc + eanCheck(enc); return warned; }
      if (eanValid(enc) && len === 12) return { format: 'UPC', value: enc };
      if (isDigits && len === 6) return { format: 'UPC', value: enc }; // UPC-E
      return { error: 'Номер не подходит для UPC-A: нужно 12 цифр (11 + контрольная), ровно 11 или 6 для UPC-E' };
    }
    if (selected === 'ITF14') {
      if (isDigits && len === 13) { warned.format = 'ITF14'; warned.value = enc + itf14Check(enc); return warned; }
      if (isDigits && len === 14 && +enc[13] === itf14Check(enc.slice(0, 13))) return { format: 'ITF14', value: enc };
      return { error: 'Номер не подходит для ITF-14: нужно 14 цифр (13 + контрольная) или ровно 13' };
    }

    // ---------- Авто ----------
    if (isDigits) {
      if (len === 13 && eanValid(enc)) return { format: 'EAN13', value: enc };
      if (len === 13) return { format: 'CODE128', value: enc, warn: 'Контрольная цифра EAN-13 не сходится — использован универсальный Code 128' };
      if (len === 12 && eanValid(enc)) return { format: 'UPC', value: enc };
      if (len === 8 && eanValid(enc)) return { format: 'EAN8', value: enc };
      if (len === 14 && +enc[13] === itf14Check(enc.slice(0, 13))) return { format: 'ITF14', value: enc };
      if (len <= 32) return { format: 'CODE128', value: enc };
      return { format: 'CODE128', value: enc, warn: 'Длинный номер будет мелким на экране — выберите формат QR-код' };
    }
    if (/^https?:\/\/\S+$/i.test(number) || number.length > 32) return { format: 'QR', value: number };
    if (/^[\x20-\x7E]+$/.test(number)) return { format: 'CODE128', value: number };
    return { format: 'QR', value: number };
  }

  function renderQr(container, text) {
    const qr = qrcode(0, 'M');
    qr.addData(text);
    qr.make();
    container.innerHTML = qr.createSvgTag({ cellSize: 4, margin: 2, scalable: true });
    const svg = container.querySelector('svg');
    if (svg) {
      svg.setAttribute('role', 'img');
      svg.setAttribute('aria-label', 'QR-код');
      svg.removeAttribute('width');
      svg.removeAttribute('height');
      svg.style.width = '100%';
      svg.style.height = 'auto';
      svg.style.display = 'block';
    }
  }

  // Текст последней ошибки отрисовки
  let lastRenderError = '';

  /**
   * Рисует штрихкод в контейнер.
   * opts: { displayValue, height, width, margin, fontSize, textMargin }
   * Возвращает итоговый формат или null при ошибке (текст — в lastRenderError).
   */
  function renderBarcode(container, resolved, opts) {
    const o = opts || {};
    lastRenderError = '';
    container.innerHTML = '';
    if (!resolved || resolved.error) {
      lastRenderError = resolved ? resolved.error : 'Нет данных';
      return null;
    }
    if (resolved.format === 'QR') {
      try {
        renderQr(container, resolved.value);
        return 'QR';
      } catch (e) {
        lastRenderError = 'Не удалось построить QR-код';
        return null;
      }
    }
    const svg = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
    svg.setAttribute('role', 'img');
    svg.setAttribute('aria-label', 'Штрихкод');
    // 6 цифр в формате UPC — это UPC-E; JsBarcode ждёт для него отдельный формат UPCE
    const jsFormat = resolved.format === 'UPC' && /^\d{6}$/.test(String(resolved.value || ''))
      ? 'UPCE' : resolved.format;
    const options = {
      format: jsFormat,
      displayValue: o.displayValue !== false,
      height: o.height || 100,
      width: o.width || 2,
      margin: o.margin == null ? 8 : o.margin,
      fontSize: o.fontSize || 18,
      textMargin: o.textMargin == null ? 3 : o.textMargin,
      font: 'monospace',
      fontOptions: 'bold',
      lineColor: '#000000',
      background: '#ffffff',
      valid: function (isValid) {
        if (!isValid) lastRenderError = 'Номер не подходит для ' + formatLabel(resolved.format, resolved.value);
      }
    };
    try {
      JsBarcode(svg, resolved.value, options);
    } catch (e) {
      lastRenderError = lastRenderError || 'Не удалось построить штрихкод';
      return null;
    }
    if (lastRenderError) return null;
    // JsBarcode задаёт фиксированную ширину/высоту — приспосабливаем SVG под контейнер
    const vb = (svg.getAttribute('viewBox') || '').split(' ').map(Number);
    if (vb.length === 4 && vb[2] > 0 && vb[3] > 0) {
      const targetH = vb[3];
      const targetW = Math.round(targetH * 2.3);
      svg.setAttribute('width', targetW);
      svg.setAttribute('height', targetH);
      svg.style.width = '100%';
      svg.style.height = 'auto';
      svg.style.maxWidth = (o.maxWidth || targetW) + 'px';
      svg.style.display = 'block';
    }
    container.appendChild(svg);
    return resolved.format;
  }

  // ============================================================
  //  Список карт
  // ============================================================

  function matchesFilter(c) {
    if (filter === 'fav' && !c.fav) return false;
    if (filter === 'other' && c.fav) return false;
    if (!query) return true;
    const rawQuery = query.trim();
    const q = rawQuery.toLowerCase().replace(/ё/g, 'е');
    const hay = (c.name + ' ' + c.number + ' ' + c.note).toLowerCase().replace(/ё/g, 'е');
    const digitsQ = q.replace(/[\s\-()]/g, '');
    const digitsHay = c.number.replace(/[\s\-()]/g, '').toLowerCase();
    if (hay.includes(q)) return true;
    if (digitsQ && digitsHay.includes(digitsQ)) return true;
    const text = c.name + ' ' + c.note;
    if (smartMatches(text, rawQuery)) return true;
    return q.split(/\s+/).filter(Boolean).every(w =>
      hay.includes(w) || digitsHay.includes(w.replace(/[\s\-()]/g, '')) || smartMatches(text, w)
    );
  }

  function visibleCards() {
    return cards.filter(matchesFilter).sort((a, b) => {
      if (a.fav !== b.fav) return a.fav ? -1 : 1;
      return a.name.localeCompare(b.name, 'ru', { sensitivity: 'base' });
    });
  }

  function render() {
    const favCount = cards.filter(c => c.fav).length;
    if (filter === 'other' && favCount === 0) filter = 'all';

    const list = visibleCards();
    el.list.innerHTML = '';

    if (cards.length === 0) {
      el.empty.classList.remove('hidden');
      el.emptyTitle.textContent = 'Пока нет карт';
      el.emptyText.textContent = 'Добавьте первую бонусную карту — она будет всегда под рукой и заработает без интернета.';
      el.emptyAddBtn.textContent = 'Добавить карту';
      el.emptyAddBtn.classList.remove('hidden');
    } else if (list.length === 0) {
      el.empty.classList.remove('hidden');
      if (query) {
        el.emptyTitle.textContent = 'Ничего не найдено';
        el.emptyText.textContent = 'Попробуйте изменить запрос — искать можно по названию магазина, заметке или номеру карты.';
        el.emptyAddBtn.classList.add('hidden');
      } else if (filter === 'fav') {
        el.emptyTitle.textContent = 'В избранном пусто';
        el.emptyText.textContent = 'Нажмите на звёздочку на карточке — и она закрепится вверху списка.';
        el.emptyAddBtn.classList.add('hidden');
      }
    } else {
      el.empty.classList.add('hidden');
    }

    const frag = document.createDocumentFragment();
    list.forEach(c => frag.appendChild(buildTile(c)));
    el.list.appendChild(frag);

    const total = cards.length;
    el.subtitle.textContent = total === 0
      ? 'Офлайн-карман для всех карт'
      : `${total} ${plural(total, ['карта', 'карты', 'карт'])} · ${favCount} в избранном`;

    const otherBtn = el.filters.querySelector('[data-filter="other"]');
    if (otherBtn) otherBtn.classList.toggle('hidden', favCount === 0);
    const favBtn = el.filters.querySelector('[data-filter="fav"]');
    if (favBtn) {
      favBtn.textContent = '★ Избранное';
      if (favCount > 0) favBtn.textContent += ' · ' + favCount;
    }
    el.filters.querySelectorAll('.filter').forEach(b => {
      const active = b.dataset.filter === filter;
      b.classList.toggle('active', active);
      b.setAttribute('aria-pressed', active ? 'true' : 'false');
    });
  }

  function hexToRgb(hex) {
    const n = parseInt(hex.slice(1), 16);
    return [(n >> 16) & 255, (n >> 8) & 255, n & 255];
  }

  function shade(hex, percent) {
    const rgb = hexToRgb(hex).map(v => Math.max(0, Math.min(255, Math.round(v + (percent / 100) * 255))));
    return '#' + rgb.map(v => v.toString(16).padStart(2, '0')).join('');
  }

  // Длинные последовательности цифр — группами по 4
  function formatNumberDots(s) {
    const compact = s.replace(/\s+/g, '');
    // EAN-13 читаем как на штрихкоде: 1 6 6 (4 6000 000 0008…)
    if (/^\d{13}$/.test(compact)) return compact[0] + ' ' + compact.slice(1, 7) + ' ' + compact.slice(7);
    // UPC-A — 6 6
    if (/^\d{12}$/.test(compact)) return compact.slice(0, 6) + ' ' + compact.slice(6);
    // остальные длинные номера — группами по 4
    if (/^\d{8,}$/.test(compact)) return compact.replace(/(\d{4})(?=\d)/g, '$1 ');
    return s;
  }

  function buildTile(c) {
    const tile = document.createElement('article');
    tile.className = 'card-tile';
    tile.tabIndex = 0;
    tile.setAttribute('role', 'button');
    tile.setAttribute('aria-label', c.name + '. Открыть карту для сканирования');
    tile.dataset.id = c.id;
    tile.style.backgroundColor = c.color;
    tile.style.backgroundImage =
      'radial-gradient(120% 90% at 100% 0%, rgba(255,255,255,.28), transparent 55%), ' +
      `linear-gradient(150deg, ${shade(c.color, 6)} 0%, ${shade(c.color, -26)} 100%)`;

    const star = document.createElement('button');
    star.type = 'button';
    star.className = 'star-btn' + (c.fav ? ' active' : '');
    star.dataset.action = 'fav';
    star.setAttribute('aria-label', c.fav ? 'Убрать «' + c.name + '» из избранного' : 'Добавить «' + c.name + '» в избранное');
    star.setAttribute('aria-pressed', c.fav ? 'true' : 'false');
    star.title = c.fav ? 'Убрать из избранного' : 'В избранное';
    star.textContent = c.fav ? '★' : '☆';
    tile.appendChild(star);

    const name = document.createElement('div');
    name.className = 'card-name';
    name.textContent = c.name;

    const num = document.createElement('div');
    num.className = 'card-num';
    num.textContent = formatNumberDots(c.number);

    tile.appendChild(name);
    tile.appendChild(num);

    if (c.note) {
      const note = document.createElement('div');
      note.className = 'card-note';
      note.textContent = c.note;
      tile.appendChild(note);
    }
    return tile;
  }

  function toggleFav(id) {
    if (storageCorrupt) {
      toast('Хранилище повреждено — сохранение остановлено, чтобы не потерять данные');
      return;
    }
    const c = getCard(id);
    if (!c) return;
    const posBefore = new Map();
    el.list.querySelectorAll('.card-tile').forEach(t => posBefore.set(t.dataset.id, t.getBoundingClientRect().top));
    c.fav = !c.fav;
    saveCards();
    render();
    // Плавно показываем, куда переехала карточка
    el.list.querySelectorAll('.card-tile').forEach(tile => {
      const id = tile.dataset.id;
      if (!posBefore.has(id)) return;
      const delta = posBefore.get(id) - tile.getBoundingClientRect().top;
      if (Math.abs(delta) < 2) return;
      tile.style.animation = 'none';
      tile.style.transition = 'none';
      tile.style.transform = 'translateY(' + delta + 'px)';
      requestAnimationFrame(() => {
        tile.style.transition = 'transform .32s cubic-bezier(.2,.8,.2,1)';
        tile.style.transform = '';
        setTimeout(() => { tile.style.transition = ''; }, 360);
      });
    });
    if (currentId === id) updateViewerFav();
    toast(c.fav ? '«' + c.name + '» в избранном' : '«' + c.name + '» убрана из избранного');
  }

  // ============================================================
  //  Просмотр карты (полноэкранный)
  // ============================================================

  function viewOptions() {
    return { displayValue: false, height: 170, width: 2, margin: 12, fontSize: 22, textMargin: 4, maxWidth: 640 };
  }

  function openViewer(id) {
    const c = getCard(id);
    if (!c) return;
    currentId = id;
    el.viewer.classList.remove('hidden');
    document.body.classList.add('no-scroll');
    el.viewerStore.textContent = c.name;
    el.viewerNumber.textContent = formatNumberDots(c.number);
    el.viewerNote.textContent = c.note || '';
    updateViewerFav();

    const opts = viewOptions();
    const resolved = resolveCode(c.number, c.format);
    let shown = renderBarcode(el.viewerCode, resolved, opts);
    // Если штатный формат не отрисовался — пробуем универсальный Code 128, затем QR
    if (!shown && c.format !== 'QR' && /^[\x20-\x7E]+$/.test(cleanNumber(c.number))) {
      shown = renderBarcode(el.viewerCode, { format: 'CODE128', value: cleanNumber(c.number) }, opts);
    }
    if (!shown) {
      const err = document.createElement('div');
      err.className = 'code-error';
      err.textContent = lastRenderError || 'Не удалось построить штрихкод. Измените номер или формат карты.';
      el.viewerCode.appendChild(err);
    }
    el.viewerCode.classList.toggle('is-qr', shown === 'QR');
    keepAwake();
  }

  function updateViewerFav() {
    const c = getCard(currentId);
    if (!c) return;
    el.viewerFav.textContent = c.fav ? '★' : '☆';
    el.viewerFav.classList.toggle('active', !!c.fav);
    el.viewerFav.setAttribute('aria-label', c.fav ? 'Убрать из избранного' : 'В избранное');
    el.viewerFav.setAttribute('aria-pressed', c.fav ? 'true' : 'false');
  }

  function closeViewer() {
    if (el.viewer.classList.contains('hidden')) return;
    el.viewer.classList.add('hidden');
    el.viewerCode.innerHTML = '';
    document.body.classList.remove('no-scroll');
    currentId = null;
    releaseAwake();
  }

  // Не даём экрану погаснуть, пока карта открыта
  async function keepAwake() {
    releaseAwake();
    try {
      if ('wakeLock' in navigator) {
        const lock = await navigator.wakeLock.request('screen');
        wakeLock = lock;
        lock.addEventListener('release', () => { if (wakeLock === lock) wakeLock = null; });
      }
    } catch (e) { /* не критично */ }
  }

  function releaseAwake() {
    try { if (wakeLock) wakeLock.release(); } catch (e) { /* ignore */ }
    wakeLock = null;
  }

  document.addEventListener('visibilitychange', () => {
    if (document.visibilityState === 'visible' && currentId && !el.viewer.classList.contains('hidden')) keepAwake();
  });

  // ============================================================
  //  Форма добавления / редактирования
  // ============================================================

  function buildColors() {
    el.colors.innerHTML = '';
    COLORS.forEach(col => {
      const b = document.createElement('button');
      b.type = 'button';
      b.className = 'swatch';
      b.style.backgroundColor = col.value;
      b.dataset.color = col.value;
      b.title = col.name;
      b.setAttribute('aria-label', col.name);
      b.addEventListener('click', () => {
        currentColor = col.value;
        syncColors();
      });
      el.colors.appendChild(b);
    });
  }

  function syncColors() {
    el.colors.querySelectorAll('.swatch').forEach(b => {
      const on = b.dataset.color.toLowerCase() === currentColor.toLowerCase();
      b.classList.toggle('selected', on);
      b.setAttribute('aria-pressed', on ? 'true' : 'false');
    });
  }

  // ---------- Список магазинов (выпадающий, по алфавиту, с поиском) ----------
  let storeItems = [];       // отсортированный список: { name, color, format }
  let storeFiltered = [];    // то, что сейчас показано в списке
  let storeActive = -1;      // индекс подсвеченного пункта (для клавиатуры)
  let storeOpen = false;
  let storeShowAll = false;  // список открыт кнопкой-стрелкой — показываем все магазины

  // Сравнение по алфавиту: «ё» приравниваем к «е», как в русских словарях
  function alphaKey(s) {
    return String(s).toLowerCase().replace(/ё/g, 'е').replace(/^[^0-9a-zа-я]+/i, '').trim();
  }

  function buildStoreItems() {
    const presets = window.CARD_PRESETS || [];
    const seen = new Set();
    const items = [];
    presets.forEach(p => {
      const key = alphaKey(p.name);
      if (!p.name || seen.has(key)) return;
      seen.add(key);
      const color = /^#[0-9a-f]{6}$/i.test(p.color || '') ? p.color : COLORS[0].value;
      items.push({ name: p.name, color, format: FORMATS.includes(p.format) ? p.format : 'auto' });
    });
    items.sort((a, b) => alphaKey(a.name).localeCompare(alphaKey(b.name), 'ru'));
    storeItems = items;
  }

  function filterStores(text) {
    const raw = String(text || '').trim();
    if (!alphaKey(raw)) return storeItems.slice();
    // Сначала названия, начинающиеся с введённого текста, затем остальные вхождения.
    // Умный поиск: «ozon», «o3oh», «jpjy» и «озон» находят Ozon, «ktynf» — Ленту.
    const starts = [], contains = [];
    storeItems.forEach(it => {
      if (smartStartsWith(it.name, raw)) starts.push(it);
      else if (smartMatches(it.name, raw)) contains.push(it);
    });
    return starts.concat(contains);
  }

  function escHtml(s) {
    return String(s).replace(/[&<>"']/g, ch => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[ch]));
  }

  // Подсвечивает совпавшую часть названия (с учётом умного поиска)
  function highlightName(name, text) {
    const raw = String(text || '').trim();
    if (!alphaKey(raw)) return escHtml(name);
    const span = smartSpan(name, raw);
    if (!span || span.length <= 0) return escHtml(name);
    const idx = span.start;
    return escHtml(name.slice(0, idx)) + '<mark>' + escHtml(name.slice(idx, idx + span.length)) + '</mark>' + escHtml(name.slice(idx + span.length));
  }

  function renderStoreList() {
    const typed = storeShowAll ? '' : el.fName.value.replace(/\s+/g, ' ').trim();
    storeFiltered = filterStores(typed);
    el.storeList.innerHTML = '';
    if (storeActive >= storeFiltered.length) storeActive = storeFiltered.length - 1;

    if (storeFiltered.length === 0) {
      const empty = document.createElement('div');
      empty.className = 'combo-empty';
      empty.textContent = typed ? 'Такого магазина нет в списке — карта сохранится с вашим названием.' : 'Список магазинов пуст';
      el.storeList.appendChild(empty);
      return;
    }

    const currentPreset = currentPresetName;
    storeFiltered.forEach((it, i) => {
      const opt = document.createElement('button');
      opt.type = 'button';
      opt.className = 'combo-option' + (i === storeActive ? ' active' : '') + (currentPreset === it.name ? ' selected' : '');
      opt.id = 'storeOpt_' + i;
      opt.setAttribute('role', 'option');
      opt.setAttribute('aria-selected', currentPreset === it.name ? 'true' : 'false');
      opt.dataset.index = String(i);
      opt.innerHTML = '<span class="dot" style="background:' + it.color + '"></span><span class="combo-name">' + highlightName(it.name, typed) + '</span>';
      el.storeList.appendChild(opt);
    });
    el.storeList.setAttribute('aria-activedescendant', storeActive >= 0 && el.storeList.children[storeActive] ? 'storeOpt_' + storeActive : '');
  }

  function scrollListToSelected() {
    const list = el.storeList;
    let idx = -1;
    storeFiltered.forEach((it, i) => { if (it.name === currentPresetName) idx = i; });
    if (idx < 0) { list.scrollTop = 0; return; }
    const node = list.children[idx];
    if (!node) return;
    // offsetTop кнопки отсчитывается от .combo (position: relative), поэтому вычитаем смещение самого списка
    const top = node.offsetTop - list.offsetTop;
    list.scrollTop = Math.max(0, top - Math.max(0, (list.clientHeight - node.offsetHeight) / 2));
  }

  function openStoreList(showAll, force) {
    if (storeOpen && !showAll && !force) return; // список уже открыт и фильтруется по вводу
    storeOpen = true;
    storeActive = -1;
    storeShowAll = !!showAll;
    renderStoreList();
    const list = el.storeList;
    el.storeList.classList.remove('hidden');
    if (showAll) scrollListToSelected();
    el.storeCombo.classList.add('open');
    el.fName.setAttribute('aria-expanded', 'true');
    el.storeToggle.setAttribute('aria-expanded', 'true');
    el.storeToggle.setAttribute('aria-label', 'Скрыть список магазинов');
  }

  function closeStoreList() {
    if (!storeOpen) return;
    storeOpen = false;
    storeShowAll = false;
    el.storeList.classList.add('hidden');
    el.storeCombo.classList.remove('open');
    el.fName.setAttribute('aria-expanded', 'false');
    el.storeToggle.setAttribute('aria-expanded', 'false');
    el.storeToggle.setAttribute('aria-label', 'Открыть список магазинов');
  }

  function chooseStore(index) {
    const it = storeFiltered[index];
    if (!it) return;
    currentPresetName = it.name;
    el.fName.value = it.name;
    // Если карта уже была сохранена с другим цветом — не перекрашиваем её при смене магазина.
    // При редактировании также не меняем формат, выбранный пользователем.
    const keepColor = editingId ? (getCard(editingId) || {}).color : null;
    if (!keepColor) currentColor = it.color;
    markField(el.fName, false);
    if (!editingId) el.fFormat.value = it.format;
    closeStoreList();
    syncColors();
    schedulePreview(true);
    // Переводим фокус на номер карты — следующий шаг после выбора магазина
    try { el.fNumber.focus({ preventScroll: true }); } catch (e) { /* ignore */ }
  }

  function moveStoreActive(delta) {
    if (!storeOpen) openStoreList();
    if (storeShowAll) {
      // навигация с клавиатуры по полному списку — возвращаем фильтр к тому, что в поле
      storeShowAll = false;
      renderStoreList();
    }
    const count = storeFiltered.length;
    if (!count) return;
    if (storeActive < 0) {
      storeActive = delta > 0 ? 0 : count - 1;
    } else {
      storeActive = (storeActive + delta + count) % count;
    }
    Array.prototype.forEach.call(el.storeList.children, (node, i) => {
      const on = i === storeActive;
      if (node.classList) node.classList.toggle('active', on);
      if (on && node.scrollIntoView) node.scrollIntoView({ block: 'nearest' });
    });
    const activeNode = el.storeList.children[storeActive];
    if (activeNode && activeNode.id) el.storeList.setAttribute('aria-activedescendant', activeNode.id);
  }

  function setupStoreCombo() {
    buildStoreItems();

    // Клик по стрелке — открыть/закрыть весь алфавитный список
    el.storeToggle.addEventListener('click', () => {
      if (storeOpen && storeShowAll) {
        closeStoreList();
        return;
      }
      if (!storeOpen) {
        // стрелка показывает полный список, даже если в поле уже введён выбранный магазин
        openStoreList(true, true);
      } else {
        storeShowAll = true;
        storeActive = -1;
        openStoreList(true, true);
      }
    });

    // Список магазинов сам не открывается ни при фокусе, ни при нажатии на поле —
    // только по стрелке справа или когда пользователь начинает вводить название.
    // Так на телефоне форма не «прыгает» и не тормозит.

    el.fName.addEventListener('input', () => {
      if (!el.fName.value) {
        // Поле очистили — прячем список, чтобы он не раскрывался сам на весь алфавит
        currentPresetName = null;
        storeActive = -1;
        closeStoreList();
        return;
      }
      const matched = findStoreByName(el.fName.value);
      if (matched) {
        // пользователь ввёл или вставил точное название — подставляем цвет и формат шаблона.
        // При редактировании существующей карты формат не меняем.
        if (currentPresetName !== matched.name) {
          currentPresetName = matched.name;
          if (!editingId) {
            el.fFormat.value = matched.format;
            currentColor = matched.color;
          }
          syncColors();
          schedulePreview(true);
        }
      } else if (currentPresetName) {
        currentPresetName = null;
      }
      storeActive = -1;
      // Показываем только подходящие под ввод магазины
      openStoreList(false, true);
    });

    el.fName.addEventListener('keydown', (e) => {
      if (e.key === 'ArrowDown') {
        e.preventDefault();
        moveStoreActive(1);
      } else if (e.key === 'ArrowUp') {
        e.preventDefault();
        moveStoreActive(-1);
      } else if (e.key === 'Enter') {
        if (storeOpen && storeActive >= 0) {
          e.preventDefault();
          chooseStore(storeActive);
        }
        // иначе Enter уйдёт в форму и сохранит карту
      } else if (e.key === 'Escape' && storeOpen) {
        e.preventDefault();
        e.stopPropagation();
        closeStoreList();
      } else if (e.key === 'Tab') {
        closeStoreList();
      }
    });

    // Выбор мышью/пальцем (mousedown — чтобы фокус не терялся раньше времени)
    el.storeList.addEventListener('mousedown', (e) => e.preventDefault());
    el.storeList.addEventListener('click', (e) => {
      const opt = e.target.closest('.combo-option');
      if (!opt) return;
      chooseStore(Number(opt.dataset.index));
    });

    // Клик вне поля — закрыть список
    document.addEventListener('pointerdown', (e) => {
      if (storeOpen && !el.storeCombo.contains(e.target)) closeStoreList();
    });
  }

  function findStoreByName(name) {
    const k = alphaKey(name);
    if (!k) return null;
    return storeItems.find(s => alphaKey(s.name) === k)
      || storeItems.find(s => smartExact(s.name, name))
      || null;
  }

  // Подсвечивает в списке магазин, если название в поле совпадает с одним из шаблонов
  // (в том числе по-английски, похожими буквами или в неверной раскладке)
  function syncStoreSelection() {
    const matched = findStoreByName(el.fName.value);
    if (matched) {
      currentPresetName = matched.name;
      if (!editingId) {
        el.fFormat.value = matched.format;
        currentColor = matched.color;
        syncColors();
        schedulePreview(true);
      }
    }
  }

  function openSheet(card, fromViewer) {
    if (storageCorrupt) {
      toast('Хранилище повреждено — сохранение остановлено, чтобы не потерять данные');
      return;
    }
    editingId = card ? card.id : null;
    formFromViewer = !!(card && fromViewer);
    currentPresetName = card ? (findStoreByName(card.name) || {}).name || null : null;

    if (card) {
      el.sheetTitle.textContent = 'Редактировать карту';
      el.fId.value = card.id;
      el.fName.value = card.name;
      el.fNumber.value = card.number;
      el.fFormat.value = FORMATS.includes(card.format) ? card.format : 'auto';
      el.fNote.value = card.note || '';
      el.fFav.checked = !!card.fav;
      currentColor = card.color || COLORS[0].value;
    } else {
      el.sheetTitle.textContent = 'Новая карта';
      el.fId.value = '';
      el.fName.value = '';
      el.fNumber.value = '';
      el.fFormat.value = 'auto';
      el.fNote.value = '';
      el.fFav.checked = false;
      currentColor = COLORS[0].value;
    }
    markField(el.fName, false);
    markField(el.fNumber, false);
    closeStoreList();
    syncColors();
    const colorsRow = el.colors.closest('.colors-row');
    if (colorsRow) colorsRow.classList.toggle('hidden', !!card);
    const favCheck = el.fFav.closest('.check');
    if (favCheck) favCheck.classList.toggle('hidden', !!card);
    el.sheet.classList.remove('hidden');
    document.body.classList.add('no-scroll');
    const sheetBox = el.sheet.querySelector('.sheet');
    if (sheetBox) sheetBox.scrollTop = 0;
    schedulePreview(true);
    setTimeout(() => {
      // На телефоне для редактирования клавиатуру не форсируем
      if (!card) { try { el.fName.focus({ preventScroll: true }); } catch (e) { /* ignore */ } }
      syncStoreSelection();
      // Список магазинов при открытии формы всегда закрыт — откроется только по стрелке или при вводе
      closeStoreList();
    }, 80);
  }

  function closeSheet() {
    // Закрытие формы во время запроса камеры должно отменять сканер
    stopScanner();
    el.sheet.classList.add('hidden');
    closeStoreList();
    editingId = null;
    formFromViewer = false;
    if (el.viewer.classList.contains('hidden') && el.menu.classList.contains('hidden')) {
      document.body.classList.remove('no-scroll');
    }
  }

  let previewTimer = null;

  function schedulePreview(immediate) {
    clearTimeout(previewTimer);
    previewTimer = setTimeout(updatePreview, immediate ? 0 : 150);
  }

  function updatePreview() {
    const number = cleanNumber(el.fNumber.value);
    const selected = el.fFormat.value;
    el.previewCaption.classList.remove('error');
    el.preview.innerHTML = '';
    el.preview.classList.remove('has-code');

    if (!number) {
      el.previewCaption.textContent = 'Введите номер — здесь появится штрихкод';
      return;
    }
    el.preview.classList.add('has-code');

    if (selected === 'QR') {
      try {
        renderQr(el.preview, number);
        el.previewCaption.textContent = 'QR-код: ' + FORMAT_HINTS.QR;
      } catch (e) {
        el.previewCaption.textContent = 'Не удалось построить QR-код';
        el.previewCaption.classList.add('error');
      }
      return;
    }

    const resolved = resolveCode(number, selected);
    if (resolved.error) {
      // неверный номер для выбранного формата — подпись под полем покажет причину
      el.preview.classList.remove('has-code');
      el.previewCaption.textContent = resolved.error;
      el.previewCaption.classList.add('error');
      return;
    }
    const opts = { displayValue: true, height: 84, width: 2, margin: 6, fontSize: 14, textMargin: 2 };
    let shown = renderBarcode(el.preview, resolved, opts);
    if (!shown && selected === 'auto' && /^[\x20-\x7E]+$/.test(number)) {
      shown = renderBarcode(el.preview, { format: 'CODE128', value: number }, opts);
    }
    if (!shown) {
      el.previewCaption.textContent = lastRenderError || 'Не удалось построить штрихкод для этого номера';
      el.previewCaption.classList.add('error');
      return;
    }
    const fname = shown === 'QR' ? 'QR-код' : formatLabel(shown, resolved.value);
    let caption;
    if (selected === 'auto') caption = '<b>' + fname + '</b> — формат выбран автоматически.';
    else if (shown !== selected) caption = '<b>' + fname + '</b> — использован вместо ' + (FORMAT_NAMES[selected] || selected) + '.';
    else caption = '<b>' + fname + '</b>. ' + (FORMAT_HINTS[shown] || '');
    if (resolved.warn) caption += ' ' + resolved.warn + '.';
    el.previewCaption.innerHTML = caption;
  }

  function markField(input, invalid) {
    input.classList.toggle('invalid', !!invalid);
  }

  function submitForm() {
    // Защита от повторной отправки: форма уже закрыта — карта уже сохранена
    if (el.sheet.classList.contains('hidden')) return;
    if (storageCorrupt) {
      toast('Хранилище повреждено — сохранение остановлено, чтобы не потерять данные');
      return;
    }
    const name = el.fName.value.trim().replace(/\s+/g, ' ');
    const number = cleanNumber(el.fNumber.value);
    const selected = el.fFormat.value;

    markField(el.fName, !name);
    const resolved = resolveCode(number, selected);
    const badNumber = !number || !!resolved.error;
    markField(el.fNumber, badNumber);

    // Поля идут сверху вниз: при неверном номере сначала показываем ошибку под ним
    if (!name || badNumber) {
      if (!name) {
        el.fName.focus();
      } else {
        // прокручиваем к полю номера, чтобы была видна подпись «не подходит для …»
        if (el.fNumber.scrollIntoView) el.fNumber.scrollIntoView({ block: 'center' });
        el.fNumber.focus({ preventScroll: true });
      }
      toast(!name ? 'Укажите название магазина' : (resolved.error || 'Введите номер карты'));
      return;
    }

    // Проверяем, что штрихкод (не QR) действительно строится
    if (selected !== 'QR') {
      const test = document.createElement('div');
      const shown = renderBarcode(test, resolved, { displayValue: false, height: 50, width: 1 });
      if (!shown) {
        markField(el.fNumber, true);
        el.fNumber.focus();
        toast('Не удалось построить штрихкод: ' + (lastRenderError || 'проверьте номер и формат'));
        return;
      }
    }

    const now = Date.now();
    const data = {
      name,
      number,
      format: selected,
      note: el.fNote.value.trim().replace(/\s+/g, ' '),
      color: currentColor,
      fav: el.fFav.checked
    };

    const editedId = editingId;
    if (editedId) {
      const c = getCard(editedId);
      if (c) {
        Object.assign(c, data, { updatedAt: now });
        saveCards();
      }
    } else {
      cards.push(normalizeCard(Object.assign({ id: uid(), createdAt: now, updatedAt: now }, data)));
      saveCards();
    }

    const reopenViewer = formFromViewer && editedId && !!getCard(editedId);
    closeSheet();
    render();

    if (reopenViewer) {
      openViewer(editedId);
      toast('Изменения сохранены');
    } else if (editedId) {
      toast('Изменения сохранены');
    } else {
      toast('Карта «' + name + '» добавлена');
    }
  }

  // ============================================================
  //  Меню: статистика, установка, экспорт, импорт
  // ============================================================

  function openMenuPanel() {
    const total = cards.length;
    const favs = cards.filter(c => c.fav).length;
    el.menuStats.textContent = total === 0
      ? 'Карт пока нет — добавьте первую, и она заработает без интернета.'
      : 'В кармане: ' + total + ' ' + plural(total, ['карта', 'карты', 'карт']) +
        (favs ? ', ' + favs + ' в избранном' : '') + '. Всё хранится только на этом устройстве.';
    el.menu.classList.remove('hidden');
    document.body.classList.add('no-scroll');
  }

  function closeMenu() {
    el.menu.classList.add('hidden');
    if (el.sheet.classList.contains('hidden') && el.viewer.classList.contains('hidden')) {
      document.body.classList.remove('no-scroll');
    }
  }

  function exportCards() {
    if (!cards.length) {
      toast('Список карт пуст — экспортировать нечего');
      return;
    }
    const payload = {
      app: 'bonus-cards',
      version: 1,
      exportedAt: new Date().toISOString(),
      cards: cards.map(c => ({
        name: c.name, number: c.number, format: c.format, note: c.note, color: c.color, fav: c.fav
      }))
    };
    const blob = new Blob([JSON.stringify(payload, null, 2)], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    const d = new Date();
    const stamp = d.getFullYear() + '-' + String(d.getMonth() + 1).padStart(2, '0') + '-' + String(d.getDate()).padStart(2, '0');
    a.href = url;
    a.download = 'bonus-cards-' + stamp + '.json';
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
    setTimeout(() => URL.revokeObjectURL(url), 4000);
    toast('Резервная копия сохранена в файл');
  }

  function importFromText(text) {
    if (storageCorrupt) {
      toast('Хранилище повреждено — импорт остановлен, чтобы не перезаписать данные');
      return;
    }
    if (!text || !text.trim()) { toast('Файл пустой'); return; }
    let data;
    try {
      data = JSON.parse(text);
    } catch (e) {
      toast('Файл повреждён: это не резервная копия');
      return;
    }
    const incoming = Array.isArray(data) ? data : (data && Array.isArray(data.cards) ? data.cards : null);
    if (!incoming) {
      toast('В файле нет списка карт');
      return;
    }
    const existing = new Set(cards.map(c => c.name.trim().toLowerCase() + '|' + c.number));
    let added = 0, skipped = 0;
    incoming.forEach(raw => {
      if (!raw || typeof raw !== 'object') { skipped++; return; }
      const name = String(raw.name || '').trim().slice(0, 40);
      const number = cleanNumber(raw.number || '').slice(0, 64);
      if (!name || !number) { skipped++; return; }
      const key = name.toLowerCase() + '|' + number;
      if (existing.has(key)) { skipped++; return; }
      existing.add(key);
      cards.push(normalizeCard({
        id: uid(), name, number, format: raw.format, note: raw.note, color: raw.color,
        fav: raw.fav, createdAt: Date.now(), updatedAt: Date.now()
      }));
      added++;
    });
    if (added) {
      saveCards();
      render();
    }
    const parts = [];
    if (added) parts.push('добавлено: ' + added);
    if (skipped) parts.push('пропущено: ' + skipped);
    toast(parts.length ? 'Импорт: ' + parts.join(', ') : 'В файле не оказалось карт');
  }

  function importCards(file) {
    if (!file) return;
    if (file.size > 2 * 1024 * 1024) {
      toast('Файл слишком большой — это не резервная копия');
      return;
    }
    const reader = new FileReader();
    reader.onerror = () => toast('Не удалось прочитать файл');
    reader.onload = () => importFromText(String(reader.result || ''));
    try {
      reader.readAsText(file);
    } catch (e) {
      // некоторые браузеры не умеют читать «сырые» File, но умеют file.text()
      if (typeof file.text === 'function') {
        file.text().then(importFromText, () => toast('Не удалось прочитать файл'));
      } else {
        toast('Не удалось прочитать файл');
      }
    }
  }

  // ---------- Установка (PWA) ----------
  function isStandalone() {
    return (window.matchMedia && window.matchMedia('(display-mode: standalone)').matches) ||
      window.navigator.standalone === true;
  }

  function isIOS() {
    const ua = navigator.userAgent || '';
    return /iphone|ipad|ipod/i.test(ua) || (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1);
  }

  function updateInstallUI() {
    const installed = isStandalone();
    el.menuInstall.classList.toggle('hidden', installed);
    el.installBtn.classList.toggle('hidden', installed || !(installPrompt || isIOS()));
    if (isIOS()) {
      el.menuInstallSub.textContent = 'Safari: кнопка «Поделиться» → «На экран Домой»';
    } else if (installPrompt) {
      el.menuInstallSub.textContent = 'Добавить иконку на главный экран';
    } else {
      el.menuInstallSub.textContent = 'Иконка на главном экране';
    }
  }

  async function doInstall() {
    if (installPrompt) {
      const prompt = installPrompt;
      installPrompt = null;
      try {
        prompt.prompt();
        const choice = await prompt.userChoice;
        if (choice && choice.outcome === 'accepted') {
          closeMenu();
          toast('Приложение устанавливается…');
        }
      } catch (e) { /* ignore */ }
      updateInstallUI();
      return;
    }
    if (isIOS()) {
      toast('Safari: нажмите «Поделиться» → «На экран Домой»');
      return;
    }
    toast('Откройте меню браузера и выберите «Установить приложение»');
  }

  window.addEventListener('beforeinstallprompt', (e) => {
    e.preventDefault();
    installPrompt = e;
    updateInstallUI();
  });
  window.addEventListener('appinstalled', () => {
    installPrompt = null;
    updateInstallUI();
    toast('Приложение установлено на телефон');
  });

  // ---------- Сканер камеры ----------
  let scanStream = null;
  let scanRaf = 0;
  let scanDetector = null;
  let scanActive = false;
  let scanOpening = false;
  let scanToken = 0;

  function scanSupported() {
    return !!(navigator.mediaDevices && navigator.mediaDevices.getUserMedia &&
      'BarcodeDetector' in window && window.isSecureContext);
  }

  // Приводит код и формат от BarcodeDetector к форматам приложения.
  // Дублирует mapScannedCode в android/core/.../ScannerFormat.kt — таблицы и тексты должны совпадать.
  function cleanScannedCode(raw) {
    return cleanNumber(String(raw == null ? '' : raw).replace(/^\][A-Z]\d/, ''));
  }

  function mapScannedCode(rawFormat, rawValue) {
    const value = cleanScannedCode(rawValue);
    const token = String(rawFormat == null ? '' : rawFormat).toLowerCase().replace(/[^a-z0-9]/g, '');
    const result = (format, warning, normalized) => ({
      value: normalized == null ? value : normalized,
      format: format,
      warning: warning || null
    });
    switch (token) {
      case 'qrcode':
      case 'qr':
        return result('QR');
      case 'ean13':
        return result('EAN13');
      case 'ean8':
        return result('EAN8');
      case 'upca':
        return result('UPC');
      case 'upce':
        if (value.length === 6 && /^\d+$/.test(value)) return result('UPC');
        // BarcodeDetector отдаёт UPC-E как 0 + 6 цифр + контрольная
        if (value.length === 8 && /^\d+$/.test(value) && value[0] === '0') {
          return result('UPC', null, value.substring(1, 7));
        }
        if (value.length === 8 && /^\d+$/.test(value) && value[0] === '1') {
          return result('auto', 'UPC-E с системой нумерации 1 не поддерживается — проверьте номер и формат');
        }
        return result('UPC');
      case 'code128':
        return result('CODE128');
      case 'code39':
        return result('CODE39');
      case 'itf':
      case 'itf14':
        if (value.length === 14 && /^\d+$/.test(value)) return result('ITF14');
        return result('auto', 'штрихкод ITF не похож на ITF-14 — проверьте номер и формат');
      case 'code93':
        return result('auto', 'формат Code 93 не поддерживается — выберите формат вручную');
      case 'codabar':
        return result('auto', 'формат Codabar не поддерживается — выберите формат вручную');
      case '':
        return result('auto');
      default:
        return result('auto', 'формат ' + rawFormat + ' не поддерживается — выберите формат вручную');
    }
  }

  async function openScanner() {
    if (scanOpening || scanActive) return;
    if (!scanSupported()) {
      toast('Сканер камеры работает в Chrome/Edge на Android и в Safari на iPhone (по HTTPS). Введите номер вручную');
      return;
    }
    const token = ++scanToken;
    scanOpening = true;
    try {
      try {
        const supported = await window.BarcodeDetector.getSupportedFormats();
        const wanted = ['ean_13', 'ean_8', 'upc_a', 'upc_e', 'code_128', 'code_39', 'itf', 'qr_code', 'code_93', 'codabar'];
        const formats = wanted.filter(f => supported.includes(f));
        scanDetector = new window.BarcodeDetector(formats.length ? { formats } : undefined);
      } catch (e) {
        try { scanDetector = new window.BarcodeDetector(); } catch (err) { scanDetector = null; }
      }
      // Пока шло определение форматов, сканер могли закрыть или отменить
      if (token !== scanToken) return;
      if (!scanDetector) { toast('Сканер не поддерживается этим браузером'); return; }
      let stream;
      try {
        stream = await navigator.mediaDevices.getUserMedia({
          video: { facingMode: { ideal: 'environment' }, width: { ideal: 1280 }, height: { ideal: 720 } }, audio: false
        });
      } catch (e) {
        if (token === scanToken) {
          toast(e && e.name === 'NotAllowedError' ? 'Нет доступа к камере — разрешите его в настройках браузера' : 'Не удалось открыть камеру');
        }
        return;
      }
      // Запрос камеры завершился уже после закрытия формы — сразу гасим поток
      if (token !== scanToken) {
        stream.getTracks().forEach(t => { try { t.stop(); } catch (e) { /* ignore */ } });
        return;
      }
      scanStream = stream;
      scanActive = true;
      el.scanner.classList.remove('hidden');
      el.scanHint.textContent = 'Наведите камеру на штрихкод карты';
      el.scanVideo.srcObject = scanStream;
      try { await el.scanVideo.play(); } catch (e) { /* ignore */ }
      if (token !== scanToken) return;
      scanLoop();
    } finally {
      if (token === scanToken) scanOpening = false;
    }
  }

  async function scanLoop() {
    if (!scanActive) return;
    const v = el.scanVideo;
    if (v.readyState >= 2 && v.videoWidth > 0 && scanDetector) {
      try {
        const found = await scanDetector.detect(v);
        if (!scanActive) return;
        if (found && found.length) {
          const item = found[0];
          const raw = String(item.rawValue || '').trim();
          if (raw) {
            finishScan(raw, item.format);
            return;
          }
        }
      } catch (e) { /* кадр не распознан — пробуем снова */ }
    }
    if (scanActive) scanRaf = requestAnimationFrame(scanLoop);
  }

  function stopScanner() {
    scanToken++;
    scanOpening = false;
    scanActive = false;
    cancelAnimationFrame(scanRaf);
    if (scanStream) {
      scanStream.getTracks().forEach(t => { try { t.stop(); } catch (e) { /* ignore */ } });
      scanStream = null;
    }
    try { el.scanVideo.pause(); } catch (e) { /* ignore */ }
    el.scanVideo.srcObject = null;
    el.scanner.classList.add('hidden');
  }

  function finishScan(raw, rawFormat) {
    stopScanner();
    const mapped = mapScannedCode(rawFormat, raw);
    if (!mapped.value) return;
    el.fNumber.value = cleanNumber(mapped.value);
    markField(el.fNumber, false);
    // Передаём формат от сканера в форму, чтобы QR из цифр не стал линейным кодом
    el.fFormat.value = FORMATS.includes(mapped.format) ? mapped.format : 'auto';
    currentPresetName = null;
    schedulePreview(true);
    if (mapped.warning) {
      toast('Код отсканирован, но ' + mapped.warning);
    } else {
      toast('Код отсканирован: ' + mapped.value.slice(0, 40));
    }
  }

  // ---------- Toast ----------
  function toast(message) {
    document.dispatchEvent(new CustomEvent('toast', { detail: message }));
  }

  const toastEl = $('toast');
  // Плашку показываем сверху, если открыт просмотр карты или меню — внизу она перекрывала бы
  // штрихкод в просмотре и кнопки в меню
  document.addEventListener('toast', (e) => {
    const overlayOpen = !el.viewer.classList.contains('hidden') || !el.menu.classList.contains('hidden');
    toastEl.classList.toggle('toast-top', overlayOpen);
    clearTimeout(toastTimer);
    toastEl.textContent = e.detail;
    toastEl.classList.remove('hidden');
    toastTimer = setTimeout(() => toastEl.classList.add('hidden'), 2800);
  });

  // ---------- Слушатели ----------
  el.list.addEventListener('click', (e) => {
    const favBtn = e.target.closest('[data-action="fav"]');
    const tile = e.target.closest('.card-tile');
    if (!tile) return;
    if (favBtn) {
      e.stopPropagation();
      toggleFav(tile.dataset.id);
      return;
    }
    openViewer(tile.dataset.id);
  });

  el.list.addEventListener('keydown', (e) => {
    if (e.key !== 'Enter' && e.key !== ' ') return;
    const tile = e.target.closest('.card-tile');
    if (!tile || e.target !== tile) return;
    e.preventDefault();
    openViewer(tile.dataset.id);
  });

  el.search.addEventListener('input', () => {
    query = el.search.value.trim();
    render();
  });

  el.filters.addEventListener('click', (e) => {
    const b = e.target.closest('.filter');
    if (!b) return;
    filter = b.dataset.filter;
    render();
  });

  el.addBtn.addEventListener('click', () => openSheet(null, false));
  el.emptyAddBtn.addEventListener('click', () => openSheet(null, false));

  // Просмотр
  el.viewerClose.addEventListener('click', closeViewer);
  el.viewerFav.addEventListener('click', () => { if (currentId) toggleFav(currentId); });
  el.viewerEdit.addEventListener('click', () => {
    const c = getCard(currentId);
    if (!c) return;
    closeViewer();
    openSheet(c, true);
  });
  el.viewerDelete.addEventListener('click', () => {
    if (storageCorrupt) {
      toast('Хранилище повреждено — удаление остановлено, чтобы не потерять данные');
      return;
    }
    const c = getCard(currentId);
    if (!c) return;
    if (!window.confirm('Удалить карту «' + c.name + '»? Это действие нельзя отменить.')) return;
    cards = cards.filter(x => x.id !== c.id);
    saveCards();
    closeViewer();
    render();
    toast('Карта «' + c.name + '» удалена');
  });

  // Форма
  el.sheetClose.addEventListener('click', closeSheet);
  el.cancelBtn.addEventListener('click', closeSheet);
  // Отправка формы (работает и с клавиатуры: Enter в поле номера сохраняет карту).
  // Важно: preventDefault, иначе браузер перезагружает страницу (а без сети — показывает ошибку),
  // а обработчик клика на кнопке убран, иначе карта сохранялась бы дважды.
  el.form.addEventListener('submit', (e) => {
    e.preventDefault();
    submitForm();
  });
  el.fNumber.addEventListener('input', () => { markField(el.fNumber, false); schedulePreview(); });
  el.fNumber.addEventListener('paste', () => setTimeout(() => schedulePreview(true), 0));
  el.fName.addEventListener('input', () => markField(el.fName, false));
  el.fFormat.addEventListener('change', () => schedulePreview(true));
  el.scanBtn.addEventListener('click', openScanner);
  el.scanClose.addEventListener('click', stopScanner);

  // Изменения из другой вкладки: перечитываем карты, чтобы не перетереть их своими
  window.addEventListener('storage', (e) => {
    if (e.key !== null && e.key !== STORAGE_KEY) return;
    cards = loadCards();
    if (currentId) {
      if (getCard(currentId)) openViewer(currentId);
      else closeViewer();
    }
    if (!el.menu.classList.contains('hidden')) openMenuPanel();
    render();
    updateStorageNotice();
  });

  // Закрытие оверлеев по клику на фон
  el.sheet.addEventListener('click', (e) => { if (e.target === el.sheet) closeSheet(); });
  el.menu.addEventListener('click', (e) => { if (e.target === el.menu) closeMenu(); });
  document.addEventListener('keydown', (e) => {
    if (e.key !== 'Escape') return;
    if (!el.scanner.classList.contains('hidden')) stopScanner();
    else if (!el.menu.classList.contains('hidden')) closeMenu();
    else if (!el.sheet.classList.contains('hidden')) closeSheet();
    else if (!el.viewer.classList.contains('hidden')) closeViewer();
  });

  // Меню
  el.menuBtn.addEventListener('click', openMenuPanel);
  el.menuClose.addEventListener('click', closeMenu);
  el.menuInstall.addEventListener('click', doInstall);
  el.installBtn.addEventListener('click', doInstall);
  el.exportBtn.addEventListener('click', exportCards);
  el.importBtn.addEventListener('click', () => { el.importFile.value = ''; el.importFile.click(); });
  el.importFile.addEventListener('change', () => {
    const f = el.importFile.files && el.importFile.files[0];
    importCards(f);
  });

  // ---------- Запуск ----------
  function init() {
    cards = loadCards();
    buildColors();
    syncColors();
    setupStoreCombo();
    if (scanSupported()) el.scanBtn.classList.remove('hidden');
    el.menuVersion.textContent = 'Бонусные карты · версия 1.2.1';
    updateInstallUI();
    updateStorageNotice();
    render();
    updatePreview();
    if (storageCorrupt) toast('Не удалось прочитать карты: данные повреждены');

    if ('serviceWorker' in navigator && window.isSecureContext && /^https?:$/.test(location.protocol)) {
      window.addEventListener('load', () => {
        navigator.serviceWorker.register('sw.js').catch(() => { /* без HTTPS офлайн-режим недоступен */ });
      });
    }
  }

  init();
})();
