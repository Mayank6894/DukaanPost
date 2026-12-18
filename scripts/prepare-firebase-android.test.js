const { test } = require("node:test");
const assert = require("node:assert/strict");
const { validateFirebaseConfig } = require("./prepare-firebase-android");
const sha = "1".repeat(40);
const pkg = "com.aistudio.dukaanpost.mkrtxz";
function config() {
  return {
    project_info: { project_id: "dukaanpost-f9f5f", project_number: "327432471833" },
    client: [{
      client_info: { mobilesdk_app_id: "1:327432471833:android:test", android_client_info: { package_name: pkg } },
      api_key: [{ current_key: "AIzaNonSecretTestValue0000000000000000" }],
      oauth_client: [
        { client_id: "test.apps.googleusercontent.com", client_type: 3 },
        { client_type: 1, android_info: { package_name: pkg, certificate_hash: sha } }
      ]
    }]
  };
}
test("correct project, package and signing fingerprint", () => assert.equal(validateFirebaseConfig(config(), sha), true));
test("wrong project rejected", () => { const c = config(); c.project_info.project_id = "dukaanpost-compile-fixture"; assert.throws(() => validateFirebaseConfig(c), /project/); });
test("preview package rejected", () => { const c = config(); c.client[0].client_info.android_client_info.package_name += ".preview"; assert.throws(() => validateFirebaseConfig(c), /Android client/); });
test("missing Google web OAuth rejected", () => { const c = config(); c.client[0].oauth_client.shift(); assert.throws(() => validateFirebaseConfig(c), /OAuth/); });
test("incorrect signer rejected", () => assert.throws(() => validateFirebaseConfig(config(), "2".repeat(40)), /signing SHA-1/));
test("compile placeholder API key rejected", () => { const c = config(); c.client[0].api_key[0].current_key = "AIzaCompileFixture"; assert.throws(() => validateFirebaseConfig(c), /API key/); });
