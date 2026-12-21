import type { VercelRequest, VercelResponse } from "@vercel/node";
import { randomBytes } from "node:crypto";
import { McpServer } from "@modelcontextprotocol/sdk/server/mcp.js";
import { StreamableHTTPServerTransport } from "@modelcontextprotocol/sdk/server/streamableHttp.js";
import { z } from "zod";
import { authorized } from "./_shared.js";

const allowed = ["refresh_integrations","collect_diagnostics","start_github_build","sync_workspace"] as const;
function makeCode() {
  const alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
  const bytes = randomBytes(8);
  return Array.from(bytes, b => alphabet[b % alphabet.length]).join("");
}
async function bridgeAction(action: string, fields: Record<string, unknown> = {}) {
  const url = process.env.SUPABASE_URL;
  const token = process.env.BGS_MCP_ACCESS_TOKEN;
  if (!url || !token) throw new Error("Bridge authentication is not configured");
  const response = await fetch(url + "/functions/v1/bgs-command-bridge", {
    method: "POST",
    headers: { "content-type": "application/json", "x-bgs-token": token },
    body: JSON.stringify({ action, ...fields })
  });
  const data = await response.json().catch(() => ({}));
  if (!response.ok) throw new Error(String(data.error || "Bridge database operation failed"));
  return data;
}

export default async function handler(req: VercelRequest, res: VercelResponse): Promise<void> {
  if (req.method !== "POST") { res.status(405).json({ error: "Method not allowed" }); return; }
  if (!authorized({ headers: new Headers({ authorization: String(req.headers.authorization || "") }) } as Request)) {
    res.status(401).json({ error: "Unauthorized" }); return;
  }

  const server = new McpServer({ name: "bgs-command-core", version: "1.1.0" });
  server.tool("bgs_create_pairing_code", "Create a one-time 10-minute pairing code for the BGS Command Core Android app.", {}, async () => {
    const code = makeCode();
    await bridgeAction("create_pairing_code", { code });
    return { content: [{ type: "text", text: JSON.stringify({ code, expires_in_seconds: 600 }) }] };
  });

  server.tool("bgs_status", "Read paired BGS Command Core Android device status.", {}, async () => {
    const data = await bridgeAction("status");
    return { content: [{ type: "text", text: JSON.stringify(data) }] };
  });

  server.tool("bgs_pair_device", "Confirm a one-time pairing code created by bgs_create_pairing_code.", {
    code: z.string().regex(/^[A-HJ-NP-Z2-9]{8}$/)
  }, async ({code}) => {
    const data = await bridgeAction("pair_device", { code: code.toUpperCase() });
    return { content: [{ type: "text", text: JSON.stringify(data) }] };
  });

  server.tool("bgs_send_command", "Queue a permitted command for the paired Android app. Execution happens when the device polls the bridge.", {
    command: z.enum(allowed),
    payload: z.record(z.string(), z.unknown()).optional()
  }, async ({command,payload}) => {
    const data = await bridgeAction("send_command", { command, payload: payload || {} });
    return { content: [{ type: "text", text: JSON.stringify(data) }] };
  });

  const transport = new StreamableHTTPServerTransport({ sessionIdGenerator: undefined });
  await server.connect(transport);
  await transport.handleRequest(req, res, req.body);
}
