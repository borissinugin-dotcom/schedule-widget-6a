// Variables used by Scriptable.
// These must be at the very top of the file. Do not edit.
// icon-color: blue; icon-glyph: calendar-alt;
// @version 1.2.0

/**
 * Расписание 6А — виджет для iPhone (Scriptable)
 * Максимальный стиль Liquid Glass + автообновление расписания из Firestore (a-work-work)
 * и автообновление самого скрипта с GitHub (borissinugin-dotcom/schedule-widget-6a).
 */

const SCRIPT_VERSION = "1.2.0";
const FIREBASE_PROJECT_ID = "a-work-work";
const FIREBASE_WEB_API_KEY = "AIzaSyDfKwMvqkAhFf1ChbII03doxgomjay_Kgo";
const GITHUB_RAW_SCRIPT_URL =
  "https://raw.githubusercontent.com/borissinugin-dotcom/schedule-widget-6a/main/ios-scriptable/Schedule6A.js";
const UPCOMING_COUNT = 3; // Можно поставить 1, 2 или 3

const DEFAULT_BELL_SLOTS = [
  { lessonNumber: 1, start: "08:30", end: "09:15" },
  { lessonNumber: 2, start: "09:30", end: "10:15" },
  { lessonNumber: 3, start: "10:30", end: "11:15" },
  { lessonNumber: 4, start: "11:35", end: "12:20" },
  { lessonNumber: 5, start: "12:35", end: "13:20" },
  { lessonNumber: 6, start: "13:40", end: "14:25" },
  { lessonNumber: 7, start: "14:35", end: "15:20" }
];

const WEEKDAYS_RU = [
  "Воскресенье",
  "Понедельник",
  "Вторник",
  "Среда",
  "Четверг",
  "Пятница",
  "Суббота"
];

function pad2(n) {
  return String(n).padStart(2, "0");
}

function toIsoDate(d) {
  return `${d.getFullYear()}-${pad2(d.getMonth() + 1)}-${pad2(d.getDate())}`;
}

function toNumericDate(d) {
  return `${pad2(d.getDate())}.${pad2(d.getMonth() + 1)}.${String(d.getFullYear()).slice(-2)}`;
}

function russianOrdinalDayNeuter(day) {
  const exact = {
    1: "Первое", 2: "Второе", 3: "Третье", 4: "Четвёртое", 5: "Пятое",
    6: "Шестое", 7: "Седьмое", 8: "Восьмое", 9: "Девятое", 10: "Десятое",
    11: "Одиннадцатое", 12: "Двенадцатое", 13: "Тринадцатое", 14: "Четырнадцатое",
    15: "Пятнадцатое", 16: "Шестнадцатое", 17: "Семнадцатое", 18: "Восемнадцатое",
    19: "Девятнадцатое", 20: "Двадцатое", 30: "Тридцатое", 31: "Тридцать первое"
  };
  if (exact[day]) return exact[day];
  if (day > 20 && day < 30) {
    return "Двадцать " + exact[day - 20].toLowerCase();
  }
  return String(day);
}

function russianGenitiveMonth(m) {
  return [
    "", "января", "февраля", "марта", "апреля", "мая", "июня",
    "июля", "августа", "сентября", "октября", "ноября", "декабря"
  ][m] || "";
}

function formatEnglishOrdinalDate(d) {
  const day = d.getDate();
  let suffix = "th";
  if (day < 11 || day > 13) {
    if (day % 10 === 1) suffix = "st";
    else if (day % 10 === 2) suffix = "nd";
    else if (day % 10 === 3) suffix = "rd";
  }
  const months = [
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December"
  ];
  return `The ${day}${suffix} of ${months[d.getMonth()]}`;
}

function formatHeaderForSubject(date, subject) {
  const numeric = toNumericDate(date);
  if (!subject) return { primary: numeric, tag: "", tagColor: "#FFFFFF" };
  const s = subject.toLowerCase();

  if (s.includes("разговор") || s.includes("важн") || s.includes("горизонт") || s.includes("рмг")) {
    return { primary: "Отдыхаем", tag: "", tagColor: "#FFFFFF" };
  }
  if (s.includes("физкульт") || s.includes("физра") || s.includes("физ-ра") || s === "фк") {
    return { primary: "Занимаемся", tag: "", tagColor: "#FFFFFF" };
  }
  if (s.includes("музык")) {
    return { primary: "Поём 🎵", tag: "", tagColor: "#FFFFFF" };
  }
  if (s.includes("истор")) {
    return { primary: numeric, tag: "Страдаем", tagColor: "#FF453A" };
  }
  if (s.includes("труд") || s.includes("технолог")) {
    return { primary: numeric, tag: "Шьём", tagColor: "#FFD60A" };
  }
  if (s.includes("англий") || s.includes("иностран") || s.includes("english") ||
      s.includes("немец") || s.includes("франц") || s.includes("испан")) {
    return { primary: formatEnglishOrdinalDate(date), tag: "", tagColor: "#FFFFFF" };
  }
  if (s.includes("русск") && !s.includes("литератур")) {
    return {
      primary: `${russianOrdinalDayNeuter(date.getDate())} ${russianGenitiveMonth(date.getMonth() + 1)}`,
      tag: "",
      tagColor: "#FFFFFF"
    };
  }
  return { primary: numeric, tag: "", tagColor: "#FFFFFF" };
}

function parseMinutes(hhmm, offsetMin) {
  const [h, m] = hhmm.split(":").map(Number);
  return h * 60 + m + offsetMin;
}

function fmtMinutes(totalMin) {
  const norm = ((totalMin % 1440) + 1440) % 1440;
  return `${pad2(Math.floor(norm / 60))}:${pad2(norm % 60)}`;
}

function compareSemver(remote, local) {
  const a = String(remote).split(".").map(x => parseInt(x, 10) || 0);
  const b = String(local).split(".").map(x => parseInt(x, 10) || 0);
  for (let i = 0; i < 3; i++) {
    if ((a[i] || 0) !== (b[i] || 0)) return (a[i] || 0) - (b[i] || 0);
  }
  return 0;
}

async function autoUpdateSelfIfNeeded() {
  try {
    const fm = FileManager.iCloud();
    const scriptPath = module.filename;
    const metaPath = FileManager.local().joinPath(
      FileManager.local().documentsDirectory(),
      "schedule6a_script_upd_ts.txt"
    );
    const nowMs = Date.now();
    if (FileManager.local().fileExists(metaPath)) {
      const lastMs = Number(FileManager.local().readString(metaPath)) || 0;
      if (nowMs - lastMs < 6 * 3600 * 1000) return;
    }
    FileManager.local().writeString(metaPath, String(nowMs));

    const req = new Request(GITHUB_RAW_SCRIPT_URL);
    req.timeoutInterval = 6;
    const body = await req.loadString();
    const match = body && body.match(/\/\/\s*@version\s+([0-9]+\.[0-9]+\.[0-9]+)/);
    if (match && compareSemver(match[1], SCRIPT_VERSION) > 0 && body.includes("Script.complete()")) {
      fm.writeString(scriptPath, body);
    }
  } catch (_) {
    // Ignore update failures cleanly when offline
  }
}

async function fetchScheduleWithCache() {
  const fm = FileManager.local();
  const cachePath = fm.joinPath(fm.documentsDirectory(), "schedule6a_ios_cache.json");
  const tokenPath = fm.joinPath(fm.documentsDirectory(), "schedule6a_ios_token.json");

  let cached = null;
  if (fm.fileExists(cachePath)) {
    try { cached = JSON.parse(fm.readString(cachePath)); } catch (_) {}
  }

  try {
    let idToken = "";
    let refreshToken = "";
    if (fm.fileExists(tokenPath)) {
      try {
        const tok = JSON.parse(fm.readString(tokenPath));
        refreshToken = tok.refreshToken || "";
      } catch (_) {}
    }

    if (refreshToken) {
      const refReq = new Request(`https://securetoken.googleapis.com/v1/token?key=${FIREBASE_WEB_API_KEY}`);
      refReq.method = "POST";
      refReq.timeoutInterval = 8;
      refReq.headers = { "Content-Type": "application/json" };
      refReq.body = JSON.stringify({ grant_type: "refresh_token", refresh_token: refreshToken });
      const refRes = await refReq.loadJSON();
      if (refRes.id_token) {
        idToken = refRes.id_token;
        fm.writeString(tokenPath, JSON.stringify({ refreshToken: refRes.refresh_token || refreshToken }));
      }
    }

    if (!idToken) {
      const authReq = new Request(`https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=${FIREBASE_WEB_API_KEY}`);
      authReq.method = "POST";
      authReq.timeoutInterval = 8;
      authReq.headers = { "Content-Type": "application/json" };
      authReq.body = JSON.stringify({ returnSecureToken: true });
      const authRes = await authReq.loadJSON();
      if (authRes.idToken) {
        idToken = authRes.idToken;
        fm.writeString(tokenPath, JSON.stringify({ refreshToken: authRes.refreshToken || "" }));
      }
    }

    if (idToken) {
      const fsReq = new Request(
        `https://firestore.googleapis.com/v1/projects/${FIREBASE_PROJECT_ID}/databases/(default)/documents/schedules/6a`
      );
      fsReq.timeoutInterval = 8;
      fsReq.headers = { Authorization: `Bearer ${idToken}` };
      const doc = await fsReq.loadJSON();
      if (doc && doc.fields && doc.fields.payloadJson) {
        const payload = JSON.parse(doc.fields.payloadJson.stringValue);
        const schedule = {
          className: (doc.fields.className && doc.fields.className.stringValue) || "6А",
          bellOffsetMinutes: Number((doc.fields.bellOffsetMinutes && doc.fields.bellOffsetMinutes.integerValue) ?? 2),
          bellSlots: (payload.bellSlots && payload.bellSlots.length) ? payload.bellSlots : DEFAULT_BELL_SLOTS,
          days: payload.days || {},
          substitutions: payload.substitutions || {}
        };
        fm.writeString(cachePath, JSON.stringify(schedule));
        return schedule;
      }
    }
  } catch (_) {
    // Fallback to cached schedule when offline
  }

  return cached || {
    className: "6А",
    bellOffsetMinutes: 2,
    bellSlots: DEFAULT_BELL_SLOTS,
    days: {},
    substitutions: {}
  };
}

function resolveDayLessons(schedule, date) {
  const jsDay = date.getDay();
  const dow = jsDay === 0 ? 7 : jsDay;
  const base = schedule.days[String(dow)] || [];
  const sub = schedule.substitutions[toIsoDate(date)];
  const hasSubs = !!(sub && sub.overrides && sub.overrides.length);

  const overrideMap = {};
  if (sub && sub.overrides) {
    for (const o of sub.overrides) overrideMap[o.lessonNumber] = o;
  }
  const baseMap = {};
  for (const b of base) baseMap[b.lessonNumber] = b;

  const slotMap = {};
  for (const s of (schedule.bellSlots || DEFAULT_BELL_SLOTS)) slotMap[s.lessonNumber] = s;

  const nums = Array.from(new Set([
    ...base.map(b => b.lessonNumber),
    ...Object.keys(overrideMap).map(Number)
  ])).sort((a, b) => a - b);

  const out = [];
  for (const num of nums) {
    const slot = slotMap[num];
    if (!slot) continue;
    const ov = overrideMap[num];
    const bl = baseMap[num];
    if (ov) {
      if (ov.cancelled) continue;
      const subj = (ov.subject || (bl ? bl.subject : "")).trim();
      if (!subj) continue;
      const room = (ov.room || (bl ? bl.room : "")).trim();
      out.push({
        lessonNumber: num,
        subject: subj,
        room,
        startMin: parseMinutes(slot.start, schedule.bellOffsetMinutes),
        endMin: parseMinutes(slot.end, schedule.bellOffsetMinutes),
        isSub: true
      });
    } else if (bl && bl.subject) {
      out.push({
        lessonNumber: num,
        subject: bl.subject.trim(),
        room: (bl.room || "").trim(),
        startMin: parseMinutes(slot.start, schedule.bellOffsetMinutes),
        endMin: parseMinutes(slot.end, schedule.bellOffsetMinutes),
        isSub: false
      });
    }
  }
  return { lessons: out, hasSubs };
}

function findNextSchoolDay(schedule, fromDate) {
  for (let i = 1; i <= 7; i++) {
    const d = new Date(fromDate.getTime() + i * 86400000);
    const { lessons } = resolveDayLessons(schedule, d);
    if (lessons.length > 0) return { date: d, lessons };
  }
  return null;
}

function evaluateWidget(schedule, now) {
  const { lessons, hasSubs } = resolveDayLessons(schedule, now);
  const hasAny = Object.values(schedule.days || {}).some(arr => arr && arr.length > 0);
  const nowMin = now.getHours() * 60 + now.getMinutes() + now.getSeconds() / 60;

  if (!hasAny && !hasSubs) {
    return {
      header: formatHeaderForSubject(now, null),
      className: schedule.className || "6А",
      hasSubs: false,
      status: "НЕТ ДАННЫХ",
      countdown: "",
      title: "Расписание не загружено",
      room: "",
      subtitle: "Опубликуйте расписание в Dev-приложении",
      startStr: "",
      endStr: "",
      progress: 0,
      isBreak: false,
      isFinished: true,
      upcomingTitle: "СЛЕДУЮЩИЕ УРОКИ",
      upcoming: []
    };
  }

  if (lessons.length === 0) {
    const nextDay = findNextSchoolDay(schedule, now);
    return {
      header: formatHeaderForSubject(now, null),
      className: schedule.className || "6А",
      hasSubs,
      status: now.getDay() === 0 ? "ВЫХОДНОЙ" : "УРОКИ ЗАКОНЧИЛИСЬ",
      countdown: "",
      title: now.getDay() === 0 ? "Сегодня выходной" : "Уроков нет",
      room: "",
      subtitle: nextDay ? `Далее: ${WEEKDAYS_RU[nextDay.date.getDay()]}` : "Отдых",
      startStr: "",
      endStr: "",
      progress: 1,
      isBreak: false,
      isFinished: true,
      upcomingTitle: nextDay ? `ДАЛЕЕ • ${WEEKDAYS_RU[nextDay.date.getDay()].toUpperCase()}` : "СЛЕДУЮЩИЕ УРОКИ",
      upcoming: nextDay ? nextDay.lessons.slice(0, UPCOMING_COUNT) : []
    };
  }

  const first = lessons[0];
  const last = lessons[lessons.length - 1];

  if (nowMin < first.startMin) {
    const left = Math.max(1, Math.ceil(first.startMin - nowMin));
    return {
      header: formatHeaderForSubject(now, first.subject),
      className: schedule.className || "6А",
      hasSubs,
      status: "СКОРО НАЧАЛО",
      countdown: `${left} мин`,
      title: `1. ${first.subject}`,
      room: first.room,
      subtitle: `Начало в ${fmtMinutes(first.startMin)}`,
      startStr: `${pad2(now.getHours())}:${pad2(now.getMinutes())}`,
      endStr: fmtMinutes(first.startMin),
      progress: 0,
      isBreak: true,
      isFinished: false,
      upcomingTitle: "СЛЕДУЮЩИЕ УРОКИ",
      upcoming: lessons.slice(0, UPCOMING_COUNT)
    };
  }

  if (nowMin >= last.endMin) {
    const nextDay = findNextSchoolDay(schedule, now);
    return {
      header: formatHeaderForSubject(now, null),
      className: schedule.className || "6А",
      hasSubs,
      status: "ЗАВЕРШЕНО",
      countdown: "Готово",
      title: "Уроки закончились",
      room: "",
      subtitle: nextDay ? `Следующий день: ${WEEKDAYS_RU[nextDay.date.getDay()]}` : "На сегодня всё",
      startStr: fmtMinutes(first.startMin),
      endStr: fmtMinutes(last.endMin),
      progress: 1,
      isBreak: false,
      isFinished: true,
      upcomingTitle: nextDay ? `ДАЛЕЕ • ${WEEKDAYS_RU[nextDay.date.getDay()].toUpperCase()}` : "СЛЕДУЮЩИЕ УРОКИ",
      upcoming: nextDay ? nextDay.lessons.slice(0, UPCOMING_COUNT) : []
    };
  }

  for (let i = 0; i < lessons.length; i++) {
    const cur = lessons[i];
    if (nowMin >= cur.startMin && nowMin < cur.endMin) {
      const pct = Math.min(1, Math.max(0, (nowMin - cur.startMin) / Math.max(1, cur.endMin - cur.startMin)));
      const left = Math.max(1, Math.ceil(cur.endMin - nowMin));
      return {
        header: formatHeaderForSubject(now, cur.subject),
        className: schedule.className || "6А",
        hasSubs,
        status: cur.isSub ? "СЕЙЧАС УРОК • ЗАМЕНА" : "СЕЙЧАС УРОК",
        countdown: `${left} мин`,
        title: `${cur.lessonNumber}. ${cur.subject}`,
        room: cur.room,
        subtitle: `Осталось ${left} мин`,
        startStr: fmtMinutes(cur.startMin),
        endStr: fmtMinutes(cur.endMin),
        progress: pct,
        isBreak: false,
        isFinished: false,
        upcomingTitle: "СЛЕДУЮЩИЕ УРОКИ",
        upcoming: lessons.slice(i + 1, i + 1 + UPCOMING_COUNT)
      };
    }

    if (i + 1 < lessons.length) {
      const next = lessons[i + 1];
      if (nowMin >= cur.endMin && nowMin < next.startMin) {
        const pct = Math.min(1, Math.max(0, (nowMin - cur.endMin) / Math.max(1, next.startMin - cur.endMin)));
        const left = Math.max(1, Math.ceil(next.startMin - nowMin));
        return {
          header: formatHeaderForSubject(now, next.subject),
          className: schedule.className || "6А",
          hasSubs,
          status: "ПЕРЕМЕНА",
          countdown: `${left} мин`,
          title: "Перемена",
          room: next.room,
          subtitle: `Далее ${next.lessonNumber}. ${next.subject}`,
          startStr: fmtMinutes(cur.endMin),
          endStr: fmtMinutes(next.startMin),
          progress: pct,
          isBreak: true,
          isFinished: false,
          upcomingTitle: "СЛЕДУЮЩИЕ УРОКИ",
          upcoming: lessons.slice(i + 1, i + 1 + UPCOMING_COUNT)
        };
      }
    }
  }

  return {
    header: formatHeaderForSubject(now, null),
    className: schedule.className || "6А",
    hasSubs,
    status: "ЗАВЕРШЕНО",
    countdown: "",
    title: "Уроки закончились",
    room: "",
    subtitle: "На сегодня всё",
    startStr: "",
    endStr: "",
    progress: 1,
    isBreak: false,
    isFinished: true,
    upcomingTitle: "СЛЕДУЮЩИЕ УРОКИ",
    upcoming: []
  };
}

function drawLiquidGlassBackground(isBreak, isFinished) {
  const w = 660;
  const h = 420;
  const dc = new DrawContext();
  dc.size = new Size(w, h);
  dc.opaque = true;
  dc.respectScreenScale = true;

  // Deep optical obsidian base
  dc.setFillColor(new Color("#11131D"));
  dc.fillRect(new Rect(0, 0, w, h));

  // Corner ambient liquid refraction blooms
  const bloomHex = isBreak ? "#FF9F0A" : isFinished ? "#636366" : "#0A84FF";
  const secHex = isBreak ? "#FFD60A" : isFinished ? "#8E8E93" : "#5AC8FA";
  dc.setFillColor(new Color(bloomHex, 0.22));
  dc.fillEllipse(new Rect(-80, -60, 420, 320));
  dc.setFillColor(new Color(secHex, 0.16));
  dc.fillEllipse(new Rect(w - 300, -40, 340, 260));
  dc.setFillColor(new Color("#FFFFFF", 0.06));
  dc.fillEllipse(new Rect(40, 20, w - 80, 120));

  // Inner frosted caustic border
  const inner = new Path();
  inner.addRoundedRect(new Rect(4, 4, w - 8, h - 8), 44, 44);
  dc.setStrokeColor(new Color("#FFFFFF", 0.28));
  dc.setLineWidth(3);
  dc.addPath(inner);
  dc.strokePath();

  // Outer Fresnel rim highlight
  const outer = new Path();
  outer.addRoundedRect(new Rect(1, 1, w - 2, h - 2), 46, 46);
  dc.setStrokeColor(new Color(secHex, 0.45));
  dc.setLineWidth(2);
  dc.addPath(outer);
  dc.strokePath();

  return dc.getImage();
}

function drawProgressImage(progress, isBreak, isFinished) {
  const w = 320;
  const h = 12;
  const dc = new DrawContext();
  dc.size = new Size(w, h);
  dc.opaque = false;
  dc.respectScreenScale = true;

  const trackPath = new Path();
  trackPath.addRoundedRect(new Rect(0, 3, w, 6), 3, 3);
  dc.setFillColor(new Color("#FFFFFF", 0.22));
  dc.addPath(trackPath);
  dc.fillPath();

  const p = Math.max(0, Math.min(1, progress));
  if (p > 0) {
    const fillW = Math.max(8, w * p);
    const colHex = isFinished ? "#8E8E93" : isBreak ? "#FF9F0A" : "#0A84FF";
    const lightHex = isFinished ? "#AEAEB2" : isBreak ? "#FFD60A" : "#5AC8FA";

    // Soft glow aura
    const glowPath = new Path();
    glowPath.addRoundedRect(new Rect(0, 1, fillW, 10), 5, 5);
    dc.setFillColor(new Color(lightHex, 0.28));
    dc.addPath(glowPath);
    dc.fillPath();

    // Main liquid fill
    const fillPath = new Path();
    fillPath.addRoundedRect(new Rect(0, 3, fillW, 6), 3, 3);
    dc.setFillColor(new Color(colHex));
    dc.addPath(fillPath);
    dc.fillPath();

    // Specular highlight ribbon
    const hiPath = new Path();
    hiPath.addRoundedRect(new Rect(2, 3.5, Math.max(4, fillW - 4), 2.2), 1.1, 1.1);
    dc.setFillColor(new Color("#FFFFFF", 0.45));
    dc.addPath(hiPath);
    dc.fillPath();

    if (p > 0.03 && p < 0.99) {
      dc.setFillColor(new Color("#FFFFFF", 0.92));
      dc.fillEllipse(new Rect(Math.max(0, fillW - 6), 3, 6, 6));
    }
  }
  return dc.getImage();
}

async function buildWidget() {
  await autoUpdateSelfIfNeeded();
  const schedule = await fetchScheduleWithCache();
  const now = new Date();
  const state = evaluateWidget(schedule, now);

  const w = new ListWidget();
  w.backgroundImage = drawLiquidGlassBackground(state.isBreak, state.isFinished);
  w.setPadding(12, 14, 12, 14);
  w.refreshAfterDate = new Date(Date.now() + 60 * 1000);

  // Top Bar
  const top = w.addStack();
  top.layoutHorizontally();
  top.centerAlignContent();

  const dateText = top.addText(state.header.primary);
  dateText.font = Font.boldSystemFont(13);
  dateText.textColor = Color.white();
  dateText.lineLimit = 1;

  if (state.header.tag) {
    top.addSpacer(5);
    const tagText = top.addText(state.header.tag);
    tagText.font = Font.boldSystemFont(12);
    tagText.textColor = new Color(state.header.tagColor);
    tagText.lineLimit = 1;
  }

  top.addSpacer(6);
  const clsBadge = top.addStack();
  clsBadge.backgroundColor = new Color("#0A84FF", 0.25);
  clsBadge.cornerRadius = 6;
  clsBadge.setPadding(1, 5, 1, 5);
  const clsTxt = clsBadge.addText(state.className);
  clsTxt.font = Font.boldSystemFont(10);
  clsTxt.textColor = new Color("#5AC8FA");

  if (state.hasSubs) {
    top.addSpacer(4);
    const subBadge = top.addStack();
    subBadge.backgroundColor = new Color("#FF9F0A", 0.25);
    subBadge.cornerRadius = 8;
    subBadge.setPadding(1, 5, 1, 5);
    const subTxt = subBadge.addText("ЗАМЕНЫ");
    subTxt.font = Font.boldSystemFont(9);
    subTxt.textColor = new Color("#FFD60A");
  }

  top.addSpacer();
  const clock = top.addDate(now);
  clock.applyTimeStyle();
  clock.font = Font.boldSystemFont(18);
  clock.textColor = Color.white();

  w.addSpacer(6);

  // Hero Glass Card
  const hero = w.addStack();
  hero.layoutVertically();
  hero.backgroundColor = new Color("#FFFFFF", 0.10);
  hero.borderColor = new Color("#FFFFFF", 0.18);
  hero.borderWidth = 1;
  hero.cornerRadius = 15;
  hero.setPadding(8, 10, 8, 10);

  const heroTop = hero.addStack();
  heroTop.layoutHorizontally();
  heroTop.centerAlignContent();
  const stTxt = heroTop.addText(state.status);
  stTxt.font = Font.boldSystemFont(9);
  stTxt.textColor = state.isBreak ? new Color("#FF9F0A") : state.isFinished ? new Color("#8E8E93") : new Color("#5AC8FA");
  heroTop.addSpacer();
  if (state.countdown) {
    const pill = heroTop.addStack();
    pill.backgroundColor = new Color(state.isBreak ? "#FF9F0A" : "#0A84FF", 0.30);
    pill.cornerRadius = 8;
    pill.setPadding(1, 6, 1, 6);
    const cTxt = pill.addText(state.countdown);
    cTxt.font = Font.boldSystemFont(10);
    cTxt.textColor = Color.white();
  }

  hero.addSpacer(2);
  const titleRow = hero.addStack();
  titleRow.layoutHorizontally();
  titleRow.centerAlignContent();
  const mainT = titleRow.addText(state.title);
  mainT.font = Font.boldSystemFont(15);
  mainT.textColor = Color.white();
  mainT.lineLimit = 1;
  titleRow.addSpacer();
  if (state.room) {
    const rPill = titleRow.addStack();
    rPill.backgroundColor = new Color("#FFFFFF", 0.16);
    rPill.cornerRadius = 8;
    rPill.setPadding(1, 6, 1, 6);
    const rTxt = rPill.addText(`каб. ${state.room}`);
    rTxt.font = Font.boldSystemFont(10);
    rTxt.textColor = new Color("#E5E5EA");
  }

  const subT = hero.addText(state.subtitle);
  subT.font = Font.systemFont(11);
  subT.textColor = new Color("#AEAEB2");
  subT.lineLimit = 1;

  hero.addSpacer(5);
  const pRow = hero.addStack();
  pRow.layoutHorizontally();
  pRow.centerAlignContent();
  if (state.startStr) {
    const sT = pRow.addText(state.startStr);
    sT.font = Font.boldSystemFont(9);
    sT.textColor = new Color("#8E8E93");
    pRow.addSpacer(5);
  }
  const pImg = pRow.addImage(drawProgressImage(state.progress, state.isBreak, state.isFinished));
  pImg.imageSize = new Size(0, 10);
  if (state.endStr) {
    pRow.addSpacer(5);
    const eT = pRow.addText(state.endStr);
    eT.font = Font.boldSystemFont(9);
    eT.textColor = new Color("#8E8E93");
  }

  w.addSpacer(6);

  // Upcoming Lessons
  const upHead = w.addText(state.upcomingTitle);
  upHead.font = Font.boldSystemFont(9);
  upHead.textColor = new Color("#8E8E93");
  w.addSpacer(3);

  if (state.upcoming.length === 0) {
    const emptyT = w.addText("Уроков больше нет");
    emptyT.font = Font.systemFont(11);
    emptyT.textColor = new Color("#8E8E93");
  } else {
    for (const item of state.upcoming) {
      const row = w.addStack();
      row.layoutHorizontally();
      row.centerAlignContent();
      row.backgroundColor = new Color("#FFFFFF", 0.09);
      row.cornerRadius = 9;
      row.setPadding(3, 7, 3, 7);

      const nTxt = row.addText(String(item.lessonNumber));
      nTxt.font = Font.boldSystemFont(10);
      nTxt.textColor = new Color("#5AC8FA");
      row.addSpacer(6);

      const sLabel = item.isSub ? `${item.subject} (зам.)` : item.subject;
      const subjT = row.addText(sLabel);
      subjT.font = Font.systemFont(11);
      subjT.textColor = item.isSub ? new Color("#FFD60A") : new Color("#F2F2F7");
      subjT.lineLimit = 1;
      row.addSpacer();

      if (item.room) {
        const rmT = row.addText(item.room);
        rmT.font = Font.systemFont(10);
        rmT.textColor = new Color("#AEAEB2");
        row.addSpacer(6);
      }
      const tmT = row.addText(fmtMinutes(item.startMin));
      tmT.font = Font.boldSystemFont(10);
      tmT.textColor = new Color("#8E8E93");

      w.addSpacer(2);
    }
  }

  return w;
}

const widget = await buildWidget();
if (config.runsInWidget) {
  Script.setWidget(widget);
} else {
  await widget.presentMedium();
}
Script.complete();
