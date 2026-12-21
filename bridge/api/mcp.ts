import type { VercelRequest, VercelResponse } from "@vercel/node";
import { randomBytes } from "node:crypto";
import { McpServer } from "@modelcontextprotocol/sdk/server/mcp.js";
import { StreamableHTTPServerTransport } from "@modelcontextprotocol/sdk/server/streamableHttp.js";
import { z } from "zod";
import { authorized, db, sha } from "./_shared.js";

const allowed = ["refresh_integrations","collect_diagnostics","start_github_build","sync_workspace"] as const;
function makeCode() {
  const alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
  const bytes = randomBytes(8);
  return Array.from(bytes, b => alphabet[b % alphabet.length]).join("");
}

export default async function handler(req: VercelRequest, res: VercelResponse): Promise<void> {
  if (req.method !== "POST") { res.status(405).json({ error: "Method not allowed" }); return; }
  if (!authorized({ headers: new Headers({ authorization: String(req.headers.authorization || "") }) } as Request)) {
    res.status(401).json({ error: "Unauthorized" }); return;
  }

  const server = new McpServer({ name: "bgs-command-core", version: "1.0.0" });
  server.tool("bgs_create_pairing_code", "Create a one-time 10-minute pairing code for the BGS Command Core Android app.", {}, async () => {
    const code = makeCode();
    const { error } = await db().from("bgs_pairing_codes").insert({
      code_hash: sha(code),
      expires_at: new Date(Date.now() + 10 * 60 * 1000).toISOString()
    });
    if (error) throw error;
    return { content: [{ type: "text", text: JSON.stringify({ code, expires_in_seconds: 600 }) }] };
  });

  server.tool("bgs_status", "Read paired BGS Command Core Android device status.", {}, async () => {
    const { data, error } = await db().from("bgs_devices").select("id,device_name,status,last_seen_at,app_version,created_at").order("created_at",{ascending:false}).limit(5);
    if (error) throw error;
    return { content: [{ type: "text", text: JSON.stringify(data) }] };
  });

  server.tool("bgs_pair_device", "Confirm a one-time pairing code created by bgs_create_pairing_code.", {
    code: z.string().regex(/^[A-HJ-NP-Z2-9]{8}$/)
  }, async ({code}) => {
    const client = db();
    const {data:pair,error:pairError}=await client.from("bgs_pairing_codes").select("code_hash,expires_at,consumed_at").eq("code_hash",sha(code.toUpperCase())).single();
    if(pairError || !pair || pair.consumed_at || new Date(pair.expires_at).getTime()<Date.now()) return {content:[{type:"text",text:"Pairing code invalid or expired."}],isError:true};
    const {data,error}=await client.from("bgs_pairing_codes").update({consumed_at:new Date().toISOString()}).eq("code_hash",pair.code_hash).is("consumed_at",null).select("code_hash").maybeSingle();
    if(error || !data) return {content:[{type:"text",text:"Pairing code already used or unavailable."}],isError:true};
    return {content:[{type:"text",text:"Pairing confirmed. Register the Android device now."}]};
  });

  server.tool("bgs_send_command", "Queue a permitted command for the paired Android app. Execution happens when the device polls the bridge.", {
    command: z.enum(allowed),
    payload: z.record(z.string(), z.unknown()).optional()
  }, async ({command,payload}) => {
    const client = db();
    const {data:devices,error:deviceError}=await client.from("bgs_devices").select("id").eq("status","online").order("last_seen_at",{ascending:false}).limit(1);
    if(deviceError) throw deviceError;
    const device=devices?.[0];
    if(!device) return {content:[{type:"text",text:"No paired BGS device is currently online."}]};
    const {data,error}=await client.from("bgs_commands").insert({device_id:device.id,command,payload:payload||{}}).select("id,command,status,created_at").single();
    if(error) throw error;
    return {content:[{type:"text",text:JSON.stringify(data)}]};
  });

  const transport = new StreamableHTTPServerTransport({ sessionIdGenerator: undefined });
  await server.connect(transport);
  await transport.handleRequest(req, res, req.body);
}
