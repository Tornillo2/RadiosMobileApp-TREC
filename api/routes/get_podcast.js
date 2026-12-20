const { Router } = require("express");
const router = new Router();
const path = require("path");
const fs = require("fs");

const { requireApiKey } = require("../lib/auth");
const { resolveWithin } = require("../lib/safe-path");

// Ruta segura base
const BASE_DIR = path.resolve(__dirname, "..", "music");

router.get("/", requireApiKey, (req, res) => {
  const podcastName = req.query.name;

  if (!podcastName) {
    return res.status(400).send({
      ok: false,
      result: "No podcast name input",
    });
  }

  const podcastXMLPath = resolveWithin(
    BASE_DIR,
    path.join(String(podcastName), "podcast.xml"),
  );

  if (!podcastXMLPath) {
    return res.status(400).send({
      ok: false,
      result: "Invalid podcast name",
    });
  }

  try {
    if (!fs.statSync(podcastXMLPath).isFile()) {
      return res.status(404).send({
        ok: false,
        result: "Podcast not exists",
      });
    }
  } catch {
    return res.status(404).send({
      ok: false,
      result: "Podcast not exists",
    });
  }

  return res.sendFile(podcastXMLPath);
});

module.exports = router;
