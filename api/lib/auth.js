const crypto = require("crypto");

// La clau pública que porta l'app mòbil. Es pot sobreescriure amb variables
// d'entorn per poder rotar-la sense desplegar codi nou.
//   RADIOS_API_KEYS="clau-nova,clau-antiga"
const API_KEYS = (
  process.env.RADIOS_API_KEYS ||
  process.env.RADIOS_API_KEY ||
  process.env.API_KEY ||
  "your_api_key"
)
  .split(",")
  .map((key) => key.trim())
  .filter(Boolean);

function safeEqual(a, b) {
  const left = Buffer.from(String(a ?? ""), "utf8");
  const right = Buffer.from(String(b ?? ""), "utf8");

  // timingSafeEqual exigeix buffers de la mateixa mida.
  if (left.length !== right.length) return false;
  return crypto.timingSafeEqual(left, right);
}

function collectKeys(value, out) {
  if (typeof value === "string" && value.length > 0) {
    out.push(value);
  } else if (Array.isArray(value)) {
    for (const item of value) collectKeys(item, out);
  }
}

function getProvidedKeys(req) {
  const keys = [];
  collectKeys(req.headers && req.headers["api_key"], keys);
  collectKeys(req.query && req.query.api_key, keys);
  return keys;
}

function isAuthorized(req) {
  const provided = getProvidedKeys(req);
  if (provided.length === 0) return false;

  // Compara sempre contra totes les claus per no dependre de l'ordre i
  // accepta la clau pel header o per la query string.
  let ok = false;
  for (const value of provided) {
    for (const key of API_KEYS) {
      if (safeEqual(value, key)) ok = true;
    }
  }
  return ok;
}

function requireApiKey(req, res, next) {
  if (!isAuthorized(req)) {
    return res.status(401).json({
      ok: false,
      result: "Required token or wrong",
    });
  }
  return next();
}

module.exports = {
  API_KEYS,
  isAuthorized,
  requireApiKey,
  safeEqual,
};
