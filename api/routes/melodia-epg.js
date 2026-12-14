const express = require("express");

const { requireApiKey } = require("../lib/auth");

const SCHEDULE_URL =
  "https://api.melodia-fm.com/cmsradios/v1/schedule?stationId=61519308db4b0300011c5648";
const TZ = "Europe/Madrid";
const NAME_PREFIX = "";
const CACHE_MS = 20_000;
const HTTP_TIMEOUT_MS = 15_000;

function madridParts(date = new Date()) {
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
      .formatToParts(date)
      .map((p) => [p.type, p.value]),
  );
  return {
    date: `${parts.year}-${parts.month}-${parts.day}`,
    time: `${parts.hour}:${parts.minute}`,
    isoLocal: `${parts.year}-${parts.month}-${parts.day}T${parts.hour}:${parts.minute}:${parts.second}`,
  };
}

function parseLocalSeconds(isoOrDateTime) {
  const m = String(isoOrDateTime || "").match(
    /^(\d{4}-\d{2}-\d{2})T(\d{2}):(\d{2})(?::(\d{2}))?/,
  );
  if (!m) return null;
  const [, d, h, min, s = "0"] = m;
  const ms = Date.parse(`${d}T${h}:${min}:${s}Z`);
  return Number.isNaN(ms) ? null : Math.floor(ms / 1000);
}

function resolveImage(program) {
  if (!program || typeof program !== "object") return null;
  for (const field of ["rawImage", "appImage", "image"]) {
    const img = program[field];
    if (img && img.url) {
      if (img.format && !img.url.endsWith(img.format)) {
        return `${img.url}${img.format}`;
      }
      return img.url;
    }
  }
  return null;
}

async function fetchSchedule() {
  const res = await fetch(SCHEDULE_URL, {
    signal: AbortSignal.timeout(HTTP_TIMEOUT_MS),
  });
  if (!res.ok) {
    throw new Error(
      `Melodía FM ${res.status}: ${(await res.text()).slice(0, 300)}`,
    );
  }
  return res.json();
}

function flattenBroadcasts(days) {
  if (!Array.isArray(days)) return [];
  const items = [];
  for (const entry of days) {
    for (const b of entry.broadcasts || []) {
      const startSec = parseLocalSeconds(b.startDate);
      const endSec = parseLocalSeconds(b.endDate);
      if (startSec !== null && endSec !== null) {
        items.push({ ...b, startSec, endSec });
      }
    }
  }
  return items.sort((a, b) => a.startSec - b.startSec);
}

async function getNowPlaying({ time } = {}) {
  const now = madridParts();
  const targetIso = /^\d{2}:\d{2}$/.test(time || "")
    ? `${now.date}T${time}:00`
    : now.isoLocal;
  const nowSec = parseLocalSeconds(targetIso);

  const days = await fetchSchedule();
  const broadcasts = flattenBroadcasts(days);

  const current =
    broadcasts.find((b) => b.startSec <= nowSec && nowSec < b.endSec) || null;
  const next = broadcasts.find((b) => b.startSec > nowSec) || null;

  let remaining = 0;
  if (current) {
    remaining = Math.max(0, current.endSec - nowSec);
  } else if (next) {
    remaining = Math.max(0, next.startSec - nowSec);
  }

  const prog = (current && current.program) || (next && next.program) || {};
  const foto = resolveImage(prog);

  return {
    nombre: `${NAME_PREFIX}${prog.name || "Melodía FM"}`.trim(),
    foto,
    comentarioprograma: (prog.description || "").trim(),
    imagenes: {
      GEN_100x100: foto,
    },
    remaining: Math.round(remaining),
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
    res.json(data);
  } catch (err) {
    console.error("[epg-melodia]", err.message);
    res.status(502).json({
      error: "now_playing_unavailable",
    });
  }
});

module.exports = router;
