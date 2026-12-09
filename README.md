# Chess Engine Prototype (Core Java)

A complete console-based chess game and AI opponent built strictly with **Core Java (Java 17+)** and standard Java data structures, with zero external chess or UI libraries.

The human player plays **White**, and the AI plays **Black** using Negamax search with Alpha-Beta pruning, Iterative Deepening, Move Ordering, Quiescence Search, Zobrist Hashing, a `HashMap`-backed Transposition Table, and a multi-factor heuristic board evaluation.

---

## Features

- **Full Standard Chess Rules**
  - Legal movement and capture rules for Pawn, Knight, Bishop, Rook, Queen, and King.
  - Strict prevention of moves that leave the player's own king in check (including pins and discovered checks).
  - Kingside and queenside castling with full validation (empty path, king not in check, king does not pass through or land on an attacked square, automatic castling-right updates on king moves, rook moves, or rook captures).
  - En passant capture with single-turn expiration and horizontal-pin safety validation.
  - Pawn promotion to Queen (`q`), Rook (`r`), Bishop (`b`), or Knight (`n`), both quiet and capture promotions.
- **Complete Game-Status & Draw Detection**
  - Check, Checkmate, and Stalemate detection.
  - Claimable Threefold Repetition and automatic Fivefold Repetition draws.
  - Claimable Fifty-Move Rule and automatic Seventy-Five-Move Rule draws (with checkmate taking precedence per FIDE rules).
  - Automatic Insufficient Material draw detection (`K vs K`, `K+B vs K`, `K+N vs K`, and `K+B vs K+B` with same-colored bishops).
  - Full state restoration via `undo` (board squares, castling rights, en passant target, halfmove/fullmove clocks, Zobrist hash, and repetition counts).
- **Advanced AI Search Engine**
  - Baseline `Minimax` (Negamax formulation) and optimized `AlphaBeta` search.
  - Iterative Deepening with configurable `maxDepth` (default `5`) and `timeLimitMs` (default `3000 ms`).
  - Timeout safety: guarantees returning a legal move whenever one exists, and restores board state cleanly via `try/finally` unwinding.
  - Move Ordering: Transposition Table best move, MVV-LVA captures, promotions, killer moves, castling, and center control.
  - Quiescence Search to resolve tactical captures and check evasions at search leaves.
  - Transposition Table using `HashMap<Long, Entry>` keyed by 64-bit Zobrist hashes with mate-distance normalization.
- **Console Interface**
  - Clean ASCII board display with algebraic coordinates (`a-h`, `1-8`), legal move listing, draw claiming, undo support, and safe invalid-input handling.

---

## Technologies Used

- **Language:** Java 17+ (compiled with `--release 17`, verified on OpenJDK 27).
- **Libraries:** Core Java Standard Library only (`java.util.*`).
- **Interface:** Command-line (`System.in` / `System.out`).

---

## Project Architecture

```text
Chessgame/
├── src/
│   └── chess/
│       ├── Main.java               # Console UI loop, command parsing, game announcements
│       ├── ChessBoard.java         # 64-square board, FEN parser/exporter, make/undo, repetition map
│       ├── GameState.java          # Immutable pre-move state snapshot for O(1) undo
│       ├── Piece.java              # Piece, Color, and Type enums with material values and FEN chars
│       ├── Move.java               # Move value object, UCI formatting, move-ordering score
│       ├── ZobristHash.java        # Deterministic 64-bit Zobrist hash keys and full hash computation
│       ├── MoveGenerator.java      # Pseudo-legal move generation & square-attack detection
│       ├── MoveValidator.java      # Legal move filtering & UCI move parsing
│       ├── GameManager.java        # Turn flow, check/mate/stalemate, draw rules, undo coordination
│       ├── Evaluation.java         # Multi-factor heuristic board evaluation (centipawns)
│       ├── TranspositionTable.java # HashMap-backed position cache with EXACT/LOWER/UPPER bounds
│       ├── Minimax.java            # Baseline Negamax search (without pruning/caching)
│       ├── AlphaBeta.java          # Alpha-Beta search, move ordering, killers, quiescence, timeout
│       ├── ChessAI.java            # Iterative deepening driver with depth & time-limit management
│       └── Perft.java              # Move-generation verification & divide tool
│   └── gui/
│       ├── ChessGUI.java           # Swing JFrame controller, click-to-move, SwingWorker AI turn
│       ├── BoardPanel.java         # Cream & dark-green 8x8 board, legal move & check highlights
│       ├── SidePanel.java          # Turn badge, AI status, difficulty, captured trays, move history
│       ├── PieceRenderer.java      # Anti-aliased vector Staunton chess piece renderer
│       ├── PromotionDialog.java    # Dark-themed Queen/Rook/Bishop/Knight promotion picker
│       ├── NotationFormatter.java  # Standard Algebraic Notation (SAN) move formatter
│       └── Theme.java              # Dark-navy palette with green, purple, and blue accents
├── test/
│   └── chess/
│       ├── MoveGeneratorTest.java  # Perft (starting, Kiwipete, EP-pin), illegal moves, Zobrist check
│       ├── SpecialMovesTest.java   # Castling, castling rights, en passant, 4 promotions
│       ├── GameStatusTest.java     # Check, checkmate, stalemate, repetitions, 50/75-move, undo
│       └── SearchTest.java         # Legal AI moves, mate-in-1/2, hanging piece, timeout safety
└── README.md
```

---

## Key Algorithms & Complexity

Let $b$ be the average branching factor in chess ($\approx 35$) and $d$ be the search depth.

| Component | Time Complexity | Space Complexity | Purpose |
| :--- | :--- | :--- | :--- |
| **Move Generation** | $O(64 + \text{rays})$ per node | $O(b)$ per ply | Generates legal moves and checks king safety |
| **Minimax / Negamax** | $O(b^d)$ | $O(d)$ call stack | Exhaustive baseline game-tree search |
| **Alpha-Beta Pruning** | $O(b^{d/2})$ best case, $O(b^d)$ worst | $O(d)$ call stack | Prunes branches that cannot affect the final choice |
| **Iterative Deepening** | $O(b^{d/2})$ (overhead $< \frac{b}{b-1}$) | $O(d)$ + TT | Searches depths $1 \dots d$, improves move ordering & enforces time limits |
| **Transposition Table** | $O(1)$ average lookup/insert | $O(\text{entries})$ bounded | Caches previously evaluated positions via Zobrist hashing |
| **Heuristic Evaluation** | $O(64)$ per leaf | $O(1)$ | Scores material, PSTs, center, pawns, development, king safety, mobility |

### How the Search Components Work

1. **Minimax & Negamax**
   Minimax assumes both players play optimally: White maximizes the score and Black minimizes it. Since chess is zero-sum, **Negamax** simplifies Minimax into one recursive formula by always evaluating from the side-to-move's perspective:
   $$\text{score}(P) = \max_{m \in \text{moves}(P)} \bigl(-\text{score}(\text{apply}(P, m))\bigr)$$

2. **Alpha-Beta Pruning**
   Maintains a search window $[\alpha, \beta]$ representing the minimum score the maximizing side is guaranteed ($\alpha$) and the maximum score the opponent will allow ($\beta$). Whenever a move achieves $\text{score} \ge \beta$, the opponent already has a better alternative earlier in the tree, so remaining sibling moves are pruned immediately (**beta cutoff**). Effective **move ordering** (TT move $\rightarrow$ MVV-LVA captures $\rightarrow$ promotions $\rightarrow$ killer moves $\rightarrow$ castling/center) maximizes these cutoffs.

3. **Iterative Deepening**
   Instead of jumping directly to depth $d$ and risking an incomplete search if time expires, the engine searches depths $1, 2, \dots, d$ sequentially. Each completed iteration provides:
   - A guaranteed fallback best move if a deeper iteration times out.
   - The Principal Variation (PV) move from depth $d-1$ to search first at depth $d$, dramatically increasing Alpha-Beta cutoffs.

4. **Transposition Tables & Zobrist Hashing**
   Different move orders frequently reach the same board state (transpositions). Each position is hashed into a 64-bit key using **Zobrist Hashing** (XORing pre-generated random 64-bit keys for piece-squares, side to move, castling rights, and effective en passant files), updated incrementally in $O(1)$ during `makeMove`. The `TranspositionTable` stores `(depth, score, boundFlag, bestMove)` in a `HashMap`, allowing immediate cutoffs or better move ordering on repeated encounters.

5. **Quiescence Search**
   Stopping search at a fixed depth in the middle of a capture sequence causes the **horizon effect** (e.g., thinking a Queen won a Pawn when it can immediately be recaptured). Quiescence search continues searching tactical captures (and check evasions) past depth 0 until a quiet position is reached.

6. **Heuristic Board Evaluation (`Evaluation.java`)**
   Leaf nodes are scored in centipawns using:
   - **Material:** Pawn `100`, Knight `320`, Bishop `330`, Rook `500`, Queen `900`.
   - **Piece-Square Tables:** Positional bonuses for each piece type (with middlegame vs. endgame king tables).
   - **Center Control:** Bonuses for occupying or attacking `d4`, `e4`, `d5`, `e5`.
   - **Pawn Advancement & Structure:** Passed-pawn bonuses scaled by rank advancement and doubled-pawn penalties.
   - **Piece Development:** Penalties for undeveloped knights/bishops on starting squares in non-endgames.
   - **King Safety:** Pawn-shield bonuses and open-file penalties near the king in middlegames.
   - **Mobility:** Available squares for Knights, Bishops, Rooks, and Queens.

---

## Compile & Run Instructions

### Prerequisites
- Java Development Kit (JDK) **17 or later** (`javac` and `java`).

### Compile Source & Tests

**Windows (PowerShell):**
```powershell
mkdir out -Force | Out-Null
javac --release 17 -d out (Get-ChildItem src\chess\*.java, src\gui\*.java, test\chess\*.java | ForEach-Object FullName)
```

**Linux / macOS (Bash):**
```bash
mkdir -p out
javac --release 17 -d out src/chess/*.java src/gui/*.java test/chess/*.java
```

### Run the Swing GUI
```bash
java -cp out gui.ChessGUI
```

### Run the Console Game
```bash
java -cp out chess.Main
```

### Run Perft Verification
```bash
java -cp out chess.Perft
```

### Run Automated Test Suites
```bash
java -cp out chess.MoveGeneratorTest
java -cp out chess.SpecialMovesTest
java -cp out chess.GameStatusTest
java -cp out chess.SearchTest
```

---

## Supported Console Commands

- `e2e4` : Play a move in coordinate notation (from-square + to-square).
- `e7e8q` : Promote a pawn (`q` = Queen, `r` = Rook, `b` = Bishop, `n` = Knight).
- `moves` : Display all legal moves in the current position.
- `undo` : Undo the previous human and AI moves.
- `board` : Redisplay the current chessboard.
- `claim` : Claim a valid draw (threefold repetition or fifty-move rule).
- `help` : Show supported commands.
- `quit` : Exit the game.

---

## Sample Gameplay

```text
CHESS ENGINE PROTOTYPE
You are White. AI is Black.
Type 'help' for supported commands.

  +-----------------+
8 | r n b q k b n r |
7 | p p p p p p p p |
6 | . . . . . . . . |
5 | . . . . . . . . |
4 | . . . . . . . . |
3 | . . . . . . . . |
2 | P P P P P P P P |
1 | R N B Q K B N R |
  +-----------------+
    a b c d e f g h

Your move: e2e4

  +-----------------+
8 | r n b q k b n r |
7 | p p p p p p p p |
6 | . . . . . . . . |
5 | . . . . . . . . |
4 | . . . . P . . . |
3 | . . . . . . . . |
2 | P P P P . P P P |
1 | R N B Q K B N R |
  +-----------------+
    a b c d e f g h

AI is thinking...
AI plays: d7d5 (depth 5, 36,529 nodes)

  +-----------------+
8 | r n b q k b n r |
7 | p p p . p p p p |
6 | . . . . . . . . |
5 | . . . p . . . . |
4 | . . . . P . . . |
3 | . . . . . . . . |
2 | P P P P . P P P |
1 | R N B Q K B N R |
  +-----------------+
    a b c d e f g h

Your move: d2d4

  +-----------------+
8 | r n b q k b n r |
7 | p p p . p p p p |
6 | . . . . . . . . |
5 | . . . p . . . . |
4 | . . . P P . . . |
3 | . . . . . . . . |
2 | P P P . . P P P |
1 | R N B Q K B N R |
  +-----------------+
    a b c d e f g h

AI is thinking...
AI plays: d5e4 (depth 5, 60,349 nodes)

  +-----------------+
8 | r n b q k b n r |
7 | p p p . p p p p |
6 | . . . . . . . . |
5 | . . . . . . . . |
4 | . . . P p . . . |
3 | . . . . . . . . |
2 | P P P . . P P P |
1 | R N B Q K B N R |
  +-----------------+
    a b c d e f g h

Your move: undo
Undid 2 half-move(s).
```

---

## Test Cases & Verified Results

### Perft Verification (Standard Starting Position)

| Depth | Expected Nodes | Observed Nodes | Status |
| :---: | :---: | :---: | :--- |
| 1 | 20 | 20 | Pass |
| 2 | 400 | 400 | Pass |
| 3 | 8,902 | 8,902 | Pass |
| 4 | 197,281 | 197,281 | Pass |

Additional verified Perft suites in `MoveGeneratorTest`:
- **Kiwipete** (`r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1`): Depths 1–3 (`48`, `2,039`, `97,862`).
- **En Passant & Pin Position** (`8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1`): Depths 1–4 (`14`, `191`, `2,812`, `43,238`).

### Automated Test Suites

| Test Suite | Coverage | Result |
| :--- | :--- | :--- |
| `MoveGeneratorTest` | Perft depths, illegal moves, pins, incremental Zobrist consistency | Passed |
| `SpecialMovesTest` | Castling both sides & restrictions, castling rights, en passant & horizontal pin, Q/R/B/N promotions | Passed |
| `GameStatusTest` | Check, checkmate, stalemate, 3-fold/5-fold repetition, 50/75-move rules, insufficient material, undo restoration | Passed |
| `SearchTest` | Legal move generation, mate-in-1 & mate-in-2, hanging piece capture, Minimax vs Alpha-Beta equivalence, timeout safety | Passed |

---

## Future Improvements

- **Bitboards & Magic Bitboards** to replace the 64-element array for faster sliding-piece move generation and evaluation.
- **Principal Variation Search (PVS) & Null-Move Pruning** for deeper search within the same time budget.
- **Static Exchange Evaluation (SEE)** and **Delta Pruning** inside quiescence search.
- **Opening Book & Endgame Tablebases** (e.g., Polyglot opening book support).
- **UCI Protocol Mode** (`uci`, `position`, `go`) so the engine can connect to standard chess GUIs such as Arena or CuteChess.
