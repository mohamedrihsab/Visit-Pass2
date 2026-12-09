import { Client } from "https://cdn.jsdelivr.net/npm/appwrite/+esm";

const APPWRITE_ENDPOINT = "https://fra.cloud.appwrite.io/v1";
const APPWRITE_PROJECT_ID = "6b140a240030e4499891";
const APPWRITE_PROJECT_NAME = "SAIT PASS+";

const client = new Client()
  .setEndpoint(APPWRITE_ENDPOINT)
  .setProject(APPWRITE_PROJECT_ID);

let startupPingPromise = null;

function pingAppwriteOnce() {
  if (!startupPingPromise) {
    startupPingPromise = client.ping().catch((err) => {
      console.warn("[Appwrite] Startup ping failed:", err);
      return null;
    });
  }
  return startupPingPromise;
}

// Run ping once when the module loads to verify Appwrite Web SDK setup
pingAppwriteOnce();

export {
  client,
  pingAppwriteOnce,
  APPWRITE_ENDPOINT,
  APPWRITE_PROJECT_ID,
  APPWRITE_PROJECT_NAME,
};
