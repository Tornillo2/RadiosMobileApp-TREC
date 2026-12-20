const net = require("net");
const dns = require("dns");

const BLOCKED_HOSTNAMES = new Set([
  "localhost",
  "localhost.localdomain",
  "metadata.google.internal",
  "metadata",
  "instance-data",
]);

function ipv4ToInt(ip) {
  const parts = ip.split(".").map(Number);
  if (parts.length !== 4) return null;
  if (parts.some((n) => !Number.isInteger(n) || n < 0 || n > 255)) return null;
  return (
    ((parts[0] << 24) >>> 0) +
    ((parts[1] << 16) >>> 0) +
    ((parts[2] << 8) >>> 0) +
    parts[3]
  );
}

function isPrivateIPv4(ip) {
  const value = ipv4ToInt(ip);
  if (value === null) return true;

  const inRange = (base, mask) => ((value & mask) >>> 0) === (base >>> 0);

  return (
    inRange(0x00000000, 0xff000000) || // 0.0.0.0/8
    inRange(0x0a000000, 0xff000000) || // 10.0.0.0/8
    inRange(0x64400000, 0xffc00000) || // 100.64.0.0/10 (CGNAT)
    inRange(0x7f000000, 0xff000000) || // 127.0.0.0/8
    inRange(0xa9fe0000, 0xffff0000) || // 169.254.0.0/16
    inRange(0xac100000, 0xfff00000) || // 172.16.0.0/12
    inRange(0xc0000000, 0xffffff00) || // 192.0.0.0/24
    inRange(0xc0000200, 0xffffff00) || // 192.0.2.0/24
    inRange(0xc0a80000, 0xffff0000) || // 192.168.0.0/16
    inRange(0xc6120000, 0xfffe0000) || // 198.18.0.0/15
    inRange(0xc6336400, 0xffffff00) || // 198.51.100.0/24
    inRange(0xcb007100, 0xffffff00) || // 203.0.113.0/24
    inRange(0xe0000000, 0xf0000000) || // 224.0.0.0/4 multicast
    inRange(0xf0000000, 0xf0000000) // 240.0.0.0/4 reserved
  );
}

function ipv6ToBigInt(input) {
  let ip = String(input).split("%")[0].toLowerCase();

  // IPv4 incrustada al final (::ffff:1.2.3.4)
  if (ip.includes(".")) {
    const lastColon = ip.lastIndexOf(":");
    if (lastColon === -1) return null;
    const v4 = ip.slice(lastColon + 1);
    const v4value = ipv4ToInt(v4);
    if (v4value === null) return null;
    const hi = (v4value >>> 16).toString(16);
    const lo = (v4value & 0xffff).toString(16);
    ip = `${ip.slice(0, lastColon + 1)}${hi}:${lo}`;
  }

  const halves = ip.split("::");
  if (halves.length > 2) return null;

  const head = halves[0] ? halves[0].split(":") : [];
  const tail = halves.length === 2 && halves[1] ? halves[1].split(":") : [];

  let groups;
  if (halves.length === 2) {
    const missing = 8 - head.length - tail.length;
    if (missing < 0) return null;
    groups = [...head, ...Array(missing).fill("0"), ...tail];
  } else {
    groups = head;
  }

  if (groups.length !== 8) return null;

  let value = 0n;
  for (const group of groups) {
    if (!/^[0-9a-f]{1,4}$/.test(group)) return null;
    value = (value << 16n) + BigInt(parseInt(group, 16));
  }
  return value;
}

function isPrivateIPv6(ip) {
  const value = ipv6ToBigInt(ip);
  if (value === null) return true;

  // :: i ::1
  if (value === 0n || value === 1n) return true;

  const embeddedIPv4 = () => {
    const v4 = Number(value & 0xffffffffn);
    return [
      (v4 >>> 24) & 0xff,
      (v4 >>> 16) & 0xff,
      (v4 >>> 8) & 0xff,
      v4 & 0xff,
    ].join(".");
  };

  // ::ffff:0:0/96 -> IPv4 mapejada
  if (value >> 32n === 0xffffn) {
    return isPrivateIPv4(embeddedIPv4());
  }

  // ::a.b.c.d -> IPv4 compatible (obsolet pero encara pot encaminar)
  if (value >> 32n === 0n) {
    return isPrivateIPv4(embeddedIPv4());
  }

  return (
    value >> 121n === 0x7en || // fc00::/7 (unique local)
    value >> 118n === 0x3fan || // fe80::/10 (link local)
    value >> 120n === 0xffn || // ff00::/8 (multicast)
    value >> 96n === 0x20010db8n || // 2001:db8::/32 (documentació)
    value >> 64n === 0x100n // 100::/64 (discard)
  );
}

function isPrivateAddress(address) {
  if (net.isIPv4(address)) return isPrivateIPv4(address);
  if (net.isIPv6(address)) return isPrivateIPv6(address);
  // Si no és una IP coneguda, no la considerem segura.
  return true;
}

function isBlockedHostname(hostname) {
  const host = String(hostname || "").toLowerCase().replace(/\.$/, "");
  if (!host) return true;
  if (BLOCKED_HOSTNAMES.has(host)) return true;
  return (
    host.endsWith(".localhost") ||
    host.endsWith(".local") ||
    host.endsWith(".internal") ||
    host.endsWith(".home.arpa")
  );
}

/**
 * Valida una URL remota que el servidor anirà a buscar.
 * Bloqueja protocols diferents d'HTTP(S), credencials incrustades,
 * hostnames interns i adreces privades/loopback/link-local.
 *
 * @param {string} rawUrl
 * @returns {Promise<URL>}
 */
async function assertSafeRemoteUrl(rawUrl) {
  if (typeof rawUrl !== "string" || rawUrl.length === 0 || rawUrl.length > 2048) {
    throw new Error("URL invàlida");
  }

  let parsed;
  try {
    parsed = new URL(rawUrl);
  } catch {
    throw new Error("URL invàlida");
  }

  if (parsed.protocol !== "http:" && parsed.protocol !== "https:") {
    throw new Error("Protocol no permès");
  }

  if (parsed.username || parsed.password) {
    throw new Error("Credencials a la URL no permeses");
  }

  const host = parsed.hostname.toLowerCase();
  if (isBlockedHostname(host)) {
    throw new Error("Host no permès");
  }

  if (net.isIP(host)) {
    if (isPrivateAddress(host)) throw new Error("Adreça privada no permesa");
    return parsed;
  }

  let records;
  try {
    records = await dns.promises.lookup(host, { all: true });
  } catch {
    throw new Error("No s'ha pogut resoldre el host");
  }

  if (!Array.isArray(records) || records.length === 0) {
    throw new Error("No s'ha pogut resoldre el host");
  }

  if (records.some((record) => isPrivateAddress(record.address))) {
    throw new Error("El host resol a una adreça privada");
  }

  return parsed;
}

/**
 * `lookup` per als agents HTTP: valida l'adreça en el moment de connectar,
 * de manera que també es bloquegen redireccions cap a xarxes internes.
 */
function safeLookup(hostname, options, callback) {
  const opts = typeof options === "function" ? {} : options || {};
  const cb = typeof options === "function" ? options : callback;

  dns.lookup(hostname, { ...opts, all: true }, (err, addresses) => {
    if (err) return cb(err);
    if (!Array.isArray(addresses) || addresses.length === 0) {
      return cb(new Error("No s'ha pogut resoldre el host"));
    }
    if (addresses.some((entry) => isPrivateAddress(entry.address))) {
      return cb(new Error("Adreça privada no permesa"));
    }
    if (opts.all) return cb(null, addresses);
    return cb(null, addresses[0].address, addresses[0].family);
  });
}

module.exports = {
  assertSafeRemoteUrl,
  isPrivateAddress,
  safeLookup,
};
