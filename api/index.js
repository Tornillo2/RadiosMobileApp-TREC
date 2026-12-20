const express = require("express");
const morgan = require("morgan");
const https = require("https");
const axios = require("axios");
const cors = require("cors");
const fs = require("fs");
const path = require("path");

const { requireApiKey } = require("./lib/auth");
const { rateLimit } = require("./lib/rate-limit");
const { resolveWithin } = require("./lib/safe-path");

const app = express();

// settings
app.disable("x-powered-by");
app.set("port", process.env.PORT || 4000);

// El servidor està darrere d'un proxy invers. Només confiem en X-Forwarded-For
// si la connexió ve de loopback (Synology reverse proxy) o de la IP/valor
// indicat a TRUST_PROXY. Ex.: TRUST_PROXY="127.0.0.1" o TRUST_PROXY="1".
const trustProxy = process.env.TRUST_PROXY || "loopback";
app.set(
  "trust proxy",
  /^\d+$/.test(trustProxy) ? Number(trustProxy) : trustProxy,
);

// middlewares
// Format propi: no registrem la query string perquè pot contenir api_key.
app.use(
  morgan((tokens, req, res) =>
    [
      tokens.method(req, res),
      req.path,
      tokens.status(req, res),
      tokens.res(req, res, "content-length"),
      "-",
      tokens["response-time"](req, res),
      "ms",
    ].join(" "),
  ),
);
app.use(express.urlencoded({ extended: false, limit: "64kb" }));
app.use(express.json({ limit: "64kb" }));

// Capçaleres de seguretat bàsiques per a totes les respostes.
app.use((req, res, next) => {
  res.setHeader("X-Content-Type-Options", "nosniff");
  res.setHeader("X-Frame-Options", "SAMEORIGIN");
  res.setHeader("Referrer-Policy", "no-referrer");
  res.setHeader(
    "Permissions-Policy",
    "geolocation=(), microphone=(), camera=()",
  );
  if (req.secure) {
    res.setHeader("Strict-Transport-Security", "max-age=15552000");
  }
  next();
});

const corsOrigins = (
  process.env.CORS_ORIGINS ||
  "http://localhost:3000,http://192.168.1.124:3000,https://radios-mobile.lacambra.synology.me"
)
  .split(",")
  .map((origin) => origin.trim())
  .filter(Boolean);

app.use(cors({ origin: corsOrigins }));

// Límit genèric per IP. Amb el proxy invers i trust proxy, req.ip és la IP
// real del client. Es pot ajustar amb API_RATE_LIMIT_MAX.
app.use(
  "/api",
  rateLimit({
    windowMs: 10_000,
    max: Number(process.env.API_RATE_LIMIT_MAX) || 200,
  }),
);

// routes
app.use("/api/getNovetats", require("./routes/novetats"));
app.use("/api/getLlistes", require("./routes/llistes"));
app.use("/api/getHome", require("./routes/home"));
app.use("/api/radios", require("./routes/radios"));
app.use("/api/podcasts", require("./routes/podcast"));
app.use("/api/version", require("./routes/version"));
app.use("/api/getImage", require("./routes/image"));
app.use("/api/getNotificacions", require("./routes/notificacions"));
app.use("/api/rss-to-json", require("./routes/rss"));
app.use("/api/epg-radios", require("./routes/radios-epg"));
app.use("/api/epg-mdtradio", require("./routes/mdtradio-epg"));
app.use("/api/epg-digitalhits", require("./routes/digitalhits-epg"));
app.use("/api/epg-melodia", require("./routes/melodia-epg"));
app.use("/api/getPodcast", require("./routes/get_podcast"));
app.use("/api/getPodcastIvoox", require("./routes/get_podcast_ivoox"));

app.get("/favicon.ico", (req, res) => {
  res.sendFile(path.join(__dirname + "/images", "tune.png"));
});

app.get("/ping", (req, res) => {
  res.send({ status: "ok" });
});

function escapeHtml(value) {
  return String(value)
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

function downloadListHandler(folderPath, mountPath) {
  return (req, res) => {
    fs.readdir(folderPath, (err, files) => {
      if (err) {
        console.error("Error al leer la carpeta:", err.message);
        return res.status(500).json({ error: "Error al leer la carpeta" });
      }

      const fileLinks = files.map((file) => {
        const downloadLink = `${mountPath}/${encodeURIComponent(file)}`;
        return `<li><a href="${downloadLink}" download>${escapeHtml(file)}</a></li>`;
      });

      const htmlResponse = `
        <html>
        <head>
          <title>Archivos para descargar</title>
        </head>
        <body>
          <h1>Archivos disponibles para descarga:</h1>
          <ul>
            ${fileLinks.join("")}
          </ul>
        </body>
        </html>
      `;

      return res.type("html").send(htmlResponse);
    });
  };
}

function downloadFileHandler(folderPath) {
  return (req, res) => {
    const filePath = resolveWithin(folderPath, req.params.filename);

    if (!filePath) {
      return res.status(403).json({ status: 403, error: "Access denied" });
    }

    fs.stat(filePath, (err, stat) => {
      if (err || !stat.isFile()) {
        return res.status(404).json({ status: 404, error: "File not found" });
      }
      return res.download(filePath, path.basename(filePath));
    });
  };
}
const versionsDir = path.join(__dirname, "versions");

app.get("/api/versions", downloadListHandler(versionsDir, "/api/versions"));
app.get("/api/versions/:filename", downloadFileHandler(versionsDir));
app.post("/api/versions/:filename", downloadFileHandler(versionsDir));

// 404 per a qualsevol ruta no gestionada.
app.use((req, res) => {
  res.status(404).json({ status: 404, error: "Not found" });
});

// Gestor d'errors: no exposem stack traces ni detalls interns al client.
app.use((err, req, res, next) => {
  console.error("[unhandled-error]", err && err.message ? err.message : err);
  if (res.headersSent) return next(err);
  return res.status(500).json({ status: 500, error: "Internal server error" });
});

// starting the server
app.listen(app.get("port"), () => {
  console.log(`Server on port ${app.get("port")}`);
});
