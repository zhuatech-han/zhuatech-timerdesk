import { chromium } from "playwright";
import assert from "node:assert/strict";
import { base, env } from "./client.js";
import { readFileSync } from "node:fs";
import { unzipSync, strFromU8 } from "fflate";
const b = await chromium.launch({ channel: process.env.CHANNEL || "msedge" });
const p = await b.newPage({
  locale: "zh-CN",
  timezoneId: "Asia/Shanghai",
  reducedMotion: "reduce",
});
try {
  const flags = [];
  p.on("pageerror", (e) => flags.push(e.message));
  p.on("request", (r) => {
    if (r.resourceType() === "font" && new URL(r.url()).origin !== base)
      flags.push(r.url());
  });
  p.setDefaultTimeout(12000);
  const el = (x) => p.locator(x),
    click = (name, root = p) =>
      root.getByRole("button", { name, exact: true }).first().click();
  const nav = async (title) => {
    if (p.viewportSize().width <= 720) await click("菜单");
    await click(title, el("nav"));
    await el("main h1")
      .getByText(title, { exact: true })
      .or(p.getByRole("heading", { name: title, exact: true }))
      .first()
      .waitFor();
    await el(".results").waitFor();
  };
  const sizes = [
    [1440, 900],
    [1366, 768],
    [768, 900],
    [721, 900],
    [720, 900],
    [421, 850],
    [420, 850],
    [390, 844],
    [360, 800],
    [320, 740],
  ];
  const resize = (width, height) => p.setViewportSize({ width, height });
  let shots = 0;
  const shot = async (name) => {
    await p.evaluate(() => document.fonts.ready);
    const w = await p.evaluate(() => [
      document.documentElement.scrollWidth,
      innerWidth,
      ...Array.from(
        document.querySelectorAll("dialog[open],.workspace,.editor-body"),
      ).flatMap((e) => [e.scrollWidth, e.clientWidth]),
    ]);
    for (let i = 0; i < w.length; i += 2)
      assert(w[i] <= w[i + 1] + 1, name + " overflow " + w);
    await p.screenshot({ path: "review/screens/" + name + ".png" });
    shots++;
  };
  console.log(b.version());
  const panel = el(".record-drawer"),
    dialog = el(".editor"),
    ok = async () => {
      await click("确认", dialog);
      await dialog.waitFor({ state: "hidden" });
      await el(".results").waitFor();
    };
  await p.goto(base);
  await el("[autocomplete=username]").fill("admin");
  await el("[type=password]").fill(env.ADMIN_PASSWORD);
  await click("登录");
  await el(".results").waitFor();
  for (let [w, h] of sizes) {
    await resize(w, h);
    await shot("desk" + w);
    await click("美式01 台");
    await panel.locator("img").waitFor();
    await shot("detail" + w);
    await click("关闭详情");
  }
  await click("下一页");
  await p.getByRole("button", { name: "中式12 台" }).waitFor();
  await p.fill(".filters input", "美式03");
  await p.press(".filters input", "Enter");
  await click("美式03 台");
  await click("编辑", panel);
  await p.fill("[name=minimum]", "32");
  await p.route(
    "**/api/command",
    (r) => r.fulfill({ status: 409, json: { message: "记录已变化" } }),
    { times: 1 },
  );
  await click("确认", dialog);
  await dialog.getByRole("alert").waitFor();
  assert.equal(await p.inputValue("[name=minimum]"), "32");
  await click("取消", dialog);
  await click("关闭详情");
  await p.route(
    "**/api/page?*",
    (r) => r.fulfill({ status: 503, json: { message: "服务繁忙" } }),
    { times: 1 },
  );
  await click("刷新");
  await click("重试");
  await click("美式03 台");
  await click("开台", panel);
  await p.fill("[name=plan]", "60");
  await shot("open320");
  await ok();
  await click("美式03 台");
  const url = await panel.locator("a").getAttribute("href");
  assert(url.includes("#order="));
  const guest = await b.newPage();
  guest.setDefaultTimeout(6500);
  await guest.goto(url);
  for (const [w, h] of sizes) {
    await guest.setViewportSize({ width: w, height: h });
    await guest.locator("form").first().waitFor();
    assert(
      await guest.evaluate(
        () => document.documentElement.scrollWidth <= innerWidth,
      ),
    );
    if (w === 390) {
      await guest.getByRole("button", { name: "下单" }).first().click();
      await guest.getByRole("status").waitFor();
      await guest.screenshot({ path: "review/screens/guest390.png" });
      shots++;
    }
  }
  await guest.close();
  await click("关闭详情");
  await click("刷新");
  await el(".results").waitFor();
  await resize(390, 844);
  await click("美式03 台");
  await click("加购", panel);
  await dialog.locator("input[name=barcode]").fill("TD1");
  await ok();
  await click("美式03 台");
  await click("暂停", panel);
  await ok();
  await click("美式03 台");
  await click("结账", panel);
  await shot("pay390");
  await ok();
  await el(".results").getByText("空闲").first().waitFor({ state: "attached" });
  await click("重置");
  await el(".results").waitFor();
  for (const [w, h] of [
    [1440, 900],
    [360, 800],
  ]) {
    await resize(w, h);
    for (const [key, v] of Object.entries(
      (await import("../frontend/src/model.js")).pages,
    )) {
      await nav(v[0]);
      await shot(key + w);
      if (w === 1440 && key === "ledger") {
        const dl = p.waitForEvent("download");
        await click("导出 Excel");
        const xml = strFromU8(
          unzipSync(readFileSync(await (await dl).path()))[
            "xl/worksheets/sheet1.xml"
          ],
        );
        assert(xml.includes("结账"));
        console.log("XLSX rows", xml.split("<row>").length - 2);
      }
      if (key === "kitchen" || key === "bills") {
        await click("详情");
        await shot(key + "Drawer" + w);
        if (w === 1440) {
          await p.emulateMedia({ media: "print" });
          await shot(key + "Print");
          await p.emulateMedia({ media: "screen" });
        }
        await click("关闭详情");
      }
    }
  }
  await click("退出");
  await el("[autocomplete=username]").waitFor();
  assert.deepEqual(flags, []);
  console.log(
    "passed desktop, mobile, guest, 409, 503, print, checkout, XLSX; shots",
    shots,
  );
} catch (e) {
  await p.screenshot({ path: "review/screens/error.png" });
  console.log((await p.locator("body").innerText()).slice(-520));
  throw e;
} finally {
  await b.close();
}
