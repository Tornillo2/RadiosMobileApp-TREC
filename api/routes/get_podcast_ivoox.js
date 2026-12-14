// Endpoints for external data
const { Router } = require("express");
const router = new Router();

const { requireApiKey } = require("../lib/auth");

const PAGE_LIMIT = 30; // Límite solicitado; la API puede recortarlo y nos adaptamos
const CONCURRENCY = 12; // Peticiones simultáneas a la API
const MAX_PAGES = 300; // 300 * 100 = 30.000 episodios máx.
const FETCH_TIMEOUT_MS = 10000;
const CACHE_TTL_MS = 10 * 60 * 1000; // 10 minutos de caché en memoria
const MAX_CACHE_ENTRIES = 25; // evita crecer sin límite en memoria

// Cache: idPodcast -> { expiresAt, programInfo, episodes }
const podcastCache = new Map();
// Evita descargas duplicadas simultáneas del mismo idPodcast
const inflightDownloads = new Map();

let requestCounter = 0;

function createLogger(reqId) {
  const start = Date.now();
  const elapsed = () => `+${Date.now() - start}ms`;
  return {
    info: (msg, meta) =>
      console.log(`[${reqId}] [${elapsed()}] ℹ️ ${msg}`, meta ?? ""),
    warn: (msg, meta) =>
      console.warn(`[${reqId}] [${elapsed()}] ⚠️ ${msg}`, meta ?? ""),
    error: (msg, meta) =>
      console.error(`[${reqId}] [${elapsed()}] ❌ ${msg}`, meta ?? ""),
  };
}

function buildPageUrl(idPodcast, page, limit) {
  const filters = encodeURIComponent(
    JSON.stringify({ program: { eq: idPodcast } })
  );
  const orders = encodeURIComponent(JSON.stringify({ uploadDate: "desc" }));
  return `https://vcore-web.ivoox.com/v1/public/audios?filters=${filters}&orders=${orders}&page=${page}&limit=${limit}`;
}

async function runWithConcurrency(tasks, limit) {
  const results = new Array(tasks.length);
  let nextIndex = 0;

  async function worker() {
    while (nextIndex < tasks.length) {
      const current = nextIndex++;
      results[current] = await tasks[current]();
    }
  }

  const workers = Array.from(
    { length: Math.min(limit, tasks.length) },
    () => worker()
  );
  await Promise.all(workers);
  return results;
}

router.get("/", requireApiKey, async (req, res) => {
  const reqId = `req-${++requestCounter}`;
  const log = createLogger(reqId);

  const idPodcast = (req.query.id || "").toString().trim().slice(0, 200);
  const filterName = (req.query.filter || "").toString().trim().slice(0, 120);
  const noCache = req.query.nocache === "1" || req.query.nocache === "true";

  log.info("Petición recibida", {
    ip: req.ip,
    idPodcast: idPodcast || "(vacío)",
    filterName: filterName || "(sin filtro)",
    noCache,
  });

  if (!idPodcast) {
    log.warn("Petición inválida: falta parámetro 'id'");
    return res.status(400).send({
      ok: false,
      result: "No valid id podcast",
    });
  }

  try {
    const rawCatalog = await getCatalogCached(idPodcast, noCache, log);
    const formatted = formatResponse(
      rawCatalog.programInfo,
      rawCatalog.episodes,
      filterName,
      log
    );
    log.info("Petición completada y enviada con éxito");
    return res.send(formatted);
  } catch (error) {
    log.error("Error crítico procesando la petición", error.message);
    return res.status(500).send({
      ok: false,
      result: "Error fetching data",
    });
  }
});

async function getCatalogCached(idPodcast, noCache, log) {
  const now = Date.now();
  const cached = podcastCache.get(idPodcast);

  if (!noCache && cached && cached.expiresAt > now) {
    const secsLeft = Math.round((cached.expiresAt - now) / 1000);
    log.info(
      `Caché HIT para ID=${idPodcast} (${cached.episodes.length} episodios, expira en ${secsLeft}s)`
    );
    return cached;
  }

  if (inflightDownloads.has(idPodcast)) {
    log.info(`Esperando descarga ya en curso para ID=${idPodcast}...`);
    return inflightDownloads.get(idPodcast);
  }

  const downloadPromise = fetchAllEpisodesParallel(idPodcast, log)
    .then((result) => {
      if (result.episodes.length > 0) {
        podcastCache.set(idPodcast, {
          ...result,
          expiresAt: Date.now() + CACHE_TTL_MS,
        });
        while (podcastCache.size > MAX_CACHE_ENTRIES) {
          podcastCache.delete(podcastCache.keys().next().value);
        }
        log.info(
          `Caché actualizada para ID=${idPodcast} (${result.episodes.length} episodios)`
        );
      }
      return result;
    })
    .finally(() => {
      inflightDownloads.delete(idPodcast);
    });

  inflightDownloads.set(idPodcast, downloadPromise);
  return downloadPromise;
}

async function fetchAllEpisodesParallel(idPodcast, log) {
  log.info(
    `Solicitando página 1 (límite solicitado: ${PAGE_LIMIT}) para ID=${idPodcast}...`
  );

  const firstData = await fetchJson(buildPageUrl(idPodcast, 1, PAGE_LIMIT));
  const firstItems = firstData?.data?.items;

  if (!Array.isArray(firstItems) || firstItems.length === 0) {
    log.warn("Página 1 sin episodios");
    return { programInfo: null, episodes: [] };
  }

  const programInfo = firstItems[0]?.program || null;
  const effectivePageSize = firstItems.length;
  const totalReported =
    typeof firstData?.data?.total === "number" ? firstData.data.total : null;

  log.info(
    `Página 1 recibida: ${firstItems.length} episodios | Programa: "${
      programInfo?.name || "Sin nombre"
    }" | Total API: ${totalReported ?? "desconocido"}`
  );

  // Si ya tenemos todos los episodios en la página 1, terminamos aquí
  if (
    effectivePageSize < PAGE_LIMIT ||
    (totalReported !== null && firstItems.length >= totalReported)
  ) {
    return { programInfo, episodes: firstItems };
  }

  // Calcular páginas restantes
  const estimatedTotalPages =
    totalReported !== null
      ? Math.ceil(totalReported / effectivePageSize)
      : MAX_PAGES;
  const lastPage = Math.min(estimatedTotalPages, MAX_PAGES);

  if (estimatedTotalPages > MAX_PAGES) {
    log.warn(
      `Total de páginas estimado (${estimatedTotalPages}) supera MAX_PAGES (${MAX_PAGES}); se limitará a ${MAX_PAGES}`
    );
  }

  const remainingPages = [];
  for (let p = 2; p <= lastPage; p++) {
    remainingPages.push(p);
  }

  log.info(
    `Descargando páginas 2..${lastPage} (${remainingPages.length} páginas) con concurrencia ${CONCURRENCY}...`
  );

  let completedPages = 1;
  let accumulatedCount = firstItems.length;
  let stopEarly = false;

  const pageTasks = remainingPages.map((pageNum) => async () => {
    if (stopEarly) return [];

    try {
      const data = await fetchJson(
        buildPageUrl(idPodcast, pageNum, PAGE_LIMIT)
      );
      const items = Array.isArray(data?.data?.items) ? data.data.items : [];

      completedPages++;
      accumulatedCount += items.length;

      if (items.length < effectivePageSize) {
        stopEarly = true;
      }

      if (completedPages % 10 === 0 || pageNum === lastPage || stopEarly) {
        log.info(
          `Progreso: ${completedPages}/${lastPage} páginas | episodios acumulados: ${accumulatedCount}${
            totalReported !== null ? ` / ${totalReported}` : ""
          }`
        );
      }

      return items;
    } catch (err) {
      log.error(`Error en página ${pageNum}: ${err.message}`);
      return [];
    }
  });

  const extraPagesItems = await runWithConcurrency(pageTasks, CONCURRENCY);
  const allEpisodes = [...firstItems, ...extraPagesItems.flat()];

  log.info(
    `Descarga completa: ${allEpisodes.length} episodios recolectados en ${completedPages} páginas`
  );

  return { programInfo, episodes: allEpisodes };
}

function formatResponse(program, episodes, filterName = "", log) {
  if (!program) {
    log?.warn("No se encontró información del programa en los episodios");
    return { error: "No program found" };
  }

  const normalizedFilter = filterName.toLowerCase();

  const filteredEpisodes = normalizedFilter
    ? episodes.filter((ep) =>
        (ep.title || "").toLowerCase().includes(normalizedFilter)
      )
    : episodes;

  if (normalizedFilter) {
    log?.info(
      `Filtro "${filterName}" aplicado: ${filteredEpisodes.length} de ${episodes.length} episodios coinciden`
    );
  }

  const formattedEpisodes = filteredEpisodes.map((ep) => {
    const publishedDate = new Date(ep.uploadDate).getTime();
    const audioPath = ep.mediaUrl || ep.downloadUrl || "";
    const audioUrl = audioPath.startsWith("http")
      ? audioPath
      : `https://www.ivoox.com${audioPath}`;

    return {
      title: ep.title,
      description: ep.description,
      link: ep.shortUrl || `https://go.ivoox.com/rf/${ep.id}`,
      published: publishedDate,
      created: publishedDate,
      category: [],
      enclosures: [
        {
          url: audioUrl,
          type: "audio/mpeg",
          length: "0",
        },
      ],
      itunes_duration: formatDuration(ep.duration),
      itunes_episodeType: ep.iTunesType || "full",
      itunes_image: {
        href: ep.image,
      },
      media: {},
    };
  });

  log?.info(`Formateo completado (${formattedEpisodes.length} items listos)`);

  return {
    title: program.name,
    description: program.description,
    link: program.shortUrl,
    image: program.image,
    category: [],
    items: formattedEpisodes,
  };
}

function formatDuration(seconds) {
  if (!seconds || seconds < 0) return "00:00";
  const totalSec = Math.floor(seconds);
  const h = Math.floor(totalSec / 3600);
  const m = Math.floor((totalSec % 3600) / 60);
  const s = totalSec % 60;

  const pad = (n) => n.toString().padStart(2, "0");
  if (h > 0) {
    return `${pad(h)}:${pad(m)}:${pad(s)}`;
  }
  return `${pad(m)}:${pad(s)}`;
}

async function fetchJson(url) {
  const controller = new AbortController();
  const timeoutId = setTimeout(() => controller.abort(), FETCH_TIMEOUT_MS);

  try {
    const response = await fetch(url, { signal: controller.signal });
    if (!response.ok) {
      throw new Error(`HTTP ${response.status} ${response.statusText}`);
    }
    return await response.json();
  } catch (err) {
    if (err.name === "AbortError") {
      throw new Error(`Timeout tras ${FETCH_TIMEOUT_MS}ms`);
    }
    throw err;
  } finally {
    clearTimeout(timeoutId);
  }
}

module.exports = router;