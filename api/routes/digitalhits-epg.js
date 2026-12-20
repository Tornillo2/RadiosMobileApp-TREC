const express = require("express");

const { requireApiKey } = require("../lib/auth");

const BASE =
  "https://firestore.googleapis.com/v1/projects/digitalhits/databases/(default)/documents";
const TZ = "Europe/Madrid";
const FALLBACK_SHOW_ID = "digitalhits";
const NAME_PREFIX = "";
const IMAGE_SIZE = "600";
const CACHE_MS = 20_000;
const HTTP_TIMEOUT_MS = 15_000;

function decodeValue(v = {}) {
  if ("stringValue" in v) return v.stringValue;
  if ("booleanValue" in v) return v.booleanValue;
  if ("integerValue" in v) return Number(v.integerValue);
  if ("doubleValue" in v) return v.doubleValue;
  if ("timestampValue" in v) return v.timestampValue;
  if ("nullValue" in v) return null;
  if ("mapValue" in v) {
    return Object.fromEntries(
      Object.entries(v.mapValue.fields || {}).map(([k, x]) => [
        k,
        decodeValue(x),
      ]),
    );
  }
  if ("arrayValue" in v) return (v.arrayValue.values || []).map(decodeValue);
  return null;
}

function decodeDoc(doc) {
  return Object.fromEntries(
    Object.entries(doc.fields || {}).map(([k, v]) => [k, decodeValue(v)]),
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
      .map((p) => [p.type, p.value]),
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

function toSeconds(hm) {
  if (!/^\d{2}:\d{2}$/.test(hm || "")) return null;
  const [h, m] = hm.split(":").map(Number);
  return h * 3600 + m * 60;
}

function tomorrow(dateStr) {
  const d = new Date(`${dateStr}T12:00:00Z`);
  d.setUTCDate(d.getUTCDate() + 1);
  return d.toISOString().slice(0, 10);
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

async function fsFetch(url, options = {}) {
  const res = await fetch(url, {
    ...options,
    signal: AbortSignal.timeout(HTTP_TIMEOUT_MS),
  });
  if (!res.ok) {
    throw new Error(
      `Firestore ${res.status}: ${(await res.text()).slice(0, 300)}`,
    );
  }
  return res.json();
}

async function fsRunQuery(structuredQuery) {
  const json = await fsFetch(`${BASE}:runQuery`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ structuredQuery }),
  });
  return json.filter((x) => x.document).map((x) => decodeDoc(x.document));
}

async function fsList(collectionId) {
  const docs = [];
  let pageToken = null;
  do {
    const url = new URL(`${BASE}/${collectionId}`);
    url.searchParams.set("pageSize", "300");
    if (pageToken) url.searchParams.set("pageToken", pageToken);
    const json = await fsFetch(url);
    docs.push(...(json.documents || []).map(decodeDoc));
    pageToken = json.nextPageToken || null;
  } while (pageToken);
  return docs;
}

const getAllShows = () => fsList("shows");

const getEpisodesForDate = (date) =>
  fsRunQuery({
    from: [{ collectionId: "episodes" }],
    where: {
      fieldFilter: {
        field: { fieldPath: "date" },
        op: "EQUAL",
        value: { stringValue: date },
      },
    },
    limit: 100,
  });

const VARIANT_ORDER = ["square"];

function collectSizes(node, out = {}) {
  if (!node || typeof node !== "object") return out;
  if (node.sizes && typeof node.sizes === "object") {
    for (const [k, u] of Object.entries(node.sizes)) {
      if (typeof u === "string" && u.startsWith("http")) out[k] ??= u;
    }
  }
  for (const [k, v] of Object.entries(node)) {
    if (k !== "sizes" && k !== "original") collectSizes(v, out);
  }
  return out;
}

function pickImage(obj, preferred = IMAGE_SIZE) {
  const assets = (obj && obj.assets) || {};
  const keys = [
    ...VARIANT_ORDER.filter((k) => assets[k]),
    ...Object.keys(assets).filter((k) => !VARIANT_ORDER.includes(k)),
  ];

  for (const key of keys) {
    const sizes = collectSizes(assets[key]);
    const url =
      sizes[preferred] ||
      sizes["1200"] ||
      sizes["600"] ||
      sizes["300"] ||
      sizes["150"];
    if (url) return { url, sizes, variant: key };
  }

  const images = (obj && obj.images) || {};
  const sizes = images.sizes || {};
  const url =
    sizes[preferred] || sizes["1200"] || sizes["600"] || images.original;
  return url
    ? { url, sizes, variant: "images" }
    : { url: null, sizes: {}, variant: null };
}

function squareImage(url, size = 100) {
  if (!url) return null;
  const match = url.match(
    /^https:\/\/images\.digitalhits\.app\/(?:cdn-cgi\/image\/[^/]+\/)?(.+)$/,
  );
  if (!match) return url;
  return (
    `https://images.digitalhits.app/cdn-cgi/image/` +
    `width=${size}&height=${size}&fit=cover&format=webp/${match[1]}`
  );
}

const inSlot = (ep, hm) => {
  if (!ep.startTime) return false;
  const end = ep.endTime === "00:00" ? "24:00" : ep.endTime || "24:00";
  return ep.startTime <= hm && hm < end;
};

function slotEndSeconds(ep) {
  const s = toSeconds(ep.endTime);
  return s === null || s === 0 ? 24 * 3600 : s;
}

function episodeItem(ep, show, preferred = IMAGE_SIZE) {
  const img = pickImage(ep, preferred);
  const chosen = img.url ? img : pickImage(show, preferred);

  return {
    showId: ep.showId || null,
    title: (show && show.title) || ep.title || ep.showId || null,
    episodeTitle: ep.title || null,
    date: ep.date || null,
    start: ep.startTime || null,
    end: ep.endTime || null,
    image: chosen.url,
    description: cleanText((show && show.description) || ep.description || ""),
    onAir: false,
  };
}

async function getNowPlaying({ time } = {}) {
  const real = madridNow();
  const fixedTime = /^\d{2}:\d{2}$/.test(time || "");
  const hm = fixedTime ? time : real.time;
  const nowSec = fixedTime ? toSeconds(hm) : real.seconds;

  const [showsDocs, todayEps] = await Promise.all([
    getAllShows(),
    getEpisodesForDate(real.date),
  ]);

  const shows = new Map(showsDocs.map((s) => [s.id, s]));
  const eps = todayEps.sort((a, b) =>
    String(a.startTime || "").localeCompare(String(b.startTime || "")),
  );

  let current = eps.find((e) => inSlot(e, hm)) || null;
  let next = eps.find((e) => (toSeconds(e.startTime) ?? -1) > nowSec) || null;
  let nextIsTomorrow = false;

  if (!next) {
    const tomorrowEps = await getEpisodesForDate(tomorrow(real.date));
    next =
      tomorrowEps.sort((a, b) =>
        String(a.startTime || "").localeCompare(String(b.startTime || "")),
      )[0] || null;
    nextIsTomorrow = Boolean(next);
  }

  const onAir = Boolean(current);
  if (!current) {
    current = { showId: FALLBACK_SHOW_ID, date: real.date, fallback: true };
  }

  const currentItem = episodeItem(current, shows.get(current.showId));
  currentItem.onAir = onAir;
  if (!onAir) {
    currentItem.start = null;
    currentItem.end = null;
  }

  let remaining;
  if (onAir) {
    remaining = Math.max(0, slotEndSeconds(current) - nowSec);
  } else if (next) {
    remaining =
      (nextIsTomorrow ? 24 * 3600 : 0) +
      (toSeconds(next.startTime) ?? 0) -
      nowSec;
  } else {
    remaining = Math.max(0, 24 * 3600 - nowSec);
  }

  return {
    current: currentItem,
    remaining,
  };
}

function displayName(item) {
  const show = item.title || "";
  const ep = item.episodeTitle || "";
  if (ep && show && !ep.toLowerCase().startsWith(show.toLowerCase())) {
    return `${show} - ${ep}`;
  }
  return ep || show || item.showId || "";
}

function toClientShape(data) {
  const cur = data.current;
  const foto = cur.image || null;

  return {
    nombre: `${NAME_PREFIX}${displayName(cur)}`.trim(),
    foto,
    comentarioprograma: cur.description || "",
    imagenes: {
      GEN_100x100: foto,
    },
    remaining: Math.round(data.remaining),
  };
}

let cache = { at: 0, data: null };
let inflight = null;

async function getNowPlayingCached() {
  if (cache.data && Date.now() - cache.at < CACHE_MS) return cache.data;
  if (inflight) return inflight;

  inflight = getNowPlaying()
    .then((data) => {
      cache = { at: Date.now(), data };
      return data;
    })
    .finally(() => {
      inflight = null;
    });

  return inflight;
}

const router = express.Router();

router.get("/", requireApiKey, async (req, res) => {
  try {
    const { time } = req.query;
    const data = /^\d{2}:\d{2}$/.test(time || "")
      ? await getNowPlaying({ time })
      : await getNowPlayingCached();

    res.set("Cache-Control", "public, max-age=20");
    res.json(toClientShape(data));
  } catch (err) {
    console.error("[epg-digitalhits]", err.message);
    res.status(502).json({
      error: "now_playing_unavailable",
    });
  }
});

module.exports = router;
