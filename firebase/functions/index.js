// Donation unlock for downloads.
//
// 1. The app calls downloadStatus with the user's AniList token. The token is checked with AniList,
//    and the account gets a short random code (codes/{code} -> userId).
// 2. The user pastes that code into the Ko-fi donation message.
// 3. Ko-fi posts the donation to kofiWebhook, which finds the code in the message and writes
//    entitlements/{userId}. The app sees it on its next downloadStatus call.
//
// The code is only handed to the AniList account it unlocks, so knowing someone's email or name
// gets nothing. Grant by hand (code left out of the message): create entitlements/{aniListUserId}.

const { onRequest, onCall, HttpsError } = require("firebase-functions/v2/https");
const { defineSecret } = require("firebase-functions/params");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");
const { parseKofi, newCode } = require("./kofi");

initializeApp();
const db = getFirestore();

// Ko-fi > Settings > API > Webhooks shows this token; set it with
// `firebase functions:secrets:set KOFI_VERIFICATION_TOKEN`.
const KOFI_TOKEN = defineSecret("KOFI_VERIFICATION_TOKEN");

const ALREADY_EXISTS = 6;

exports.kofiWebhook = onRequest({ secrets: [KOFI_TOKEN] }, async (req, res) => {
  if (req.method !== "POST") {
    res.status(405).end();
    return;
  }
  const parsed = parseKofi(req.body, KOFI_TOKEN.value());
  if (parsed.status !== 200) {
    res.status(parsed.status).end();
    return;
  }

  let userId = null;
  for (const code of parsed.codes) {
    const doc = await db.collection("codes").doc(code).get();
    if (doc.exists) {
      userId = doc.get("userId");
      break;
    }
  }

  const donation = db.collection("donations").doc(parsed.id);
  await db.runTransaction(async (tx) => {
    // Ko-fi retries a delivery until it gets a 200; the first one wins.
    if ((await tx.get(donation)).exists) return;
    const entitlement = userId != null && parsed.record.qualifies
      ? db.collection("entitlements").doc(String(userId))
      : null;
    const alreadyUnlocked = entitlement ? (await tx.get(entitlement)).exists : false;
    tx.create(donation, { ...parsed.record, userId, receivedAt: FieldValue.serverTimestamp() });
    if (entitlement && !alreadyUnlocked) {
      tx.create(entitlement, { donation: parsed.id, grantedAt: FieldValue.serverTimestamp() });
    }
  });
  res.status(200).end();
});

async function aniListUserId(token) {
  const res = await fetch("https://graphql.anilist.co", {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      Accept: "application/json",
      Authorization: `Bearer ${token}`,
    },
    body: JSON.stringify({ query: "{ Viewer { id } }" }),
  });
  const id = (await res.json().catch(() => null))?.data?.Viewer?.id;
  if (!res.ok || !id) throw new HttpsError("unauthenticated", "AniList login required");
  return id;
}

async function codeFor(userId) {
  const existing = await db.collection("codes").where("userId", "==", userId).limit(1).get();
  if (!existing.empty) return existing.docs[0].id;
  for (;;) {
    const code = newCode();
    try {
      await db.collection("codes").doc(code).create({ userId, createdAt: FieldValue.serverTimestamp() });
      return code;
    } catch (e) {
      if (e.code !== ALREADY_EXISTS) throw e; // Taken by another account: draw again.
    }
  }
}

/** { unlocked: true } once a donation unlocked this AniList account, else { unlocked: false, code }. */
exports.downloadStatus = onCall(async (req) => {
  const token = req.data?.token;
  if (typeof token !== "string" || !token) {
    throw new HttpsError("unauthenticated", "AniList login required");
  }
  const userId = await aniListUserId(token);
  if ((await db.collection("entitlements").doc(String(userId)).get()).exists) {
    return { unlocked: true };
  }
  return { unlocked: false, code: await codeFor(userId) };
});
