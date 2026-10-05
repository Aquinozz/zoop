import assert from "node:assert/strict";
import test from "node:test";

import { load } from "./support/load.mjs";

const token = await load("/lib/token.ts");

const jwt = (payload) => {
  const encode = (value) => Buffer.from(JSON.stringify(value)).toString("base64url");
  return `${encode({ alg: "HS256" })}.${encode(payload)}.assinatura`;
};

test("parseToken lê e-mail, papel e validade do JWT", () => {
  const user = token.parseToken(jwt({ sub: "bianca@email.com", roles: ["ROLE_TUTOR"], exp: 1800000000 }));
  assert.deepEqual(user, { email: "bianca@email.com", role: "ROLE_TUTOR", exp: 1800000000 });
});

test("parseToken devolve null para token malformado", () => {
  assert.equal(token.parseToken("nao-e-um-jwt"), null);
  assert.equal(token.parseToken("a.%%%.c"), null);
});

test("isExpired considera vencido o token sem usuário ou com exp no passado", () => {
  const agora = 1_700_000_000_000;
  assert.equal(token.isExpired(null, agora), true);
  assert.equal(token.isExpired({ email: "a", role: "ROLE_TUTOR", exp: 1_699_999_999 }, agora), true);
  assert.equal(token.isExpired({ email: "a", role: "ROLE_TUTOR", exp: 1_700_000_001 }, agora), false);
  assert.equal(token.isExpired({ email: "a", role: "ROLE_TUTOR" }, agora), false);
});

test("dashboardPathFor manda cada papel para o painel certo", () => {
  assert.equal(token.dashboardPathFor("ROLE_TUTOR"), "/tutor");
  assert.equal(token.dashboardPathFor("ROLE_PROFISSIONAL"), "/profissional");
  assert.equal(token.dashboardPathFor("ROLE_ADMIN"), "/profissional");
  assert.equal(token.dashboardPathFor(undefined), "/tutor");
});
