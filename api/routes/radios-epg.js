const { Router } = require("express");
const router = new Router();
const axios = require("axios");
const crypto = require("crypto");

const { requireApiKey } = require("../lib/auth");

const APP_CODENAME = process.env.MYTUNER_APP_CODENAME || "radiospain_web";
const SECRET =
  process.env.MYTUNER_SECRET || "3a0db880-77be-493e-a618-c1aa588b6164";
const HOST = "www.radio-espana.es";
const HTTP_TIMEOUT_MS = 10000;

function generateAuthorization(endpoint, radioId, timestamp) {
  const message =
    `${HOST}:/api/v1/metadata-api/web/${endpoint}` +
    `?app_codename=${APP_CODENAME}` +
    `&radio_id=${radioId}` +
    `&time=${timestamp}`;

  const signature = crypto
    .createHmac("sha256", SECRET)
    .update(message, "utf8")
    .digest("base64")
    .replace(/\+/g, "-")
    .replace(/\//g, "_")
    .replace(/=+$/, "");

  return `HMAC ${APP_CODENAME}:${signature}`;
}

router.get("/", requireApiKey, async (req, res) => {
  try {
    const tuneinID = req.query.tuneinID;
    const currentMetadataID = req.query.currentMetadataID;

    if (!tuneinID && !currentMetadataID) {
      return res.status(400).send({
        ok: false,
        result: "Missing tuneinID or currentMetadataID",
      });
    }

    // ---------- TuneIn ----------
    let tunein = null;

    if (tuneinID) {
      const tuneinUrl =
        `https://feed.tunein.com/profiles/${encodeURIComponent(tuneinID)}/nowPlaying` +
        `?itemToken=BgUFAAAAAAAAAAAAAAABajoEAAEFAWo6BAABajoEAA` +
        `&formats=mp3,aac,ogg,flash,hls` +
        `&serial=c337c0b7-4d3e-4298-8b71-4724762aca8f` +
        `&partnerId=RadioTime` +
        `&version=0.77` +
        `&itemUrlScheme=secure` +
        `&mode=embed` +
        `&reqAttempt=1`;

      tunein = await axios.get(tuneinUrl, { timeout: HTTP_TIMEOUT_MS });
    }

    // ---------- MyTuner Metadata ----------
    let metadata = null;

    if (currentMetadataID) {
      const timestamp = Date.now();
      const authorization = generateAuthorization(
        "metadata",
        currentMetadataID,
        timestamp,
      );

      const metadataUrl =
        `https://metadata-api.mytuner.mobi/api/v1/metadata-api/web/metadata` +
        `?app_codename=${encodeURIComponent(APP_CODENAME)}` +
        `&radio_id=${encodeURIComponent(currentMetadataID)}` +
        `&time=${timestamp}`;

      metadata = await axios.get(metadataUrl, {
        timeout: HTTP_TIMEOUT_MS,
        headers: { Authorization: authorization },
      });
    }

    const titleTunein = tunein?.data?.Secondary?.Title || null;
    const imageTunein = tunein?.data?.Secondary?.Image || null;

    const titleMetadata = metadata?.data?.radio_metadata?.metadata || null;
    const imageMetadata =
      metadata?.data?.radio_metadata?.artwork_url_large || null;

    let song = "";
    let image = "";

    if (titleTunein && titleMetadata) {
      song = `${titleTunein} 💿 ${titleMetadata}`;
    } else if (titleMetadata) {
      song = "💿 " + titleMetadata;
    } else if (titleTunein) {
      song = titleTunein;
    }

    image = imageMetadata || imageTunein || "";

    return res.send({
      nombre: song,
      foto: image,
      comentarioprograma: "",
      imagenes: {
        GEN_100x100: image,
      },
      remaining: 0,
    });
  } catch (err) {
    console.error("[epg-radios]", err.message);
    return res.status(502).send({
      ok: false,
      error: "now_playing_unavailable",
    });
  }
});

module.exports = router;
