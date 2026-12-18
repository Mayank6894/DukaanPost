const { test } = require("node:test");
const assert = require("node:assert/strict");
const { createHash } = require("node:crypto");
const { inspectTestSubscription, PRODUCT } = require("../policy");
const now = Date.parse("2026-12-18T00:00:00Z");
const valid = () => ({
  testPurchase: {},
  externalAccountIdentifiers: {obfuscatedExternalAccountId: createHash("sha256").update("alice").digest("hex")},
  subscriptionState: "SUBSCRIPTION_STATE_ACTIVE", acknowledgementState: "ACKNOWLEDGEMENT_STATE_PENDING",
  lineItems: [{productId: PRODUCT, expiryTime: "2027-01-01T00:00:00Z"}]
});
test("accepts matching, current test purchase", () => assert.equal(inspectTestSubscription(valid(), "alice", now).acknowledgementPending, true));
test("rejects another user", () => assert.equal(inspectTestSubscription(valid(), "bob", now), null));
test("rejects real purchase", () => { const x = valid(); delete x.testPurchase; assert.equal(inspectTestSubscription(x, "alice", now), null); });
test("rejects expired and unrelated product", () => { const x = valid(); x.lineItems[0].productId = "other"; assert.equal(inspectTestSubscription(x, "alice", now), null); assert.equal(inspectTestSubscription(valid(), "alice", now + 30 * 86400000), null); });
test("rejects paused/pending/expired status", () => { for (const state of ["SUBSCRIPTION_STATE_PAUSED", "SUBSCRIPTION_STATE_PENDING", "SUBSCRIPTION_STATE_EXPIRED"]) assert.equal(inspectTestSubscription({...valid(), subscriptionState: state}, "alice", now), null); });
