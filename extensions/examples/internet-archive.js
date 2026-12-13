// Internet Archive: early Japanese animation in the public domain, from archive.org.
//
// A worked example of an Animity extension. It plays a series only when both are true:
//  - it was published at least 95 years ago, so it is in the public domain in the United
//    States (as of 2026: 1930 or earlier), and
//  - its archive.org copy carries the Public Domain Mark or CC0.
// Uploaders set that mark themselves and sometimes set it wrongly, so the mark alone is never
// enough. Try it on "Katsudou Shashin" (AniList 101429) or "Momotarou" (AniList 10758).

const BASE = "https://archive.org/";
const VIDEO = /\.(mp4|m4v|webm|ogv|mkv)$/i;
const SUBTITLE = /\.(vtt|srt)$/i;

// media: { anilistId, titles: [romaji, english, ...], year }
async function episodes(media) {
  if (!isOldEnough(media.year)) return [];
  const wanted = new Set(media.titles.map(normalize).filter(Boolean));
  // archive.org writes long vowels as "ô" or "o" where AniList's romaji has "ou": search both.
  const queries = [...new Set(media.titles.flatMap((title) => [clean(title), clean(fold(title))]))]
    .filter(Boolean);

  for (const query of queries) {
    // The search API, not the website: one JSON request, already narrowed to public domain.
    const q = `title:(${query}) AND mediatype:movies AND licenseurl:*publicdomain*`;
    const search = await animity.fetch(
      `${BASE}advancedsearch.php?q=${encodeURIComponent(q)}&fl[]=identifier&fl[]=title&fl[]=year&rows=25&output=json`,
    );
    if (search.status !== 200) continue;

    // The title must match exactly once normalised, and the year when archive.org has one,
    // so a short title does not pick up an unrelated film.
    const item = JSON.parse(search.body).response.docs.find((doc) =>
      wanted.has(normalize(doc.title)) && (!doc.year || Number(doc.year) === media.year));
    if (!item) continue;

    const files = await videoFiles(item.identifier);
    if (files.length === 0) continue;
    return files.map((file, i) => ({
      number: String(i + 1),
      title: files.length > 1 ? file.name.replace(VIDEO, "") : "",
      url: download(item.identifier, file.name),
      thumbnail: `${BASE}services/img/${encodeURIComponent(item.identifier)}`,
    }));
  }
  return [];
}

// url: a download url from episodes(). The file plays as it is; subtitles come from the
// same item when it has any.
async function sources(url) {
  if (!url.startsWith(`${BASE}download/`)) return [];
  const id = decodeURIComponent(url.slice(`${BASE}download/`.length).split("/")[0]);
  const metadata = await item(id);
  if (!isPublicDomain(metadata)) return [];
  const subtitles = metadata.files.filter((file) => SUBTITLE.test(file.name)).map((file) => {
    const lang = (file.name.match(/\.([a-z]{2,3})\.(vtt|srt)$/i) || [])[1] || "";
    return { url: download(id, file.name), label: lang || "Subtitles", lang, format: file.name.split(".").pop() };
  });
  return [{ label: "Internet Archive", url, headers: {}, subtitles }];
}

// The item's playable files: the uploaded originals, else archive.org's own copies.
async function videoFiles(id) {
  const metadata = await item(id);
  if (!isPublicDomain(metadata)) return [];
  const videos = metadata.files.filter((file) => VIDEO.test(file.name) && !file.name.includes(".thumbs/"));
  const originals = videos.filter((file) => file.source === "original");
  return (originals.length ? originals : videos)
    .sort((a, b) => a.name.localeCompare(b.name, "en", { numeric: true }));
}

async function item(id) {
  const response = await animity.fetch(`${BASE}metadata/${encodeURIComponent(id)}`);
  if (response.status !== 200) return { files: [] };
  const body = JSON.parse(response.body);
  return { ...body.metadata, files: body.files || [] };
}

// Published at least 95 years ago: in the US public domain since 1 January of this year.
function isOldEnough(year) {
  return Number.isInteger(year) && year <= new Date().getFullYear() - 96;
}

// Checked on the item itself too, in case the search index is out of date.
function isPublicDomain(metadata) {
  return /creativecommons\.org\/publicdomain\//.test(metadata.licenseurl || "");
}

function download(id, name) {
  return `${BASE}download/${encodeURIComponent(id)}/${name.split("/").map(encodeURIComponent).join("/")}`;
}

// For comparing titles: folded, a trailing "(1917)" dropped, letters and digits only.
// "Momotarô (1918)" and "Momotarou" become the same text.
function normalize(title) {
  return fold(String(title || "").replace(/\(\d{4}\)\s*$/, "")).replace(/[^a-z0-9]/g, "");
}

// Lowercase, accents dropped, Japanese long vowels written short: "Tarô" and "Tarou" → "taro".
function fold(title) {
  let text = String(title || "").toLowerCase();
  try {
    text = text.normalize("NFD").replace(/[̀-ͯ]/g, "");
  } catch (_) {}
  return text.replace(/ou/g, "o").replace(/uu/g, "u").replace(/oo/g, "o");
}

// Characters the search API reads as syntax.
function clean(title) {
  return title.replace(/[():"'\[\]{}^~*?\\/!+\-,.]/g, " ").replace(/\s+/g, " ").trim();
}
