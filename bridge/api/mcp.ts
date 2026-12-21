import { McpServer } from "@modelcontextprotocol/sdk/server/mcp.js";
import { StreamableHTTPServerTransport } from "@modelcontextprotocol/sdk/server/streamableHttp.js";
import { z } from "zod";
import { authorized, db, json, sha } from "./_shared.js";

export const config = { runtime: "nodejs" };
const allowed = ["refresh_integrations","collect_diagnostics","start_github_build","sync_workspace"] as const;

export default async function handler(req: Request): Promise<Response> {
  if (req.method !== "POST") return json({ error: "Method not allowed" }, 405);
  if (!authorized(req)) return json({ error: "Unauthorized" }, 401);
  const server = new McpServer({ name: "bgs-command-core", version: "1.0.0" });
  server.tool("bgs_status", "Read paired BGS Command Core Android device status.", {}, async () => {
    const client = db();
    const { data, error } = await client.from("bgs_devices").select("id,device_name,status,last_seen_at,app_version,created_at").order("created_at",{ascending:false}).limit(5);
    if (error) throw error;
    return { content: [{ type: "text", text: JSON.stringify(data) }] };
  });
  server.tool("bgs_pair_device", "Confirm an 8-character pairing code displayed by BGS Command Core. The app must first submit its code to /api/pair/start.", {
    code: z.string().regex(/^[A-Za-z0-9]{8}$/)
  }, async ({code}) => {
    const client = db();
    const {data:pair,error:pairError}=await client.from("bgs_pairing_codes").select("code_hash,expires_at,consumed_at").eq("code_hash",sha(code.toUpperCase())).single();
    if(pairError || !pair || pair.consumed_at || new Date(pair.expires_at).getTime()<Date.now()) return {content:[{type:"text",text:"Pairing code invalid or expired."}],isError:true};
    const {error}=await client.from("bgs_pairing_codes").update({consumed_at:new Date().toISOString()}).eq("code_hash",pair.code_hash).is("consumed_at",null);
    if(error) throw error;
    return {content:[{type:"text",text:"Pairing confirmed. The Android app can now complete device registration and activate background polling."}]};
  });
  server.tool("bgs_send_command", "Queue a permitted command for the paired Android app. Commands execute only when the device polls the bridge.", {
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
  try { return await transport.handleRequest(req); }
  finally { await transport.close(); await server.close(); }
}
