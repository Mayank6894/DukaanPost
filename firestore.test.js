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

test("AI reports are private, validated and deletable; entitlements are server-written only", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const guest = testEnv.unauthenticatedContext().firestore();
  const report = (db, uid) => db.collection("users").doc(uid).collection("reports").doc("r1");
  const firebase = require("firebase/compat/app");
  require("firebase/compat/firestore");
  const payload = {userId: ALICE_UID, platform:"INSTAGRAM", reason:"Misleading or incorrect", generatedText:"incorrect discount", createdAt: firebase.firestore.FieldValue.serverTimestamp()};
  await assertFails(report(guest, ALICE_UID).set(payload));
  await assertFails(report(bob, ALICE_UID).set(payload));
  await assertSucceeds(report(alice, ALICE_UID).set(payload));
  await assertFails(report(alice, ALICE_UID).update({reason:"Other safety concern"}));
  await assertFails(report(bob, ALICE_UID).get());
  await assertSucceeds(report(alice, ALICE_UID).delete());
  const billing = alice.collection("users").doc(ALICE_UID).collection("billing").doc("entitlement");
  await assertFails(billing.set({active:true}));
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).collection("billing").doc("entitlement").set({active:true});
  });
  await assertSucceeds(billing.get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("billing").doc("entitlement").get());
});

test("social profiles are private and accept only public handle fields", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ref = alice.doc("users/"+ALICE_UID+"/social/profile");
  const payload = {whatsapp:"",instagram:"@shop",youtube:"",facebook:""};
  await assertSucceeds(ref.set(payload));
  await assertSucceeds(ref.get());
  await assertFails(bob.doc("users/"+ALICE_UID+"/social/profile").get());
  await assertFails(ref.set({...payload,password:"no"}));
  await assertSucceeds(ref.delete());
});

test("only the verified plan owner may change proposed pricing and allowed features", async () => {
  const owner = testEnv.authenticatedContext("owner", {email:"mayank.agarwal6894@gmail.com",email_verified:true}).firestore();
  const unverified = testEnv.authenticatedContext("fake", {email:"mayank.agarwal6894@gmail.com",email_verified:false}).firestore();
  const user = testEnv.authenticatedContext(ALICE_UID).firestore();
  const plan = {monthly:199, annual:1999, free:["Posters"], pro:["Posters","AI campaigns"]};
  await assertSucceeds(owner.doc("app_config/plans").set(plan));
  await assertSucceeds(user.doc("app_config/plans").get());
  await assertFails(user.doc("app_config/plans").set(plan));
  await assertFails(unverified.doc("app_config/plans").set(plan));
  await assertFails(owner.doc("app_config/plans").set({...plan, monthly:-1}));
  await assertFails(owner.doc("app_config/plans").set({...plan, pro:["Unrecognized feature"]}));
});

test("Updates cannot bypass field validation or add unapproved fields", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 1000);
  const post = alice.doc("users/" + ALICE_UID + "/posts/valid");
  const shop = alice.doc("users/" + ALICE_UID + "/shops/primary");
  await assertSucceeds(post.set(validPostPayload(ALICE_UID, now)));
  await assertSucceeds(shop.set(validShopPayload(ALICE_UID, now)));
  for (const change of [
    {userId: BOB_UID}, {caption: "x".repeat(2001)}, {hashtags: Array(11).fill("#tag")},
    {hashtags: ["#good", 42]}, {title: 12}, {isAdmin: true}, {posterTheme: "UNKNOWN"}
  ]) await assertFails(post.update({...change, updatedAt: now}));
  for (const change of [{userId: BOB_UID}, {category: 4}, {contactPhone: "x".repeat(31)}, {role:"admin"}])
    await assertFails(shop.update({...change, updatedAt: now}));
});

test("Default-deny and private collection ownership prevent undocumented access", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(alice.doc("users/" + ALICE_UID).set({role:"admin"}));
  await assertFails(alice.doc("users/" + ALICE_UID + "/unknown/value").set({data:"x"}));
  await assertFails(bob.doc("users/" + ALICE_UID + "/social/profile").set({whatsapp:"",instagram:"",youtube:"",facebook:""}));
  await assertFails(alice.doc("app_config/unknown").set({enabled:true}));
  await assertFails(alice.doc("users/" + ALICE_UID + "/billing/entitlement").set({testOnly:false,active:true}));
});
