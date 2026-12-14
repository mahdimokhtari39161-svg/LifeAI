import express from "express";
import helmet from "helmet";
import cors from "cors";
import multer from "multer";
import { rateLimit } from "express-rate-limit";

const app = express();
const upload = multer({
  storage: multer.memoryStorage(),
  limits: { fileSize: 8 * 1024 * 1024 },
  fileFilter: (_req, file, cb) => {
    cb(null, /^image\/(jpeg|png|webp)$/.test(file.mimetype));
  }
});

app.use(helmet());
const analysisLimiter = rateLimit({ windowMs: 900000, limit: 10, standardHeaders: "draft-7", legacyHeaders: false });
const allowed = (process.env.ALLOWED_ORIGINS || "").split(",").map(x => x.trim()).filter(Boolean);
app.use(cors({
  origin(origin, callback) {
    if (!origin || allowed.length === 0 || allowed.includes(origin)) return callback(null, true);
    return callback(new Error("Origin not allowed"));
  }
}));

const prompts = {
  age: "Give a cautious, broad estimate of the person's apparent age range based only on visible appearance. State that this is a rough guess and may be wrong. Do not infer identity, ethnicity, health, personality, or other sensitive traits.",
  caption: "Write three short, funny, friendly captions for this image. Avoid insulting or sexualizing anyone.",
  objects: "Describe the visible objects and scene in this image. Do not identify people.",
  style: "Give kind, constructive, non-judgmental feedback about visible clothing colors and styling. Do not infer personality, income, or identity."
};

app.get("/health", (_req, res) => res.json({ ok: true, service: "WOW AI" }));

app.post("/api/analyze", analysisLimiter, upload.single("image"), async (req, res) => {
  try {
    if (!process.env.OPENAI_API_KEY) return res.status(503).json({ error: "AI service is not configured on the server." });
    if (!req.file) return res.status(400).json({ error: "Please upload a JPG, PNG or WEBP image." });

    const mode = String(req.body.mode || "objects");
    if (!Object.prototype.hasOwnProperty.call(prompts, mode)) {
      return res.status(400).json({ error: "Unsupported analysis mode." });
    }
    const language = req.body.language === "en" ? "English" : "Persian";
    const instruction = prompts[mode];
    const mime = req.file.mimetype;
    const dataUrl = `data:${mime};base64,${req.file.buffer.toString("base64")}`;

    const upstream = await fetch("https://api.openai.com/v1/chat/completions", {
      method: "POST",
      headers: {
        "Authorization": `Bearer ${process.env.OPENAI_API_KEY}`,
        "Content-Type": "application/json"
      },
      body: JSON.stringify({
        model: process.env.OPENAI_MODEL || "gpt-4.1-mini",
        max_tokens: 450,
        messages: [{
          role: "user",
          content: [
            { type: "text", text: `${instruction}\nReply in ${language}. Be concise and friendly. This is for entertainment only.` },
            { type: "image_url", image_url: { url: dataUrl, detail: "low" } }
          ]
        }]
      })
    });

    const payload = await upstream.json();
    if (!upstream.ok) {
      const message = payload?.error?.message || "AI provider request failed.";
      return res.status(502).json({ error: message });
    }
    const answer = payload?.choices?.[0]?.message?.content?.trim();
    if (!answer) return res.status(502).json({ error: "The AI provider returned an empty response." });
    return res.json({ answer });
  } catch (error) {
    console.error("Analysis request failed:", error.message);
    return res.status(500).json({ error: "Analysis failed. Please try again." });
  }
});

app.use((error, _req, res, _next) => {
  if (error?.code === "LIMIT_FILE_SIZE") return res.status(413).json({ error: "Image is too large. Maximum size is 8 MB." });
  if (error instanceof multer.MulterError) return res.status(400).json({ error: "Invalid image upload." });
  console.error("Request error:", error?.message || error);
  return res.status(400).json({ error: "Request could not be processed." });
});

const port = Number(process.env.PORT || 8787);
app.listen(port, () => console.log(`WOW AI backend listening on ${port}`));
