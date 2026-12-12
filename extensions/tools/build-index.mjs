#!/usr/bin/env node
// Writes each extension's SHA-256 into index.json. Run after every change to a script:
//   node build-index.mjs ../index.json
import { createHash } from "node:crypto";
import { readFile, writeFile } from "node:fs/promises";
import path from "node:path";

const indexPath = path.resolve(process.argv[2] ?? "../index.json");
const index = JSON.parse(await readFile(indexPath, "utf8"));
const ID = /^[a-z0-9_.]{1,64}$/;

for (const ext of index.extensions ?? []) {
  if (!ID.test(ext.id ?? "")) throw new Error(`Bad id "${ext.id}": lowercase letters, digits, _ and . only`);
  if (!Number.isInteger(ext.version) || ext.version < 1) throw new Error(`${ext.id}: version must be a whole number from 1`);
  if (ext.api !== 1) throw new Error(`${ext.id}: api must be 1`);
  const bytes = await readFile(path.resolve(path.dirname(indexPath), ext.file));
  const sha256 = createHash("sha256").update(bytes).digest("hex");
  if (ext.sha256 !== sha256) console.log(`${ext.id}: ${ext.sha256 ?? "(none)"} -> ${sha256}`);
  ext.sha256 = sha256;
}
await writeFile(indexPath, JSON.stringify(index, null, 2) + "\n");
console.log(`${index.extensions?.length ?? 0} extensions in ${indexPath}`);
