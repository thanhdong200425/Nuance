import { Hono } from "hono";
import type { Env } from "./env";
import { bearerAuth } from "./middleware/auth";
import { applyRoute } from "./routes/apply";
import { framesRoute } from "./routes/frames";
import { learnRoute } from "./routes/learn";
import { lookupRoute } from "./routes/lookup";
import { syncRoute } from "./routes/sync";
import { audioRoute, ttsRoute } from "./routes/tts";

const app = new Hono<{ Bindings: Env }>();

app.get("/v1/health", (c) =>
  c.json({
    status: "ok",
    service: "nuance-api",
    aiProvider: c.env.AI_PROVIDER ?? "claude",
    applyAiProvider: c.env.APPLY_AI_PROVIDER ?? "claude",
    ttsProvider: c.env.TTS_PROVIDER ?? "elevenlabs",
    timestamp: new Date().toISOString(),
  }),
);

// Require Personal Bearer Token on all protected /v1/* endpoints
app.use("/v1/*", bearerAuth);

app.route("/v1/lookup", lookupRoute);
app.route("/v1/apply", applyRoute);
app.route("/v1/frames", framesRoute);
app.route("/v1/learn", learnRoute);
app.route("/v1/tts", ttsRoute);
app.route("/v1/audio", audioRoute);
app.route("/v1/sync", syncRoute);

app.notFound((c) => c.json({ error: "not_found", message: "Route not found." }, 404));

app.onError((err, c) => {
  console.error("Unhandled worker error:", err);
  return c.json(
    {
      error: "internal_error",
      message: err instanceof Error ? err.message : "Unexpected server error.",
    },
    500,
  );
});

export default app;
