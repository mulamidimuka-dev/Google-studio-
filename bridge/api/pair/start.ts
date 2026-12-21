import { db, json, sha } from "../_shared.js";
export default async function handler(req: Request): Promise<Response> {
  if(req.method!=="POST") return json({error:"Method not allowed"},405);
  const body=await req.json().catch(()=>null) as {code?:string}|null;
  const code=(body?.code||"").trim().toUpperCase();
  if(!/^[A-Z0-9]{8}$/.test(code)) return json({error:"Pairing code must be 8 alphanumeric characters"},400);
  const client=db();
  const {error}=await client.from("bgs_pairing_codes").insert({code_hash:sha(code),expires_at:new Date(Date.now()+10*60*1000).toISOString()});
  if(error) return json({error:"Could not create pairing request"},409);
  return json({status:"awaiting_chatgpt_confirmation",expiresInSeconds:600});
}
