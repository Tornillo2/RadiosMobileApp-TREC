// Endpoints for external data
const http = require("http");
const https = require("https");
const { Router } = require("express");
const { parse } = require("rss-to-json");

const { requireApiKey } = require("../lib/auth");
const { assertSafeRemoteUrl, safeLookup } = require("../lib/ssrf");

const router = new Router();

const httpAgent = new http.Agent({ lookup: safeLookup });
const httpsAgent = new https.Agent({ lookup: safeLookup });

router.get("/", requireApiKey, async (req, res) => {
  const rssUrl = typeof req.query.url === "string" ? req.query.url : "";

  if (!rssUrl) {
    return res.status(400).send({
      ok: false,
      result: "No valid url",
    });
  }

  try {
    // Bloqueja SSRF: només HTTP(S) públic, mai xarxes internes.
    await assertSafeRemoteUrl(rssUrl);

    const rss = await parse(rssUrl, {
      timeout: 10000,
      maxRedirects: 5,
      maxContentLength: 5 * 1024 * 1024,
      httpAgent,
      httpsAgent,
      headers: { "User-Agent": "RadiosMobile/1.0 (+rss-to-json)" },
    });

    if (!rss) {
      return res.status(400).send({
        ok: false,
        result: "No valid url",
      });
    }

    return res.json(rss);
  } catch (error) {
    console.error("Error procesando RSS:", error.message);
    return res.status(400).send({
      ok: false,
      result: "No valid url",
    });
  }
});

module.exports = router;
