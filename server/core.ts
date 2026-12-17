import postgres from "postgres";
import { z } from "zod";
let db: ReturnType<typeof postgres> | undefined;
export function sql() {
  if (!process.env.DATABASE_URL) throw new Fault(503);
  return (db ??= postgres(process.env.DATABASE_URL, {
    max: 2,
    prepare: false,
    idle_timeout: 10,
    connect_timeout: 5,
  }));
}
export class Fault extends Error {
  constructor(public status: number) {
    super();
  }
}
export async function identify(req: Request) {
  const auth = req.headers.get("authorization") ?? "";
  if (!/^Bearer [\w-]+\.[\w-]+$/.test(auth) || auth.length > 2007)
    throw new Fault(401);
  const [body] = auth.slice(7).split(".");
  let claim;
  try {
    claim = JSON.parse(Buffer.from(body!, "base64url").toString());
  } catch {
    throw new Fault(401);
  }
  if (claim?.app !== "editime" || claim.t !== "game") throw new Fault(401);
  const me = await fetch("https://id.raneddie.com/api/game/me", {
    headers: { Authorization: auth },
    redirect: "error",
    cache: "no-store",
    signal: AbortSignal.timeout(6000),
  });
  if (!me.ok) throw new Fault(me.status === 401 ? 401 : 503);
  const user = await me.json();
  if (!user.id || user.id !== claim.sub) throw new Fault(401);
  return user.id as string;
}
export function route(
  methods: string[],
  handler: (req: Request, owner: string) => Promise<unknown>,
) {
  return async (req: Request) => {
    try {
      if (!methods.includes(req.method)) throw new Fault(405);
      const id = await identify(req);
      const [rate] =
        await sql()`insert into limits values(${id},floor(extract(epoch from now())/60),1)
 on conflict(owner) do update set hits=case when limits.bucket=excluded.bucket then limits.hits+1 else 1 end,bucket=excluded.bucket returning hits`;
      if (rate.hits > 30) throw new Fault(429);
      return Response.json(await handler(req, id), {
        headers: { "cache-control": "private,no-store" },
      });
    } catch (e) {
      const status =
        e instanceof Fault
          ? e.status
          : e instanceof z.ZodError || e instanceof SyntaxError
            ? 400
            : 503;
      if (status >= 500) console.error("Editime service failure", status);
      return Response.json({ error: status }, { status });
    }
  };
}
const clip = z
  .object({
    label: z.string().max(128),
    start: z.int().nonnegative(),
    end: z.int().positive(),
    source: z.int().positive(),
    mute: z.boolean(),
    mono: z.boolean(),
    rotation: z.int().min(0).max(270),
    caption: z.string().max(160),
  })
  .strict()
  .refine((c) => c.start < c.end && c.end <= c.source);
export const snapshot = z
  .object({
    schema: z.literal(1),
    remote: z.int().nonnegative(),
    id: z.uuid(),
    name: z.string().min(1).max(180),
    model: z.string().max(200),
    updated: z.int(),
    height: z.int().min(480).max(2160),
    clips: z.array(clip),
    media: z.array(clip),
  })
  .strict();
