const test = require("node:test");
const assert = require("node:assert");
const { parseKofi, codesIn, newCode } = require("./kofi");

const body = (d) => ({ data: JSON.stringify({ verification_token: "tok", kofi_transaction_id: "tx1", currency: "USD", type: "Donation", ...d }) });

test("more than 1 qualifies, 1 or less does not", () => {
  assert.equal(parseKofi(body({ amount: "1.01" }), "tok").record.qualifies, true);
  assert.equal(parseKofi(body({ amount: "1.00" }), "tok").record.qualifies, false);
  assert.equal(parseKofi(body({ amount: "abc" }), "tok").record.qualifies, false);
});

test("wrong or missing token is rejected", () => {
  assert.equal(parseKofi(body({ amount: "5" }), "other").status, 401);
  assert.equal(parseKofi(body({ amount: "5", verification_token: "" }), "").status, 401);
  assert.equal(parseKofi({ data: "not json" }, "tok").status, 400);
});

test("codes are found in the message, nothing personal is kept", () => {
  const p = parseKofi(body({ amount: "3", message: "love the app! code: 7k3q9x", email: "a@b.c", from_name: "Jo" }), "tok");
  assert.deepEqual(p.codes, ["7K3Q9X"]);
  assert.equal(JSON.stringify(p.record).includes("a@b.c"), false);
});

test("ordinary words are not codes", () => {
  assert.deepEqual(codesIn("thanks, great anime player"), []);
  assert.deepEqual(codesIn(null), []);
});

test("new codes are always found again", () => {
  for (let i = 0; i < 200; i++) {
    const c = newCode();
    assert.deepEqual(codesIn(`here ${c.toLowerCase()}!`), [c]);
  }
});
