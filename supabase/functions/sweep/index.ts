import { createClient } from "npm:@supabase/supabase-js@2";

const sazumi_db = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!);

Deno.serve(async (sazumi_request) => {
  if (sazumi_request.headers.get("x-sazumi-key") !== Deno.env.get("SAZUMI_HOOK_KEY")) {
    return new Response("no", { status: 401 });
  }
  const { data: sazumi_files, error: sazumi_error } = await sazumi_db.rpc("sazumi_old_files");
  if (sazumi_error) return new Response(sazumi_error.message, { status: 500 });
  if (sazumi_files.length) await sazumi_db.storage.from("sealed").remove(sazumi_files);
  return new Response(String(sazumi_files.length));
});
