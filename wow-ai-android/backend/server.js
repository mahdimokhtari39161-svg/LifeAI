import express from "express";
import helmet from "helmet";
import cors from "cors";
import multer from "multer";
import { rateLimit } from "express-rate-limit";

const app = express();
app.set("trust proxy", 1);
const upload = multer({
  storage: multer.memoryStorage(),
  limits: { fileSize: 8 * 1024 * 1024 },
  fileFilter: (_req, file, cb) => cb(null, /^image\/(jpeg|png|webp)$/.test(file.mimetype))
});

app.use(helmet());
app.use(express.json({ limit: "32kb" }));
const analysisLimiter = rateLimit({ windowMs: 900000, limit: 10, standardHeaders: "draft-7", legacyHeaders: false });
const textLimiter = rateLimit({ windowMs: 900000, limit: 25, standardHeaders: "draft-7", legacyHeaders: false });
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

const stonePrompts = {
  identify: "Act as a cautious natural-stone visual assistant. Examine the uploaded stone photo and describe the likely stone family/type, visible color, veining, texture, finish, and possible commercial names. Give a confidence level and explain what cannot be confirmed from a photo. Never claim laboratory certainty or invent quarry origin, mineral composition, strength, water absorption, dimensions, or certifications. Ask for a close-up and a dry/wet photo if useful.",
  quality: "Inspect only visible surface characteristics in this stone photo. Report visible cracks, open pores, resin/fill, stains, color variation, edge damage, and finish consistency when actually visible. Separate observations from uncertain possibilities. A photo cannot establish internal soundness or engineering suitability. Do not invent defects.",
  catalog: "Create a polished, persuasive but truthful natural-stone product listing from the user's supplied facts. Do not invent origin, dimensions, thickness, finish, availability, certifications, technical values, or price. If a key fact is missing, mark it as 'needs confirmation'. Include a short title, description, key features, suggested applications, and a concise call to action.",
  translate: "Translate the supplied natural-stone sales text professionally. Preserve all numbers, units, product names, commercial conditions and uncertainty exactly. Do not add claims.",
  quote: "Prepare a professional proforma quotation for a natural-stone sale using only supplied facts. Preserve all prices, currencies, quantities and units exactly. Do not invent taxes, freight, totals, payment terms, delivery dates, stock or validity. If arithmetic is explicitly possible from quantity and unit price, show the calculation transparently and label it indicative. Mark missing commercial terms as to be confirmed.",
  buyer_reply: "Draft a ready-to-send professional reply to a natural-stone buyer. Respond directly using only seller facts provided. Do not invent stock, prices, dimensions, lead times, references, certifications or promises. If information is missing, politely ask a focused follow-up question.",
  compare: "Compare two natural-stone products using only supplied specifications. Present a clear side-by-side table, identify supported differences and practical commercial considerations, and mark missing information as unknown. Never infer technical performance or claim one stone is superior without evidence."
};

function providerConfig() {
  const provider = (process.env.AI_PROVIDER || "openai").toLowerCase();
  const isGroq = provider === "groq";
  const isOpenRouter = provider === "openrouter";
  const apiKey = isGroq ? process.env.GROQ_API_KEY : isOpenRouter ? process.env.OPENROUTER_API_KEY : process.env.OPENAI_API_KEY;
  const endpoint = isGroq ? "https://api.groq.com/openai/v1/chat/completions"
    : isOpenRouter ? "https://openrouter.ai/api/v1/chat/completions"
    : "https://api.openai.com/v1/chat/completions";
  const model = isGroq ? (process.env.GROQ_MODEL || "qwen/qwen3.8-27b")
    : isOpenRouter ? (process.env.OPENROUTER_MODEL || "nvidia/nemotron-3.5-super-vl:free")
    : (process.env.OPENAI_MODEL || "gpt-4.1-mini");
  return { provider, isOpenRouter, apiKey, endpoint, model };
}

async function askAI(messages, maxTokens = 900) {
  const config = providerConfig();
  if (!config.apiKey) throw new Error("AI provider API key is not configured on the server.");
  const headers = { Authorization: `Bearer ${config.apiKey}`, "Content-Type": "application/json" };
  if (config.isOpenRouter) {
    headers["HTTP-Referer"] = "https://wow-ai-api.onrender.com";
    headers["X-Title"] = "WOW AI / SangYar";
  }
  const upstream = await fetch(config.endpoint, {
    method: "POST", headers,
    body: JSON.stringify({ model: config.model, max_tokens: maxTokens, messages })
  });
  const payload = await upstream.json().catch(() => ({}));
  if (!upstream.ok) {
    const message = payload?.error?.message || `AI provider request failed (${upstream.status}).`;
    console.error(`${config.provider} request failed:`, message);
    const error = new Error(message);
    error.status = 502;
    throw error;
  }
  const answer = payload?.choices?.[0]?.message?.content?.trim();
  if (!answer) throw new Error("The AI provider returned an empty response.");
  return answer;
}

app.get("/health", (_req, res) => res.json({ ok: true, service: "WOW AI" }));

app.post("/api/analyze", analysisLimiter, upload.single("image"), async (req, res) => {
  try {
    if (!req.file) return res.status(400).json({ error: "Please upload a JPG, PNG or WEBP image." });
    const mode = String(req.body.mode || "objects");
    if (!Object.prototype.hasOwnProperty.call(prompts, mode)) return res.status(400).json({ error: "Unsupported analysis mode." });
    const language = req.body.language === "en" ? "English" : "Persian";
    const dataUrl = `data:${req.file.mimetype};base64,${req.file.buffer.toString("base64")}`;
    const answer = await askAI([{ role: "user", content: [
      { type: "text", text: `${prompts[mode]}\\nReply in ${language}. Be concise and friendly. This is for entertainment only.` },
      { type: "image_url", image_url: { url: dataUrl, detail: "low" } }
    ] }], 450);
    return res.json({ answer });
  } catch (error) {
    console.error("Analysis request failed:", error.message);
    return res.status(error.status || 500).json({ error: error.status ? error.message : "Analysis failed. Please try again." });
  }
});

app.post("/api/stone/analyze", analysisLimiter, upload.single("image"), async (req, res) => {
  try {
    if (!req.file) return res.status(400).json({ error: "یک عکس JPG، PNG یا WEBP بارگذاری کنید." });
    const mode = String(req.body.mode || "identify");
    if (!Object.prototype.hasOwnProperty.call(stonePrompts, mode)) return res.status(400).json({ error: "حالت تحلیل نامعتبر است." });
    const language = req.body.language === "en" ? "English" : req.body.language === "ar" ? "Arabic" : "Persian";
    const extra = typeof req.body.notes === "string" ? req.body.notes.slice(0, 1200) : "";
    const dataUrl = `data:${req.file.mimetype};base64,${req.file.buffer.toString("base64")}`;
    const answer = await askAI([{ role: "user", content: [
      { type: "text", text: `${stonePrompts[mode]}\\nUser notes: ${extra || "None"}\\nReply in ${language}. Use clear headings and distinguish visual observations from assumptions.` },
      { type: "image_url", image_url: { url: dataUrl, detail: "high" } }
    ] }], 1100);
    return res.json({ answer });
  } catch (error) {
    console.error("Stone image analysis failed:", error.message);
    return res.status(error.status || 500).json({ error: error.status ? error.message : "تحلیل عکس انجام نشد. دوباره تلاش کنید." });
  }
});

app.post("/api/stone/assist", textLimiter, async (req, res) => {
  try {
    const mode = String(req.body.mode || "catalog");
    if (!Object.prototype.hasOwnProperty.call(stonePrompts, mode) || mode === "identify" || mode === "quality") {
      return res.status(400).json({ error: "حالت متنی نامعتبر است." });
    }
    const input = typeof req.body.text === "string" ? req.body.text.trim() : "";
    if (!input || input.length > 7000) return res.status(400).json({ error: "متن باید بین ۱ تا ۷۰۰۰ نویسه باشد." });
    const language = req.body.language === "en" ? "English" : req.body.language === "ar" ? "Arabic" : "Persian";
    const answer = await askAI([{ role: "user", content: `${stonePrompts[mode]}\\nOutput language: ${language}.\\nUser content and facts:\\n${input}` }], 1200);
    return res.json({ answer });
  } catch (error) {
    console.error("Stone text assistant failed:", error.message);
    return res.status(error.status || 500).json({ error: error.status ? error.message : "درخواست انجام نشد. دوباره تلاش کنید." });
  }
});

app.use((error, _req, res, _next) => {
  if (error?.code === "LIMIT_FILE_SIZE") return res.status(413).json({ error: "حجم عکس بیش از حد مجاز است؛ حداکثر ۸ مگابایت." });
  if (error instanceof multer.MulterError) return res.status(400).json({ error: "فایل عکس معتبر نیست." });
  console.error("Request error:", error?.message || error);
  return res.status(400).json({ error: "درخواست قابل پردازش نیست." });
});

const port = Number(process.env.PORT || 8787);
app.listen(port, () => console.log(`WOW AI backend listening on ${port}`));
