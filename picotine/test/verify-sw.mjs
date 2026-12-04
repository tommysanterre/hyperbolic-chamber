import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { EXERCISES } from "../js/routine.js";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const root = path.resolve(__dirname, "..");

const swSource = fs.readFileSync(path.join(root, "sw.js"), "utf8");
const match = swSource.match(/PRECACHE_ASSETS\s*=\s*\[([\s\S]*?)\];/);
if (!match) {
  throw new Error("Could not find PRECACHE_ASSETS in sw.js");
}

const assets = [...match[1].matchAll(/"([^"]+)"/g)].map((m) => m[1]);
const missing = [];
for (const rel of assets) {
  if (rel === "./") continue;
  const full = path.join(root, rel.replace(/^\.\//, ""));
  if (!fs.existsSync(full)) {
    missing.push(rel);
  }
}

for (const ex of EXERCISES) {
  for (const field of ["artworkStart", "artworkEnd"]) {
    const asset = ex[field];
    if (!asset || !assets.includes(asset)) {
      missing.push(`(not precached) ${ex.id}.${field}: ${asset}`);
    }
  }
}

if (missing.length > 0) {
  console.error("Missing or uncached PWA assets:", missing);
  process.exit(1);
}

console.log(`Verified ${assets.length} precached offline PWA assets.`);
