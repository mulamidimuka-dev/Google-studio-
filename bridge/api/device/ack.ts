import { db, json, sha } from "../_shared.js";
export default async function handler(req: Request): Promise<Response> {
  if(req.method!=="POST") return json({error:"Method not allowed"},405);
  const token=(req.headers.get("authorization")||"").replace(/^Bearer\s+/i,"");
  const body=await req.json().catch(()=>null) as {commandId?:string;status?:"succeeded"|"failed";result?:unknown}|null;
  if(!token || !body?.commandId || !body.status) return json({error:"Missing acknowledgement data"},400);
  const client=db();
  const {data:device,error}=await client.from("bgs_devices").select("id").eq("device_token_hash",sha(token)).eq("status","online").single();
  if(error || !device) return json({error:"Unauthorized"},401);
  const {data,error:updateError}=await client.from("bgs_commands").update({status:body.status,result:body.result||{},completed_at:new Date().toISOString()}).eq("id",body.commandId).eq("device_id",device.id).eq("status","claimed").select("id,status").single();
  if(updateError || !data) return json({error:"Command not found or already completed"},404);
  return json(data);
}
