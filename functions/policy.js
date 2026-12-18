const { createHash } = require("node:crypto");
const PRODUCT = "dukaanpost_pro_monthly";
function inspectTestSubscription(receipt, uid, now = Date.now()) {
  const hash = createHash("sha256").update(uid).digest("hex");
  if (!receipt || !Object.hasOwn(receipt, "testPurchase") ||
      receipt.externalAccountIdentifiers?.obfuscatedExternalAccountId !== hash ||
      !["SUBSCRIPTION_STATE_ACTIVE", "SUBSCRIPTION_STATE_IN_GRACE_PERIOD", "SUBSCRIPTION_STATE_CANCELED"].includes(receipt.subscriptionState)) return null;
  const expiry = Math.max(...(receipt.lineItems || []).filter(x => x.productId === PRODUCT).map(x => Date.parse(x.expiryTime)).filter(Number.isFinite));
  if (!(expiry > now)) return null;
  return { expiresAt: new Date(expiry).toISOString(), acknowledgementPending: receipt.acknowledgementState === "ACKNOWLEDGEMENT_STATE_PENDING" };
}
module.exports = { PRODUCT, inspectTestSubscription };
