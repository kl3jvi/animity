// <Site name>: one line on what this extension finds.
// Copy this file, fill in the two functions, add it to index.json and run:
//   node tools/build-index.mjs index.json && node tools/run.mjs <file>.js check <anilist id>

const BASE = "https://site.example/";

// media: { anilistId, titles: [romaji, english, ...], year }
// Returns [{ number, title, url, thumbnail }]: number as text ("1", "12.5"), url for sources().
async function episodes(media) {
  for (const title of media.titles) {
    const search = await animity.fetch(`${BASE}search?q=${encodeURIComponent(title)}`);
    if (search.status !== 200) continue;
    const result = animity.select(search.body, "a.result", search.url)
      .find((a) => a.text.toLowerCase() === title.toLowerCase());
    if (!result) continue;

    const series = await animity.fetch(animity.resolve(search.url, result.attrs.href));
    return animity.select(series.body, "a.episode", series.url).map((a) => ({
      number: a.attrs["data-number"],
      title: a.text,
      url: animity.resolve(series.url, a.attrs.href),
    }));
  }
  return [];
}

// url: one of the episode urls above.
// Returns [{ label, url, headers, subtitles, edition }]: HLS, DASH or a video file.
async function sources(url) {
  const page = await animity.fetch(url);
  const player = animity.select(page.body, "video source[src]", page.url)[0];
  if (!player) return [];
  return [{
    label: "Site",
    url: animity.resolve(page.url, player.attrs.src),
    headers: { Referer: BASE },
    subtitles: [],
  }];
}
