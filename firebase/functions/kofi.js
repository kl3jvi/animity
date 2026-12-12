const { timingSafeEqual, randomInt } = require("node:crypto");

// A donation must be strictly more than this. Ko-fi reports amounts in the page's currency (USD).
const MIN_AMOUNT = 1;

// No vowels or look-alikes (0/O, 1/I), so codes never spell words or get misread.
const CODE_ALPHABET = "23456789BCDFGHJKLMNPQRSTVWXZ";
const CODE_LENGTH = 6;

function newCode() {
  let code = "";
  for (let i = 0; i < CODE_LENGTH; i++) code += CODE_ALPHABET[randomInt(CODE_ALPHABET.length)];
  return code;
}

/** Every word in a donation message that could be an unlock code. */
function codesIn(message) {
  const words = String(message ?? "").toUpperCase().match(/[A-Z0-9]+/g) ?? [];
  return [...new Set(words.filter((w) => w.length === CODE_LENGTH && [...w].every((c) => CODE_ALPHABET.includes(c))))];
}

function sameSecret(a, b) {
  const x = Buffer.from(String(a ?? ""));
  const y = Buffer.from(String(b ?? ""));
  return x.length > 0 && x.length === y.length && timingSafeEqual(x, y);
}

/** Reads Ko-fi's form field `data`: an HTTP status, and on 200 the donation to keep and its codes. */
function parseKofi(body, token) {
  let d;
  try {
    d = JSON.parse(body?.data ?? "");
  } catch {
    return { status: 400 };
  }
  if (!sameSecret(d.verification_token, token)) return { status: 401 };
  const id = d.kofi_transaction_id || d.message_id;
  if (!id) return { status: 400 };
  const amount = Number(d.amount);
  return {
    status: 200,
    id: String(id),
    codes: codesIn(d.message),
    // Kept without the donor's name, email or message.
    record: {
      amount,
      currency: d.currency ?? null,
      type: d.type ?? null,
      qualifies: Number.isFinite(amount) && amount > MIN_AMOUNT,
    },
  };
}

module.exports = { parseKofi, codesIn, newCode };
