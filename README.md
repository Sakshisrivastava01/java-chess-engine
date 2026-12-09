# ♟️ Java Chess Engine

**Technologies:** Java 17+ | Java Swing | OOP | Data Structures & Algorithms | Minimax | Negamax | Alpha-Beta Pruning | Zobrist Hashing

A complete chess engine built in Core Java, featuring a rule-verified chess engine, an AI opponent powered by search and heuristic evaluation, an interactive Java Swing GUI, and a console interface.

---

## Key Features

- Legal move generation and validation for all pieces, preventing moves that leave the king in check
- Castling (kingside and queenside), en passant captures, and pawn promotion to Queen, Rook, Bishop, or Knight
- Check, checkmate, stalemate, threefold/fivefold repetition, 50/75-move rules, and insufficient-material draw detection
- AI opponent (Black) using Iterative Deepening with configurable depth and search time limits
- Baseline Negamax (`Minimax`) and optimized Alpha-Beta pruning search
- Move ordering (TT move, MVV-LVA captures, promotions, killer moves) and quiescence search
- 64-bit Zobrist hashing and a `HashMap`-backed transposition table
- Multi-factor heuristic board evaluation (material, piece-square tables, center control, pawn advancement, development, king safety, and mobility)
- Interactive Java Swing GUI with cream/dark-green board, custom vector pieces, legal-move highlights, captured-piece trays, algebraic move history, and background `SwingWorker` AI execution
- Console-based gameplay (`chess.Main`)
- Complete undo and game restart functionality with full state restoration

---

## System Architecture

```mermaid
flowchart TD
    A["User"] --> B["Java Swing GUI / Console UI"]
    B --> C["GameManager"]
    C --> D["MoveValidator"]
    D --> E["MoveGenerator"]
    E --> F["ChessBoard & GameState"]
    F --> Z["ZobristHash"]
    C --> N["Game Status & Draw Detection"]
    N --> B
    B --> G["ChessAI"]
    G --> H["Iterative Deepening"]
    H --> I["AlphaBeta Search"]
    I --> J["Move Ordering & Quiescence"]
    I --> K["TranspositionTable"]
    I --> L["Evaluation"]
    I --> M["Best Move Selection"]
    M --> B
```

---

## How It Works

```mermaid
flowchart TD
    A["Start Game"] --> B["Player Makes a Move"]
    B --> C["Validate Move"]
    C --> D{"Move Legal?"}
    D -->|No| B
    D -->|Yes| E["Update Board"]
    E --> F{"Game Over?"}
    F -->|Yes| G["Display Result"]
    F -->|No| H["AI Generates Legal Moves"]
    H --> I["Search Best Move"]
    I --> J["Evaluate Positions"]
    J --> K["Select Best Move"]
    K --> E
    G --> L["New Game / Exit"]
```

On the human player's turn (White), moves are validated through `GameManager` and `MoveValidator` before updating `ChessBoard`. Whenever the game continues after White's move, `ChessAI` runs its iterative-deepening Alpha-Beta search on Black's turn (off the Swing Event Dispatch Thread via `SwingWorker` in the GUI) and plays the selected legal move.

---

## AI Algorithms

- **Negamax:** Searches the game tree from the current side-to-move's perspective (implemented both as a baseline in `Minimax` and with pruning in `AlphaBeta`).
- **Alpha-Beta Pruning:** Eliminates branches that cannot improve the guaranteed search bounds, aided by move ordering.
- **Iterative Deepening:** Searches depths `1` through `maxDepth` sequentially while enforcing the time limit, always retaining a legal fallback move if interrupted.
- **Quiescence Search:** Extends search at leaf nodes across tactical captures and check evasions to reduce horizon-effect errors.
- **Transposition Table:** Caches evaluated positions in a `HashMap` keyed by incremental 64-bit Zobrist hashes.
- **Evaluation Function:** Scores positions in centipawns using material values, middlegame/endgame piece-square tables, center control, passed/doubled pawns, minor-piece development, king safety, and piece mobility.

---

## Project Structure

```text
java-chess-engine/
├── src/
│   ├── chess/
│   │   ├── Main.java               # Console interface entry point
│   │   ├── ChessBoard.java         # Board state, FEN support, make/undo, repetition map
│   │   ├── GameState.java          # Pre-move state snapshot for O(1) undo
│   │   ├── MoveGenerator.java      # Pseudo-legal move generation & attack checks
│   │   ├── MoveValidator.java      # Legal move filtering & UCI parsing
│   │   ├── GameManager.java        # Game flow, status, and draw rule enforcement
│   │   ├── ChessAI.java            # Iterative deepening & time-limit controller
│   │   ├── AlphaBeta.java          # Alpha-Beta, move ordering, quiescence search
│   │   ├── Minimax.java            # Baseline Negamax search
│   │   ├── Evaluation.java         # Heuristic board evaluation
│   │   ├── TranspositionTable.java # HashMap-backed position cache
│   │   ├── ZobristHash.java        # 64-bit Zobrist hashing
│   │   └── Perft.java              # Move-generation verification utility
│   └── gui/
│       ├── ChessGUI.java           # Swing GUI entry point & SwingWorker integration
│       ├── BoardPanel.java         # Cream & dark-green board, highlights, click handling
│       ├── SidePanel.java          # Controls, difficulty, captured trays, move history
│       └── PieceRenderer.java      # Vector Staunton piece rendering
└── test/
    └── chess/
        ├── MoveGeneratorTest.java  # Perft, illegal moves, Zobrist consistency
        ├── SpecialMovesTest.java   # Castling, en passant, promotions
        ├── GameStatusTest.java     # Check, mate, stalemate, draws, undo
        └── SearchTest.java         # AI legality, tactics, timeout handling
```

---

## Run Locally

**Prerequisite:** Java 17 or later (`javac` and `java`).

### Compile and Launch the Swing GUI (Windows PowerShell)

```powershell
New-Item -ItemType Directory -Force -Path out | Out-Null
javac --release 17 -d out (Get-ChildItem src\chess\*.java, src\gui\*.java | ForEach-Object FullName)
java -cp out gui.ChessGUI
```

### Launch the Console Interface

```powershell
java -cp out chess.Main
```

---

## Testing

The `test/chess/` suite verifies move generation, special rules, game-status/draw rules, undo restoration, and AI search behavior (`MoveGeneratorTest`, `SpecialMovesTest`, `GameStatusTest`, `SearchTest`).

To compile and run the test suite and `Perft` validation:

```powershell
javac --release 17 -d out (Get-ChildItem src\chess\*.java, test\chess\*.java | ForEach-Object FullName)
java -cp out chess.Perft
java -cp out chess.MoveGeneratorTest
java -cp out chess.SpecialMovesTest
java -cp out chess.GameStatusTest
java -cp out chess.SearchTest
```

Verified `Perft` node counts from the standard starting position:
- Depth 1: `20`
- Depth 2: `400`
- Depth 3: `8,902`
- Depth 4: `197,281`

---

## Future Improvements

- Opening book integration
- Stronger evaluation function
- UCI protocol support
- Improved AI strength
