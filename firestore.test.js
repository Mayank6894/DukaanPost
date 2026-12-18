const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_merchant_1";
const BOB_UID = "bob_merchant_2";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function validShopPayload(uid, ts) {
  return {
    userId: uid,
    shopName: "Asha Sweets & Bakery",
    category: "Bakery & Cafe",
    city: "Indiranagar, Bengaluru",
    tagline: "Fresh mithai & artisan cakes daily",
    contactPhone: "+91 98765 43210",
    preferredLanguage: "Hinglish",
    brandTone: "Festive & Vibrant",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validPostPayload(uid, ts) {
  return {
    userId: uid,
    title: "Weekend Mithai Box Flash Offer",
    platform: "WHATSAPP",
    campaignType: "FLASH_SALE",
    language: "Hinglish",
    offerBadge: "FLAT 20% OFF",
    caption: "Weekend special! Order fresh handcrafted kaju katli and chocolate brownies from Asha Sweets & Bakery today.",
    callToAction: "Reply YES on WhatsApp to reserve your box!",
    hashtags: ["#AshaSweets", "#WeekendOffer", "#FreshMithai"],
    posterTheme: "TERRACOTTA",
    shopNameSnapshot: "Asha Sweets & Bakery",
    favorite: false,
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated user cannot read or write shops or posts", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("shops").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("posts").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("shops").doc("primary").set(validShopPayload(ALICE_UID, past))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("posts").doc("post_1").set(validPostPayload(ALICE_UID, past))
  );
});

test("Owner can create, update, list, and delete shop profile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  const shopRef = aliceDb.collection("users").doc(ALICE_UID).collection("shops").doc("primary");
  await assertSucceeds(shopRef.set(validShopPayload(ALICE_UID, created)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("shops").get());

  await assertSucceeds(
    shopRef.update({
      shopName: "Asha Artisanal Bakery",
      brandTone: "Warm & Local",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt change
  await assertFails(
    shopRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject shadow field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("shops").doc("secondary").set({
      ...validShopPayload(ALICE_UID, created),
      isAdmin: true,
    })
  );

  await assertSucceeds(shopRef.delete());
});

test("Owner can create, partial-update favorite, edit, list, and delete marketing posts", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  const postRef = aliceDb.collection("users").doc(ALICE_UID).collection("posts").doc("post_1");
  await assertSucceeds(postRef.set(validPostPayload(ALICE_UID, created)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("posts").get());

  // Toggle favorite partial update
  await assertSucceeds(
    postRef.update({
      favorite: true,
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Edit post fields
  await assertSucceeds(
    postRef.update({
      title: "Updated Diwali Mithai Offer",
      posterTheme: "SAFFRON",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject @DocumentId "id" field inside payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("posts").doc("post_2").set({
      ...validPostPayload(ALICE_UID, created),
      id: "post_2",
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("posts").doc("post_3").set(
      validPostPayload(ALICE_UID, new Date(Date.now() + 60000))
    )
  );

  // Reject invalid platform enum
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("posts").doc("post_4").set({
      ...validPostPayload(ALICE_UID, created),
      platform: "TIKTOK",
    })
  );

  await assertSucceeds(postRef.delete());
});

test("Cross-user isolation blocks Bob from reading or modifying Alice's shop and posts", async () => {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).collection("shops").doc("primary").set(validShopPayload(ALICE_UID, created));
    await db.collection("users").doc(ALICE_UID).collection("posts").doc("post_1").set(validPostPayload(ALICE_UID, created));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("shops").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("shops").doc("primary").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("posts").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("posts").doc("post_1").update({ favorite: true, updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("posts").doc("post_1").delete());
});


test("YouTube Shorts draft is allowed but non-string hashtags are rejected", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const posts = alice.collection("users").doc(ALICE_UID).collection("posts");
  const payload = { ...validPostPayload(ALICE_UID, new Date(Date.now() - 2000)), platform: "YOUTUBE" };
  await assertSucceeds(posts.doc("shorts").set(payload));
  await assertFails(posts.doc("bad_tags").set({ ...payload, hashtags: ["#Valid", 42] }));
});
