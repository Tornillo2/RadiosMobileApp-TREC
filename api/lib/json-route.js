const { Router } = require("express");
const fs = require("fs");
const path = require("path");

const { requireApiKey } = require("./auth");

const JSON_DIR = path.resolve(__dirname, "..", "json");

/**
 * Crea un router que serveix un fitxer JSON estàtic protegit amb API key.
 * Evita repetir la mateixa lògica (i els errors d'autenticació) a cada ruta.
 *
 * @param {string} fileName Nom del fitxer dins de src/json.
 * @returns {import("express").Router}
 */
function jsonFileRoute(fileName) {
  const router = new Router();
  const filePath = path.join(JSON_DIR, path.basename(fileName));

  router.get("/", requireApiKey, (req, res) => {
    try {
      const data = JSON.parse(fs.readFileSync(filePath, "utf8"));
      return res.json(data);
    } catch (error) {
      console.error(`Error leyendo ${fileName}:`, error.message);
      return res.status(500).json({
        ok: false,
        result: "Internal server error",
      });
    }
  });

  return router;
}

module.exports = { jsonFileRoute };
