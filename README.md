# Parlour - Board Games

A classic board game collection for Android and the web, inspired by the vintage card-and-board game packs on old PCs. Six games on one well-worn parlour table: walnut and maple boards, green baize, brass lamps, a little chamber music, and a witty rival across the table.

[**▶ Play in your browser**](https://sf49ers64.github.io/Parlour-Games/) · [**⬇ Download the latest APK**](https://github.com/sf49ers64/Parlour-Games/releases/latest)

Android app requires Android 7.0 or later.

---

## The games

| Game | Style | Goal |
|------|-------|------|
| **Checkers** | American draughts | Jumps are mandatory and multi-jumps chain together. Reach the far row to crown a King. |
| **Reversi** | Classic Othello | Outflank your opponent's discs to flip them. Whoever holds the most discs when the board fills wins. |
| **Four in a Row** | Vertical drop tactics | Drop discs into a 7×6 frame and be first to line up four across, down or diagonally. |
| **Backgammon** | Race and hit | Roll the dice, build points, hit blots and bear off all 15 checkers first. |
| **Yacht Dice** | Five-dice scorecard | Three rolls a turn to chase straights, full houses and 50-point Yachts across 13 rounds. |
| **Chess** | The royal game | Full rules: castling, en passant, promotion, checkmate, stalemate and draws. |

Every game has its full rules built into the app.

## Features

- **Play a rival or a friend.** Take on the computer or pass the device back and forth for two players.
- **Three rivals, three levels.** Pick your opponent and you pick the difficulty: Capt. Redbeard plays at Novice, Lady Evelyn at Club and Prof. Barnaby at Master, each with a running commentary.
- **Hints and undo.** Ask for a suggested move at any time, and take moves back.
- **Original soundtrack.** Seven pieces, from the Grand Parlour Overture to Brass Lamp Swing. Shuffle them or pin a favourite.
- **Make it yours.** Four table finishes (Emerald Baize, Crimson Velvet, Admiralty Navy, Walnut Study), board coordinates, haptics, and separate music and sound-effect controls.
- **No ads, no account, no internet needed.**

## Installing

1. Download `Parlour-Games-vX.Y.apk` from the [latest release](https://github.com/sf49ers64/Parlour-Games/releases/latest).
2. Open it on your device. If Android asks, allow your browser or file manager to install unknown apps.

New releases install over the old one and keep your settings.

## Built with AI

Parlour - Board Games was made with the help of AI, and I'd rather say so plainly:

- **Gemini** (Google AI Studio) generated the original app's code: the six game engines, the interface and the rivals' dialogue.
- **Claude** (Anthropic) reviewed the code, fixed the bugs listed under "What's new in 8.0", added tests, and set up the automatic release workflow and this README.
- **sf49ers64** came up with the idea, directed the work, tested the app on real devices and decides what ships.

## Building from source

Built with Kotlin and Compose Multiplatform (`:composeApp` shared module targeting Android and Kotlin/Wasm, plus the `:app` Android shell). You'll need JDK 21 and the Android SDK (platform 37).

### Android

```sh
./gradlew :app:assembleDebug
```

The APK lands in `app/build/outputs/apk/debug/`.

The debug build is signed with `debug.keystore` in the project root, which isn't kept in this repository. Put your own there before building (Android Studio can create one, or use `keytool`).

### Web (Browser / WebAssembly)

```sh
./gradlew :composeApp:wasmJsBrowserDistribution
```

The static web app lands in `composeApp/build/dist/wasmJs/productionExecutable/` and is deployed to **GitHub Pages** automatically via `.github/workflows/pages.yml` once **Settings → Pages → Source** is set to **GitHub Actions**.

## Publishing a release

Releases are built and published automatically by GitHub Actions:

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Push to `main`.

About five minutes later, a release called `v<versionName>` appears with the signed APK attached. Pushes that don't change the version are skipped. You can also start a build from the **Actions** tab with **Run workflow**.

The workflow signs the APK with the key stored in the `DEBUG_KEYSTORE_BASE64` repository secret, so releases install as updates over existing copies.

## License

Licensed under the [GNU General Public License v3.0](LICENSE).

## What's new in 8.17

- **Removed Evening Parlour lighting toggle.** Locked the app to the warm mahogany and brass lamp parlour theme and removed the unused light theme and lighting toggle from Table Settings.

## What's new in 8.16

- **Yacht Dice end-of-match banner overlay.** Moved the victory/outcome banner to appear directly over the dice rolling tray when a Yacht Dice match finishes so the full final scorecard remains visible below with no scrolling.

## What's new in 8.15

- **No-scroll Yacht Dice scorecard.** Redesigned the Yacht Dice scorecard into a symmetrical two-column Upper / Lower layout with a tighter dice rolling tray so all 13 categories, the Upper Bonus tracker, and Grand Totals stay visible at once without vertical scrolling on mobile screens.

## What's new in 8.14

- **Turned Staunton Wood chess pieces.** Replaced the flat Unicode chess glyphs on the board and pawn promotion dialog with custom sculpted Boxwood and Smoked Espresso vector Staunton chessmen matching the rest of the parlour tabletop suite.

## What's new in 8.13

- **Turned wood pieces.** Upgraded the playing pieces in Checkers, Four in a Row, Backgammon, and Reversi to a unified lathe-turned wood style (Boxwood, Smoked Espresso, Crimson, and Honey Gold) with carved concentric grooves, directional lamp-lit bevels, recessed slot shadows in Four in a Row, and stacked embossed-crown Kings in Checkers.

## What's new in 8.10

- **Web version (WebAssembly).** Shared the game engines, rivals, soundtrack, and UI in a Compose Multiplatform `:composeApp` module targeting both Android and browser WebAssembly (`wasmJs`), with `localStorage` settings persistence, Web Audio sound effects, MP3 soundtrack playback, and automatic GitHub Pages deployment.

## What's new in 8.9

- New illustrated game card thumbnails for all six games (Checkers, Reversi, Four in a Row, Backgammon, Yacht Dice, and Chess) matching the lamp-lit parlour banner artwork.

## What's new in 8.8

- Launcher icon: removed the gold border around the walnut board.

## What's new in 8.7

- New banner artwork: the same lamp-lit parlour table, now with iced tea on the table.

## What's new in 8.6

- The five-dice game is now called **Yacht Dice**, and five of a kind is a "Yacht". The rules and scoring are unchanged.
- The rulebook is now simply "The Parlour Rulebook".
- In the Yacht Dice picture, the dice tray and score pad no longer overlap.

## What's new in 8.5

- New launcher icon: a brass-framed corner of the walnut-and-maple board with a crowned red king, on the same parlour green.

## What's new in 8.4

- **Checkers jumping is your call.** A new "Checkers: Must Jump" switch in Table settings makes jumps optional when turned off. Standard rules (jumps are compulsory) stay the default.
- **Offer a draw in Chess** once either side is down to a bare king. Redbeard always accepts, Evelyn accepts unless she still has a queen or rook, and Barnaby plays on for the win. A rival left with only its king always accepts. In Pass & Play the other player decides.
- Stalemate ends the game as a draw (now covered by a test).
- More detailed game pictures in the cabinet: full 8×8 boards for Checkers, Chess and Reversi, a complete Four in a Row frame, the full Backgammon board with dice, and a Yacht Dice tray and score pad.
- The Challenge buttons on the Rivals tab are gold.
- The banner shows just the title.

## What's new in 8.3

- Four in a Row discs fall at a gentler pace and no longer flash in their slot just before falling. Your rival waits for your disc to land before replying.
- The Chess card in the game cabinet now matches the Checkers card, with chess pieces on the board.
- The vs. Rival and Pass & Play buttons are highlighted edge to edge, with no stray box around the label.
- Backgammon is now played with black and white checkers instead of red and white.
- A cleaner banner: the Rivals button is gone (rivals are picked just below it, or from the Rivals tab), and the title sits lower in the picture.

## What's new in 8.2

- A cleaner main menu: the "6-in-1 Classic Edition" badge is gone from the banner.

## What's new in 8.1

- Choosing a rival now sets the difficulty: Redbeard is Novice, Evelyn is Club and Barnaby is Master. The skill picker is replaced by a rival picker styled like Parlour - Solitaire's mentor picker, with each rival's level in brackets under their name.
- The bottom bar slides away while you scroll down and comes back as soon as you scroll up.
- Cleaner game cabinet: the yellow play buttons are gone. Tap any game card to play.

## What's new in 8.0

- Backgammon now follows the full dice rule: use both dice whenever you can, and the larger one if only one fits. The computer plays by it too.
- Chess games end in a draw by threefold repetition or the fifty-move rule, and Checkers games end in a draw after 40 moves each with no capture or advance. Games against the computer can no longer go on forever.
- The computer no longer walks into a stalemate when it's ahead.
- Yacht Dice supports the Joker rule: an extra Yacht scores as a full house or straight once its matching number box is filled.
- Hints can no longer undo a move you made while the hint was being worked out.
- In Backgammon, undo works within your turn but can't take you back to before your roll.
- Pass & Play games no longer count as losses in your record against the rivals.
- Switching between vs. Rival and Pass & Play during a game takes effect straight away.
- The app asks before you leave a game in progress.
- Match setup is still reachable with rival banter turned off.
- Sound effects no longer slow down the computer's thinking, and the music volume slider saves once you let go.
- "Parlor" is now spelled "Parlour" throughout the app.
