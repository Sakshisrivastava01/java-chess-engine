const DEFAULT_BASE_URL = "";
const DEFAULT_TIMEOUT_MS = 12000;
const AI_TIMEOUT_MS = 25000;

async function requestJson(path, options = {}, timeoutMs = DEFAULT_TIMEOUT_MS) {
  const controller = new AbortController();
  const timerId = setTimeout(() => controller.abort(), timeoutMs);

  try {
    const response = await fetch(`${DEFAULT_BASE_URL}${path}`, {
      headers: {
        "Content-Type": "application/json",
        ...(options.headers || {}),
      },
      signal: controller.signal,
      ...options,
    });

    const rawText = await response.text();
    let data = {};
    if (rawText) {
      try {
        data = JSON.parse(rawText);
      } catch {
        throw new Error(`Unexpected non-JSON response from server (HTTP ${response.status}).`);
      }
    }

    if (!response.ok) {
      const error = new Error(data.error || `Request failed with status ${response.status}`);
      error.status = response.status;
      error.payload = data;
      throw error;
    }

    if (!data || typeof data !== "object") {
      throw new Error("Unexpected empty response from server.");
    }
    return data;
  } catch (err) {
    if (err.name === "AbortError") {
      const timeoutErr = new Error("Request timed out while waiting for the Java backend.");
      timeoutErr.isTimeout = true;
      throw timeoutErr;
    }
    throw err;
  } finally {
    clearTimeout(timerId);
  }
}

export const ChessApi = {
  checkHealth() {
    return requestJson("/api/health", { method: "GET" }, 5000);
  },

  createGame(difficulty = "MASTER") {
    return requestJson("/api/game/new", {
      method: "POST",
      body: JSON.stringify({ difficulty }),
    });
  },

  getState(sessionId) {
    return requestJson(`/api/game/${encodeURIComponent(sessionId)}/state`, {
      method: "GET",
    });
  },

  submitMove(sessionId, uci) {
    return requestJson(`/api/game/${encodeURIComponent(sessionId)}/move`, {
      method: "POST",
      body: JSON.stringify({ uci }),
    });
  },

  requestAiMove(sessionId) {
    return requestJson(
      `/api/game/${encodeURIComponent(sessionId)}/ai-move`,
      {
        method: "POST",
        body: "{}",
      },
      AI_TIMEOUT_MS
    );
  },

  undoTurn(sessionId) {
    return requestJson(`/api/game/${encodeURIComponent(sessionId)}/undo`, {
      method: "POST",
      body: "{}",
    });
  },

  restartGame(sessionId, difficulty) {
    return requestJson(`/api/game/${encodeURIComponent(sessionId)}/restart`, {
      method: "POST",
      body: JSON.stringify(difficulty ? { difficulty } : {}),
    });
  },

  claimDraw(sessionId) {
    return requestJson(`/api/game/${encodeURIComponent(sessionId)}/claim-draw`, {
      method: "POST",
      body: "{}",
    });
  },

  setDifficulty(sessionId, difficulty) {
    return requestJson(`/api/game/${encodeURIComponent(sessionId)}/difficulty`, {
      method: "POST",
      body: JSON.stringify({ difficulty }),
    });
  },

  deleteGame(sessionId) {
    return requestJson(`/api/game/${encodeURIComponent(sessionId)}`, {
      method: "DELETE",
    });
  },
};
