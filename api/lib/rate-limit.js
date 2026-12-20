/**
 * Rate limit molt simple en memòria (finestra fixa) per protegir els
 * endpoints HTTP davant d'abús accidental o bàsic.
 *
 * Si el servidor està darrere d'un proxy invers, cal que `app.set("trust
 * proxy", "loopback")` estiga configurat perquè `req.ip` siga la IP real.
 */
function rateLimit({ windowMs = 60_000, max = 1200, name = "api" } = {}) {
  const hits = new Map();

  const cleanup = setInterval(() => {
    const now = Date.now();
    for (const [key, entry] of hits) {
      if (entry.resetAt <= now) hits.delete(key);
    }
  }, windowMs);
  if (typeof cleanup.unref === "function") cleanup.unref();

  return function rateLimitMiddleware(req, res, next) {
    const now = Date.now();
    const key = `${name}:${req.ip || req.socket?.remoteAddress || "unknown"}`;

    let entry = hits.get(key);
    if (!entry || entry.resetAt <= now) {
      entry = { count: 0, resetAt: now + windowMs };
      hits.set(key, entry);
    }

    entry.count += 1;

    const remaining = Math.max(0, max - entry.count);
    res.setHeader("X-RateLimit-Limit", String(max));
    res.setHeader("X-RateLimit-Remaining", String(remaining));
    res.setHeader("X-RateLimit-Reset", String(Math.ceil(entry.resetAt / 1000)));

    if (entry.count > max) {
      res.setHeader(
        "Retry-After",
        String(Math.ceil((entry.resetAt - now) / 1000)),
      );
      return res.status(429).json({
        ok: false,
        result: "Too many requests",
      });
    }

    return next();
  };
}

module.exports = { rateLimit };
