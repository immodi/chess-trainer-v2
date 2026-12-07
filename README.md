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
- **Seed curriculum**: 43 concepts, 5 lessons, and 18 reviewed exercises across
  tactics, defense, positional play, and endgames. A CI-friendly validator
  checks every FEN, accepted line, refutation, hint, and transfer reference.
- **Analyze**: import/paste/sample PGN, move navigation, live engine lines,
  legal variation exploration, full-game screening, deeper re-analysis of key
  moments, and a concise review summary.
- **Play**: White/Black/random, difficulty presets, timed or untimed games,
  takeback, pause, resign, Stockfish replies, saved PGN, and review.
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

Current suite: 48 JVM tests covering perft, FEN, castling, en passant,
promotion, mate/stalemate, PGN parsing/export and variations, curriculum
legality, UCI parsing including real Stockfish output, position facts, exercise
runner, move classification, and explanation validation.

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

- Game review currently reviews the whole game, not a declared “your side”.
  Adding a side selector would let game evidence feed the player's concept
  profile without attributing an opponent's mistakes to the user.
- Game-review evidence is persisted, but only exercise attempts currently
  update concept mastery. The `recordGameEvidence` path is ready for a future
  side-aware review flow.
- No cloud, account, LLM, opening explorer, repertoire manager, or social play.
- Board pieces use platform Unicode chess glyphs; a custom vector piece set
  would make rendering more consistent across devices.
- Release signing, ABI splits, and store packaging are not configured yet.
