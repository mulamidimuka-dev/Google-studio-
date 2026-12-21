# BGS Command Core Bridge

A remote MCP endpoint for ChatGPT plus a secure command queue for the Android companion.

## Runtime contract
- MCP endpoint: `POST /api/mcp`, Streamable HTTP, bearer authentication.
- Android pairing: a short-lived one-time code is stored as a SHA-256 hash in `bgs_pairing_codes`; the app exchanges it for a device token.
- Device polling: `POST /api/device/poll` every 15 minutes (WorkManager) or during an explicitly enabled foreground session.
- Acknowledgement: `POST /api/device/ack`.
- Commands are allow-listed. Arbitrary shell execution and arbitrary code execution are not exposed.

## Required free-tier storage
Provision a Supabase project in the user's selected organization, apply `schema.sql`, and configure `SUPABASE_URL`, `SUPABASE_SERVICE_ROLE_KEY`, and a high-entropy `BGS_MCP_ACCESS_TOKEN` in Vercel. Never commit these values.

## ChatGPT connector
Register the deployed MCP URL in ChatGPT's supported custom connector settings using bearer auth. This final account-side registration cannot be performed by an APK or by a repository deployment.

## Android background behavior
WorkManager periodic execution is best-effort and has a 15-minute minimum interval. For near-real-time operation Android requires an explicitly started foreground service with a persistent notification and may still apply battery restrictions. Do not describe periodic polling as instant.
