import { route } from "../server/core.js";
import { registry } from "../server/planner.js";
export const GET = route(["GET"], async () => ({ models: await registry() }));
