const path = require("path");

/**
 * Resol un camí demanat per l'usuari dins d'un directori base.
 * Retorna null si el camí no és vàlid o escapa del directori permès.
 *
 * @param {string} baseDir Directori arrel permès.
 * @param {string} userPath Camí relatiu demanat per l'usuari.
 * @returns {string|null}
 */
function resolveWithin(baseDir, userPath) {
  const base = path.resolve(baseDir);

  let decoded;
  try {
    decoded = decodeURIComponent(String(userPath ?? ""));
  } catch {
    // Percentatges mal formats (p. ex. "%ZZ") => petició invàlida.
    return null;
  }

  if (!decoded || decoded.includes("\0")) return null;

  // Els clients poden enviar el nom amb una barra inicial ("/tune.png").
  // La traiem perquè siga tractat com un camí relatiu dins del directori base.
  const relative = decoded.replace(/^[/\\]+/, "");
  if (!relative) return null;

  const resolved = path.resolve(base, relative);

  // path.resolve permite escapar con "..". Comprovem el prefix amb el
  // separador per evitar que "/music2" passe com a fill de "/music".
  if (resolved !== base && !resolved.startsWith(base + path.sep)) {
    return null;
  }

  return resolved;
}

module.exports = { resolveWithin };
