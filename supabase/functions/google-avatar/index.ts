import { createClient } from "npm:@supabase/supabase-js@2";

const MAX_AVATAR_BYTES = 2 * 1024 * 1024;
const MAX_REDIRECTS = 3;

function isAllowedGoogleAvatarUrl(value: string): boolean {
  try {
    const url = new URL(value);
    const host = url.hostname.toLowerCase();
    return url.protocol === "https:" &&
      (host === "googleusercontent.com" || host.endsWith(".googleusercontent.com"));
  } catch {
    return false;
  }
}

async function fetchAllowedAvatar(initialUrl: string): Promise<Response> {
  let currentUrl = initialUrl;
  for (let redirect = 0; redirect <= MAX_REDIRECTS; redirect += 1) {
    if (!isAllowedGoogleAvatarUrl(currentUrl)) {
      return new Response("Avatar host is not allowed", { status: 400 });
    }
    const upstream = await fetch(currentUrl, {
      redirect: "manual",
      headers: {
        Accept: "image/*",
        "User-Agent": "Nanfengji-Avatar-Proxy/1.0",
      },
    });
    if (upstream.status >= 300 && upstream.status < 400) {
      const location = upstream.headers.get("location");
      if (!location || redirect === MAX_REDIRECTS) {
        return new Response("Avatar redirect was rejected", { status: 502 });
      }
      currentUrl = new URL(location, currentUrl).toString();
      continue;
    }
    return upstream;
  }
  return new Response("Avatar redirect limit exceeded", { status: 502 });
}

Deno.serve(async (request) => {
  if (request.method !== "POST") {
    return new Response("Method not allowed", { status: 405 });
  }
  const authorization = request.headers.get("Authorization");
  if (!authorization?.startsWith("Bearer ")) {
    return new Response("Authentication required", { status: 401 });
  }
  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  const anonKey = Deno.env.get("SUPABASE_ANON_KEY");
  if (!supabaseUrl || !anonKey) {
    return new Response("Service is not configured", { status: 500 });
  }
  const client = createClient(supabaseUrl, anonKey, {
    global: { headers: { Authorization: authorization } },
    auth: { persistSession: false },
  });
  const { data: { user }, error } = await client.auth.getUser();
  if (error || !user) {
    return new Response("Invalid session", { status: 401 });
  }
  const body = await request.json().catch(() => null) as { url?: unknown } | null;
  const avatarUrl = typeof body?.url === "string" ? body.url.trim() : "";
  if (!isAllowedGoogleAvatarUrl(avatarUrl)) {
    return new Response("Invalid avatar URL", { status: 400 });
  }
  const upstream = await fetchAllowedAvatar(avatarUrl);
  if (!upstream.ok) {
    return new Response("Avatar is unavailable", { status: 502 });
  }
  const contentType = upstream.headers.get("content-type") ?? "";
  const declaredSize = Number(upstream.headers.get("content-length") ?? "0");
  if (!contentType.startsWith("image/") || declaredSize > MAX_AVATAR_BYTES) {
    return new Response("Avatar response was rejected", { status: 502 });
  }
  const bytes = new Uint8Array(await upstream.arrayBuffer());
  if (bytes.byteLength > MAX_AVATAR_BYTES) {
    return new Response("Avatar is too large", { status: 413 });
  }
  return new Response(bytes, {
    status: 200,
    headers: {
      "Content-Type": contentType,
      "Cache-Control": "private, max-age=86400",
      "X-Content-Type-Options": "nosniff",
      Vary: "Authorization",
    },
  });
});
