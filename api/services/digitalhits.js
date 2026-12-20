const BASE =
  "https://firestore.googleapis.com/v1/projects/digitalhits/databases/(default)/documents";
const TZ = "Europe/Madrid";
const FALLBACK_SHOW_ID = "digitalhits";
const IMAGE_SIZE = "600";
const CACHE_MS = 20_000;
const SHOWS_CACHE_MS = 5 * 60_000;
const EPISODES_CACHE_MS = 30_000;
const HTTP_TIMEOUT_MS = 10_000;

function decodeValue(value = {}) {
  if ("stringValue" in value) return value.stringValue;
  if ("booleanValue" in value) return value.booleanValue;
  if ("integerValue" in value) return Number(value.integerValue);
  if ("doubleValue" in value) return value.doubleValue;
  if ("timestampValue" in value) return value.timestampValue;
  if ("nullValue" in value) return null;
  if ("mapValue" in value) {
    return Object.fromEntries(
      Object.entries(value.mapValue.fields || {}).map(([key, item]) => [
        key,
        decodeValue(item),
      ]),
    );
  }
  if ("arrayValue" in value) {
    return (value.arrayValue.values || []).map(decodeValue);
  }
  return null;
}

function decodeDoc(doc) {
  return Object.fromEntries(
    Object.entries(doc.fields || {}).map(([key, value]) => [
      key,
      decodeValue(value),
    ]),
  );
}

function madridNow() {
  const parts = Object.fromEntries(
    new Intl.DateTimeFormat("en-CA", {
      timeZone: TZ,
      hourCycle: "h23",
      year: "numeric",
      month: "2-digit",
      day: "2-digit",
      hour: "2-digit",
      minute: "2-digit",
      second: "2-digit",
    })
      .formatToParts(new Date())
      .map((part) => [part.type, part.value]),
  );

  const hour = Number(parts.hour);
  const minute = Number(parts.minute);
  const second = Number(parts.second);

  return {
    date: `${parts.year}-${parts.month}-${parts.day}`,
    time: `${parts.hour}:${parts.minute}`,
    seconds: hour * 3600 + minute * 60 + second,
  };
}

function toSeconds(hhmm) {
  const match = /^(\d{1,2}):(\d{2})$/.exec(String(hhmm || "").trim());
  if (!match) return null;

  const hours = Number(match[1]);
  const minutes = Number(match[2]);
  if (hours > 24 || minutes > 59) return null;
  if (hours === 24 && minutes !== 0) return null;

  return hours * 3600 + minutes * 60;
}

function slotEndSeconds(episode) {
  const seconds = toSeconds(episode.endTime);
  return seconds === null || seconds === 0 ? 24 * 3600 : seconds;
}

function inSlot(episode, seconds) {
  const start = toSeconds(episode.startTime);
  if (start === null) return false;

  const end = slotEndSeconds(episode);
  if (end === start) return false;

  // Normalment les franges acaben el mateix dia. Si alguna acaba més tard
  // (per exemple 23:00-01:00), tractem el salt de mitjanit.
  if (end > start) return seconds >= start && seconds < end;
  return seconds >= start || seconds < end;
}

function tomorrow(dateStr) {
  const date = new Date(`${dateStr}T12:00:00Z`);
  date.setUTCDate(date.getUTCDate() + 1);
  return date.toISOString().slice(0, 10);
}

function cleanText(value) {
  return String(value || "")
    .replace(/<[^>]*>/g, " ")
    .replace(/&nbsp;/g, " ")
    .replace(/&amp;/g, "&")
    .replace(/&quot;/g, '"')
    .replace(/&#39;|&apos;/g, "'")
    .replace(/&lt;/g, "<")
    .replace(/&gt;/g, ">")
    .replace(/&agrave;/g, "à")
    .replace(/&egrave;/g, "è")
    .replace(/&iacute;/g, "í")
    .replace(/&ograve;/g, "ò")
    .replace(/&uacute;/g, "ú")
    .replace(/&ccedil;/g, "ç")
    .replace(/&middot;/g, "·")
    .replace(/\s+/g, " ")
    .trim();
}

async function fetchJson(url, options = {}) {
  const response = await fetch(String(url), {
    ...options,
    headers: {
      Accept: "application/json",
      ...(options.headers || {}),
    },
    signal: AbortSignal.timeout(HTTP_TIMEOUT_MS),
  });

  if (!response.ok) {
    const detail = (await response.text().catch(() => "")).slice(0, 300);
    throw new Error(`Firestore ${response.status}: ${detail}`);
  }

  return response.json();
}

async function runQuery(structuredQuery) {
  const json = await fetchJson(`${BASE}:runQuery`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ structuredQuery }),
  });

  return json
    .filter((entry) => entry.document)
    .map((entry) => decodeDoc(entry.document));
}

async function listCollection(collectionId) {
  const docs = [];
  let pageToken = null;

  do {
    const url = new URL(`${BASE}/${collectionId}`);
    url.searchParams.set("pageSize", "300");
    if (pageToken) url.searchParams.set("pageToken", pageToken);

    const json = await fetchJson(url);
    docs.push(...(json.documents || []).map(decodeDoc));
    pageToken = json.nextPageToken || null;
  } while (pageToken);

  return docs;
}

let showsCache = { at: 0, data: [] };
let showsInflight = null;

async function getShows() {
  if (showsCache.data.length && Date.now() - showsCache.at < SHOWS_CACHE_MS) {
    return showsCache.data;
  }
  if (showsInflight) return showsInflight;

  showsInflight = listCollection("shows")
    .then((docs) => {
      showsCache = { at: Date.now(), data: docs };
      return docs;
    })
    .finally(() => {
      showsInflight = null;
    });

  return showsInflight;
}

const episodesCache = new Map();
const episodesInflight = new Map();

async function getEpisodesForDate(date) {
  const cached = episodesCache.get(date);
  if (cached && Date.now() - cached.at < EPISODES_CACHE_MS) return cached.data;
  if (episodesInflight.has(date)) return episodesInflight.get(date);

  const request = runQuery({
    from: [{ collectionId: "episodes" }],
    where: {
      fieldFilter: {
        field: { fieldPath: "date" },
        op: "EQUAL",
        value: { stringValue: date },
      },
    },
    limit: 200,
  })
    .then((docs) => {
      episodesCache.set(date, { at: Date.now(), data: docs });
      return docs;
    })
    .finally(() => {
      episodesInflight.delete(date);
    });

  episodesInflight.set(date, request);
  return request;
}

const VARIANT_ORDER = ["square"];

function collectSizes(node, out = {}) {
  if (!node || typeof node !== "object") return out;
  if (node.sizes && typeof node.sizes === "object") {
    for (const [key, url] of Object.entries(node.sizes)) {
      if (typeof url === "string" && url.startsWith("http")) out[key] ??= url;
    }
  }
  for (const [key, value] of Object.entries(node)) {
    if (key !== "sizes" && key !== "original") collectSizes(value, out);
  }
  return out;
}

function pickImage(obj, preferred = IMAGE_SIZE) {
  const assets = (obj && obj.assets) || {};
  const keys = [
    ...VARIANT_ORDER.filter((key) => assets[key]),
    ...Object.keys(assets).filter((key) => !VARIANT_ORDER.includes(key)),
  ];

  for (const key of keys) {
    const sizes = collectSizes(assets[key]);
    const url =
      sizes[preferred] ||
      sizes["1200"] ||
      sizes["600"] ||
      sizes["300"] ||
      sizes["150"];
    if (url) return url;
  }

  const images = (obj && obj.images) || {};
  const sizes = images.sizes || {};
  return (
    sizes[preferred] ||
    sizes["1200"] ||
    sizes["600"] ||
    sizes["300"] ||
    sizes["150"] ||
    images.original ||
    null
  );
}

function entryFor(episode, show, fallback = {}) {
  const image = pickImage(episode) || pickImage(show);

  return {
    source: "digitalhits",
    showId: episode?.showId || fallback.showId || null,
    title: show?.title || episode?.title || fallback.title || null,
    episodeTitle: episode?.title || null,
    description: cleanText(
      (show && show.description) || (episode && episode.description) || "",
    ),
    image,
    date: episode?.date || fallback.date || null,
    start: episode?.startTime || null,
    end: episode?.endTime || null,
  };
}

async function computeNowPlaying() {
  const real = madridNow();
  const [showDocs, todayEpisodes] = await Promise.all([
    getShows(),
    getEpisodesForDate(real.date),
  ]);

  const shows = new Map(showDocs.map((show) => [show.id, show]));
  const episodes = [...todayEpisodes].sort((a, b) =>
    String(a.startTime || "").localeCompare(String(b.startTime || "")),
  );

  const current =
    episodes.find((episode) => inSlot(episode, real.seconds)) || null;
  let next = episodes.find(
    (episode) => (toSeconds(episode.startTime) ?? -1) > real.seconds,
  );
  let nextDate = real.date;

  if (!next) {
    const nextDay = tomorrow(real.date);
    const nextDayEpisodes = await getEpisodesForDate(nextDay);
    next =
      [...nextDayEpisodes].sort((a, b) =>
        String(a.startTime || "").localeCompare(String(b.startTime || "")),
      )[0] || null;
    nextDate = nextDay;
  }

  const fallbackShow = shows.get(FALLBACK_SHOW_ID) || null;
  const onAir = Boolean(current);

  const liveEntry = current
    ? entryFor(current, shows.get(current.showId), { date: real.date })
    : {
        ...entryFor(null, fallbackShow, {
          showId: FALLBACK_SHOW_ID,
          title: fallbackShow?.title || "Fórmula Digital Hits",
          date: real.date,
        }),
        start: null,
        end: null,
      };

  let remaining;
  if (onAir) {
    remaining = Math.max(0, slotEndSeconds(current) - real.seconds);
  } else if (next) {
    remaining =
      (nextDate === real.date ? 0 : 24 * 3600) +
      (toSeconds(next.startTime) ?? 0) -
      real.seconds;
  } else {
    remaining = Math.max(0, 24 * 3600 - real.seconds);
  }

  return {
    ...liveEntry,
    station: "Digital Hits FM",
    onAir,
    remaining: Math.round(remaining),
    next: next
      ? {
          ...entryFor(next, shows.get(next.showId), { date: nextDate }),
          date: nextDate,
        }
      : null,
    updatedAt: new Date().toISOString(),
  };
}

let cache = { at: 0, data: null };
let inflight = null;

async function getDigitalHitsNowPlaying() {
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
  getDigitalHitsNowPlaying,
  computeNowPlaying,
};
