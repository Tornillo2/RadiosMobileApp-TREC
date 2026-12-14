const ENDPOINT =
  "https://los40.com/pf/api/v3/content/fetch/radio-api-program-schedules";
const STATION_ID = "002375"; // LOS40 Dance
const TZ = "Europe/Madrid";
const CACHE_MS = 20_000;
const HTTP_TIMEOUT_MS = 10_000;
const MAX_FULL_DAY_MS = 20 * 3600 * 1000;

function madridDate(date = new Date()) {
  const parts = Object.fromEntries(
    new Intl.DateTimeFormat("en-CA", {
      timeZone: TZ,
      hourCycle: "h23",
      year: "numeric",
      month: "2-digit",
      day: "2-digit",
    })
      .formatToParts(date)
      .map((part) => [part.type, part.value]),
  );
  return `${parts.year}-${parts.month}-${parts.day}`;
}

function madridOffset(date = new Date()) {
  const value = new Intl.DateTimeFormat("en-US", {
    timeZone: TZ,
    timeZoneName: "longOffset",
  })
    .formatToParts(date)
    .find((part) => part.type === "timeZoneName")?.value;

  const match = String(value || "").match(/GMT([+-]\d{2}:\d{2})/);
  return match ? match[1] : "+01:00";
}

function addDays(dateStr, days) {
  const date = new Date(`${dateStr}T12:00:00Z`);
  date.setUTCDate(date.getUTCDate() + days);
  return date.toISOString().slice(0, 10);
}

function cleanText(value) {
  return String(value || "")
    .replace(/<[^>]*>/g, " ")
    .replace(/&nbsp;/g, " ")
    .replace(/&amp;/g, "&")
    .replace(/&quot;/g, '"')
    .replace(/&#39;|&apos;/g, "'")
    .replace(/\s+/g, " ")
    .trim();
}

function prettify(slug) {
  return String(slug || "")
    .replace(/[_-]+/g, " ")
    .replace(/\b\w/g, (character) => character.toUpperCase())
    .trim();
}

function timeOf(isoString) {
  const match = String(isoString || "").match(/T(\d{2}:\d{2})/);
  return match ? match[1] : null;
}

function isNormal(entry) {
  return String(entry.emissionType || "").toLowerCase() === "normal";
}

function withTimes(entries) {
  return entries
    .map((entry) => ({
      ...entry,
      startMs: Date.parse(entry.dateStart),
      endMs: Date.parse(entry.dateEnd),
    }))
    .filter(
      (entry) =>
        Number.isFinite(entry.startMs) &&
        Number.isFinite(entry.endMs) &&
        entry.endMs > entry.startMs,
    );
}

function selectSchedule(entries) {
  const timed = withTimes(entries);
  const normal = timed.filter(isNormal);
  if (normal.length) return normal;

  // Les entrades "Especial" de dia complet són canals/senyal alternatius.
  // Si no hi ha graella normal, evitem-les sempre que siga possible.
  const focused = timed.filter(
    (entry) => entry.endMs - entry.startMs < MAX_FULL_DAY_MS,
  );
  return focused.length ? focused : timed;
}

function pickCurrent(entries, nowMs) {
  const matches = entries.filter(
    (entry) => entry.startMs <= nowMs && nowMs < entry.endMs,
  );
  if (!matches.length) return null;

  // Si hi ha solapaments, guanya la franja més específica (més curta).
  return matches.sort((a, b) => a.endMs - a.startMs - (b.endMs - b.startMs))[0];
}

function pickNext(entries, nowMs) {
  return (
    entries
      .filter((entry) => entry.startMs > nowMs)
      .sort((a, b) => a.startMs - b.startMs)[0] || null
  );
}

async function fetchSchedule(date) {
  const query = JSON.stringify({
    radioStationId: STATION_ID,
    date: `${date}T00:00:00${madridOffset()}`,
    deviceType: "web",
    cutTypeCode: "Rec_App_LOS40",
    withAudios: false,
  });

  const url = `${ENDPOINT}?query=${encodeURIComponent(query)}`;
  const response = await fetch(url, {
    headers: { Accept: "application/json" },
    signal: AbortSignal.timeout(HTTP_TIMEOUT_MS),
  });

  if (!response.ok) {
    const detail = (await response.text().catch(() => "")).slice(0, 300);
    throw new Error(`LOS40 ${response.status}: ${detail}`);
  }

  const data = await response.json();
  return Array.isArray(data) ? data : [];
}

function entryFor(entry, date) {
  const base = {
    source: "los40dance",
    station: "LOS 40 DANCE",
    showId: null,
    title: "LOS 40 DANCE",
    episodeTitle: null,
    description: "",
    image: null,
    date,
    start: null,
    end: null,
  };

  if (!entry) return base;

  return {
    ...base,
    showId: entry.programNormalizedName || null,
    title:
      cleanText(entry.description) ||
      prettify(entry.programNormalizedName) ||
      base.title,
    description: cleanText(
      entry.comment || entry.emissionComment || entry.description || "",
    ),
    image: entry.programScheduleImage || null,
    start: timeOf(entry.dateStart),
    end: timeOf(entry.dateEnd),
  };
}

function madridSecondsNow() {
  const parts = Object.fromEntries(
    new Intl.DateTimeFormat("en-CA", {
      timeZone: TZ,
      hourCycle: "h23",
      hour: "2-digit",
      minute: "2-digit",
      second: "2-digit",
    })
      .formatToParts(new Date())
      .map((part) => [part.type, part.value]),
  );

  return (
    Number(parts.hour) * 3600 + Number(parts.minute) * 60 + Number(parts.second)
  );
}

async function computeNowPlaying() {
  const today = madridDate();
  const nowMs = Date.now();

  const todayEntries = selectSchedule(await fetchSchedule(today));
  const current = pickCurrent(todayEntries, nowMs);
  let next = pickNext(todayEntries, nowMs);
  let nextDate = today;

  if (!next) {
    nextDate = addDays(today, 1);
    const tomorrowEntries = selectSchedule(await fetchSchedule(nextDate));
    next = tomorrowEntries.sort((a, b) => a.startMs - b.startMs)[0] || null;
  }

  const onAir = Boolean(current);

  let remaining;
  if (current) {
    remaining = Math.max(0, Math.round((current.endMs - nowMs) / 1000));
  } else if (next) {
    remaining = Math.max(0, Math.round((next.startMs - nowMs) / 1000));
  } else {
    remaining = Math.max(0, 24 * 3600 - madridSecondsNow());
  }

  return {
    ...entryFor(current, today),
    onAir,
    remaining,
    next: next ? { ...entryFor(next, nextDate), date: nextDate } : null,
    updatedAt: new Date().toISOString(),
  };
}

let cache = { at: 0, data: null };
let inflight = null;

async function getLos40DanceNowPlaying() {
  if (cache.data && Date.now() - cache.at < CACHE_MS) return cache.data;
  if (inflight) return inflight;

  inflight = computeNowPlaying()
    .then((data) => {
      cache = { at: Date.now(), data };
      return data;
    })
    .finally(() => {
      inflight = null;
    });

  return inflight;
}

module.exports = {
  getLos40DanceNowPlaying,
  computeNowPlaying,
};
