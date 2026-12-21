import { createClient } from "@supabase/supabase-js";
import { createHash, timingSafeEqual } from "node:crypto";

export function db() {
  const url = process.env.SUPABASE_URL;
  const key = process.env.SUPABASE_SERVICE_ROLE_KEY;
  if (!url || !key) throw new Error("Bridge storage is not configured");
  return createClient(url, key, { auth: { persistSession: false } });
}
export function sha(value: string) { return createHash("sha256").update(value).digest("hex"); }
export function authorized(req: Request) {
  const expected = process.env.BGS_MCP_ACCESS_TOKEN || "";
  const actual = (req.headers.get("authorization") || "").replace(/^Bearer\s+/i, "");
  if (!expected || !actual) return false;
  const a = Buffer.from(actual), b = Buffer.from(expected);
  return a.length === b.length && timingSafeEqual(a,b);
}
export function json(data: unknown, status=200) {
  return new Response(JSON.stringify(data), { status, headers: { "content-type": "application/json", "cache-control": "no-store" } });
}
