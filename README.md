# Triack

Ad-free Android media tracker for film, TV, anime, manga, manhwa, donghua, and comics built with Kotlin, Jetpack Compose, Room, Hilt, Retrofit, Apollo GraphQL, and Vico.

## Download APK

- [`Triack-v1.0.0-release-debugsigned.apk`](https://github.com/Gilgametes/Triack/raw/main/releases/Triack-v1.0.0-release-debugsigned.apk) — Android 8.0+ (`minSdk 26`, `targetSdk 35`), R8-minified (`2.6 MB`, debug-key signed)

## Architecture & Highlights

- **Screening Room Obsidian UI:** Multi-step matte dark surfaces (`#08080A` to `#202028`), `1px` neutral hairline separators, brushed-brass progress indicator, and self-hosted `Schibsted Grotesk` + `Bodoni Moda` variable typography.
- **Tactile Tracking:** Edge-to-edge parallax media detail screen, horizontal swipe-to-mark bar with velocity flick physics and `Undo` rollback, adaptive season accordions and 5-column chapter range grids.
- **Analytics (`Pulse`):** SQLite window-function streak query, 90-day activity heatmap, Vico weekly activity curve, and interactive canvas genre donut chart.
- **Encrypted API Vault (`Discover`):** Android Keystore AES-256-GCM + Preferences DataStore storage for user-provided TMDB, AniList (OAuth + PKCE / manual bearer), and Metron credentials, backed by a 24-hour Room search cache.
- **Design & Audit Docs:** [`DESIGN.md`](DESIGN.md) · [`SLOP_AUDIT.md`](SLOP_AUDIT.md)
