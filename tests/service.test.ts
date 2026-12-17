import test from "node:test";
import assert from "node:assert/strict";
import { PGlite } from "@electric-sql/pglite";
import { readFileSync } from "node:fs";
import { validate, request } from "../server/planner.js";
import { identify } from "../server/core.js";
import { GET as health } from "../api/health.js";
import { GET as projects } from "../api/projects.js";
test("public health and private endpoints", async () => {
  assert.equal((await health().json()).service, "editime");
  assert.equal(
    (await projects(new Request("https://example.org"))).status,
    401,
  );
  const body = Buffer.from(
    JSON.stringify({ app: "floppy", t: "game" }),
  ).toString("base64url");
  await assert.rejects(
    identify(
      new Request("https://example.org", {
        headers: { Authorization: "Bearer " + body + ".invalid" },
      }),
    ),
  );
});
test("validate sequentially and block unknown tools", () => {
  const input = request.parse({
    task: crypto.randomUUID(),
    model: "auto",
    selected: 0,
    prompt: "cut",
    clips: [{ duration: 6000, mute: false, mono: false, rotation: 0 }],
  });
  const cut = { action: "split", index: 0, ms: 3000, text: "" };
  assert.equal(validate({ ops: [cut] }, input).ops.length, 1);
  assert.throws(() => validate({ ops: [cut, cut] }, input));
  assert.throws(() => validate({ ops: [{ ...cut, action: "shell" }] }, input));
});
test("migration, owner isolation, conflicts, reservations and refunds", async () => {
  const db = new PGlite();
  try {
    await db.exec(readFileSync("db/001.sql", "utf8"));
    async function one(expr: string) {
      return (await db.query<{ v: unknown }>("select " + expr + " as v"))
        .rows[0].v;
    }
    const key = "'" + crypto.randomUUID() + "'";
    const doc = JSON.stringify({ id: crypto.randomUUID(), remote: 0 });
    assert.equal(await one("save_project('a','" + doc + "')"), 1);
    assert.equal(await one("save_project('a','" + doc + "')"), null);
    assert.equal(await one("save_project('b','" + doc + "')"), 1);
    assert.equal(await one("post_credit('a'," + key + ",'grant',3)"), true);
    const reserve = "reserve('a'," + key + ",'abc',2)";
    assert.equal(await one(reserve), "new");
    assert.equal(await one(reserve), "pending");
    assert.equal(await one("reserve('a'," + key + ",'other',2)"), "conflict");
    assert.equal(await one("(select balance from wallets where owner='a')"), 1);
    await assert.rejects(one("reserve('a',gen_random_uuid(),'abc',2)"));
    const refund = "finish('a'," + key + ",null,null)";
    assert.equal(await one(refund), true);
    assert.equal(await one(refund), false);
    assert.equal(await one("(select balance from wallets where owner='a')"), 3);
  } finally {
    await db.close();
  }
});
