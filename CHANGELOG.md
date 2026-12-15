# Changelog

Every notable change to Faharis, newest first. A release's notes are its
section here. Versions follow [Semantic Versioning](https://semver.org).

## [1.0.0] — 2026-12-15

The first published release: a native Android client for MyAnimeList, to
keep your list and find what to watch next.

### Your list

- **My Anime:** one page per status (Watching, Plan to watch, Completed,
  On hold, Dropped), swiped round in a loop, with a filter that matches
  original and English titles and a remembered sort order.
- **Tracking:** +1 an episode with Undo, finish and rate in one prompt,
  long-press quick actions, rewatches, and MAL's start and finish dates
  filled in as MAL's site does.
- **Offline:** changes made without a connection are queued on the phone
  and sent once it is back; nothing is lost or undone.
- **Profile:** MAL's statistics, plus charts of your scores and your top
  genres, drawn from your list so they work offline.

### Finding anime

- **Discover:** a season at a time, swiped back to Winter 1917 or forward
  to the newest season MAL lists, then top airing, upcoming, most popular
  and more, with search. The eye icon hides anime already on your list.
- **Anime pages:** MAL's pictures full screen, the whole series in order
  with where each entry sits on your list, related anime and MAL's
  recommendations.
- **Tablets:** the list and an anime's page side by side in landscape.

### Look and privacy

- Faharis's own coral colours, on near-black or slate white, or Material
  You from your wallpaper, 23 palettes and a background of your own.
- English or original titles first.
- Sign-in on MAL's own page; the password never reaches the app, and the
  tokens are encrypted with an Android Keystore key.
- No Google Play Services, Firebase or analytics: it runs the same on
  de-googled devices. Its only permissions are internet access and the
  network state.
