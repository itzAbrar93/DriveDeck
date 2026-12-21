import { NextResponse } from "next/server";
import { createUserClient } from "@/lib/supabase/server";
import { assertSameOrigin } from "@/lib/request";

export async function POST(req: Request) {
  try {
    assertSameOrigin(req);
  } catch {
    return new NextResponse(null, { status: 403 });
  }
  const supabase = await createUserClient();
  await supabase.auth.signOut();
  return NextResponse.redirect(new URL("/login", req.url), { status: 303 });
}
