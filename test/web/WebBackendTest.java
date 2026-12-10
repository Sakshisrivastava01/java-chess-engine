package web;

import chess.ChessAI;
import chess.ChessBoard;
import chess.GameManager;
import chess.Move;
import chess.MoveValidator;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;

/**
 * Phase 4 formal integration and verification tests for the Java Chess Web API,
 * session isolation, difficulty configuration, full gameplay loop, and error handling.
 */
public final class WebBackendTest {
    public static void main(String[] args) throws Exception {
        runAll();
        System.out.println("WebBackendTest: ALL TESTS PASSED");
    }

    public static void runAll() throws Exception {
        testDifficultyPresetsAndAiConfig();
        testAiDoesNotMoveAfterGameOver();
        testHttpEndpointsAndErrorHandling();
        testConcurrentIndependentSessions();
        testMultiTurnGameplayUndoRestartAndDrawClaimRejection();
        testJsonRoundTripAndEscaping();
    }

    private static void testDifficultyPresetsAndAiConfig() throws Exception {
        ChessWebServer server = new ChessWebServer(0);
        server.start();
        String base = "http://localhost:" + server.getPort();
        HttpClient client = HttpClient.newHttpClient();

        try {
            Map<String, Integer> expectedDepths = Map.of(
                    "EASY", 2,
                    "MEDIUM", 3,
                    "HARD", 4,
                    "MASTER", 5,
                    "GRANDMASTER", 6
            );
            Map<String, Long> expectedTimes = Map.of(
                    "EASY", 500L,
                    "MEDIUM", 1500L,
                    "HARD", 2500L,
                    "MASTER", 3500L,
                    "GRANDMASTER", 5000L
            );

            Map<String, Object> created = JsonUtil.parseObject(
                    post(client, base + "/api/game/new", "{\"difficulty\":\"EASY\"}").body());
            String id = (String) created.get("sessionId");

            for (String diff : List.of("EASY", "MEDIUM", "HARD", "MASTER", "GRANDMASTER")) {
                HttpResponse<String> res = post(client, base + "/api/game/" + id + "/difficulty",
                        "{\"difficulty\":\"" + diff + "\"}");
                assertEq(200, res.statusCode(), "Difficulty HTTP 200 for " + diff);
                Map<String, Object> body = JsonUtil.parseObject(res.body());
                assertEq(diff, body.get("difficulty"), "Difficulty updated to " + diff);
                @SuppressWarnings("unchecked")
                Map<String, Object> aiInfo = (Map<String, Object>) body.get("aiInfo");
                assertEq(expectedDepths.get(diff).longValue(), ((Number) aiInfo.get("maxDepth")).longValue(),
                        "maxDepth matches " + diff);
                assertEq(expectedTimes.get(diff).longValue(), ((Number) aiInfo.get("timeLimitMs")).longValue(),
                        "timeLimitMs matches " + diff);
            }
        } finally {
            server.stop(0);
        }
    }

    private static void testAiDoesNotMoveAfterGameOver() {
        ChessBoard checkmate = new ChessBoard("rnb1kbnr/pppp1ppp/8/4p3/6Pq/5P2/PPPPP2P/RNBQKBNR w KQkq - 1 3");
        GameManager gm = new GameManager(checkmate);
        assertEq(GameManager.GameStatus.CHECKMATE, gm.getStatus(), "Fool's mate detected");
        ChessAI ai = new ChessAI(3, 1000L);
        assertNull(ai.chooseBestMove(checkmate), "AI returns null when checkmated");

        ChessBoard stalemate = new ChessBoard("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1");
        GameManager staleGm = new GameManager(stalemate);
        assertEq(GameManager.GameStatus.STALEMATE, staleGm.getStatus(), "Stalemate detected");
        assertNull(ai.chooseBestMove(stalemate), "AI returns null on stalemate");
    }

    private static void testHttpEndpointsAndErrorHandling() throws Exception {
        ChessWebServer server = new ChessWebServer(0);
        server.start();
        String base = "http://localhost:" + server.getPort();
        HttpClient client = HttpClient.newHttpClient();

        try {
            // Static assets check
            for (String path : List.of("/", "/index.html", "/css/style.css", "/css/board.css",
                    "/css/components.css", "/css/responsive.css", "/js/app.js", "/js/api.js",
                    "/js/board.js", "/js/pieces.js", "/js/state.js", "/js/ui.js",
                    "/assets/pieces/wK.svg", "/assets/pieces/bQ.svg")) {
                assertEq(200, get(client, base + path).statusCode(), "Asset 200: " + path);
            }

            // Path traversal blocked
            assertEq(404, get(client, base + "/../src/chess/Main.java").statusCode(), "Traversal blocked");

            // Health & invalid method
            assertEq(200, get(client, base + "/api/health").statusCode(), "Health 200");
            assertEq(405, get(client, base + "/api/game/new").statusCode(), "GET /api/game/new -> 405");

            // Invalid session ID
            assertEq(404, get(client, base + "/api/game/nonexistent-id/state").statusCode(), "Missing session 404");

            // Invalid difficulty
            assertEq(400, post(client, base + "/api/game/new", "{\"difficulty\":\"IMPOSSIBLE\"}").statusCode(),
                    "Invalid difficulty 400");

            // Create session
            Map<String, Object> created = JsonUtil.parseObject(
                    post(client, base + "/api/game/new", "{}").body());
            String id = (String) created.get("sessionId");

            // Cannot request AI move on White's turn
            assertEq(409, post(client, base + "/api/game/" + id + "/ai-move", "{}").statusCode(),
                    "AI move on White turn -> 409");

            // Cannot undo before any moves
            assertEq(409, post(client, base + "/api/game/" + id + "/undo", "{}").statusCode(),
                    "Undo with 0 moves -> 409");

            // Malformed JSON -> 400
            assertEq(400, post(client, base + "/api/game/" + id + "/move", "{bad json").statusCode(),
                    "Malformed JSON -> 400");

            // Illegal move -> 400
            assertEq(400, post(client, base + "/api/game/" + id + "/move", "{\"uci\":\"e2e5\"}").statusCode(),
                    "Illegal move e2e5 -> 400");

            // Play legal move e2e4 -> then duplicate human move while Black's turn -> 409
            assertEq(200, post(client, base + "/api/game/" + id + "/move", "{\"uci\":\"e2e4\"}").statusCode(),
                    "Valid e2e4 -> 200");
            assertEq(409, post(client, base + "/api/game/" + id + "/move", "{\"uci\":\"d2d4\"}").statusCode(),
                    "Human move on Black turn -> 409");
        } finally {
            server.stop(0);
        }
    }

    private static void testConcurrentIndependentSessions() throws Exception {
        ChessWebServer server = new ChessWebServer(0);
        server.start();
        String base = "http://localhost:" + server.getPort();
        HttpClient client = HttpClient.newHttpClient();

        try {
            String idA = (String) JsonUtil.parseObject(
                    post(client, base + "/api/game/new", "{\"difficulty\":\"EASY\"}").body()).get("sessionId");
            String idB = (String) JsonUtil.parseObject(
                    post(client, base + "/api/game/new", "{\"difficulty\":\"EASY\"}").body()).get("sessionId");

            post(client, base + "/api/game/" + idA + "/move", "{\"uci\":\"e2e4\"}");
            post(client, base + "/api/game/" + idA + "/ai-move", "{}");

            Map<String, Object> stateA = JsonUtil.parseObject(get(client, base + "/api/game/" + idA + "/state").body());
            Map<String, Object> stateB = JsonUtil.parseObject(get(client, base + "/api/game/" + idB + "/state").body());

            assertEq(1, ((List<?>) stateA.get("moveHistory")).size(), "Session A has 1 move pair");
            assertEq(0, ((List<?>) stateB.get("moveHistory")).size(), "Session B unaffected with 0 moves");
            assertEq("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
                    stateB.get("fen"), "Session B still at starting FEN");
        } finally {
            server.stop(0);
        }
    }

    private static void testMultiTurnGameplayUndoRestartAndDrawClaimRejection() throws Exception {
        ChessWebServer server = new ChessWebServer(0);
        server.start();
        String base = "http://localhost:" + server.getPort();
        HttpClient client = HttpClient.newHttpClient();

        try {
            Map<String, Object> state = JsonUtil.parseObject(
                    post(client, base + "/api/game/new", "{\"difficulty\":\"EASY\"}").body());
            String id = (String) state.get("sessionId");

            // Claim draw not allowed at start
            assertEq(409, post(client, base + "/api/game/" + id + "/claim-draw", "{}").statusCode(),
                    "Claim draw disallowed at start");

            List<String> preferredOpening = List.of("e2e4", "g1f3", "f1c4", "e1g1", "d2d3", "b1c3");

            for (int turn = 0; turn < 5; turn++) {
                if (Boolean.TRUE.equals(state.get("gameOver"))) {
                    break;
                }
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> legalMoves = (List<Map<String, Object>>) state.get("legalMoves");
                assertTrue(!legalMoves.isEmpty(), "White has legal moves on turn " + turn);

                String chosenUci = pickMove(legalMoves, preferredOpening);
                ChessBoard shadowBoard = new ChessBoard((String) state.get("fen"));
                Move parsed = MoveValidator.parseMove(shadowBoard, chosenUci);
                assertNotNull(parsed, "Chosen White move is legal per Java engine: " + chosenUci);

                state = JsonUtil.parseObject(
                        post(client, base + "/api/game/" + id + "/move", "{\"uci\":\"" + chosenUci + "\"}").body());
                if (Boolean.TRUE.equals(state.get("gameOver"))) {
                    break;
                }

                assertEq("BLACK", state.get("sideToMove"), "Black to move before AI search");
                state = JsonUtil.parseObject(
                        post(client, base + "/api/game/" + id + "/ai-move", "{}").body());
                assertEq("WHITE", state.get("sideToMove"), "White to move after AI search");

                @SuppressWarnings("unchecked")
                Map<String, Object> aiInfo = (Map<String, Object>) state.get("aiInfo");
                assertTrue(((Number) aiInfo.get("depthReached")).intValue() >= 1, "AI depthReached >= 1");
                assertTrue(((Number) aiInfo.get("nodesSearched")).longValue() >= 1, "AI nodesSearched >= 1");
            }

            // Undo one full turn and verify moveHistory shrinks
            @SuppressWarnings("unchecked")
            int beforeUndoPairs = ((List<?>) state.get("moveHistory")).size();
            assertTrue(beforeUndoPairs >= 2, "At least 2 move pairs played");
            Map<String, Object> afterUndo = JsonUtil.parseObject(
                    post(client, base + "/api/game/" + id + "/undo", "{}").body());
            assertEq(beforeUndoPairs - 1, ((List<?>) afterUndo.get("moveHistory")).size(),
                    "Undo removes 1 full player+AI turn");
            @SuppressWarnings("unchecked")
            Map<String, Object> aiInfoAfterUndo = (Map<String, Object>) afterUndo.get("aiInfo");
            assertNull(aiInfoAfterUndo.get("lastMoveUci"), "lastMoveUci cleared after undo");

            // Restart restores starting position and clears history
            Map<String, Object> afterRestart = JsonUtil.parseObject(
                    post(client, base + "/api/game/" + id + "/restart", "{}").body());
            assertEq("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
                    afterRestart.get("fen"), "Restart restores initial FEN");
            assertEq(0, ((List<?>) afterRestart.get("moveHistory")).size(), "Restart clears history");
        } finally {
            server.stop(0);
        }
    }

    private static String pickMove(List<Map<String, Object>> legalMoves, List<String> preferred) {
        for (String pref : preferred) {
            for (Map<String, Object> m : legalMoves) {
                if (pref.equals(m.get("uci"))) {
                    return pref;
                }
            }
        }
        return (String) legalMoves.get(0).get("uci");
    }

    private static void testJsonRoundTripAndEscaping() {
        String raw = "{\"text\":\"hello \\\"world\\\"\\nline2\",\"num\":42,\"flag\":true,\"empty\":null}";
        Map<String, Object> parsed = JsonUtil.parseObject(raw);
        assertEq("hello \"world\"\nline2", parsed.get("text"), "JSON string unescaping");
        assertEq(42L, ((Number) parsed.get("num")).longValue(), "JSON number parsing");
        assertEq(Boolean.TRUE, parsed.get("flag"), "JSON boolean parsing");
        assertNull(parsed.get("empty"), "JSON null parsing");
    }

    private static HttpResponse<String> get(HttpClient client, String url) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create(url)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private static HttpResponse<String> post(HttpClient client, String url, String json) throws Exception {
        return client.send(
                HttpRequest.newBuilder(URI.create(url))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(json))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private static void assertEq(Object expected, Object actual, String msg) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError(msg + " | expected=" + expected + " actual=" + actual);
        }
    }

    private static void assertEq(int expected, int actual, String msg) {
        if (expected != actual) {
            throw new AssertionError(msg + " | expected=" + expected + " actual=" + actual);
        }
    }

    private static void assertEq(long expected, long actual, String msg) {
        if (expected != actual) {
            throw new AssertionError(msg + " | expected=" + expected + " actual=" + actual);
        }
    }

    private static void assertNull(Object obj, String msg) {
        if (obj != null) {
            throw new AssertionError(msg + " | expected null, got=" + obj);
        }
    }

    private static void assertNotNull(Object obj, String msg) {
        if (obj == null) {
            throw new AssertionError(msg + " | expected non-null");
        }
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError(msg);
        }
    }
}
