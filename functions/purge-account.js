// Owner-only verified external deletion procedure. Never expose as an HTTP endpoint.
// Authenticate locally via ADC using an authorized account; confirm the user after email verification.
const { initializeApp } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
const { getFirestore } = require("firebase-admin/firestore");
async function main() {
  const uid = process.argv[2];
  const projectId = process.env.GOOGLE_CLOUD_PROJECT;
  const databaseId = process.env.DUKAANPOST_DATABASE_ID;
  if (!uid || uid.length > 128 || !/^[A-Za-z0-9_-]+$/.test(uid) || process.argv[3] !== "--confirm=" + uid || !projectId || !databaseId) throw Error("Usage: GOOGLE_CLOUD_PROJECT=... DUKAANPOST_DATABASE_ID=... node purge-account.js UID --confirm=UID");
  const app = initializeApp({projectId});
  const auth = getAuth(app);
  await auth.getUser(uid);
  await auth.revokeRefreshTokens(uid);
  await auth.updateUser(uid, {disabled:true});
  await getFirestore(app,databaseId).recursiveDelete(getFirestore(app,databaseId).doc("users/" + uid));
  await auth.deleteUser(uid);
  console.log("Cloud account and user tree deleted. Confirm completion through support.");
}
main().catch(() => { console.error("Deletion failed; check configuration and retry carefully. No user data logged."); process.exitCode=1; });
