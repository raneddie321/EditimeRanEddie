import { route, Fault, sql } from "../server/core.js";
import { plan, request, registry } from "../server/planner.js";
import { createHash } from "node:crypto";
export const POST = route(["POST"], async (req, id) => {
  const input = request.parse(await req.json()),
    db = sql(),
    key = input.task;
  const hash = createHash("sha256").update(JSON.stringify(input)).digest("hex");
  const models = await registry();
  if (!models.length) throw new Fault(503);
  const [r] =
    await db`select reserve(${id},${key},${hash},${input.model === "team" ? 2 : 1}) status`.catch(
      (e) => {
        if (e.code === "23514") throw new Fault(402);
        throw e;
      },
    );
  if (r.status === "done")
    return (
      await db`select result from tasks where owner=${id} and task=${key}`
    )[0].result;
  if (r.status !== "new") throw new Fault(409);
  try {
    const { result, cost } = await plan(input, models);
    const [done] =
      await db`select finish(${id},${key},${db.json(result)},${cost}) ok`;
    if (!done.ok) throw new Fault(409);
    return result;
  } catch (err) {
    await db`select finish(${id},${key},null,null)`;
    throw err;
  }
});
