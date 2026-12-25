import { createClient } from "npm:@supabase/supabase-js@2";

const sazumi_account = JSON.parse(Deno.env.get("SAZUMI_FIREBASE")!);
const sazumi_db = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!);
const sazumi_encode = (sazumi_value: string) =>
  btoa(sazumi_value).replaceAll("+", "-").replaceAll("/", "_").replaceAll("=", "");
let sazumi_access = { token: "", until: 0 };

async function sazumi_login() {
  const sazumi_now = Math.floor(Date.now() / 1000);
  if (sazumi_access.until > sazumi_now) return sazumi_access.token;
  const sazumi_pem = sazumi_account.private_key.replace(/-----[^-]+-----|\s/g, "");
  const sazumi_key = await crypto.subtle.importKey(
    "pkcs8",
    Uint8Array.from(atob(sazumi_pem), (c) => c.charCodeAt(0)),
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["sign"],
  );
  const sazumi_text = sazumi_encode(JSON.stringify({ alg: "RS256", typ: "JWT" })) + "." + sazumi_encode(JSON.stringify({
    iss: sazumi_account.client_email,
    scope: "https://www.googleapis.com/auth/firebase.messaging",
    aud: "https://oauth2.googleapis.com/token",
    iat: sazumi_now,
    exp: sazumi_now + 3600,
  }));
  const sazumi_sign = await crypto.subtle.sign("RSASSA-PKCS1-v1_5", sazumi_key, new TextEncoder().encode(sazumi_text));
  const sazumi_jwt = sazumi_text + "." + sazumi_encode(String.fromCharCode(...new Uint8Array(sazumi_sign)));
  const sazumi_reply = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    body: new URLSearchParams({ grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer", assertion: sazumi_jwt }),
  });
  const sazumi_data = await sazumi_reply.json();
  if (!sazumi_reply.ok) throw new Error("google login failed");
  sazumi_access = { token: sazumi_data.access_token, until: sazumi_now + 3000 };
  return sazumi_access.token;
}

Deno.serve(async (sazumi_request) => {
  if (sazumi_request.headers.get("x-sazumi-key") !== Deno.env.get("SAZUMI_HOOK_KEY")) {
    return new Response("no", { status: 401 });
  }
  const { record: sazumi_record } = await sazumi_request.json();
  if (sazumi_record.quiet) return new Response("quiet");
  const { data: sazumi_row } = await sazumi_db.from("sazumi_pushes").select("token")
    .eq("user_id", sazumi_record.recipient).maybeSingle();
  if (!sazumi_row) return new Response("no token");
  const sazumi_reply = await fetch(
    `https://fcm.googleapis.com/v1/projects/${sazumi_account.project_id}/messages:send`,
    {
      method: "POST",
      headers: { Authorization: `Bearer ${await sazumi_login()}`, "Content-Type": "application/json" },
      body: JSON.stringify({
        message: { token: sazumi_row.token, data: { type: "wake" }, android: { priority: "HIGH", collapse_key: "wake" } },
      }),
    },
  );
  if (sazumi_reply.status === 404) {
    await sazumi_db.from("sazumi_pushes").delete().eq("user_id", sazumi_record.recipient);
  }
  return new Response("done");
});
