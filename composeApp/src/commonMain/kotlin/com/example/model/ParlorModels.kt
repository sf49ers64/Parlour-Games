package com.example.model

import com.example.resources.Res
import com.example.resources.img_game_backgammon
import com.example.resources.img_game_checkers
import com.example.resources.img_game_chess
import com.example.resources.img_game_four_in_a_row
import com.example.resources.img_game_reversi
import com.example.resources.img_game_yacht_dice
import com.example.resources.img_rival_captain_1797222828736
import com.example.resources.img_rival_duchess_1797222828540
import com.example.resources.img_rival_professor_1797222827787
import org.jetbrains.compose.resources.DrawableResource

enum class BoardGameType(
    val id: String,
    val title: String,
    val subtitle: String,
    val tagline: String,
    val category: String,
    val estimatedMinutes: String,
    val boardDescriptor: String,
    val thumbnailRes: DrawableResource
) {
    CHECKERS(
        id = "checkers",
        title = "Checkers",
        subtitle = "American Draughts",
        tagline = "Mandatory leaps, multi-jumps & gilded kings",
        category = "Classic Capture",
        estimatedMinutes = "5–10 min",
        boardDescriptor = "8×8 Walnut & Maple",
        thumbnailRes = Res.drawable.img_game_checkers
    ),
    REVERSI(
        id = "reversi",
        title = "Reversi",
        subtitle = "Classic Othello",
        tagline = "Outflank discs and seize the four corners",
        category = "Territory Flip",
        estimatedMinutes = "5–8 min",
        boardDescriptor = "8×8 Baize Felt",
        thumbnailRes = Res.drawable.img_game_reversi
    ),
    FOUR_IN_A_ROW(
        id = "four_in_a_row",
        title = "Four in a Row",
        subtitle = "Captain's Drop",
        tagline = "Drop crimson & gold discs in vertical tactics",
        category = "Quick Strategy",
        estimatedMinutes = "3–5 min",
        boardDescriptor = "7×6 Upright Frame",
        thumbnailRes = Res.drawable.img_game_four_in_a_row
    ),
    BACKGAMMON(
        id = "backgammon",
        title = "Backgammon",
        subtitle = "Royal Tables",
        tagline = "Roll dice, hit blots, build primes & bear off all 15 checkers",
        category = "Classic Race",
        estimatedMinutes = "8–15 min",
        boardDescriptor = "24-Point Case",
        thumbnailRes = Res.drawable.img_game_backgammon
    ),
    YAHTZEE(
        id = "yahtzee",
        title = "Yacht Dice",
        subtitle = "Classic 5-Dice",
        tagline = "Roll five ivory dice for straights, full houses & 50-pt Yachts",
        category = "Dice Parlour",
        estimatedMinutes = "5–10 min",
        boardDescriptor = "5 Dice · 13 Rounds",
        thumbnailRes = Res.drawable.img_game_yacht_dice
    ),
    CHESS(
        id = "chess",
        title = "Classic Chess",
        subtitle = "Royal Parlour Chess",
        tagline = "Full castling, en passant, promotions & checkmate",
        category = "Grand Strategy",
        estimatedMinutes = "10–20 min",
        boardDescriptor = "8×8 Staunton Board",
        thumbnailRes = Res.drawable.img_game_chess
    )
}

enum class Difficulty(val label: String, val depthLabel: String) {
    NOVICE("Novice", "Relaxed & forgiving"),
    CLUB("Club", "Sharp parlour regular"),
    MASTER("Master", "Deep tactical lookahead")
}

enum class PlayMode(val label: String) {
    VS_RIVAL("vs. Rival"),
    PASS_AND_PLAY("Pass & Play")
}

enum class RivalId(
    val id: String,
    val displayName: String,
    val title: String,
    val signatureGame: BoardGameType,
    val defaultDifficulty: Difficulty,
    val bio: String,
    val portraitRes: DrawableResource,
    val greetings: List<String>,
    val playerGoodMoveQuips: List<String>,
    val rivalGoodMoveQuips: List<String>,
    val thinkingQuips: List<String>,
    val hintQuips: List<String>,
    val rivalWinQuips: List<String>,
    val playerWinQuips: List<String>,
    val drawQuips: List<String>
) {
    CAPTAIN(
        id = "captain",
        displayName = "Capt. Redbeard",
        title = "Jovial Sea Dog",
        signatureGame = BoardGameType.FOUR_IN_A_ROW,
        defaultDifficulty = Difficulty.NOVICE,
        bio = "A hearty retired navigator who learned every parlour game by lantern light across the seven seas.",
        portraitRes = Res.drawable.img_rival_captain_1797222828736,
        greetings = listOf(
            "Ahoy! Pull up a chair and let's see your sea legs!",
            "Steady as she goes—first move is yours, friend!",
            "Nothing beats a warm lantern and a fair tabletop duel."
        ),
        playerGoodMoveQuips = listOf(
            "Blimey! A fine maneuver across my bow!",
            "Ha! You've got a sharp eye on that board!",
            "Well played, matey—that shook my timbers!"
        ),
        rivalGoodMoveQuips = listOf(
            "Har! Full steam ahead with this one!",
            "Charted that course three turns ago!",
            "Watch the starboard flank—here comes a broadside!"
        ),
        thinkingQuips = listOf(
            "Consulting the compass...",
            "Scanning the horizon...",
            "Let's see which way the wind blows..."
        ),
        hintQuips = listOf(
            "Need a lighthouse beacon? Try steering right there!",
            "I'd drop anchor on that highlighted spot, matey."
        ),
        rivalWinQuips = listOf(
            "Victory! Drinks are on the house—care for a rematch?",
            "Smooth sailing to the finish! Shall we set the board again?"
        ),
        playerWinQuips = listOf(
            "You sank my strategy fair and square! Tip of the cap!",
            "Splendidly sailed! You've outfoxed an old sea captain!"
        ),
        drawQuips = listOf(
            "Dead calm! A fair draw across the table.",
            "Honors even, friend! Another round to break the tie?"
        )
    ),
    DUCHESS(
        id = "duchess",
        displayName = "Lady Evelyn",
        title = "Parlour Tactician",
        signatureGame = BoardGameType.REVERSI,
        defaultDifficulty = Difficulty.CLUB,
        bio = "Undefeated three winters running at the Grand Drawing Room. Sharp wit, sharper traps.",
        portraitRes = Res.drawable.img_rival_duchess_1797222828540,
        greetings = listOf(
            "Delightful—I do hope you've brought your finest tactics.",
            "The tea is poured and the board is set. After you.",
            "Let us see if you can outmaneuver me this evening."
        ),
        playerGoodMoveQuips = listOf(
            "Oh, how clever! I nearly overlooked that line.",
            "Bravo—an unexpectedly bold stroke!",
            "Impressive poise. Now I must pay proper attention."
        ),
        rivalGoodMoveQuips = listOf(
            "A rather tidy reply, wouldn't you agree?",
            "Everything falls neatly into place.",
            "Mind the corners—they rarely forgive carelessness."
        ),
        thinkingQuips = listOf(
            "Weighing the subtleties...",
            "Considering an elegant counter...",
            "One moment, darling..."
        ),
        hintQuips = listOf(
            "If I were in your shoes, I'd look closely at that square.",
            "A small parlour courtesy—try that line."
        ),
        rivalWinQuips = listOf(
            "Check and elegance! Care to try your luck once more?",
            "A lovely match. The parlour trophy stays on my mantel."
        ),
        playerWinQuips = listOf(
            "Well! Color me thoroughly outplayed. Magnificently done!",
            "A brilliant triumph—you've earned my utmost respect."
        ),
        drawQuips = listOf(
            "A poised stalemate. Equally matched minds!",
            "Neither of us gave an inch—how thrilling!"
        )
    ),
    PROFESSOR(
        id = "professor",
        displayName = "Prof. Barnaby",
        title = "Grandmaster Scholar",
        signatureGame = BoardGameType.CHESS,
        defaultDifficulty = Difficulty.MASTER,
        bio = "Author of seven volumes on classical endgames. Speaks gently, calculates mercilessly.",
        portraitRes = Res.drawable.img_rival_professor_1797222827787,
        greetings = listOf(
            "Splendid! Nothing sharpens the mind like a classic tabletop match.",
            "Adjusting my spectacles—do show me an intriguing opening!",
            "Every classic game is a conversation in pure logic. Your move."
        ),
        playerGoodMoveQuips = listOf(
            "Fascinating! Straight out of the 1894 Vienna treatise!",
            "Aha! A textbook tactical flourish—well spotted!",
            "My word, that complicates my calculations delightfully!"
        ),
        rivalGoodMoveQuips = listOf(
            "Observe how geometry governs the center.",
            "A quiet move, yet it carries considerable weight.",
            "Just as theory suggests—your reply should be instructive."
        ),
        thinkingQuips = listOf(
            "Calculating variations...",
            "Stroking my mustache in thought...",
            "Examining the endgame implications..."
        ),
        hintQuips = listOf(
            "A scholar's tip: examine the glowing move carefully.",
            "Consider this candidate move—it strengthens your position."
        ),
        rivalWinQuips = listOf(
            "A most illuminating study! Shall we analyze another game?",
            "The classics reward patience. Care for a swift rematch?"
        ),
        playerWinQuips = listOf(
            "Extraordinary! I must write that combination in my notebook!",
            "Masterfully played! The student has surpassed the professor!"
        ),
        drawQuips = listOf(
            "Perfect equilibrium—an academic draw!",
            "Neither side could tip the balance. Bravo!"
        )
    );

    companion object {
        fun fromId(id: String): RivalId = entries.find { it.id == id } ?: DUCHESS
    }
}

enum class MatchOutcome {
    ONGOING,
    PLAYER_ONE_WIN,
    PLAYER_TWO_WIN,
    DRAW
}

data class SessionTally(
    val wins: Int = 0,
    val draws: Int = 0,
    val losses: Int = 0
) {
    val played: Int get() = wins + draws + losses
}

data class RuleSection(
    val heading: String,
    val body: String
)

data class GameRulebook(
    val game: BoardGameType,
    val objective: String,
    val sections: List<RuleSection>,
    val parlorTip: String
)

object ParlorRulebooks {
    fun forGame(game: BoardGameType): GameRulebook = when (game) {
        BoardGameType.CHECKERS -> GameRulebook(
            game = game,
            objective = "Capture all of your opponent's checkers or leave them with no legal moves.",
            sections = listOf(
                RuleSection("Movement", "Regular pieces move diagonally forward one dark square at a time. Kings can move diagonally both forward and backward."),
                RuleSection("Mandatory Jumps", "If a diagonal jump over an opposing piece to an empty landing square is available, you must take a jump. Multi-jump chains continue automatically until no further jumps remain. Prefer a looser game? Turn off \"Checkers: Must Jump\" in Table settings to make jumps optional; a jump already under way must still be finished."),
                RuleSection("Crowning Kings", "Reach the far back row to crown your checker with a golden crest, unlocking backward movement and captures.")
            ),
            parlorTip = "Keep your back row guarded early—those 'home guards' prevent your opponent from crowning easy Kings."
        )
        BoardGameType.REVERSI -> GameRulebook(
            game = game,
            objective = "Finish the match with more discs of your color facing up than your opponent.",
            sections = listOf(
                RuleSection("Outflanking", "Place a disc so that it brackets one or more straight lines (horizontal, vertical, or diagonal) of opponent discs against another of your own discs. Every bracketed disc flips to your color."),
                RuleSection("Passing", "If you have no valid flanking move, your turn automatically passes back. The game ends when the board fills or neither side can move."),
                RuleSection("Live Preview", "Glowing markers show every legal move, with numbers indicating how many discs will flip.")
            ),
            parlorTip = "Corners can never be flipped! Avoid playing on the squares diagonally adjacent to an empty corner unless you must."
        )
        BoardGameType.FOUR_IN_A_ROW -> GameRulebook(
            game = game,
            objective = "Be the first player to align four of your discs horizontally, vertically, or diagonally.",
            sections = listOf(
                RuleSection("Dropping Discs", "Tap any open column to drop your disc to the lowest available slot in that column."),
                RuleSection("Threats & Forks", "Watch for diagonals and double-threats where two winning spots open at once."),
                RuleSection("Draws", "If all 42 slots fill with no line of four, the match ends in a draw.")
            ),
            parlorTip = "Controlling the center column gives you the most horizontal and diagonal winning lines."
        )
        BoardGameType.BACKGAMMON -> GameRulebook(
            game = game,
            objective = "Race all 15 of your checkers into your home board and bear them all off before your opponent.",
            sections = listOf(
                RuleSection("Rolling & Direction", "Roll two dice each turn (doubles grant four moves!). Ivory moves counter-clockwise from Point 24 down to your bottom-right Home Board (Points 6–1). Obsidian moves clockwise from Point 1 up to the top-right Home Board (Points 19–24)."),
                RuleSection("Hitting Blots & The Bar", "A point held by two or more opposing checkers is blocked. Landing on a single exposed checker (a blot) hits it onto the central Bar—checkers on the Bar must re-enter before any other piece can move."),
                RuleSection("Bearing Off", "Once all 15 of your checkers are inside your 6-point Home Board, roll to bear them off into the tray. If a die exceeds your highest occupied point, you may bear off from your furthest checker.")
            ),
            parlorTip = "Build consecutive 2-checker points (a 'prime') to trap your opponent's back checkers and protect your own blots."
        )
        BoardGameType.YAHTZEE -> GameRulebook(
            game = game,
            objective = "Score the highest grand total across 13 rounds by filling every row on your Upper and Lower scorecard.",
            sections = listOf(
                RuleSection("Rolling & Holding", "You get up to 3 rolls per turn. Roll all five dice, tap any dice you want to keep in place, and re-roll the rest—or lock in a scorecard row early whenever you like."),
                RuleSection("Upper Section Bonus", "Ones through Sixes total only matching dice. Reach 63 or more points in the Upper Section (averaging three of each number) to unlock a +35 point bonus!"),
                RuleSection("Lower Section & Yacht Bonus", "Score 3/4 of a Kind, Full House (25), Small Straight (30), Large Straight (40), Chance, and Yacht—five of a kind (50). Additional Yachts after scoring 50 award a +100 bonus!")
            ),
            parlorTip = "Save Chance as a late-game safety net, and try to hit at least three Fours, Fives, and Sixes early to secure the +35 Upper Bonus."
        )
        BoardGameType.CHESS -> GameRulebook(
            game = game,
            objective = "Trap the opposing King in checkmate—attacked with no legal escape.",
            sections = listOf(
                RuleSection("Classical Rules", "All pieces move by official rules, including double-step pawn opening moves, en passant captures, and kingside/queenside castling."),
                RuleSection("Check & Promotion", "You cannot leave your King in check. Pawns reaching the eighth rank promote to Queen, Rook, Bishop, or Knight via the promotion chooser."),
                RuleSection("Draws", "Stalemate (no legal moves while not in check) or insufficient mating material ends the match in a draw.")
            ),
            parlorTip = "Develop your Knights and Bishops toward the center and castle early to tuck your King safely behind pawns."
        )
    }
}
