package web;

import chess.ChessAI;
import chess.ChessBoard;
import chess.GameManager;
import chess.Move;
import chess.MoveGenerator;
import chess.MoveValidator;
import chess.Piece;
import gui.NotationFormatter;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Thread-safe, per-session wrapper owning isolated ChessBoard, GameManager, and ChessAI instances.
 * All engine state mutations and searches are synchronized per session.
 */
public final class GameSession {
    public enum Difficulty {
        EASY("Easy", 2, 500L),
        MEDIUM("Medium", 3, 1500L),
        HARD("Hard", 4, 2500L),
        MASTER("Master", 5, 3500L),
        GRANDMASTER("Grandmaster", 6, 5000L);

        private final String label;
        private final int depth;
        private final long timeLimitMs;

        Difficulty(String label, int depth, long timeLimitMs) {
            this.label = label;
            this.depth = depth;
            this.timeLimitMs = timeLimitMs;
        }

        public String getLabel() {
            return label;
        }

        public int getDepth() {
            return depth;
        }

        public long getTimeLimitMs() {
            return timeLimitMs;
        }

        public static Difficulty fromName(String raw) {
            if (raw == null || raw.isBlank()) {
                return MASTER;
            }
            for (Difficulty d : values()) {
                if (d.name().equalsIgnoreCase(raw.trim())) {
                    return d;
                }
            }
            throw new BadRequestException("Invalid difficulty: " + raw);
        }
    }

    public static final class BadRequestException extends RuntimeException {
        public BadRequestException(String message) {
            super(message);
        }
    }

    public static final class ConflictException extends RuntimeException {
        public ConflictException(String message) {
            super(message);
        }
    }

    private final String sessionId;
    private final List<Move> playedMoves = new ArrayList<>();
    private final List<String> sanHistory = new ArrayList<>();

    private ChessBoard board;
    private GameManager manager;
    private ChessAI ai;
    private Difficulty difficulty;
    private String lastAiMoveUci;
    private String lastAiMoveSan;
    private long lastAccessedMillis;

    public GameSession(String sessionId, Difficulty initialDifficulty) {
        this.sessionId = sessionId;
        this.difficulty = initialDifficulty != null ? initialDifficulty : Difficulty.MASTER;
        this.board = new ChessBoard();
        this.manager = new GameManager(board);
        this.ai = new ChessAI(this.difficulty.getDepth(), this.difficulty.getTimeLimitMs());
        touch();
    }

    public String getSessionId() {
        return sessionId;
    }

    public synchronized long getLastAccessedMillis() {
        return lastAccessedMillis;
    }

    private void touch() {
        this.lastAccessedMillis = System.currentTimeMillis();
    }

    public synchronized Map<String, Object> getStateSnapshot() {
        touch();
        return toStateMap();
    }

    public synchronized Map<String, Object> playHumanMove(String uci) {
        touch();
        if (manager.isGameOver()) {
            throw new ConflictException("Game is already over.");
        }
        if (board.getSideToMove() != Piece.Color.WHITE) {
            throw new ConflictException("It is currently Black's (AI) turn.");
        }
        if (uci == null || uci.isBlank()) {
            throw new BadRequestException("Move 'uci' is required.");
        }
        Move move = MoveValidator.parseMove(board, uci);
        if (move == null) {
            throw new BadRequestException("Illegal or invalid move: " + uci);
        }
        applyAndRecord(move);
        return toStateMap();
    }

    public synchronized Map<String, Object> playAiMove() {
        touch();
        if (manager.isGameOver()) {
            throw new ConflictException("Game is already over.");
        }
        if (board.getSideToMove() != Piece.Color.BLACK) {
            throw new ConflictException("It is not Black's (AI) turn.");
        }
        Move aiMove = ai.chooseBestMove(board);
        if (aiMove == null) {
            throw new ConflictException("No legal AI moves available.");
        }
        applyAndRecord(aiMove);
        this.lastAiMoveUci = aiMove.toUci();
        this.lastAiMoveSan = sanHistory.get(sanHistory.size() - 1);
        return toStateMap();
    }

    public synchronized Map<String, Object> undoTurn() {
        touch();
        if (board.getMoveHistorySize() == 0) {
            throw new ConflictException("No moves available to undo.");
        }
        int undone = manager.undoPlayerTurn();
        for (int i = 0; i < undone; i++) {
            if (!playedMoves.isEmpty()) {
                playedMoves.remove(playedMoves.size() - 1);
            }
            if (!sanHistory.isEmpty()) {
                sanHistory.remove(sanHistory.size() - 1);
            }
        }
        ai.clearCache();
        lastAiMoveUci = null;
        lastAiMoveSan = null;
        return toStateMap();
    }

    public synchronized Map<String, Object> restart(String optionalDifficulty) {
        touch();
        if (optionalDifficulty != null && !optionalDifficulty.isBlank()) {
            this.difficulty = Difficulty.fromName(optionalDifficulty);
        }
        this.board = new ChessBoard();
        this.manager = new GameManager(board);
        this.ai = new ChessAI(difficulty.getDepth(), difficulty.getTimeLimitMs());
        this.playedMoves.clear();
        this.sanHistory.clear();
        this.lastAiMoveUci = null;
        this.lastAiMoveSan = null;
        return toStateMap();
    }

    public synchronized Map<String, Object> claimDraw() {
        touch();
        if (manager.isGameOver()) {
            throw new ConflictException("Game is already over.");
        }
        if (!manager.claimDraw()) {
            throw new ConflictException("No threefold repetition or fifty-move draw is currently claimable.");
        }
        return toStateMap();
    }

    public synchronized Map<String, Object> setDifficulty(String difficultyName) {
        touch();
        this.difficulty = Difficulty.fromName(difficultyName);
        this.ai.setMaxDepth(difficulty.getDepth());
        this.ai.setTimeLimitMs(difficulty.getTimeLimitMs());
        return toStateMap();
    }

    private void applyAndRecord(Move move) {
        List<Move> legalBefore = manager.getLegalMoves();
        manager.playMove(move);
        String san = NotationFormatter.toSan(legalBefore, board, move);
        playedMoves.add(move);
        sanHistory.add(san);
    }

    private Map<String, Object> toStateMap() {
        GameManager.GameStatus status = manager.getStatus();
        boolean inCheck = MoveGenerator.isInCheck(board, board.getSideToMove());
        int kingSq = board.getKingSquare(board.getSideToMove());

        Map<String, Object> state = new LinkedHashMap<>();
        state.put("sessionId", sessionId);
        state.put("fen", board.toFen());
        state.put("sideToMove", board.getSideToMove().name());
        state.put("status", status.name());
        state.put("gameOver", manager.isGameOver());
        state.put("inCheck", inCheck);
        state.put("checkedKingSquare", (inCheck && kingSq != -1) ? Move.squareToAlgebraic(kingSq) : null);
        state.put("halfmoveClock", board.getHalfmoveClock());
        state.put("fullmoveNumber", board.getFullmoveNumber());
        state.put("repetitionCount", board.getRepetitionCount());
        state.put("canUndo", board.getMoveHistorySize() > 0);
        state.put("canClaimDraw", manager.canClaimDraw());
        state.put("canClaimThreefold", manager.canClaimThreefoldRepetition());
        state.put("canClaimFiftyMove", manager.canClaimFiftyMoveRule());
        state.put("difficulty", difficulty.name());

        Move lastMove = board.getLastMove();
        if (lastMove != null) {
            Map<String, Object> lastMoveMap = new LinkedHashMap<>();
            lastMoveMap.put("from", Move.squareToAlgebraic(lastMove.getFromSquare()));
            lastMoveMap.put("to", Move.squareToAlgebraic(lastMove.getToSquare()));
            lastMoveMap.put("uci", lastMove.toUci());
            lastMoveMap.put("san", sanHistory.isEmpty() ? lastMove.toUci() : sanHistory.get(sanHistory.size() - 1));
            state.put("lastMove", lastMoveMap);
        } else {
            state.put("lastMove", null);
        }

        List<Map<String, Object>> legalMoveDtos = new ArrayList<>();
        if (!manager.isGameOver()) {
            for (Move m : manager.getLegalMoves()) {
                Map<String, Object> dto = new LinkedHashMap<>();
                dto.put("from", Move.squareToAlgebraic(m.getFromSquare()));
                dto.put("to", Move.squareToAlgebraic(m.getToSquare()));
                dto.put("uci", m.toUci());
                dto.put("capture", m.isCapture());
                dto.put("castling", m.isCastling());
                dto.put("enPassant", m.isEnPassant());
                dto.put("promotion", m.isPromotion()
                        ? Character.toLowerCase(m.getPromotionPiece().getFenChar()) + ""
                        : null);
                legalMoveDtos.add(dto);
            }
        }
        state.put("legalMoves", legalMoveDtos);

        addCapturedAndAdvantage(state);
        state.put("moveHistory", buildMoveHistoryPairs());
        state.put("aiInfo", buildAiInfo());
        return state;
    }

    private void addCapturedAndAdvantage(Map<String, Object> state) {
        List<Piece> byWhite = new ArrayList<>();
        List<Piece> byBlack = new ArrayList<>();
        int whiteCapturedValue = 0;
        int blackCapturedValue = 0;

        for (Move move : playedMoves) {
            Piece captured = move.getCapturedPiece();
            if (captured != null) {
                if (move.getMovedPiece().isWhite()) {
                    byWhite.add(captured);
                    whiteCapturedValue += captured.getValue();
                } else {
                    byBlack.add(captured);
                    blackCapturedValue += captured.getValue();
                }
            }
        }

        Comparator<Piece> byValueDesc = Comparator.comparingInt(Piece::getValue).reversed();
        byWhite.sort(byValueDesc);
        byBlack.sort(byValueDesc);

        state.put("capturedByWhite", toPieceDtos(byWhite));
        state.put("capturedByBlack", toPieceDtos(byBlack));
        state.put("materialAdvantage", (whiteCapturedValue - blackCapturedValue) / 100);
    }

    private static List<Map<String, Object>> toPieceDtos(List<Piece> pieces) {
        List<Map<String, Object>> list = new ArrayList<>(pieces.size());
        for (Piece p : pieces) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("type", p.getType().name());
            item.put("color", p.getColor().name());
            item.put("fenChar", String.valueOf(p.getFenChar()));
            item.put("value", p.getValue());
            list.add(item);
        }
        return list;
    }

    private List<Map<String, Object>> buildMoveHistoryPairs() {
        List<Map<String, Object>> pairs = new ArrayList<>();
        for (int i = 0; i < sanHistory.size(); i += 2) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("moveNumber", (i / 2) + 1);
            row.put("whiteSan", sanHistory.get(i));
            row.put("whiteUci", playedMoves.get(i).toUci());
            row.put("blackSan", (i + 1 < sanHistory.size()) ? sanHistory.get(i + 1) : null);
            row.put("blackUci", (i + 1 < playedMoves.size()) ? playedMoves.get(i + 1).toUci() : null);
            pairs.add(row);
        }
        return pairs;
    }

    private Map<String, Object> buildAiInfo() {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("difficulty", difficulty.name());
        info.put("label", difficulty.getLabel());
        info.put("maxDepth", ai.getMaxDepth());
        info.put("timeLimitMs", ai.getTimeLimitMs());
        info.put("depthReached", ai.getLastDepthReached());
        info.put("nodesSearched", ai.getLastNodesSearched());
        info.put("scoreCentipawns", ai.getLastScore());
        info.put("timedOut", ai.wasLastSearchTimedOut());
        info.put("lastMoveUci", lastAiMoveUci);
        info.put("lastMoveSan", lastAiMoveSan);
        return info;
    }
}
