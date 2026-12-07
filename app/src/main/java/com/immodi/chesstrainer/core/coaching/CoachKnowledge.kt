package com.immodi.chesstrainer.core.coaching

data class KnowledgeConcept(
    val id: String,
    val name: String,
    val principle: String,
    val remember: String,
    val misconception: String? = null
)

/**
 * Curated, reviewed chess knowledge. These are principles, not engine output.
 * Content lessons can add more detail, but every generated explanation can
 * fall back to this reviewed baseline when the position matches a concept.
 */
object CoachKnowledge {
    private val concepts = listOf(
        KnowledgeConcept(
            "hanging-piece",
            "Loose piece",
            "A piece that is attacked and insufficiently defended can be taken or used to win material. Before choosing a move, check every undefended piece, including your own.",
            "Scan for loose pieces before and after every candidate move."
        ),
        KnowledgeConcept(
            "threat-awareness",
            "Opponent threats",
            "Most practical mistakes come from answering your own idea while ignoring the opponent's immediate threat. Identify the opponent's most forcing reply before committing.",
            "Ask: what is my opponent threatening right now?"
        ),
        KnowledgeConcept(
            "checks-captures-threats",
            "Checks, captures, threats",
            "Forcing moves narrow the opponent's choices. Calculate checks, captures, and direct threats first, then compare the quiet alternatives.",
            "Look at checks, captures, and threats in that order."
        ),
        KnowledgeConcept(
            "forcing-moves",
            "Forcing moves",
            "A forcing move limits the opponent's replies. Forcing lines are easier to calculate accurately and often decide tactical positions.",
            "When the position is sharp, calculate the forcing moves first."
        ),
        KnowledgeConcept(
            "king-safety",
            "King safety",
            "King safety is about the interaction of pawn cover, open lines, attacking pieces, and the defender's ability to bring help. A king is not safe merely because it has not been checked yet.",
            "Count attackers and defenders around the king, not just the pawn shield."
        ),
        KnowledgeConcept(
            "pawn-shield",
            "Pawn shield",
            "Pawns in front of the king reduce checks and restrict attacking pieces. Moving them can create permanent weaknesses, especially on open files.",
            "Every pawn move near your king changes its long-term safety."
        ),
        KnowledgeConcept(
            "back-rank-weakness",
            "Back-rank weakness",
            "A king confined to its back rank can be mated by a rook or queen, especially when the pawn shield has no escape square.",
            "Give your king an escape square before the position becomes tactical."
        ),
        KnowledgeConcept(
            "open-file",
            "Open file",
            "Rooks are strongest on open and semi-open files. Occupying an open file can be more valuable than a routine developing move.",
            "Put rooks where they can see through the position."
        ),
        KnowledgeConcept(
            "rook-activity",
            "Rook activity",
            "A passive rook defends and waits; an active rook creates threats and contests entry squares. Rook activity is often the difference in equal-looking endings.",
            "Compare rook activity before trading or defending passively."
        ),
        KnowledgeConcept(
            "isolated-pawn",
            "Isolated pawn",
            "An isolated pawn has no friendly pawns on adjacent files. It can be a strength when it supports activity, or a target when it cannot advance.",
            "An isolated pawn is a feature, not automatically a weakness."
        ),
        KnowledgeConcept(
            "doubled-pawns",
            "Doubled pawns",
            "Doubled pawns reduce pawn mobility and can leave weak squares, but they may also open files or support a strong center.",
            "Judge doubled pawns by the resulting squares and files, not by the label."
        ),
        KnowledgeConcept(
            "passed-pawn",
            "Passed pawn",
            "A passed pawn has no enemy pawns ahead on its file or adjacent files. Its value grows as it advances and as pieces are traded.",
            "Push passed pawns when the king and pieces can support them."
        ),
        KnowledgeConcept(
            "pawn-structure",
            "Pawn structure",
            "Pawn structure determines the permanent features of a position: open files, weak squares, space, and long-term targets. Piece play should respect it.",
            "Ask what the pawn structure allows each side to do."
        ),
        KnowledgeConcept(
            "outpost",
            "Outpost",
            "An outpost is a square protected by your pawn that an enemy pawn cannot easily challenge. A knight there can dominate the position.",
            "A knight needs a secure square more than a temporary attack."
        ),
        KnowledgeConcept(
            "knight-outpost",
            "Knight outpost",
            "Knights are strongest on protected squares in the opponent's half where no enemy pawn can dislodge them.",
            "Find the square where your knight cannot be kicked away."
        ),
        KnowledgeConcept(
            "weak-square",
            "Weak square",
            "A weak square is one that cannot be defended by a pawn. Pieces, especially knights, can use it as a permanent home.",
            "Weak squares matter most when a piece can occupy them."
        ),
        KnowledgeConcept(
            "development",
            "Development",
            "In the opening, bring minor pieces into play, contest the center, and make the king safe. Repeated pawn moves or queen sorties can fall behind in development.",
            "Count how many pieces are still on their starting squares."
        ),
        KnowledgeConcept(
            "piece-activity",
            "Piece activity",
            "A position is not only material and pawns. The side with more active pieces can create threats faster, even with a small material deficit.",
            "Improve your least active piece before starting a new plan."
        ),
        KnowledgeConcept(
            "central-control",
            "Central control",
            "Pieces and pawns that control the central squares can switch between wings and restrict the opponent's pieces.",
            "Control the center with pieces and pawns that can stay there."
        ),
        KnowledgeConcept(
            "space",
            "Space",
            "More space gives pieces more squares and makes it harder for the opponent to coordinate. Overextension can turn space into a target.",
            "Use space to improve pieces, not to attack prematurely."
        ),
        KnowledgeConcept(
            "material-imbalance",
            "Material imbalance",
            "Material counts are evidence, not the whole evaluation. Activity, king safety, and pawn structure can outweigh a small material difference.",
            "Compare what the pieces can do, not only how many points each side has."
        ),
        KnowledgeConcept(
            "tactical-awareness",
            "Tactical awareness",
            "Tactics arise from undefended pieces, exposed kings, alignment, and overloaded defenders. Recognizing the underlying condition is more useful than memorizing the motif name.",
            "Before calculating a tactic, identify the loose piece or exposed king that makes it work."
        ),
        KnowledgeConcept(
            "pin",
            "Pin",
            "A pinned piece cannot move without exposing a more valuable piece. Pins are strongest when the pinned piece is also attacked.",
            "Look for aligned pieces on a line and attack the pinned piece."
        ),
        KnowledgeConcept(
            "fork",
            "Fork",
            "A fork attacks two or more targets at once. Knights fork best from protected squares; pawns and queens can fork too.",
            "Find the square from which one move attacks two valuable pieces."
        ),
        KnowledgeConcept(
            "skewer",
            "Skewer",
            "A skewer attacks a valuable piece so it must move, exposing a less valuable piece behind it. It is the reverse of a pin.",
            "Look through a valuable piece to the piece behind it."
        ),
        KnowledgeConcept(
            "discovered-attack",
            "Discovered attack",
            "Moving one piece can uncover an attack from another. Discovered checks are especially forcing because the opponent must answer the check.",
            "Check whether moving a piece opens a line for your rook, bishop, or queen."
        ),
        KnowledgeConcept(
            "removal-of-defender",
            "Removal of the defender",
            "A tactic often works only after the key defender is eliminated, deflected, or overloaded. Identify the defender before calculating the combination.",
            "Ask which piece is holding the position together."
        ),
        KnowledgeConcept(
            "overloaded-defender",
            "Overloaded defender",
            "A piece with too many defensive jobs can be distracted. Attack one duty so it cannot perform another.",
            "Find a defender that is guarding two things at once."
        ),
        KnowledgeConcept(
            "intermediate-move",
            "Intermediate move",
            "An in-between check, capture, or threat can be stronger than recapturing immediately. Zwischenzugs change the order of forcing moves.",
            "Before recapturing, check whether you have a more forcing move."
        ),
        KnowledgeConcept(
            "mating-pattern",
            "Mating pattern",
            "Mating patterns combine restricted king squares, checking pieces, and the opponent's inability to interpose or capture. Learn the pattern, then verify the concrete squares.",
            "For every check, list the king's escapes, blocks, and captures."
        ),
        KnowledgeConcept(
            "candidate-moves",
            "Candidate moves",
            "Strong calculation starts with a small set of plausible candidates, not with the first move that comes to mind. Compare candidates by the opponent's best reply.",
            "Write down two or three candidates before calculating deeply."
        ),
        KnowledgeConcept(
            "calculation",
            "Calculation",
            "Calculate forcing lines to a quiet position, and always include the opponent's strongest reply. One-sided calculation is a common source of blunders.",
            "After every move in your line, ask what the opponent would play if they were trying to refute it."
        ),
        KnowledgeConcept(
            "opponent-reply",
            "Opponent's best reply",
            "A line is only as good as the opponent's best answer to it. Checking the opponent's most forcing resource prevents most tactical oversights.",
            "Assume the opponent will find the move that hurts you most."
        ),
        KnowledgeConcept(
            "active-defense",
            "Active defense",
            "Passive defense gives the attacker time. Active defense creates counter-threats, trades attackers, or changes the structure so the attack loses force.",
            "When defending, look for the move that creates your own threat."
        ),
        KnowledgeConcept(
            "prophylaxis",
            "Prophylaxis",
            "A prophylactic move prevents the opponent's plan before it starts. It is often quiet, but it can be the most useful move in the position.",
            "Ask what your opponent wants to do next, then consider stopping it."
        ),
        KnowledgeConcept(
            "counterplay",
            "Counterplay",
            "Counterplay means creating your own threats rather than only answering the opponent's. It can be more practical than defending passively.",
            "Look for the resource that changes the question your opponent must answer."
        ),
        KnowledgeConcept(
            "pawn-break",
            "Pawn break",
            "A pawn break challenges the opponent's structure and opens lines for pieces. The timing matters more than the break itself.",
            "Prepare a pawn break when your pieces are ready to use the opened lines."
        ),
        KnowledgeConcept(
            "good-bishop",
            "Good bishop",
            "A bishop is good when its pawns are on the opposite color and its diagonals are open. A bad bishop is restricted by its own pawns.",
            "Put pawns on the opposite color from your bishop."
        ),
        KnowledgeConcept(
            "worst-piece",
            "Improve the worst piece",
            "The fastest way to improve a position is often to find the least active piece and give it a better square or role.",
            "When there is no forcing move, improve your worst-placed piece."
        ),
        KnowledgeConcept(
            "exchange-decision",
            "Exchange decision",
            "Every trade changes the remaining pieces, pawn structure, and defending/attacking balance. Trade to improve your remaining pieces or relieve pressure, not by habit.",
            "Ask which pieces will be left and which side benefits from that."
        ),
        KnowledgeConcept(
            "endgame-technique",
            "Endgame technique",
            "Endgames reward precise king activity, pawn timing, and zugzwang. Calculate the king race and the pawn race concretely.",
            "Activate the king before pushing pawns in most endings."
        ),
        KnowledgeConcept(
            "opposition",
            "Opposition",
            "In king and pawn endings, opposition means the kings face each other with one square between them and the side to move must give way.",
            "Count the squares and use opposition to win key squares."
        ),
        KnowledgeConcept(
            "key-squares",
            "Key squares",
            "Key squares are the squares a pawn must reach for the king to escort it to promotion. Occupying them with the king is often the winning idea.",
            "Know the key squares before trading into a pawn ending."
        ),
        KnowledgeConcept(
            "lucena",
            "Lucena position",
            "The Lucena position is a winning rook-and-pawn ending where the king is cut off. The stronger side builds a bridge with the rook to shelter the king.",
            "Learn the bridge-building technique rather than memorizing moves."
        ),
        KnowledgeConcept(
            "philidor",
            "Philidor position",
            "The Philidor position is a drawing rook-and-pawn setup where the defending rook controls the third rank and then checks from behind.",
            "Defend rook endings actively from behind the passed pawn."
        ),
        KnowledgeConcept(
            "opening-structure",
            "Opening structure",
            "Openings are best understood through the pawn structure and the plans it creates, not through memorized move order alone.",
            "After the opening, identify the structure and the pawn breaks."
        ),
        KnowledgeConcept(
            "simplify",
            "Simplification",
            "Trading pieces can be good or bad. Simplify when ahead in material or when the remaining position is easier to convert; avoid it when you need activity.",
            "Ask who benefits from fewer pieces."
        )
    ).associateBy { it.id }

    fun concept(id: String): KnowledgeConcept? = concepts[id]

    fun all(): List<KnowledgeConcept> = concepts.values.toList()

    fun forIds(ids: List<String>): List<KnowledgeConcept> = ids.mapNotNull { concepts[it] }

    fun primaryConcept(ids: List<String>): KnowledgeConcept? =
        ids.firstNotNullOfOrNull { concepts[it] }
}
