const { Router } = require("express");
const router = new Router();
const fs = require("fs");
const path = require("path");

const { requireApiKey } = require("../lib/auth");
const { getDigitalHitsNowPlaying } = require("../services/digitalhits");
const { getLos40DanceNowPlaying } = require("../services/los40dance");

const HORARIOS_PATH = path.join(__dirname, "..", "json", "notificacions.json");
const HOME_PATH = path.join(__dirname, "..", "json", "inici.json");

const EPG_TIMEOUT_MS = 3000;
const EPG_CACHE_MS = 20_000;
const NOW_PLAYING_CACHE_MS = 15_000;
const EPG_CONCURRENCY = 8;

// Caché per a l'EPG de cada ràdio
const epgCache = new Map();

// Caché per als "now playing" d'arrel del JSON
const nowPlayingCache = new Map();

function isHttpUrl(value) {
  try {
    const url = new URL(String(value));
    return url.protocol === "http:" || url.protocol === "https:";
  } catch {
    return false;
  }
}

async function fetchEpgTitle(urlEpg) {
  if (!urlEpg || !isHttpUrl(urlEpg)) return null;

  const cached = epgCache.get(urlEpg);
  if (cached && Date.now() - cached.at < EPG_CACHE_MS) return cached.title;

  try {
    const response = await fetch(urlEpg, {
      headers: { Accept: "application/json" },
      signal: AbortSignal.timeout(EPG_TIMEOUT_MS),
    });

    if (!response.ok) throw new Error(`HTTP ${response.status}`);

    const data = await response.json();
    const title =
      typeof data?.nombre === "string" && data.nombre.trim() !== ""
        ? data.nombre.trim()
        : null;

    epgCache.set(urlEpg, { at: Date.now(), title });
    return title;
  } catch (err) {
    console.error(`Error obteniendo EPG desde ${urlEpg}:`, err.message);

    // Caché negativa curta per no martellejar un EPG que està fallant.
    epgCache.set(urlEpg, { at: Date.now(), title: null });
    return null;
  }
}

async function getCachedNowPlaying(key, loader, label) {
  const cached = nowPlayingCache.get(key);
  if (cached && Date.now() - cached.at < NOW_PLAYING_CACHE_MS) {
    return cached.data;
  }

  try {
    const data = await loader();
    nowPlayingCache.set(key, { at: Date.now(), data });
    return data;
  } catch (err) {
    console.error(`Error obteniendo "ara sonant" de ${label}:`, err.message);
    nowPlayingCache.set(key, { at: Date.now(), data: null });
    return null;
  }
}

async function getRadioEpgInfo(radio) {
  const epgTitle = await fetchEpgTitle(radio?.url_epg);
  return {
    ...radio,
    currentEpgTitle: epgTitle,
  };
}

// Construeix els blocs que van al nivell superior de `home` (no dins d'una ràdio)
async function buildLiveRootItems() {
  const [digitalHits, los40Dance] = await Promise.all([
    getCachedNowPlaying(
      "digitalhits",
      getDigitalHitsNowPlaying,
      "Digital Hits FM",
    ),
    getCachedNowPlaying("los40dance", getLos40DanceNowPlaying, "LOS 40 Dance"),
  ]);

  const extraItems = [];

  if (digitalHits) {
    extraItems.push({
      type: "now_playing",
      station: "DIGITAL HITS FM",
      ...digitalHits,
    });
  }

  if (los40Dance) {
    extraItems.push({
      type: "now_playing",
      station: "LOS 40 DANCE",
      ...los40Dance,
    });
  }

  return extraItems;
}

async function mapWithConcurrency(items, limit, fn) {
  const results = new Array(items.length);
  let nextIndex = 0;

  async function worker() {
    while (nextIndex < items.length) {
      const index = nextIndex++;
      results[index] = await fn(items[index], index);
    }
  }

  await Promise.all(
    Array.from({ length: Math.min(limit, items.length) }, () => worker()),
  );

  return results;
}

const EXCLUDED_SHOW_IDS = new Set(["digitalhits", "los40_dance_deluxe"]);

const STATION_CONFIG = {
  digitalhits: {
    nameStation: "DIGITAL HITS FM",
    urlAudio: "https://dhits.frilab.com:8443/dhits",
    urlImageStation:
      "https://api.radiosmobile.lacambra.synology.me/api/getImage?api_key=eQ0-eEj2&url=digital_hits_fm.jpg",
    epgStation:
      "https://api.radiosmobile.lacambra.synology.me/api/epg-digitalhits?api_key=eQ0-eEj2",
  },
  los40dance: {
    nameStation: "LOS 40 DANCE",
    urlAudio:
      "https://playerservices.streamtheworld.com/api/livestream-redirect/LOS40_DANCE.mp3",
    urlImageStation:
      "https://api.radiosmobile.lacambra.synology.me/api/getImage?api_key=eQ0-eEj2&url=40_dance.jpg",
    epgStation:
      "https://api.radiosmobile.lacambra.synology.me/api/epg-radios?api_key=eQ0-eEj2&tuneinID=s309858&currentMetadataID=403849",
  },
};

function parseHour(hhmm, fallbackHour) {
  const match = /^(\d{1,2}):(\d{2})$/.exec(String(hhmm || "").trim());
  if (!match) return fallbackHour;
  return Number(match[1]);
}

function formatNowPlayingAsNotification(
  data,
  stationKey,
  adjustedDay,
  currentHour,
) {
  if (!data || typeof data !== "object") return null;

  const normalizedShowId = String(data.showId || "")
    .trim()
    .toLowerCase();
  if (EXCLUDED_SHOW_IDS.has(normalizedShowId)) return null;

  const cfg = STATION_CONFIG[stationKey];
  if (!cfg) return null;

  const title = String(
    data.title || data.episodeTitle || cfg.nameStation,
  ).trim();
  const inici = parseHour(data.start, currentHour);
  const fi = parseHour(data.end, (inici + 1) % 24);

  return {
    inici,
    fi,
    name: title,
    days: [adjustedDay],
    type: "image",
    name_text: `ARA EN DIRECTE 👆 ${title}`,
    url: data.image,
    url_audio: cfg.urlAudio,
    url_image_station: cfg.urlImageStation,
    type_station: "radio",
    name_station: cfg.nameStation,
    epg_station: cfg.epgStation,
  };
}

async function buildLiveRootItems(adjustedDay, currentHour) {
  const [digitalHits, los40Dance] = await Promise.all([
    getCachedNowPlaying(
      "digitalhits",
      getDigitalHitsNowPlaying,
      "Digital Hits FM",
    ),
    getCachedNowPlaying("los40dance", getLos40DanceNowPlaying, "LOS 40 Dance"),
  ]);

  return [
    formatNowPlayingAsNotification(
      digitalHits,
      "digitalhits",
      adjustedDay,
      currentHour,
    ),
    formatNowPlayingAsNotification(
      los40Dance,
      "los40dance",
      adjustedDay,
      currentHour,
    ),
  ].filter(Boolean);
}

router.get("/", requireApiKey, async (req, res) => {
  try {
    const horariosData = fs.readFileSync(HORARIOS_PATH, "utf8");
    const horariosJson = JSON.parse(horariosData);

    const homes = fs.readFileSync(HOME_PATH, "utf8");
    const home = JSON.parse(homes);

    const now = new Date();
    const currentHour = now.getHours();
    const currentDay = now.getDay(); // 0 (domingo) - 6 (sábado)
    const adjustedDay = currentDay === 0 ? 1 : currentDay + 1;

    const filteredHorarios = horariosJson.filter(
      (entry) =>
        entry.days.includes(adjustedDay) &&
        currentHour >= entry.inici &&
        currentHour < entry.fi,
    );

    // Només EPG per a les emissores dins de type: "radios"
    for (const section of home) {
      if (section.type === "radios" && Array.isArray(section.json)) {
        section.json = await mapWithConcurrency(
          section.json,
          EPG_CONCURRENCY,
          getRadioEpgInfo,
        );
      }
    }

    // Obtenim els elements de "now playing" per inserir-los al nivell superior de `home`
    const liveRootItems = await buildLiveRootItems(adjustedDay, currentHour);
    const itemsToInsert = [...filteredHorarios, ...liveRootItems];

    if (itemsToInsert.length > 0) {
      const thirdPosition = Math.min(2, home.length);
      home.splice(thirdPosition, 0, ...itemsToInsert);
    }

    return res.json(home);
  } catch (error) {
    console.error("Error en GET /:", error);
    return res.status(500).send({
      ok: false,
      result: "Internal server error",
    });
  }
});

module.exports = router;
