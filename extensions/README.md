# Animity Extension SDK

Animity is an AniList client. It ships with no video sources: it plays an episode only through
an extension the user installs. An extension is one JavaScript file with two functions. It
finds a series' episodes on a site, then the streams for one episode. You need no Android
tools, no build step and no account with anyone: write the file, host it next to an
`index.json`, and share the URL.

- [How it works](#how-it-works)
- [Quick start](#quick-start)
- [The script](#the-script)
- [The `animity` object](#the-animity-object)
- [Limits](#limits)
- [Finding the right series](#finding-the-right-series)
- [The repository](#the-repository)
- [Testing](#testing)
- [Publishing and updates](#publishing-and-updates)
- [The example](#the-example)

## How it works

1. A user adds your repository URL in Settings → Extensions and installs your extension.
2. They open a series. Animity calls `episodes(media)` with its AniList titles and year, and
   lists what you return.
3. They press play. Animity calls `sources(url)` with the episode's `url`, plays the first
   stream and offers the others in the player.

Each call runs in a fresh QuickJS sandbox: no files, no Android APIs, no access to the user's
AniList account, only the `animity` object below. Nothing carries over between calls.

## Quick start

```sh
git clone https://github.com/kl3jvi/animity && cd animity/extensions/tools && npm install
cp ../template.js ../mysite.js              # fill in episodes() and sources()
node run.mjs ../mysite.js check 101429      # an AniList id: episodes, then sources for episode 1
```

When `check` prints sources, add the file to an `index.json` (below), run
`node build-index.mjs <your index.json>`, host both files, and add the index URL in the app.

## The script

Define two async functions at the top level.

### `episodes(media)`

`media` is the series the user opened:

```js
{
  anilistId: 101429,
  titles: ["Katsudou Shashin"],  // romaji, English, the user's preferred, native; no duplicates
  year: 1907                     // may be null
}
```

Return an array, in order, of:

| Field | Type | |
|---|---|---|
| `number` | string | Required. `"1"`, `"12.5"`, `"OVA"`. Shown as "Episode 12". |
| `url` | string | Required. Passed back to `sources()`. Any string your extension understands, usually the episode page. |
| `title` | string | Optional. |
| `thumbnail` | string | Optional. An http(s) image URL. |

Return `[]` when the site does not have the series. Animity then tries the user's next
extension.

### `sources(url)`

`url` is one of the episode `url`s you returned. Return an array of streams, best first:

| Field | Type | |
|---|---|---|
| `url` | string | Required. HLS (`.m3u8`), DASH (`.mpd`) or a video file, over http(s). |
| `label` | string | Shown in the player's source list. Defaults to the extension's name. |
| `headers` | object | Sent with every request for this stream, such as `{ "Referer": "https://site/" }`. |
| `edition` | string | `"sub"`, `"dub"` or `"raw"`, when the site says so. |
| `subtitles` | array | `{ url, label, lang, format, default, forced }`. `format` is `"vtt"`, `"srt"` or `"ass"`; left out, it comes from the file name. |

```js
return [{
  label: "Site 1080p",
  url: "https://cdn.example/master.m3u8",
  headers: { Referer: "https://site.example/" },
  edition: "sub",
  subtitles: [{ url: "https://cdn.example/en.vtt", label: "English", lang: "en", format: "vtt", default: true }],
}];
```

Throwing is fine: Animity treats an error as no result and logs it.

## The `animity` object

| Call | Returns |
|---|---|
| `await animity.fetch(url, { method, headers, body })` | `{ status, url, headers, setCookie, body }`. `method` is `GET` (default), `POST` or `HEAD`. `url` is the final URL after redirects. `setCookie` lists every `Set-Cookie` value. `body` is text, at most 5 MB. |
| `animity.select(html, css, baseUrl?)` | Elements matching a [jsoup CSS selector](https://jsoup.org/cookbook/extracting-data/selector-syntax): `[{ text, html, outerHtml, data, attrs }]`. `data` is a `<script>` or `<style>` element's content. |
| `animity.resolve(baseUrl, url)` | `url` made absolute, or `null`. QuickJS has no `URL` class. |
| `animity.unpack(code)` | The source of a Dean Edwards packed script (`eval(function(p,a,c,k,e,d)...`), or `null`. |
| `animity.log(...values)` | Writes to logcat under `Extension:<id>`. |

Requests carry only the headers you set: no cookies are kept between requests, and the user's
AniList login is never sent. Modern JavaScript works (`async`, classes, spread, `JSON`,
regular expressions, `String.normalize`). There is no `URL`, global `fetch`, `setTimeout`,
DOM or `require`.

## Limits

Per call: 60 seconds, 64 MB of memory, 60 requests, 2,000 elements per `select`. Animity
keeps the first 5,000 episodes and 50 sources. Over a limit, the call fails.

## Finding the right series

Most broken extensions pick the wrong series, not the wrong stream. What works:

- Search with each title in `media.titles` in turn; the romaji title finds most anime.
- Compare titles after normalising both sides: lowercase, accents removed, letters and digits
  only. Sites write long vowels differently ("Tarô", "Taro", "Tarou"), so fold those too.
- Accept a result only on an exact normalised match, and check the year when the site shows
  one. "Bleach" must not match "Bleach: Thousand-Year Blood War".
- Return `[]` rather than a guess. A wrong series is worse than none.

[`examples/internet-archive.js`](examples/internet-archive.js) has `normalize()` and `fold()`
you can copy.

## The repository

A repository is an `index.json` at any https URL, with the scripts beside it:

```json
{
  "name": "My repository",
  "extensions": [
    { "id": "mysite", "name": "My Site", "version": 1, "api": 1, "lang": "en",
      "file": "mysite.js", "sha256": "<written by build-index.mjs>" }
  ]
}
```

| Field | |
|---|---|
| `id` | Lowercase letters, digits, `_` and `.`, at most 64 characters. Never changes. |
| `name` | Shown to users. |
| `version` | A whole number from 1. Raise it to offer an update. |
| `api` | The extension API version: `1`. Animity refuses versions it does not know. |
| `lang` | The language of the site's content, such as `en` or `ja`. |
| `file` | The script, relative to the index URL. |
| `sha256` | Of the script's bytes. Animity refuses a script that does not match. |

## Testing

`tools/` runs an extension outside the app with the same `animity` API and limits. Run
`npm install` once in `tools/`, then:

```sh
node run.mjs ../mysite.js check 101429                # episodes for an AniList id, then sources for the first
node run.mjs ../mysite.js episodes 101429
node run.mjs ../mysite.js episodes '{"anilistId":1,"titles":["Cowboy Bebop"],"year":1998}'
node run.mjs ../mysite.js sources https://site.example/episode/1
node build-index.mjs ../index.json                    # checks ids and versions, writes every sha256
```

In the app: serve your folder with `python3 -m http.server 8000`, install a debug build of
Animity on the Android emulator, and add `http://10.0.2.2:8000/index.json`. Release builds
accept only https repositories. Logs: `adb logcat -s Extension:<id>`.

## Publishing and updates

Host `index.json` and your scripts anywhere that serves files over https, such as a GitHub
repository (`https://raw.githubusercontent.com/<you>/<repo>/main/index.json`) or GitHub
Pages. To release a change: raise `version`, run `build-index.mjs`, and push. Users see an
Update button in Settings → Extensions.

Animity does not list, host or review extensions, and links to none. You are responsible for
what yours reaches; make sure you have the right to use it.

## The example

[`examples/internet-archive.js`](examples/internet-archive.js) is a complete, working
extension. It plays early Japanese animation from archive.org, through archive.org's JSON APIs
rather than its web pages. It returns a series only when both are true:

- the series was published at least 95 years ago, so it is in the public domain in the United
  States, and
- archive.org's copy carries the Public Domain Mark or CC0.

archive.org's uploaders set that mark themselves, and some set it on works still under
copyright, so the extension never relies on the mark alone.

To try it, add this repository in the app:

```
https://raw.githubusercontent.com/kl3jvi/animity/main/extensions/examples/index.json
```

Then open "Katsudou Shashin" (1907) or "Momotarou" (1918).

Start your own from [`template.js`](template.js).
