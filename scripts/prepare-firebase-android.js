"use strict";
const fs = require("node:fs");
const path = require("node:path");

const PROJECT_ID = "dukaanpost-f9f5f";
const PACKAGE_NAME = "com.aistudio.dukaanpost.mkrtxz";
const PROJECT_NUMBER = "327432471833";

function validateFirebaseConfig(config, sha1 = "") {
  const project = config?.project_info;
  if (project?.project_id !== PROJECT_ID || String(project.project_number) !== PROJECT_NUMBER) {
    throw new Error("Firebase config must belong to the owner's DukaanPost project (" + PROJECT_ID + ").");
  }
  const matches = (config.client || []).filter(c => c.client_info?.android_client_info?.package_name === PACKAGE_NAME);
  if (matches.length !== 1) throw new Error("Expected exactly one Firebase Android client for " + PACKAGE_NAME + ".");
  const client = matches[0];
  if (!client.client_info?.mobilesdk_app_id?.startsWith("1:" + PROJECT_NUMBER + ":android:")) throw new Error("Android Firebase app ID is missing or mismatched.");
  if (!(client.api_key || []).some(k => typeof k.current_key === "string" && k.current_key.startsWith("AIza") && !/fixture|placeholder/i.test(k.current_key))) {
    throw new Error("Firebase Android client API key missing; use the downloaded SDK config, not a Gemini secret.");
  }
  if (!(client.oauth_client || []).some(c => c.client_type === 3 && c.client_id?.endsWith(".apps.googleusercontent.com"))) {
    throw new Error("Google sign-in web OAuth client missing. Enable Google sign-in, register the signing SHA-1, then redownload google-services.json.");
  }
  const normalize = v => String(v || "").replace(/:/g, "").toLowerCase();
  if (sha1 && !/^[a-f0-9]{40}$/.test(normalize(sha1))) throw new Error("Invalid expected signing SHA-1.");
  if (sha1 && !(client.oauth_client || []).some(c =>
    c.client_type === 1 && c.android_info?.package_name === PACKAGE_NAME &&
    normalize(c.android_info?.certificate_hash) === normalize(sha1))) {
    throw new Error("No Android OAuth client matches the live APK signing SHA-1. Register it in Firebase, then redownload config.");
  }
  return true;
}

function main() {
  const destination = path.resolve(__dirname, "../app/google-services.json");
  const raw = process.env.FIREBASE_GOOGLE_SERVICES_JSON || (fs.existsSync(destination) ? fs.readFileSync(destination, "utf8") : "");
  if (!raw) throw new Error("Missing real Firebase configuration. Set the private FIREBASE_GOOGLE_SERVICES_JSON secret or download app/google-services.json.");
  let config;
  try { config = JSON.parse(raw); } catch { throw new Error("Firebase configuration is not valid JSON."); }
  validateFirebaseConfig(config, process.env.DUKAANPOST_EXPECTED_SHA1 || "");
  if (process.env.FIREBASE_GOOGLE_SERVICES_JSON) fs.writeFileSync(destination, JSON.stringify(config), { mode: 0o600 });
  console.log("DukaanPost live Firebase config validated. No credential values printed.");
}

if (require.main === module) {
  try { main(); } catch (err) { console.error(err.message); process.exitCode = 1; }
}
module.exports = { validateFirebaseConfig };
