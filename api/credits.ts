import { route, sql } from "../server/core.js";
export const GET = route(["GET"], async (_, owner) => {
  const db = sql();
  return {
    balance:
      (await db`select balance from wallets where owner=${owner}`)[0]
        ?.balance ?? 0,
    events:
      await db`select kind,delta,created from ledger where owner=${owner} order by created desc limit 50`,
  };
});
