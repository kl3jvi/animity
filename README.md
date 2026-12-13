<p align="center"><img src="assets/branding/animity-icon.svg" width="120" alt="Animity icon"></p>
<h2 align="center">Animity</h2>
<p align="center">An AniList client for Android.</p>
<p align="center">
<a href="https://github.com/kl3jvi/animity/releases/latest">Download</a> ·
<a href="https://discord.gg/nCdBcegenu">Discord</a> ·
<a href="https://ko-fi.com/kl3jvi">Support development</a>
</p>

<p align="center">
<a href="https://github.com/kl3jvi/animity/releases"><img src="https://img.shields.io/github/v/release/kl3jvi/animity" alt="Latest release"></a>
<a href="LICENSE"><img src="https://img.shields.io/github/license/kl3jvi/animity" alt="License"></a>
<a href="https://github.com/kl3jvi/animity/stargazers"><img src="https://img.shields.io/github/stars/kl3jvi/animity" alt="Stars"></a>
<a href="https://discord.gg/nCdBcegenu"><img src="https://img.shields.io/discord/744894305193164851?label=Discord" alt="Discord members online"></a>
</p>

Animity is a dark, fast client for your [AniList](https://anilist.co) account: browse each season,
search every title and person, and keep your list, progress, scores and favorites in sync.

## Features

- Home with Continue Watching, today's Top 10, seasonal picks and recommendations
- Search across anime, characters and staff
- Series pages with synopsis, genres, episodes, reviews and AniList's official streaming links
- My List editing: status, progress and score, synced to AniList
- Favorites, profile stats and AniList notifications

## Extensions

Animity ships with no video sources and hosts no content. Users can add third party extension
repositories in Settings → Extensions. Extensions run in a sandbox with no access to the user's
account or files.

To write one, see the [Extension SDK](extensions/README.md): the API, a template, a local test
runner, and a working example that plays public domain animation from the Internet Archive.
Apart from that example, this project does not make, host or endorse any extension.

## Community

Questions, ideas and help with extensions: join the [Animity Discord](https://discord.gg/nCdBcegenu).
Bugs can also go to [GitHub issues](https://github.com/kl3jvi/animity/issues).

## Building

Requires Android Studio (JDK 17+) and the Android NDK.

1. Copy `local.properties.example` to `local.properties` and fill in the values. The AniList values
   come from an API client you create at [anilist.co/settings/developer](https://anilist.co/settings/developer).
2. Add a `google-services.json` from your own Firebase project to `app/`.
3. `./gradlew :app:assembleDebug`

`firebase/` holds the Cloud Functions behind the supporter unlock, and `website/` the project page.

## Built with

Kotlin, Coroutines and Flow, Hilt, Apollo GraphQL, Retrofit and OkHttp, Media3, Room, Epoxy,
QuickJS (for the extension sandbox).

## Contributing

Ideas, translations, design changes and code are welcome. Open an issue or a
[pull request](https://github.com/kl3jvi/animity/pulls).

## Disclaimer

Animity is not affiliated with AniList. It hosts no video and includes no video sources.
