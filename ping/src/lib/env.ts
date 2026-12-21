import "server-only";

function required(name: string): string {
  const v = process.env[name];
  if (!v) throw new Error(`Missing required environment variable ${name}`);
  return v;
}

export const serverEnv = {
  get supabaseUrl() {
    return required("NEXT_PUBLIC_SUPABASE_URL");
  },
  get supabaseAnonKey() {
    return process.env.NEXT_PUBLIC_SUPABASE_ANON_KEY || required("NEXT_PUBLIC_SUPABASE_PUBLISHABLE_KEY");
  },
  get serviceRoleKey() {
    return process.env.SUPABASE_SERVICE_ROLE_KEY || required("SUPABASE_SECRET_KEY");
  },
  get guestTokenSecret() {
    const s = required("GUEST_TOKEN_SECRET");
    if (s.length < 32) throw new Error("GUEST_TOKEN_SECRET must be at least 32 characters");
    return s;
  },
  get appUrl() {
    return (process.env.NEXT_PUBLIC_APP_URL || "http://localhost:3000").replace(/\/$/, "");
  },
  get isProduction() {
    return process.env.NODE_ENV === "production";
  },
};
