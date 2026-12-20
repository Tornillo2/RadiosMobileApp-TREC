// Endpoints for external data
const { Router } = require("express");
const router = new Router();
const axios = require("axios");

const { requireApiKey } = require("../lib/auth");

const url = "https://metadatos.mdtradio.com/";

router.get("/", requireApiKey, async (req, res) => {
  try {
    const { data } = await axios.get(url, {
      timeout: 10000,
      responseType: "text",
    });

    return res.send({
      nombre: data,
      foto: "https://graph.facebook.com/mdtradio/picture?width=1200&height=1200",
      comentarioprograma: "La Emisora del Remember",
      imagenes: {
        GEN_100x100:
          "https://graph.facebook.com/mdtradio/picture?width=1200&height=1200",
      },
      remaining: 0,
    });
  } catch (error) {
    console.error("[epg-mdtradio]", error.message);
    return res.status(502).send({
      ok: false,
      error: "now_playing_unavailable",
    });
  }
});

module.exports = router;
