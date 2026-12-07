# Chess Trainer 2.0

An offline-first Android chess coach for intermediate players. It is not a
"best move" viewer: every review is built from reproducible position facts,
legal variations, and verified engine evidence, then explained in plain
language.

**Package:** `com.immodi.chesstrainer`  
**Platform:** Android 8.0+ (minSdk 26), target/compile SDK 35  
**Language/UI:** Kotlin, Jetpack Compose, Material 3  
**Engine:** bundled Stockfish 17.1 (arm64-v8a and x86_64)

| Home | Train | Exercise review |
| --- | --- | --- |
| ![Home](docs/screenshots/home.png) | ![Train](docs/screenshots/train.png) | ![Exercise](docs/screenshots/exercise.png) |

| Game review | Play |
| --- | --- |
| ![Review](docs/screenshots/review.png) | ![Play](docs/screenshots/play.png) |

| Puzzles | Puzzle | Endgame practice |
| --- | --- | --- |
| ![Puzzles](docs/screenshots/puzzles.png) | ![Puzzle](docs/screenshots/puzzle.png) | ![Endgame](docs/screenshots/endgame.png) |

## What is implemented

- **Dependable chessboard** using Chesslib behind an app-owned `ChessRules`
  boundary: legal moves, FEN, SAN/UCI, castling, en passant, promotion,
  checkmate/stalemate, draw detection, perft tests.
- **Offline Stockfish UCI service** as a native process, with search
  cancellation, MultiPV, stale-search protection, resource limits, and
  structured analysis flows.
- **PGN import/export** with headers, comments, NAGs, custom starting FENs,
  and variation branches. Every move is validated through the rules layer.
- **Position fact extraction**: material, hanging pieces, king safety, pawn
  structure, open files, outposts, passed pawns, checks/captures/threats.
- **Coaching pipeline**:
  - staged move comparison against the engine's best continuation;
  - concrete tactical evidence before classification;
  - confidence levels (`verified tactical`, `strong engine-supported`,
    `curated instructional`, `tentative interpretation`);
  - explanations with “what changed / what was overlooked / why it matters /
    a stronger idea / remember”;
  - every cited line is replayed through the rules layer before display.
- **Training runner**: guided positions, candidate selection, calculation mode,
  progressive hints, solution, partial credit, saved attempts, transfer
  exercises, and concept evidence.
- **Opening explorer**: eight curated openings with move playback, structures,
  plans, ideas, and a saved repertoire.
- **Puzzle mode**: 12 curated puzzles with daily puzzle, rating/difficulty,
  progressive hints, automatic opponent replies, solution explanations, and
  saved puzzle evidence.
- **Endgame practice and play from FEN**: curated endgame positions or any valid
  FEN, with engine difficulty presets, clocks, coaching prompts, and saved
  reviewable games.
- **Diagnostic assessment**: six positions across candidate moves, tactics,
  calculation, defense, positional play, and endgames. It seeds the skill
  profile without pretending to measure Elo.
- **Persistent annotations**: mark positions and write notes during game
  review; both survive app restarts.
- **Seed curriculum**: 48 concepts, 11 lessons, 19 reviewed exercises, 12
  puzzles, 4 endgame positions, and 8 opening-structure guides. A CI-friendly validator checks every FEN,
  accepted line, refutation, hint, puzzle solution, and transfer reference.
- **Analyze**: import/paste/sample PGN, move navigation, live engine lines,
  legal variation exploration, persistent position notes/marks, full-game
  screening, deeper re-analysis of key moments, and a concise review summary.
- **Play**: White/Black/random, difficulty presets, timed or untimed games,
  takeback, pause, resign, Stockfish replies, optional coaching prompts,
  arbitrary-FEN starts, saved PGN, and review.
- **Local progress**: separate skill dimensions, mastery states, evidence
  counts, confidence, spaced-review dates, and evidence-based recommendations.
- **Settings**: board/piece themes, orientation, coordinates, guidance level,
  engine threads/hash/depth, privacy, licences, and local data clearing.

All core features work without an account, network connection, or LLM.

## Architecture

The app is a single Gradle module with logical package boundaries:

```
app/src/main/java/com/immodi/chesstrainer/
  core/chess/        rules boundary, FEN, PGN, variation tree, position facts
  core/engine/       UCI client, parser, engine models
  core/analysis/     move comparison, classification, game review
  core/coaching/     knowledge base, explanation composer and validation
  core/content/      content schema and validator
  core/training/     exercise runner and training state
  data/local/        Room entities, DAOs, database
  data/repository/   games, analysis, content, progress, settings
  feature/           home, learn, train, analyze, play, progress, settings
  ui/board/          Compose chessboard
  ui/components/     shared board controls, engine panel, cards
```

The third-party rules library and Stockfish process are hidden behind
`ChessRules` and `EngineClient`, so they can be replaced without touching the
feature layer.

## Build

Requirements:

- JDK 17+ (the development container uses JDK 21)
- Android SDK platform 35 and build-tools 35
- Gradle wrapper (included)

```bash
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The debug APK includes both emulator and ARM Stockfish binaries and is large
(~150 MB). A production release should use ABI splits or Play Asset Delivery.

### Rebuilding Stockfish

The binaries in `app/src/main/jniLibs/` were built from Stockfish 17.1 with NDK
r27. To rebuild them:

```bash
export ANDROID_NDK_HOME=/path/to/ndk/27.2.12479018
tools/build_stockfish.sh
```

The script downloads the official Stockfish source and NNUE nets, builds
`x86_64` and `arm64-v8a`, and installs them into the app.

## Tests

```bash
./gradlew :app:testDebugUnitTest
```

Current suite: 54 JVM tests covering perft, FEN, castling, en passant,
promotion, mate/stalemate, PGN parsing/export and variations, curriculum
legality, UCI parsing including real Stockfish output, position facts, exercise
runner, puzzle runner, move classification, and explanation validation.

The project was also smoke-tested on an Android 35 x86_64 emulator: content
seeding, exercise flow, Stockfish startup, live engine lines, full-game
review, and Play against Stockfish.

## Content

Seed content lives in `app/src/main/assets/content/curriculum.json`. Its schema
is `core/content/ContentModels.kt`; `ContentValidator` rejects:

- invalid FENs, wrong side to move;
- illegal accepted/continuation/refutation lines;
- unknown concept or transfer IDs;
- exercises without hints or explanation points;
- duplicate IDs.

`ContentValidationTest` runs this validation on every test run.

## Release workflow

The repository includes two GitHub Actions workflows:

- `.github/workflows/ci.yml` — runs unit tests and builds a debug APK on pushes
  and pull requests.
- `.github/workflows/release.yml` — builds, tests, signs, and publishes the APK
  to a GitHub Release when a tag such as `v2.2.0` is pushed.

```bash
git tag v2.2.0
git push origin v2.2.0
```

The release job publishes:

- `chess-trainer-2.2.0.apk`
- `SHA256SUMS.txt`

Release signing is optional. If these repository secrets are configured, the
workflow uses them:

- `ANDROID_KEYSTORE_BASE64`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

Without a keystore secret, the release APK is signed with the debug key so it
remains installable for personal testing. Configure a real keystore before
distributing through a store.

## Licensing and provenance

- **Stockfish 17.1** — GNU GPL v3. The exact upstream source tag is `sf_17.1`.
  Full GPL text is bundled at
  `app/src/main/assets/licenses/stockfish-gplv3.txt`. The app includes an
  in-app source offer and points to the official repository.
- **Chesslib** — Apache License 2.0. Text at
  `app/src/main/assets/licenses/chesslib-apache2.txt`.
- Seed positions and exercises were authored for this project and verified with
  Stockfish 17.1 and legal-move replay. Each exercise records provenance and
  review status.

If you distribute the APK, review the GPLv3 source-distribution requirements
for the exact bundled Stockfish binaries and any network files before release.

## Known limitations / next steps

- Games played in the app feed game-review evidence into the concept profile
  for the player's side. Imported PGNs do not yet ask which side the user
  played, so they are reviewed without attributing mistakes to the user.
  Adding a side selector on import is the next step.
- Cloud analysis, accounts, social play, leaderboards, chess variants, and an
  optional LLM remain outside the product boundaries in the specification.
- The opening explorer is a curated teaching set, not a multi-million-game
  database.
- Board pieces use platform Unicode chess glyphs; a custom vector piece set
  would make rendering more consistent across devices.
- The release workflow produces a universal APK. ABI splits/Play Asset Delivery
  and a store signing key are distribution-engineering work; without a
  keystore secret the APK uses the debug key.
