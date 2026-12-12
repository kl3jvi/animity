#!/usr/bin/env node
// Runs an Animity extension outside the app, with the same `animity` API and limits.
//
//   node run.mjs ../example.js episodes 113415          # AniList id: titles and year come from AniList
//   node run.mjs ../example.js episodes '{"anilistId":1,"titles":["Cowboy Bebop"],"year":1998}'
//   node run.mjs ../example.js sources https://site.example/episode/1
//   node run.mjs ../example.js check 113415             # episodes, then sources for the first episode
import { readFile } from "node:fs/promises";
import vm from "node:vm";
import * as cheerio from "cheerio";

const MAX_REQUESTS = 60;
const MAX_ELEMENTS = 2000;
const MAX_BODY = 5 * 1024 * 1024;
const CALL_TIMEOUT_MS = 60_000;

const [file, fn, arg] = process.argv.slice(2);
if (!file || !["episodes", "sources", "check"].includes(fn) || !arg) {
  console.error("usage: node run.mjs <extension.js> episodes <anilistId|media json> | sources <episode url> | check <anilistId>");
  process.exit(2);
}
const code = await readFile(file, "utf8");

if (fn === "check") {
  const episodes = await call("episodes", await media(arg));
  console.log(`${episodes.length} episodes`, episodes.slice(0, 3));
  if (episodes.length === 0) process.exit(1);
  const sources = await call("sources", episodes[0].url);
  console.log(`${sources.length} sources`, JSON.stringify(sources, null, 2));
  process.exit(sources.length ? 0 : 1);
} else {
  const input = fn === "episodes" ? await media(arg) : arg;
  console.log(JSON.stringify(await call(fn, input), null, 2));
}

/** One call in a fresh context, as the app does it. */
async function call(name, input) {
  let requests = 0;
  const animity = Object.freeze({
    async fetch(url, options = {}) {
      if (++requests > MAX_REQUESTS) throw new Error(`More than ${MAX_REQUESTS} requests in one call`);
      const method = String(options.method ?? "GET").toUpperCase();
      if (!["GET", "POST", "HEAD"].includes(method)) throw new Error(`Method ${method} is not allowed`);
      if (!/^https?:\/\//i.test(String(url))) throw new Error(`Not an http(s) URL: ${url}`);
      const response = await fetch(String(url), {
        method,
        headers: options.headers ?? {},
        body: method === "POST" ? String(options.body ?? "") : undefined,
        redirect: "follow",
      });
      const buffer = Buffer.from(await response.arrayBuffer()).subarray(0, MAX_BODY);
      const headers = {};
      response.headers.forEach((value, key) => { if (key !== "set-cookie") headers[key] = value; });
      return {
        status: response.status,
        url: response.url,
        headers,
        setCookie: response.headers.getSetCookie(),
        body: buffer.toString("utf8"),
      };
    },
    select(html, css, baseUrl = "") {
      const $ = cheerio.load(String(html ?? ""), { baseURI: baseUrl || undefined });
      return $(jsoupSelector(String(css))).toArray().slice(0, MAX_ELEMENTS).map((el) => {
        const node = $(el);
        const isData = el.tagName === "script" || el.tagName === "style";
        return {
          text: isData ? "" : node.text().replace(/\s+/g, " ").trim(),
          html: node.html() ?? "",
          outerHtml: $.html(el),
          data: isData ? node.html() ?? "" : "",
          attrs: { ...(el.attribs ?? {}) },
        };
      });
    },
    resolve(baseUrl, url) {
      try {
        const resolved = new URL(String(url), String(baseUrl));
        return /^https?:$/.test(resolved.protocol) ? resolved.href : null;
      } catch {
        return null;
      }
    },
    unpack,
    log(...values) {
      console.error(`[${name}]`, ...values.map((v) => (typeof v === "string" ? v : JSON.stringify(v))));
    },
  });

  // Only JavaScript's own globals and `animity`: no URL, timers, console or require, as in the app.
  const context = vm.createContext({ animity });
  vm.runInContext(code, context, { filename: file, timeout: CALL_TIMEOUT_MS });
  const run = vm.runInContext(`(async (input) => JSON.stringify((await ${name}(input)) ?? null))`, context);
  let timer;
  const timeout = new Promise((_, reject) => {
    timer = setTimeout(() => reject(new Error(`${name} took longer than ${CALL_TIMEOUT_MS / 1000} s`)), CALL_TIMEOUT_MS);
  });
  try {
    const result = JSON.parse(await Promise.race([run(JSON.parse(JSON.stringify(input))), timeout]));
    console.error(`${name}: ${requests} requests`);
    return result ?? [];
  } finally {
    clearTimeout(timer);
  }
}

/** The media object the app passes to episodes(): from JSON, or looked up on AniList by id. */
async function media(value) {
  if (value.trim().startsWith("{")) return JSON.parse(value);
  const id = Number(value);
  const response = await fetch("https://graphql.anilist.co", {
    method: "POST",
    headers: { "Content-Type": "application/json", Accept: "application/json" },
    body: JSON.stringify({
      query: "query($id:Int){Media(id:$id,type:ANIME){title{romaji english userPreferred native} startDate{year} seasonYear}}",
      variables: { id },
    }),
  });
  const m = (await response.json()).data?.Media;
  if (!m) throw new Error(`No AniList anime with id ${id}`);
  const titles = [...new Set([m.title.romaji, m.title.english, m.title.userPreferred, m.title.native].filter((t) => t?.trim()))];
  return { anilistId: id, titles, year: m.startDate?.year ?? m.seasonYear ?? null };
}

/** jsoup takes `[wire:snapshot]` as an attribute name; CSS needs the colon escaped. */
function jsoupSelector(css) {
  return css.replace(/\[([^\]=~|^$*\s]+)/g, (_, name) => `[${name.replace(/(?<!\\):/g, "\\:")}`);
}

/** Dean Edwards' packer: `eval(function(p,a,c,k,e,d){...}('payload',radix,count,'words'.split('|')...))`. */
function unpack(source) {
  const js = String(source ?? "");
  if (!/eval\(function\(p,a,c,k,e,[rd]/.test(js.replace(/ /g, ""))) return null;
  const m = /\}\s*\('(.*)',\s*(.*?),\s*(\d+),\s*'(.*?)'\.split\('\|'\)/s.exec(js);
  if (!m) return null;
  const payload = m[1].replace(/\\'/g, "'");
  const radix = Number.parseInt(m[2], 10) || 36;
  const words = m[4].split("|");
  if (words.length !== Number(m[3])) return null;
  const alphabet = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";
  const decode = (word) => {
    if (radix <= 36) return Number.parseInt(word, radix);
    let n = 0;
    for (const ch of word) {
      const digit = alphabet.indexOf(ch);
      if (digit < 0 || digit >= radix) return NaN;
      n = n * radix + digit;
    }
    return n;
  };
  return payload.replace(/\b\w+\b/g, (word) => {
    const value = words[decode(word)];
    return value ? value : word;
  });
}
