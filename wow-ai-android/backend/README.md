# WOW AI API backend

The Android app sends multipart requests to `POST /api/analyze` with `image`, `mode` and `language` fields.

Set `OPENAI_API_KEY` as a server environment secret. Never put it in the Android app or GitHub source. This backend is a deployment template; it is not hosted automatically by GitHub Pages.

The age mode asks for a broad apparent-age range for entertainment only. It must not be used for identity, eligibility, employment, credit, health or other consequential decisions.

## Basic abuse protection

The analysis endpoint accepts images up to 8 MB and is limited to 10 requests per IP per 15 minutes. This in-memory rate limit is a basic safeguard for a small deployment, not a complete production abuse-prevention system. For a public launch, add persistent rate limiting, authentication or per-user quotas, monitoring, and provider-cost alerts.
