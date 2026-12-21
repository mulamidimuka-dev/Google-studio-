import { db, json, sha } from "../_shared.js";
export default async function handler(req: Request): Promise<Response> {
  if(req.method!=="POST") return json({error:"Method not allowed"},405);
  const body=await req.json().catch(()=>null) as {code?:string;deviceToken?:string;deviceName?:string;appVersion?:string}|null;
  if(!body?.code || !body.deviceToken) return json({error:"Pairing code and device token required"},400);
  const client=db();
  const {data:pair,error:pairError}=await client.from("bgs_pairing_codes").select("code_hash,expires_at,consumed_at").eq("code_hash",sha(body.code.toUpperCase())).single();
  if(pairError || !pair || !pair.consumed_at || new Date(pair.expires_at).getTime()<Date.now()) return json({error:"Pairing code has not been confirmed or has expired"},401);
  const {data,error}=await client.from("bgs_devices").insert({device_name:body.deviceName||"BGS Command Core Android",device_token_hash:sha(body.deviceToken),status:"online",last_seen_at:new Date().toISOString(),app_version:body.appVersion||null}).select("id,status").single();
  if(error) return json({error:"Device registration failed"},500);
  return json(data);
}
