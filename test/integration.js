import assert from "node:assert/strict";
import { setTimeout as pause } from "node:timers/promises";
import { client, secret, checks, empPass } from "./client.js";
import { pages } from "../frontend/src/model.js";
const a = client(),
  e = client(),
  g = client(),
  store = "中心店",
  dest = "滨江店",
  card = "M008",
  expiry = "2099-12-31";
const { cmd, list } = a;
const get = async (k, id, q = "") =>
  (await list(k, { q, export: !["seats", "bills"].includes(k) })).rows.find(
    (x) => x.id === id,
  );
const ref = (r) => ({ id: r.id, revision: r.revision });
async function race(op, v, count = 4) {
  await pause(600);
  const responses = await Promise.all(
    Array.from({ length: count }, () => cmd(op, v, [200, 409])),
  );
  assert.equal(responses.filter((x) => x.http === 200).length, 1);
  console.log(op, "1 /", count);
  return responses.find((x) => x.http === 200);
}
await g.list("seats", {}, 401);
await a.login();
await a.call("command", { op: "桌台" }, 403, false);
for (const k in pages) await list(k);
let seat = {
  store,
  zone: "大厅",
  weekday: "00:00=30,12:00=36,18:00=48",
  weekend: "00:00=48,18:00=60",
  minutes: 120,
  minimum: 30,
  packagefee: 80,
};
await cmd("桌台", { ...seat, weekday: "24:00=1", title: "异常" }, 400);
if (!(await list("seats")).total)
  for (let i = 1; i <= 12; i++)
    await cmd("桌台", {
      ...seat,
      title: (i <= 6 ? "美式" : "中式") + String(i).padStart(2, "0") + " 台",
      zone: i <= 6 ? "大厅" : "静区",
    });
assert.equal((await list("seats", { page: 2 })).rows.length, 2);
await cmd("门店", { store: dest });
await cmd("员工", {
  store: dest,
  login: "op37",
  password: empPass,
  label: "滨江前台",
  kind: "收银员",
});
await e.login("op37", empPass);
await e.list("audit", {}, 403);
assert.equal((await e.list("seats")).total, 0);
await e.cmd("开台", { id: 1, revision: 1, plan: 0 }, 403);
await cmd("停用", { id: 2, revision: 1 });
await cmd("启用", { id: 2, revision: 2 });
await e.list("seats", {}, 401);
await pause(800);
await cmd("会员", { card, person: "陈女士", tier: "银卡", discount: 90 });
await cmd("会员", {
  card: "M009",
  person: "张先生",
  tier: "普通",
  discount: 100,
});
await race("充值", { store, id: 1, amount: 300, token: secret() });
await cmd("发券", { store, id: 1, threshold: 50, saving: 10, expiry });
await cmd("营销", {
  id: 1,
  revision: 1,
  threshold: 90,
  saving: 5,
  rounding: "不抹零",
});
let i = 0;
for (const [title, price, kitchen] of [
  ["茉莉花茶", 12, "水吧"],
  ["黑椒牛肉饭", 32, "热厨"],
  ["苏打水", 8, "水吧"],
  ["鸡肉三明治", 18, "冷餐"],
  ["桂花拿铁", 26, "水吧"],
  ["香烤薯角", 20, "热厨"],
]) {
  let barcode = "TD" + ++i;
  await cmd("商品", {
    title,
    barcode,
    price,
    vip: price - 2,
    cost: price / 2,
    category: kitchen === "水吧" ? "饮品" : "简餐",
    kitchen,
    supplier: "江南食品",
    safety: 5,
    reward: "是",
    gift: 20,
  });
  await cmd("进货", { store, barcode, qty: i === 4 ? 4 : 50, expiry });
  await pause(180);
}
let unit = { store, barcode: "TD1" };
await cmd("退货", { ...unit, qty: 51 }, 409);
await cmd("进货", { ...unit, qty: 5, expiry: "2022-12-01" }, 409);
await cmd("盘点", { ...unit, qty: 49, revision: 2 });
await cmd("盘点", { ...unit, qty: 40, revision: 2 }, 409);
await cmd("退货", { ...unit, qty: 1 });
let transfer = await cmd("调拨", { ...unit, qty: 8, dest });
await race("签收", { id: transfer.id });
const open = async (id, extra = {}) => ({
  ...ref(await get("seats", id)),
  plan: 90,
  mode: "计时",
  ...extra,
});
let start = await open(1, { card, mode: "包时" });
let key = (await race("开台", start, 6)).id;
const bill = () => get("bills", key),
  task = async (op, data = {}, status) =>
    cmd(op, { ...ref(await bill()), ...data }, status);
let qr = (await bill()).accesskey;
await cmd("开台", await open(1), 409);
await task("结账", { points: 0, expected: 8000, method: "现金" }, 409);
await task("加购", { barcode: "TD1", qty: 1 });
await g.call("guest", { key: "no" }, 404);
const order = { key: qr, barcode: "TD1", qty: 1, token: secret() };
await g.call("guest", order);
await g.call("guest", order, 409);
await task("暂停");
await g.call("guest", { ...order, token: secret() }, 409);
await task("暂停", {}, 409);
await task("续时", { more: 30 });
assert.equal((await bill()).plan, 120);
await task("换台", { target: 2 });
await g.call("guest", { key: qr }, 404);
await task("继续");
await task("挂单");
let r = await bill();
assert.equal(r.charge, 8000);
assert.equal(r.goods, 2000);
assert.equal(r.total, 7500);
let pay = { ...ref(r), points: 0, expected: 7500, method: "储值" };
await cmd("结账", { ...pay, expected: 1 }, 409);
await cmd("结账", { ...pay, points: 5, expected: 7495 }, 409);
await race("结账", pay);
const member = () => get("members", 1),
  stock = async () =>
    (await list("stock", { q: "TD1" })).rows.find((x) => x.store === store);
assert.equal((await member()).balance, 22500);
assert.equal((await member()).points, 75);
assert.equal((await stock()).qty, 38);
assert.equal((await get("coupons", 1)).usedby, key);
await race("退单", { ...ref(await bill()), remark: "整单撤销" });
assert.equal((await stock()).qty, 40);
assert.equal((await member()).balance, 30000);
assert.equal((await member()).points, 0);
assert.equal((await get("coupons", 1)).usedby, null);
console.log(
  "80 + 20 -> 90 - 5 - 10 = 75; refund restored balance, stock, points, coupon",
);
const openBill = async (id, extra) => {
  key = (await cmd("开台", await open(id, extra))).id;
};
const settle = async (method, points = 0) => {
  await task("暂停");
  const v = await bill();
  await task("结账", { method, points, expected: v.total - points });
};
await openBill(1, { card });
await task("加购", { barcode: "TD2", qty: 2 });
await settle("赊账");
await race("回款", ref(await bill()));
await cmd("兑换", { id: 1, store, barcode: "TD1" });
await openBill(2, { card });
await settle("现金", 10);
await openBill(3);
let root = key;
await openBill(4);
await task("加购", { barcode: "TD3", qty: 1 });
await task("并台", { target: 3 });
key = root;
assert.equal((await bill()).total, 6800);
await settle("现金");
await openBill(1, { mode: "包时", card });
await task("加购", { barcode: "TD5", qty: 1 });
await openBill(2);
await task("加购", { barcode: "TD2", qty: 1 });
await task("暂停");
await openBill(4);
await task("加购", { barcode: "TD3", qty: 2 });
await task("挂单");
await pause(700);
await openBill(6, { card: "M009" });
await task("加购", { barcode: "TD6", qty: 1 });
await openBill(8, { mode: "包时" });
await task("加购", { barcode: "TD1", qty: 2 });
let line = (await list("kitchen")).rows[0];
await cmd("退菜", { id: line.id });
await cmd("出餐", { id: line.id }, 409);
await cmd("出餐", { id: (await list("kitchen")).rows[1].id });
let ledger = (await list("ledger")).rows;
assert.equal(
  ledger.reduce((n, r) => n + r.amount, 0),
  30000 + 7100 + 2690 + 6800,
);
assert.equal((await list("stores")).rows[0].amount, 16590);
for (let k in pages) {
  const l = await list(k);
  console.log(k, l.total);
}
console.log(
  "net sales 165.90, cash incl. recharge 465.90; HTTP checks",
  checks,
);
