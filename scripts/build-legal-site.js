const fs = require("node:fs");
const path = require("node:path");
const dir = path.resolve(__dirname, "../legal-site");
const out = path.resolve(__dirname, "../legal-public");
let config;
try {
  config = JSON.parse(process.env.DUKAANPOST_LEGAL_CONFIG_JSON || fs.readFileSync(path.join(dir, "config.json"), "utf8"));
} catch {
  throw new Error("Provide verified legal-site/config.json or DUKAANPOST_LEGAL_CONFIG_JSON (valid JSON).");
}
for (const key of ["operator", "supportEmail", "retentionDetails", "effectiveDate"]) {
  if (typeof config[key] !== "string" || !config[key].trim() || /example\.|placeholder|replace me|TODO/i.test(config[key])) throw new Error("Verified owner configuration required: " + key);
}
if (!/^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/.test(config.supportEmail)) throw new Error("Invalid support email");
if (!/^\d{4}-\d{2}-\d{2}$/.test(config.effectiveDate)) throw new Error("Use YYYY-MM-DD effective date");
function escape(value) { return value.replace(/[&<>"']/g, c => ({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c])); }
fs.mkdirSync(out, {recursive: true});
for (const file of ["index.html","privacy.html","terms.html","delete-account.html","style.css"]) {
  const content = fs.readFileSync(path.join(dir,file),"utf8").replace(/\{\{(\w+)\}\}/g, (_, key) => escape(config[key] ?? ""));
  fs.writeFileSync(path.join(out,file),content);
}
console.log("Legal/support pages built; verify published URLs after deploying.");
