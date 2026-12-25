import { createClient } from "npm:@supabase/supabase-js@2";

const sazumi_db = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!);

Deno.serve(async (sazumi_request) => {
  const sazumi_token = (sazumi_request.headers.get("Authorization") ?? "").replace("Bearer ", "");
  const { data: sazumi_data } = await sazumi_db.auth.getUser(sazumi_token);
  if (!sazumi_data.user) return new Response("no", { status: 401 });
  const sazumi_reply = await fetch(
    `https://rtc.live.cloudflare.com/v1/turn/keys/${Deno.env.get("SAZUMI_TURN_ID")}/credentials/generate-ice-servers`,
    {
      method: "POST",
      headers: { Authorization: `Bearer ${Deno.env.get("SAZUMI_TURN_SECRET")}`, "Content-Type": "application/json" },
      body: JSON.stringify({ ttl: 86400 }),
    },
  );
  if (!sazumi_reply.ok) return new Response("no relay", { status: 502 });
  return new Response(await sazumi_reply.text(), { headers: { "Content-Type": "application/json" } });
});
