import { route, sql, snapshot, Fault } from "../server/core.js";
export const GET = route(["GET", "POST", "DELETE"], async (req, id) => {
  const db = sql();
  if (req.method === "GET")
    return {
      projects:
        await db`select data,revision from projects where owner=${id} order by updated desc limit 25`,
    };
  if (req.method === "DELETE") {
    const { id: key, remote } = snapshot
      .pick({ id: true, remote: true })
      .parse(await req.json());
    const rows =
      await db`delete from projects where owner=${id} and id=${key} and revision=${remote} returning id`;
    if (!rows.length) throw new Fault(409);
    return { deleted: key };
  }
  const data = snapshot.parse(await req.json());
  if (JSON.stringify(data).length > 100000) throw new Fault(413);
  const [r] = await db`select save_project(${id},${db.json(data)}) as revision`;
  if (!r.revision) throw new Fault(409);
  return r;
});
export const POST = GET,
  DELETE = GET;
