# Chess Trainer
## Product and Technical Specification — Version 2.0

**Platform:** Android  
**Primary language:** Kotlin  
**UI:** Jetpack Compose  
**Audience:** Intermediate chess players who can play complete games and know common tactical ideas, but want to improve their evaluation, calculation, planning, and understanding of their own mistakes.  
**Product type:** Offline-first, interactive chess coach.

---

# 1. Product definition

## 1.1 The problem

Most chess tools are good at one of three things:

- Showing moves and positions.
- Finding strong moves with an engine.
- Providing tactical puzzles with a right answer.

Those capabilities do not automatically teach a player how to think. A player can be told that a move is inaccurate, shown a different move, and still have no idea what they overlooked or how to avoid the same mistake in a new position.

This application exists to close that gap.

## 1.2 Product promise

**The app helps the player understand positions and make better decisions, not merely reproduce engine moves.**

The coach should help the player:

1. Notice the important features of a position.
2. Identify what the opponent is threatening.
3. Generate plausible candidate moves.
4. Calculate forcing variations accurately.
5. Compare the resulting positions.
6. Choose a move for a reason.
7. Understand the consequences of that decision.
8. Recognize the same pattern in a different position later.

The application should feel like a thoughtful chess coach sitting beside the player: asking useful questions, listening to the player's decision, showing concrete evidence, and teaching a reusable idea.

## 1.3 Product principles

- **Understanding before evaluation:** an engine score is evidence for the analysis system, not the explanation shown to the player.
- **Position before label:** explain the actual threat, plan, weakness, or tactical sequence before calling a move a mistake.
- **More than one good move:** accept multiple reasonable moves when the position supports them.
- **Concrete evidence:** important explanations must be supported by legal variations, identifiable position features, or curated instructional knowledge.
- **Process matters:** assess how the player evaluated and calculated, not only which move they selected.
- **Transfer matters:** test the same concept in a new position rather than treating repetition of one puzzle as mastery.
- **No false certainty:** distinguish forced tactical conclusions from strategic interpretations and uncertain engine preferences.
- **Offline first:** the core training experience, engine analysis, and saved games work without an account or network connection.

## 1.4 Explicit product boundaries

This is not intended to be:

- A puzzle app with thousands of unrelated positions.
- A Stockfish wrapper that displays centipawn loss.
- An opening memorization tool.
- A chatbot that guesses at chess explanations.
- A social chess platform.
- A rating simulator that claims to reproduce a human rating from a weak-engine setting.

The first product should be excellent at guided training and instructive game review. Other features are secondary.

---

# 2. Target player and assumptions

The initial target player:

- Knows the rules, notation, checkmate, and common tactical motifs.
- Can play complete games without assistance.
- Has some opening and endgame knowledge.
- Sometimes sees a good move but struggles to explain why it is good.
- Misses opponent ideas, tactical resources, or positional plans.
- Wants to improve through deliberate practice rather than consume passive lessons.

Do not spend the initial onboarding teaching how each piece moves. Let the player configure board preferences and optionally complete a short diagnostic assessment.

The diagnostic must identify areas to train, not claim to calculate the player's true Elo. A short set of exercises is not a reliable rating measurement.

---

# 3. The core coaching loop

Every major training feature should use the same learning cycle:

1. **Observe:** show a position without revealing the engine's answer.
2. **Interpret:** ask the player to identify threats, imbalances, or relevant features.
3. **Choose:** ask for candidate moves or a plan.
4. **Calculate:** let the player enter a line or predict the opponent's response.
5. **Commit:** record the chosen move and, where useful, the player's reason.
6. **Review:** compare the player's reasoning with verified chess evidence.
7. **Teach:** explain the idea in plain language and show a concrete variation.
8. **Transfer:** present a different position that tests the same concept.
9. **Remember:** schedule a later review based on the player's performance.

Not every exercise needs all nine steps. A tactical exercise may move quickly from observation to calculation, while a positional exercise may spend more time on evaluation and planning.

The player must be able to request a hint, skip a question, or switch to a more direct explanation. Guidance should support learning, not trap the player in a rigid questionnaire.

---

# 4. Main application structure

Use five primary destinations:

1. **Home** — training recommendations and recent activity.
2. **Learn** — structured lessons and demonstrations.
3. **Train** — interactive exercises and guided positions.
4. **Analyze** — imported and played games, with instructive review.
5. **Play** — games against the engine.

Progress and settings are accessible from Home and the relevant modules; they do not need to occupy a permanent bottom-navigation slot.

## 4.1 Home

The home screen should answer one question: **What is the most useful thing for me to do next?**

Display:

- Continue current lesson or training session.
- One recommended session with a specific reason.
- A short view of current learning priorities.
- Recent games awaiting review.
- Recently practiced concepts.
- Optional weekly activity summary.

Recommendation example:

> **Work on opponent-threat awareness**  
> In several reviewed positions, you selected a move without addressing a direct threat. Try a short defensive calculation session.

Recommendations must be tied to recorded evidence. Do not display generic daily recommendations simply to fill the screen.

## 4.2 Learn

Learn is the structured curriculum. It teaches concepts through explanations and interactive positions, not long blocks of text.

Each lesson contains:

- Learning objective.
- Short conceptual explanation.
- One or more annotated positions.
- An interactive demonstration.
- A guided exercise.
- An independent exercise.
- A summary of the key idea.
- Related concepts and prerequisites.

### Curriculum

**A. Position evaluation**

- Material and material imbalances.
- King safety.
- Piece activity and coordination.
- Development and central control.
- Pawn structure.
- Weak squares and outposts.
- Open and semi-open files.
- Space and initiative.
- Strong and weak pieces.
- Positional imbalances.

**B. Tactical awareness**

- Forks, pins, skewers, and double attacks.
- Discovered attacks and discovered checks.
- Deflection, decoy, and clearance.
- Removal of the defender.
- Overloading and interference.
- Zwischenzug and intermediate moves.
- Back-rank weaknesses.
- Mating patterns and defensive resources.

**C. Calculation and decision-making**

- Candidate-move generation.
- Checks, captures, and threats.
- Forcing versus quiet moves.
- Calculating the opponent's best response.
- Avoiding one-sided calculation.
- Comparing resulting positions.
- Recognizing when calculation is necessary.
- Managing uncertainty and practical decisions.

**D. Positional play and planning**

- Good and bad bishops.
- Knight outposts.
- Isolated, doubled, backward, and hanging pawns.
- Pawn chains and pawn majorities.
- Weak color complexes.
- Improving the worst-placed piece.
- Restriction and prophylaxis.
- Pawn breaks and creating weaknesses.
- Exchanges that improve or worsen a position.
- Playing against structural weaknesses.

**E. Defense and counterplay**

- Identifying the opponent's real threat.
- Active defense versus passive defense.
- Eliminating attacking pieces.
- Trading into a defensible position.
- Creating counterplay.
- Returning material to escape a bind.
- Recognizing when a position is difficult but holdable.

**F. Endgames**

- King and pawn fundamentals.
- Opposition and key squares.
- Pawn races and outside passed pawns.
- Rook activity and rook endgames.
- Lucena and Philidor positions.
- Minor-piece endgames.
- Active king and zugzwang.
- Converting and defending practical endgames.

**G. Opening understanding**

- Development, center, and king safety.
- Typical pawn structures.
- Typical piece placement.
- Plans and pawn breaks.
- Common tactical themes.
- Transitions from opening to middlegame.

Openings are taught through resulting structures and plans, not through memorizing long move sequences. A full opening explorer and repertoire manager are later enhancements, not first-release requirements.

## 4.3 Train

Train is the central product experience. It contains the following exercise types.

### Guided position

The coach chooses questions based on the position. It may ask the player to identify a threat, compare pieces, notice a pawn break, or calculate a forcing line. The questions must be position-specific; do not ask the same generic checklist every time.

### Candidate moves

The player selects one or more plausible candidate moves before choosing a final move. The coach explains what each candidate tries to achieve, its drawbacks, and the opponent's strongest response.

### Calculation

The player enters a sequence on a variation board. They can create multiple candidate lines, undo, annotate, and compare their line with verified continuations. The exercise checks whether they considered the opponent's strongest reply and reached a sound evaluation of the resulting position.

### Tactical recognition

The player identifies the tactical idea, calculates the continuation, and explains the condition that makes the tactic work. Correctly guessing the first move is not sufficient for full mastery.

### Defense

The player finds defensive resources, prevents a plan, neutralizes an attack, or creates counterplay. Defensive exercises are a first-class category, not an occasional variation of attacking puzzles.

### Positional decision

The player identifies a plan, improves a piece, chooses a pawn break, decides whether to exchange, or determines which side benefits from simplification. Several answers may be acceptable.

### Endgame practice

The player plays a specific endgame against the engine, receives feedback at meaningful moments, and can replay the position with a different plan.

### Play from a position

The player plays against the engine from a curated or imported FEN. They may choose to receive no hints, occasional coaching prompts, or a review afterward.

## 4.4 Analyze

Analyze supports PGN import, saved games, and interactive game review.

Features:

- Import one or more games from PGN files.
- Preserve headers, result, comments, and variations supported by the parser.
- Navigate every move and variation.
- Show an analysis board with legal exploration.
- Run engine analysis on demand or for a complete game.
- Mark positions for later review.
- Add personal annotations.
- Export the game and variations as PGN.
- Generate a concise post-game coaching report.

The report should highlight a small number of instructive moments, not produce a paragraph for every move.

## 4.5 Play

Play provides complete games against Stockfish.

Features:

- Play White or Black.
- Select a time control or untimed game.
- Choose an engine strength preset.
- Pause, resign, or restart.
- Optional takeback for practice games.
- Save every completed game locally.
- Review the game afterward.
- Optional coaching prompts at selected moments.

Engine settings must be described as difficulty presets, not as an exact human rating. Stockfish's strength controls do not make a game equivalent to playing a human of a stated Elo.

---

# 5. The coaching system: non-negotiable quality requirements

This is the defining system of the application. It needs its own design, tests, and acceptance criteria.

## 5.1 Separate three kinds of information

The coaching system must keep these distinct:

**A. Engine evidence**

- Candidate moves.
- Search evaluations.
- Principal variations.
- Tactical refutations.
- Mate results.
- Search depth, nodes, and limits.

**B. Position facts**

- Material balance.
- Hanging or insufficiently defended pieces.
- King exposure.
- Pawn structure.
- Open files and weak squares.
- Available checks, captures, threats, and pawn breaks.
- Piece activity and coordination features.

**C. Educational interpretation**

- The concept being demonstrated.
- What the player likely overlooked.
- Why the consequence matters.
- What alternative plan or move is available.
- What the player should learn for future positions.

An engine score is not an educational interpretation. A detected feature is not automatically a weakness. The coach must connect the evidence to the position and explain why it matters here.

## 5.2 Explanation contract

For an instructive mistake or decision, the feedback should answer as many of these as are relevant:

1. **What changed?** Describe the concrete threat, weakness, or opportunity.
2. **What was overlooked?** Identify the relevant opponent resource or positional consequence.
3. **Why does it matter?** Explain the chess principle in this position.
4. **What could be done instead?** Show a sound alternative and a short, legal continuation.
5. **What should I remember?** State a reusable lesson.

A concise explanation is preferable to a long generic essay. The structure is a checklist for quality, not a requirement to print five headings after every move.

### Feedback that is forbidden

Do not show feedback such as:

> Bad move. You lost 0.9 pawns.

Do not treat a fixed centipawn threshold as a complete explanation. Do not call a move a blunder simply because the engine's preferred move was different. Do not describe a position as lost unless the analysis supports that claim.

### Example of acceptable feedback

> **You played:**  ...  
> **The problem:** Your move allows Black to occupy the open file with a rook. Your rook then has to defend passively, while the isolated pawn becomes a long-term target.  
> **What to consider:** Keep the rook active before spending a tempo on the other side of the board. Compare the resulting rook activity after the alternative move.  
> **Remember:** Before making a useful-looking developing move, check whether your opponent has an immediate improvement that changes the position more urgently.

The example above is illustrative. Actual feedback must be generated from the position being reviewed, not reused as a generic template.

## 5.3 Explanation confidence levels

Every generated explanation must have an internal confidence category:

- **Verified tactical:** the line and tactical conclusion are validated by legal move replay and sufficient engine analysis.
- **Strong engine-supported:** the engine consistently prefers a plan or move, and the explanation is supported by position features and concrete continuations.
- **Curated instructional:** the explanation comes from a reviewed lesson or authored exercise.
- **Tentative interpretation:** the strategic explanation is plausible but not strong enough to state as fact.

Tentative interpretations must use careful language such as "one idea is..." or "this may become a weakness...". Do not present them as forced conclusions.

If the system cannot produce a useful explanation, it should say that the position is complex or that the difference is difficult to explain confidently. It is better to provide no explanation than to invent one.

## 5.4 Multiple good moves

A position may have several moves that are practically and objectively reasonable.

The coaching system must distinguish:

- Clearly best or uniquely important move.
- Several moves with similar merits.
- Sound move that is not the engine's first choice.
- Playable move with a specific drawback.
- Serious tactical or strategic error.

For authored exercises, the content must define accepted alternatives. For arbitrary game analysis, engine similarity alone is not enough: the system must also consider whether the alternatives lead to comparable plans and whether the supposed distinction is stable under further analysis.

Never force one answer where the chess position does not justify it.

## 5.5 Progressive hints

Hints should reveal information gradually:

- **Hint 1 — Direction:** what kind of thing should the player inspect? For example, king safety, a loose defender, or a pawn break.
- **Hint 2 — Focus:** identify a relevant piece, square, file, or candidate response without giving away the move.
- **Hint 3 — Candidate:** suggest a move or concrete idea.
- **Solution:** show the full line and explanation.

Record how much help was used. Do not make the user feel punished for asking for help.

## 5.6 LLM policy

An LLM is optional and must not be the authority for chess correctness.

It may:

- Rewrite verified facts into natural, level-appropriate language.
- Choose which of several validated explanation points to emphasize.
- Ask a follow-up coaching question based on structured evidence.

It must not:

- Generate unverified legal move sequences.
- Decide move legality.
- Invent threats, tactics, or positional weaknesses.
- Decide on its own that a move is a blunder.
- Replace the engine or curated chess knowledge.

Any move sequence produced or modified by an LLM must be parsed and replayed through the chess rules layer. Any factual claim must map to structured evidence or reviewed content. The complete core experience must work without an LLM or network connection.

---

# 6. Game analysis pipeline

Do not classify moves by comparing two raw numbers and applying a single threshold. Use a staged analysis pipeline.

## 6.1 Import and replay

1. Parse the PGN.
2. Validate the initial position and every move.
3. Reconstruct the position before and after each ply.
4. Preserve move numbers, side to move, comments, and variations.
5. Mark invalid or unsupported game data instead of silently corrupting the game.

## 6.2 Find candidate critical moments

Candidate moments may include:

- A missed forced tactic or defensive resource.
- A move that permits a concrete tactical sequence.
- A major change in king safety.
- A missed opportunity to win or save material.
- An important pawn break or exchange decision.
- A large change in the availability of plans.
- A transition into a difficult or decisive endgame.
- A missed conversion or defensive resource.

Evaluation change can help identify candidate moments, but it must not be the sole selection mechanism.

## 6.3 Analyze fairly and consistently

- Use a recent, recorded engine build.
- Use consistent analysis settings when comparing moves.
- Record time, nodes or depth, engine version, and relevant options.
- Normalize all scores to the same player's perspective before comparing them.
- Treat mate scores and tablebase outcomes separately from ordinary centipawn scores.
- Re-analyze important positions with additional time before making strong claims.
- Do not compare shallow, unstable searches as if they were definitive.

Stockfish's own documentation notes that analysis quality depends on sufficient search and that MultiPV greater than one reduces the quality of the best line because search resources are divided. Therefore, use MultiPV for candidate discovery when useful, but verify important conclusions with focused searches, especially a single-PV search of the critical line. See the Stockfish FAQ: https://official-stockfish.github.io/docs/stockfish-wiki/Stockfish-FAQ.html

## 6.4 Compare the played move with alternatives

For each critical position:

1. Identify the played move.
2. Obtain the strongest verified alternative or alternatives.
3. Analyze the played continuation.
4. Determine the opponent's strongest relevant reply.
5. Identify the concrete difference between the resulting positions.
6. Check whether the difference is tactical, material, king-safety related, structural, or strategic.
7. Determine whether the move classification is stable enough to show.

Do not rely on the engine's single principal variation as a complete explanation. The coach needs to inspect the relevant branch and describe the actual consequence.

## 6.5 Move classification

Use classifications sparingly:

- **Excellent:** a particularly effective move, often finding an important resource or idea.
- **Good:** sound and appropriate for the position.
- **Inaccuracy:** misses a meaningful improvement or creates a manageable drawback.
- **Mistake:** creates a significant, demonstrable problem.
- **Blunder:** allows a decisive tactical or strategic consequence, such as a forced material loss, mate, or major conversion of the result.
- **Missed opportunity:** fails to take advantage of a concrete, important chance.

These labels are derived annotations, not raw Stockfish output. Stockfish provides evaluations and candidate moves; it does not itself provide move annotations such as blunder or brilliant. The application must implement and validate its own classification logic. Reference: https://official-stockfish.github.io/docs/stockfish-wiki/Stockfish-FAQ.html

If the evidence does not justify a label, do not show one. The interface may say "Worth reviewing" rather than exaggerating the mistake.

## 6.6 Prioritize instructional value

A post-game review should normally select only a few important moments.

Rank moments by:

- How clearly the player could learn from them.
- Whether the position demonstrates a reusable concept.
- Whether the player repeated a known weakness.
- Whether the move changed the practical character of the game.
- Whether the explanation can be supported by concrete evidence.

A large evaluation swing is not automatically more educational than a small but recurring positional misunderstanding.

---

# 7. Chess knowledge and content system

## 7.1 Why a knowledge base is required

Stockfish is a calculation engine, not a chess teacher. The Stockfish developer documentation explicitly says that it does not comment on its moves; applications must implement their own explanatory logic: https://official-stockfish.github.io/docs/stockfish-wiki/Developers.html

The app therefore needs a separate chess knowledge system.

## 7.2 Concept model

Each concept should have:

- Stable identifier and name.
- Plain-language definition.
- Prerequisite concepts.
- Related concepts.
- Common misconceptions.
- Position features that may indicate the concept.
- Examples and counterexamples.
- Typical plans and tactical motifs.
- Difficulty and curriculum placement.

Examples: weak square, outpost, isolated pawn, active rook, overloaded defender, intermediate move, prophylaxis, outside passed pawn.

The relationship between a feature and a concept must be contextual. An isolated pawn is a structural feature, not automatically a weakness; its value depends on piece activity, control, and tactical possibilities.

## 7.3 Exercise content format

Each authored exercise should contain:

- Exercise ID and version.
- Starting FEN.
- Side to move.
- Learning objective.
- Exercise type.
- Relevant concept IDs.
- Difficulty and prerequisites.
- Accepted moves or plans.
- Rejected candidates and their specific refutations, where applicable.
- One or more verified solution trees.
- Alternative acceptable continuations.
- Progressive hints.
- Explanation points tied to concrete position facts.
- Transfer exercise IDs.
- Source and licensing/provenance information.
- Author/reviewer status.

A solution should support branches, not just one hard-coded sequence. Every stored line must be legal from its parent position.

## 7.4 Content quality process

Lessons and exercises should be curated and reviewed. A content authoring workflow should validate:

- FEN validity.
- Legal move sequences.
- SAN/UCI notation.
- Correct side to move.
- Solution branches.
- Engine-supported claims.
- Accepted alternative moves.
- Consistency between the explanation and the actual variation.
- Rights and provenance of source positions.

The first release should prioritize a small, well-reviewed set of exercises over a huge imported puzzle database.

---

# 8. Personalization and measuring improvement

## 8.1 Skill dimensions

Track separate abilities rather than compressing chess strength into one invented score:

- Threat awareness.
- Tactical recognition.
- Calculation accuracy.
- Candidate-move quality.
- Position evaluation.
- Strategic planning.
- Defensive resource recognition.
- Pawn-structure understanding.
- Endgame technique.
- Opening-structure understanding.

## 8.2 Evidence model

A player's skill profile should be based on multiple kinds of evidence:

- Exercise accuracy.
- Quality of the selected candidate moves.
- Correctness of calculated opponent replies.
- Hint usage.
- Time spent, used carefully and never as the only quality measure.
- Performance on delayed reviews.
- Performance on unfamiliar transfer positions.
- Recurring patterns in the player's own games.

Do not declare a weakness after one mistake. Record evidence over time and track confidence in the diagnosis.

## 8.3 Mastery states

Use understandable states instead of pretending to know the player's exact skill:

- **Unseen:** not assessed yet.
- **Learning:** concept introduced, but performance is inconsistent.
- **Developing:** often recognizes the concept with some support.
- **Reliable:** performs well on varied exercises without much help.
- **Demonstrated in games:** the skill also appears in the player's own games.

A concept should only be considered reliable after repeated success, including delayed recall and transfer to different positions.

## 8.4 Adaptive recommendations

The recommendation system should:

1. Identify a possible weakness from repeated evidence.
2. Show why the app recommends training it.
3. Offer a relevant lesson or exercise set.
4. Test the concept with decreasing levels of help.
5. Re-test later with new positions.
6. Check whether the concept appears in real-game reviews.

Recommendations must be explainable. The player should be able to see why a session was suggested and dismiss it.

## 8.5 Spaced review

Schedule concepts and exercises for review based on correctness, difficulty, hint use, and elapsed time.

Do not simply repeat the exact same position until it is memorized. Mix:

- The original exercise for recall.
- A structurally similar position for pattern recognition.
- A different context that tests whether the player understands the principle rather than the visual pattern.

---

# 9. Chessboard and interaction requirements

The board is the main learning surface and must be dependable.

Requirements:

- Standard chess rules, including castling, en passant, promotion, repetition, and draw conditions.
- Tap-to-select and drag-and-drop moves.
- Legal destination highlighting.
- Last-move highlighting.
- Check indication.
- Promotion chooser.
- Board rotation.
- Coordinates.
- Multiple board and piece themes.
- Arrows and square highlights.
- Variation navigation and branching.
- Undo and redo.
- Accessibility labels and optional move announcements.
- Smooth operation on typical Android phone screen sizes.

The board must distinguish the live game position from analysis variations. Exploring a line must not accidentally modify the saved game.

---

# 10. Technical architecture

## 10.1 Technology choices

| Area | Choice |
|---|---|
| Language | Kotlin |
| UI | Jetpack Compose |
| Async and state | Coroutines and Flow |
| Persistence | Room |
| Preferences | DataStore |
| Dependency injection | Hilt, or constructor injection if the app remains small |
| Serialization | Kotlin Serialization |
| Background work | WorkManager for deferrable tasks, not live engine searches |
| Chess engine | Stockfish via UCI |
| Chess rules | Established rules library behind an app-owned interface |
| Tests | JUnit, property/perft tests, and Compose UI tests |

Avoid writing a custom chess rules engine. Correct handling of castling rights, en passant, repetition, promotions, and edge cases is too important to treat as incidental application code.

A candidate for evaluation is Chesslib: it advertises legal move generation, FEN/PGN support, perft testing, and an Apache 2.0 license. It must still pass an Android compatibility and correctness spike before adoption: https://github.com/bhlangonijr/chesslib

Wrap the selected library behind an app-owned `ChessPosition` / `ChessRules` boundary so the rest of the application does not depend on a third-party API.

## 10.2 Logical components

Start with clear package boundaries. Split into Gradle modules only when the boundaries have stabilized; do not create a module for every screen on day one.

Suggested logical components:

**Chess domain**

- Position and move abstractions.
- Rules adapter.
- FEN, PGN, SAN, and UCI handling.
- Game state and variation tree.

**Engine**

- UCI protocol client.
- Stockfish runtime adapter.
- Search lifecycle and cancellation.
- Engine options and analysis records.

**Analysis**

- Position comparison.
- Candidate-move analysis.
- Critical-moment detection.
- Move annotation and classification.
- Tactical and strategic feature extraction.

**Coaching**

- Evidence model.
- Explanation rules and templates.
- Knowledge-base lookup.
- Hint generation.
- Confidence handling and explanation validation.

**Training**

- Exercise runner.
- Lesson progression.
- Training sessions.
- Skill evidence and review scheduling.

**Data**

- Room entities and DAOs.
- Repositories.
- PGN import/export.
- Local content and migrations.

**Presentation**

- Home, Learn, Train, Analyze, Play, Progress, and Settings screens.
- Board components and reusable coaching UI.

## 10.3 Engine integration

Stockfish communicates through UCI. Implement a single engine service that owns the engine lifecycle and serializes commands.

Responsibilities:

- Initialize and verify the engine.
- Send UCI commands and parse output.
- Set positions using FEN and move history.
- Start, stop, and cancel searches.
- Expose structured analysis results through Kotlin flows or callbacks.
- Prevent stale results from updating a different position.
- Handle engine failure and restart safely.
- Enforce CPU, memory, and battery limits.

The Android packaging strategy needs an early technical prototype. Validate whether the selected build will run as a native executable in app-private storage or through a JNI/native wrapper on supported Android ABIs. Do not defer this decision until the rest of the application depends on it.

Engine work must never block the UI thread. Stop or reduce analysis when the user leaves a screen, changes position, or the app enters a constrained lifecycle state.

## 10.4 Analysis records

Persist enough metadata to reproduce and interpret an analysis:

- Engine name and exact version/build.
- Network file/version where applicable.
- Position FEN and move history.
- Side to move and score perspective.
- Search limit (time, nodes, or depth).
- Depth, nodes, and MultiPV setting.
- Candidate moves and principal variations.
- Analysis timestamp.
- Device/search profile where useful.

Do not treat evaluations from different engine versions or materially different search settings as directly interchangeable without re-analysis.

## 10.5 Suggested packages

```text
app/
  navigation/
  di/
  ui/

core/
  chess/
  engine/
  analysis/
  coaching/
  training/
  content/

data/
  local/
  repository/

feature/
  home/
  learn/
  train/
  analyze/
  play/
  progress/
  settings/
```

This is a logical layout, not a mandate to create many Gradle modules immediately.

---

# 11. Local data model

The exact Room schema may change during implementation, but it must represent the following concepts.

## UserProfile

- ID.
- Creation date.
- Board orientation and visual preferences.
- Preferred training duration and guidance level.

## Game

- ID.
- White and Black player names.
- Result and termination.
- Date and time control, when known.
- PGN headers and move text.
- Source (played in app, imported, or manually created).

## PositionRecord

- ID.
- Game ID or exercise ID.
- Ply index.
- FEN.
- Position hash.
- Side to move.

## EngineAnalysis

- ID.
- Position ID.
- Engine/build metadata.
- Search configuration.
- Candidate lines and evaluation records.
- Completion state and timestamp.

## MoveReview

- ID.
- Game ID and ply.
- Played move.
- Optional classification.
- Verified alternative moves.
- Evidence references.
- Explanation reference.
- Instructional priority.

## ChessConcept

- Stable ID.
- Name and definition.
- Category.
- Prerequisites and related concepts.
- Content version.

## Lesson

- ID.
- Title and objective.
- Ordered lesson sections.
- Prerequisites.
- Related concepts.
- Content version.

## Exercise

- ID.
- Starting FEN.
- Exercise type.
- Objective and concept IDs.
- Accepted solution tree.
- Alternative lines.
- Hint sequence.
- Provenance and review status.

## TrainingAttempt

- ID.
- Exercise ID.
- Start and completion timestamps.
- Player moves and variations.
- Selected candidate moves.
- Answer/reason selections, if used.
- Hints used.
- Outcome and feedback.

## ConceptEvidence

- ID.
- Concept ID.
- Evidence source (lesson, exercise, transfer test, or game review).
- Result and support level.
- Timestamp.

## UserConceptProgress

- Concept ID.
- Current mastery state.
- Evidence count and confidence.
- Last practiced time.
- Next review time.

## Variation

- ID.
- Parent game or analysis node.
- Parent variation ID, if any.
- Starting ply/FEN.
- Move sequence.
- Comments and annotations.

Use stable identifiers and version lesson/exercise content so that saved attempts remain interpretable after content updates.

---

# 12. Offline, privacy, and licensing

## 12.1 Offline requirements

The following must work offline:

- Chessboard and legal moves.
- Lessons already installed with the app.
- Training exercises.
- Stockfish analysis and engine games.
- PGN import/export.
- Saved games and variations.
- Progress tracking.
- Rule-based explanations and curated coaching content.

No login or cloud service is required for the first release.

## 12.2 Privacy

Games, PGNs, and training history should remain on the device by default. If a future optional cloud or LLM feature uploads positions or PGNs, clearly explain what leaves the device and obtain explicit consent.

## 12.3 Licensing

Stockfish is distributed under GPLv3. If it is bundled or distributed with the application, the release process must comply with the applicable license requirements, including providing the license and corresponding source for the exact distributed binary. Review the upstream terms carefully before choosing the app's distribution and licensing model: https://official-stockfish.github.io/docs/stockfish-wiki/Developers.html

Review the licenses and provenance of engine network files, chess libraries, fonts, board themes, and training-position sources separately. Do not assume that the engine's license covers every bundled asset or dataset.

---

# 13. Quality and testing requirements

## 13.1 Chess correctness

- Run perft tests against known positions and expected node counts.
- Test FEN round trips.
- Test PGN parsing and export.
- Test castling rights, en passant, promotion, repetition, checkmate, stalemate, and draw rules.
- Test legal move validation on curated edge cases.
- Ensure analysis variations cannot corrupt the main game state.

## 13.2 Engine correctness

- Test UCI startup and readiness.
- Test position synchronization.
- Test search completion and cancellation.
- Test multi-line output parsing.
- Test MultiPV parsing and score perspective.
- Test mate scores.
- Test engine crashes, timeouts, and restart behavior.
- Verify that stale search output cannot overwrite a newer position.

## 13.3 Coaching correctness

Every explanation test should verify:

- The cited move is legal.
- The displayed variation is legal from the stated position.
- The described threat exists in the position.
- The explanation refers to the correct side and pieces.
- A tactical conclusion is supported by the verified line.
- Alternative sound moves are not falsely rejected.
- Uncertain strategic conclusions are qualified.
- The feedback tells the player something more useful than an evaluation number.

Maintain a regression set of positions with reviewed explanations. Any change to analysis or coaching logic must run against this set.

## 13.4 Training correctness

- Exercise completion and partial credit.
- Multiple accepted answers.
- Branching solution trees.
- Hint progression.
- Save/resume behavior.
- Delayed reviews.
- Transfer exercises.
- Progress recalculation after content updates.

## 13.5 Product quality

- No engine computation on the main thread.
- No unexplained long-running searches.
- No accidental battery drain from background analysis.
- Clear loading and cancellation states.
- Crash-safe game and analysis persistence.
- TalkBack labels for board controls and move navigation.
- Usable board at common phone sizes and font scales.

---

# 14. Release plan

The roadmap should be organized around delivering a complete coaching loop, not checking off every chess feature.

## Phase 0 — Technical validation

Build small prototypes to answer high-risk questions:

1. Validate a chess rules library on Android, including legal moves, FEN, PGN, and perft tests.
2. Build and run Stockfish on target Android ABIs.
3. Validate UCI communication, cancellation, and resource limits.
4. Verify license and source-distribution requirements.
5. Prototype the chessboard and variation model.

**Exit criteria:** The app can load a FEN, display a legal board, make and undo legal moves, parse a PGN, and obtain a Stockfish result on a real Android device.

## Phase 1 — The first complete coaching loop

Build one polished training experience:

- Curated position.
- Contextual questions.
- Candidate-move selection.
- Variation entry.
- Progressive hints.
- Evidence-backed explanation.
- Transfer position.
- Saved attempt and concept evidence.

**Exit criteria:** A player can complete an exercise and understand the reason behind the answer without seeing a raw evaluation as the explanation.

## Phase 2 — Instructive game review

Build:

- PGN import.
- Move navigation and variation board.
- Engine analysis records.
- Critical-moment detection.
- Tactical and forcing-line explanations.
- Concise post-game report.

Begin with high-confidence tactical and concrete mistakes. Do not attempt to explain every subtle positional decision yet.

**Exit criteria:** Importing a real game produces a small set of accurate, useful, verified review moments.

## Phase 3 — Curriculum and personalization

Build:

- Concept graph.
- Structured lessons.
- More exercise types.
- Skill evidence.
- Mastery states.
- Delayed review scheduling.
- Explainable recommendations.

**Exit criteria:** The app can identify an evidenced training priority and show improvement on new positions over time.

## Phase 4 — Playing and broader chess study

Build:

- Complete engine games.
- Coached game mode.
- Endgame practice.
- Opening structure lessons.
- Advanced positional exercises.
- Optional opening explorer, subject to dataset licensing and quality.

**Exit criteria:** Playing games and studying openings/endgames feed into the same training and review system.

---

# 15. First-release scope

The first public or personal-use release should focus on a narrow but complete experience:

**Must have**

- Reliable legal chessboard and game state.
- FEN and PGN support.
- Stockfish integration.
- Curated guided training positions.
- Candidate-move and calculation exercises.
- Progressive hints.
- Explanations grounded in actual variations and reviewed chess concepts.
- A small amount of tactical, defensive, and positional content.
- PGN game review with a few high-confidence instructive moments.
- Local progress and review history.
- Offline operation.

**Can wait**

- Online accounts and synchronization.
- Social play.
- Opening repertoire management.
- Huge third-party puzzle datasets.
- LLM-generated explanations.
- Cloud analysis.
- Advanced ratings and leaderboards.
- Chess variants.

A smaller product with reliable teaching is better than a large product that confidently gives poor advice.

---

# 16. Definition of success

The product succeeds when users can demonstrate improvement on unfamiliar positions and in their own games.

Measure:

- Better recognition of opponent threats.
- More accurate calculation of forcing lines.
- Better candidate-move selection.
- More coherent positional plans.
- Fewer repeated instances of the same identified mistake.
- Better performance on delayed and transfer exercises.
- Ability to explain why a move or plan works.

Do not use raw puzzle count, number of games, time in app, or engine accuracy as the primary measure of learning.

## Final acceptance test

Take a real game from the user. Find a meaningful mistake. The application must:

1. Show the position before the move.
2. Ask what the player was trying to achieve or what they considered.
3. Identify the concrete feature or opponent resource they missed.
4. Show a legal, verified continuation demonstrating the consequence.
5. Explain the relevant chess concept in plain language.
6. Show a better alternative when one exists, without claiming it is the only acceptable move when it is not.
7. Present a new position that tests the same idea.
8. Record whether the player later recognizes that idea without help.

If the app cannot do this reliably, it has not yet delivered its central feature.

---

# 17. Technical references

- Stockfish developer integration guidance and licensing: https://official-stockfish.github.io/docs/stockfish-wiki/Developers.html
- Stockfish FAQ, evaluation interpretation, MultiPV, and move annotation limitations: https://official-stockfish.github.io/docs/stockfish-wiki/Stockfish-FAQ.html
- Chesslib repository, capabilities, and Apache 2.0 license: https://github.com/bhlangonijr/chesslib

These references are starting points, not substitutes for checking the exact dependency version, build, and license used in the application.
