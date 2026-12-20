const { Router } = require("express");
const router = new Router();
const path = require("path");
const fs = require("fs");

const { requireApiKey } = require("../lib/auth");
const { resolveWithin } = require("../lib/safe-path");

// Directorio base seguro
const BASE_DIR = path.resolve(__dirname, "..", "images");

router.get("/", requireApiKey, (req, res) => {
  const imagePath = resolveWithin(BASE_DIR, req.query.url || "");

  if (!imagePath) {
    return res.status(400).send({
      ok: false,
      result: "No image name input or invalid image name",
    });
  }

  try {
    if (!fs.statSync(imagePath).isFile()) {
      return res.status(404).send({
        ok: false,
        result: "Image not exists",
      });
    }
  } catch {
    return res.status(404).send({
      ok: false,
      result: "Image not exists",
    });
  }

  return res.sendFile(imagePath);
});

module.exports = router;
