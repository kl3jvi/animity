# Animity extensions

Animity is an AniList client: it plays nothing until an extension is installed. An extension is
one JavaScript file that finds a series' episodes and their streams on a site.
Animity runs it in a QuickJS sandbox: no file, account or Android access, only the `animity`
object below. Users install extensions from repositories they add in Settings → Extensions.

## Repository

A repository is an `index.json` at any URL, with the scripts beside it:

```json
{
  "name": "My repository",
  "extensions": [
    { "id": "example", "name": "Example", "version": 1, "api": 1, "lang": "en",
      "file": "example.js", "sha256": "<sha256 of example.js>" }
  ]
}
```

- `id`: lowercase letters, digits, `_` and `.`, at most 64 characters. Stays the same across versions.
- `version`: a whole number; raise it to offer an update.
- `api`: the extension API version, `1`. Animity refuses other versions.
- `file`: resolved against the index URL.
- `sha256`: of the file's bytes. Animity refuses a file that does not match:
  `shasum -a 256 example.js`.

## Script

Define two async functions.

```js
// media: { anilistId: 21, titles: ["One Piece", "ONE PIECE", "ワンピース"], year: 1999 }
async function episodes(media) {
  return [{ number: "1", title: "Episode title", url: "https://site/ep/1", thumbnail: "https://..." }];
}

// url: an episode url returned by episodes()
async function sources(url) {
  return [{
    label: "Site 1080p",
    url: "https://cdn/master.m3u8",           // HLS, DASH or a video file
    headers: { Referer: "https://site/" },    // sent with every request for the stream
    edition: "sub",                           // optional: "sub", "dub" or "raw"
    subtitles: [{ url: "https://cdn/en.vtt", label: "English", lang: "en",
                  format: "vtt", default: true, forced: false }],
  }];
}
```

Return `[]` when the site has nothing. Throwing is fine: Animity treats it as no result.

## The `animity` object

| Call | Returns |
|---|---|
| `await animity.fetch(url, { method, headers, body })` | `{ status, url, headers, setCookie, body }`. `method` is GET, POST or HEAD; `url` is the final URL after redirects; `setCookie` lists every `Set-Cookie` value; `body` is text, at most 5 MB. |
| `animity.select(html, css, baseUrl?)` | Elements matching a jsoup CSS selector: `[{ text, html, outerHtml, data, attrs }]`. `data` is a script or style element's content. |
| `animity.resolve(baseUrl, url)` | `url` made absolute, or `null`. QuickJS has no `URL` class. |
| `animity.unpack(code)` | The source of a Dean Edwards packed script (`eval(function(p,a,c,k,e,d)...`), or `null`. |
| `animity.log(...values)` | Writes to logcat under `Extension:<id>`. |

Requests go out without cookies or headers you did not set, and never carry the user's AniList
login.

## Limits per call

60 seconds, 64 MB of memory, 60 requests, 2,000 elements per `select`, 5,000 episodes and 50
sources returned.

## Tools

`tools/` runs extensions outside the app with the same `animity` API and limits, so most work
needs no phone. `cd tools && npm install` once, then:

```sh
node run.mjs ../example.js check 113415          # episodes for an AniList id, then sources for the first
node run.mjs ../example.js episodes 113415
node run.mjs ../example.js sources https://site.example/episode/1
node build-index.mjs ../index.json               # checks ids and versions, writes every sha256
```

Start a new extension from `template.js`.

## Testing in the app

Serve this folder with `python3 -m http.server 8000`, then add
`http://10.0.2.2:8000/index.json` in a debug build on the Android emulator. Logs:
`adb logcat -s Extension:<id>`.
