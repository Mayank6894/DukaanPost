const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const { GoogleAuth } = require("google-auth-library");
const { PRODUCT, inspectTestSubscription } = require("./policy");
const app = initializeApp();
const PACKAGE = "com.aistudio.dukaanpost.mkrtxz";
const DATABASE = process.env.DUKAANPOST_DATABASE_ID || "ai-studio-android-dukaanpo-c67344f4-f070-4758-90df-dfd8747eca48";

// Explicit test-only switch. No real purchase is acknowledged and no paid access is granted.
exports.verifyTestSubscription = onCall({ region: "asia-south1", enforceAppCheck: true, maxInstances: 2, timeoutSeconds: 30 }, async (request) => {
  if (process.env.DUKAANPOST_BILLING_TEST_ENABLED !== "true") throw new HttpsError("failed-precondition", "Billing test disabled.");
  if (!request.auth) throw new HttpsError("unauthenticated", "Sign in first.");
  const token = request.data?.purchaseToken;
  if (typeof token !== "string" || token.length < 8 || token.length > 4096) throw new HttpsError("invalid-argument", "Invalid token.");
  const uid = request.auth.uid;
  const base = "https://androidpublisher.googleapis.com/androidpublisher/v3/applications/" + PACKAGE;
  try {
    const client = await new GoogleAuth({ scopes: ["https://www.googleapis.com/auth/androidpublisher"] }).getClient();
    const receipt = (await client.request({ url: base + "/purchases/subscriptionsv2/tokens/" + encodeURIComponent(token), method: "GET" })).data;
    const verified = inspectTestSubscription(receipt, uid);
    if (!verified) throw new HttpsError("permission-denied", "Not an eligible test purchase for this account.");
    if (verified.acknowledgementPending) {
      await client.request({ url: base + "/purchases/subscriptions/" + PRODUCT + "/tokens/" + encodeURIComponent(token) + ":acknowledge", method: "POST", data: {} });
    }
    await getFirestore(app, DATABASE).doc("users/" + uid + "/billing/entitlement").set({
      testOnly: true, verifiedAt: FieldValue.serverTimestamp(), expiresAt: verified.expiresAt, productId: PRODUCT
    });
    return { verified: true, testOnly: true, expiresAt: verified.expiresAt };
  } catch (error) {
    if (error instanceof HttpsError) throw error;
    // Do not log or expose purchase tokens, identifiers or raw upstream exceptions.
    throw new HttpsError("unavailable", "Test verification unavailable.");
  }
});
