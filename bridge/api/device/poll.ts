import { db, json, sha } from "../_shared.js";
export default async function handler(req: Request): Promise<Response> {
  if(req.method!=="POST") return json({error:"Method not allowed"},405);
  const token=(req.headers.get("authorization")||"").replace(/^Bearer\s+/i,"");
  if(!token) return json({error:"Unauthorized"},401);
  const client=db();
  const {data:device,error}=await client.from("bgs_devices").select("id").eq("device_token_hash",sha(token)).eq("status","online").single();
  if(error || !device) return json({error:"Unauthorized"},401);
  await client.from("bgs_devices").update({last_seen_at:new Date().toISOString()}).eq("id",device.id);
  const {data,error:claimError}=await client.rpc("bgs_claim_commands",{p_device_id:device.id,p_limit:5});
  if(claimError) return json({error:"Queue unavailable"},503);
  return json({commands:data||[]});
}
