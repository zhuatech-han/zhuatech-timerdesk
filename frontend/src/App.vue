<script setup>
import { onBeforeUnmount, ref, computed, nextTick, onMounted } from "vue";
import QRCode from "qrcode";
import { download } from "./excel";
import { options, money } from "./model";
import RecordDrawer from "./RecordDrawer.vue";
import StatusText from "./StatusText.vue";
import {
  pages,
  forms,
  labels,
  defaults,
  show,
  currency,
  numeric,
  actions,
} from "./model";
const me = ref(null),
  login = ref(""),
  password = ref(""),
  busy = ref(false),
  restoring = ref(true),
  error = ref(""),
  message = ref(""),
  failure = ref(""),
  menu = ref(false),
  kind = ref("seats"),
  rows = ref([]),
  page = ref(1),
  total = ref(0),
  loading = ref(false),
  detail = ref(null),
  draft = ref({}),
  applied = ref({}),
  editor = ref(),
  op = ref(""),
  form = ref({}),
  subject = ref({});
let epoch = 0,
  turn = 0;
const admin = computed(() => me.value?.kind === "admin");
const can = (k) => admin.value || me.value?.rights.split(",").includes(k);

const allowed = computed(() =>
  Object.keys(pages).filter(
    (k) => can(pages[k][1]) || (k === "kitchen" && can("收银")),
  ),
);
const config = computed(() => pages[kind.value]),
  cols = computed(() => config.value[2].split(" ")),
  title = computed(() => config.value[0]),
  fields = computed(() => forms[op.value]?.split(" ").filter(Boolean) || []);
const permitted = (r) => actions(kind.value, r, admin.value, can),
  human = (k) =>
    k === "target" && kind.value === "audit" ? "对象" : labels[k];
const dated = computed(() =>
  "bills kitchen moves ledger daily sales staff customers revenue profit stores audit"
    .split(" ")
    .includes(kind.value),
);
const qr = ref(""),
  link = ref(""),
  voice = ref(false),
  choices = ref([]),
  camera = "BarcodeDetector" in window;
const due = computed(
  () => subject.value.total - Number(form.value.points || 0),
);
const receipt = computed(() =>
  kind.value === "kitchen"
    ? ["seatname", "bill", "kitchen", "title", "qty", "created"]
    : kind.value === "ledger"
      ? ["bill", "method", "amount", "actor", "created"]
      : [
          "title",
          "created",
          "closed",
          "elapsed",
          "charge",
          "goods",
          "rebate",
          "points",
          "total",
          "method",
          "cashier",
        ],
);
const subline = (r) =>
  kind.value === "seats"
    ? r.store
    : r.id < 0
      ? r.store + " · 未入库"
      : (r.store && cols.value[0] !== "store" ? r.store + " " : "") +
        "#" +
        r.id;
const print = () => window.print();
async function scan(event) {
  try {
    const file = event.target.files[0];
    if (!file) return;
    const stamp = epoch;
    const img = await createImageBitmap(file);
    const result = await new window.BarcodeDetector().detect(img);
    img.close();
    if (!result.length) throw Error();
    if (stamp === epoch) form.value.barcode = result[0].rawValue;
  } catch {
    error.value = "未识别条码，请手动输入";
  }
}
async function saveExcel() {
  try {
    const key = kind.value,
      result = await api(url(1, true));
    if (key === kind.value) download(key, title.value, result.rows);
  } catch (e) {
    error.value = e.message;
  }
}
let timer;
onMounted(() => {
  timer = setInterval(async () => {
    if (
      !me.value ||
      !["seats", "kitchen"].includes(kind.value) ||
      loading.value ||
      busy.value ||
      op.value ||
      detail.value ||
      document.hidden ||
      failure.value
    )
      return;
    let current = turn;
    try {
      let data = await api(url(page.value));
      if (current === turn && !op.value && !detail.value) {
        rows.value = data.rows;
        total.value = data.total;
        page.value = data.page;
      }
    } catch (e) {
      if (current === turn) failure.value = e.message;
    }
  }, 10000);
});
onBeforeUnmount(() => clearInterval(timer));

function clear() {
  epoch++;
  turn++;
  me.value = null;
  menu.value = false;
  detail.value = null;
  rows.value = [];

  password.value = "";
  op.value = "";
  form.value = {};
  loading.value = false;
  failure.value = "";
  message.value = "";
  error.value = "";
  editor.value?.close();
}
async function api(path, data) {
  const session = epoch;
  let r;
  try {
    r = await fetch("/api/" + path, {
      method: data ? "POST" : "GET",
      headers: {
        "Content-Type": "application/json",
        "X-TimerDesk": "1",
        ...(me.value ? { "X-Account": me.value.login } : {}),
      },
      body: data ? JSON.stringify(data) : null,
    });
  } catch {
    throw Error(data ? "网络中断，请先核对记录" : "网络中断");
  }
  const body = await r.json().catch(() => null);
  if (session !== epoch) throw Error("会话已切换");
  if (r.status === 401 && me.value) clear();
  if (!r.ok || !body)
    throw Error(
      body?.message ||
        (r.status === 429
          ? "请求过于频繁，请稍后重试"
          : "服务暂不可用，请核对后重试"),
    );
  return body;
}
async function enter(auto = false) {
  busy.value = true;
  error.value = "";
  try {
    if (!auto)
      await api("login", { login: login.value, password: password.value });
    const s = await api("session");
    me.value = s.user;
    password.value = "";
    await go(allowed.value[0]);
  } catch (e) {
    if (!auto || !e.message.includes("登录")) error.value = e.message;
  } finally {
    busy.value = false;
    restoring.value = false;
  }
}
onMounted(() => enter(true));
async function exit() {
  try {
    await api("logout", {});
    clear();
  } catch (e) {
    error.value = e.message;
  }
}
function go(k) {
  menu.value = false;
  kind.value = k;
  detail.value = null;
  window.scrollTo(0, 0);
  return reset();
}
function reset() {
  draft.value = { state: "" };
  if (kind.value === "daily") {
    const day = new Date(Date.now() + 28800000).toISOString().slice(0, 10);
    draft.value.start = day;
    draft.value.end = day;
  }
  return query();
}
function today() {
  const day = new Date(Date.now() + 28800000).toISOString().slice(0, 10);
  draft.value.start = day;
  draft.value.end = day;
  query();
}
function query() {
  message.value = "";
  error.value = "";
  applied.value = Object.fromEntries(
    Object.entries(draft.value).filter(([, v]) => v != null),
  );
  return load(1);
}
const url = (p, exp = false) =>
  "page?" +
  new URLSearchParams({
    ...applied.value,
    kind: kind.value,

    page: p,
    export: exp,
  });
async function load(p = page.value) {
  let seq = ++turn;
  loading.value = true;
  failure.value = "";
  rows.value = [];
  try {
    const result = await api(url(p));
    if (seq === turn) {
      rows.value = result.rows;
      total.value = result.total;
      page.value = result.page;
    }
  } catch (e) {
    if (seq === turn) failure.value = e.message;
  } finally {
    if (seq === turn) loading.value = false;
  }
}

async function view(r) {
  qr.value = link.value = "";
  detail.value = r;
  if (r.accesskey && r.state === "计时中") {
    const url = location.origin + "/#order=" + r.accesskey;
    const png = await QRCode.toDataURL(url, { width: 220, margin: 2 });
    if (detail.value?.accesskey === r.accesskey) {
      link.value = url;
      qr.value = png;
    }
  }
}
async function edit(action, r = {}) {
  subject.value = r;
  op.value = action;
  error.value = "";
  const v = { token: crypto.randomUUID() };
  if (r.ticket) {
    v.id = r.ticket;
    v.revision = r.billrev;
  } else if (r.id > 0) {
    v.id = r.id;
    v.revision = r.revision;
  }
  for (let raw of fields.value) {
    const k = raw.replace("?", "");
    v[k] =
      r[k] != null
        ? currency.includes(k)
          ? (r[k] / 100).toFixed(2)
          : r[k]
        : (defaults[k] ?? "");
  }

  if (action === "开台" && !can("收银")) delete v.card;
  if (["加购", "退货", "报损", "进货", "调拨"].includes(action)) v.qty = 1;
  if (action === "续时") v.more = 30;
  if (!admin.value && v.store) v.store = me.value.dept;
  form.value = v;
  choices.value = [];
  if (["加购", "兑换"].includes(action)) {
    const stamp = epoch;
    try {
      let result = await api(
        "page?kind=menu&store=" + encodeURIComponent(r.store || v.store),
      );
      if (stamp !== epoch) return;
      choices.value = result.rows;
    } catch (e) {
      op.value = "";
      error.value = e.message;
      return;
    }
  }
  if (["换台", "并台"].includes(action)) {
    try {
      const stamp = epoch,
        all = [];
      for (let i = 1; i <= 100; i++) {
        let result = await api("page?kind=seats&page=" + i);
        all.push(...result.rows);
        if (all.length >= result.total) break;
      }
      if (stamp !== epoch) return;
      choices.value = all.filter(
        (x) =>
          x.store === r.store &&
          x.ticket !== v.id &&
          (action === "并台" ? !!x.ticket : !x.ticket),
      );
    } catch (e) {
      error.value = e.message;
      op.value = "";
      return;
    }
  }

  await nextTick();
  editor.value.showModal();
}
async function submit() {
  if (busy.value) return;
  busy.value = true;
  error.value = "";
  try {
    const label = op.value;
    await api("command", {
      ...form.value,
      op: label,
      ...(label === "结账" ? { expected: due.value } : {}),
    });
    if (label === "改密") {
      clear();
      return;
    }
    if (
      label === "结账" &&
      voice.value &&
      form.value.method !== "赊账" &&
      window.speechSynthesis
    ) {
      const utterance = new SpeechSynthesisUtterance(
        "收款" + (due.value / 100).toFixed(2) + "元",
      );
      utterance.lang = "zh-CN";
      window.speechSynthesis.speak(utterance);
    }
    message.value = op.value + "已保存";
    editor.value.close();
    detail.value = null;
    await load();
  } catch (e) {
    error.value = e.message;
  } finally {
    busy.value = false;
  }
}
</script>
<template>
  <header class="topbar">
    <button
      v-if="me"
      class="menu-toggle"
      aria-label="菜单"
      @click="menu = !menu"
    >
      <i class="next-icon next-icon-menu next-medium"></i>
    </button>
    <div class="brand">知华科技<span>桌台计时收银</span></div>
    <small>TimerDesk</small>
    <div class="spacer"></div>
    <template v-if="me"
      ><button class="link" title="修改密码" @click="edit('改密')">
        {{ me.label }}</button
      ><button class="link" @click="exit">退出</button></template
    >
  </header>
  <div v-if="!me" class="login-page">
    <form v-if="!restoring" class="login-content" @submit.prevent="enter()">
      <h1>桌台计时收银系统</h1>
      <label
        >账号<input
          v-model.trim="login"
          required
          autocomplete="username" /></label
      ><label
        >密码<input
          v-model="password"
          required
          type="password"
          autocomplete="current-password"
      /></label>
      <p v-if="error" role="alert">{{ error }}</p>
      <button class="primary" :disabled="busy">登录</button>
    </form>
  </div>
  <template v-else>
    <div v-if="menu" class="shade" @click="menu = false"></div>
    <nav class="sidebar" :class="{ open: menu }">
      <template v-for="k in allowed" :key="k"
        ><h2 v-if="pages[k][5]">{{ pages[k][5] }}</h2>
        <button :class="{ active: kind === k }" @click="go(k)">
          {{ pages[k][0] }}
        </button></template
      >
    </nav>
    <main class="workspace">
      <div class="breadcrumb">
        <button class="link" @click="go(allowed[0])">工作台</button> /
        {{ title }}
      </div>
      <div class="heading">
        <h1>{{ title }}</h1>
        <div class="action-bar">
          <button
            v-if="config[3] && (admin || kind === 'members')"
            class="primary"
            @click="edit(config[3])"
          >
            新增{{ config[3] }}
          </button>
        </div>
      </div>
      <form class="filters" @submit.prevent="query">
        <input
          v-model.trim="draft.q"
          aria-label="关键词"
          :placeholder="kind === 'seats' ? '名称、区域或门店' : '输入关键词'"
        />
        <select v-if="config[4]" v-model="draft.state" aria-label="状态">
          <option value="">全部状态</option>
          <option v-for="s in config[4].split(' ')" :key="s">{{ s }}</option>
        </select>
        <template v-if="dated"
          ><input
            v-model="draft.start"
            type="date"
            aria-label="开始日期" /><input
            v-model="draft.end"
            type="date"
            aria-label="结束日期"
        /></template>
        <button
          v-if="kind === 'ledger' || kind === 'bills'"
          type="button"
          @click="today"
        >
          今日
        </button>
        <button class="primary">查询</button
        ><button type="button" @click="reset">重置</button
        ><button type="button" @click="load()">刷新</button>
        <button
          v-if="!['seats', 'bills'].includes(kind)"
          type="button"
          @click="saveExcel"
        >
          导出 Excel
        </button>
      </form>
      <p v-if="message" role="status">{{ message }}</p>
      <p v-if="error && !op" role="alert">{{ error }}</p>
      <p v-if="failure" role="alert">
        {{ failure }} <button @click="load()">重试</button>
      </p>
      <p v-else-if="loading" class="empty">正在加载…</p>
      <section v-else class="results">
        <div v-if="!rows.length" class="empty">
          暂无记录 <button class="link" @click="reset">重置条件</button>
        </div>
        <template v-else>
          <div class="desktop-record-table">
            <table>
              <thead>
                <tr>
                  <th
                    v-for="k in cols"
                    :key="k"
                    :class="{ number: numeric.includes(k) }"
                  >
                    {{ human(k) }}
                  </th>
                  <th>操作</th>
                </tr>
              </thead>
              <tbody>
                <tr
                  v-for="r in rows"
                  :key="[r.id, r.store, r.state, r.title].join('-')"
                >
                  <td
                    v-for="(k, i) in cols"
                    :key="k"
                    :class="{ number: numeric.includes(k) }"
                  >
                    <template v-if="!i"
                      ><button class="name link" @click="view(r)">
                        {{ show(r, k) }}</button
                      ><span class="code-line">{{ subline(r) }}</span></template
                    ><StatusText
                      v-else-if="k === 'state'"
                      :text="r.state"
                    /><template v-else>{{ show(r, k) }}</template>
                  </td>
                  <td>
                    <div class="row-actions">
                      <button class="link" @click="view(r)">详情</button
                      ><button
                        v-for="a in permitted(r).slice(0, 1)"
                        :key="a"
                        class="link"
                        @click="edit(a, r)"
                      >
                        {{ ["桌台", "商品", "营销"].includes(a) ? "编辑" : a }}
                      </button>
                    </div>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
          <div class="mobile-record-list">
            <article
              v-for="r in rows"
              :key="[r.id, r.store, r.state, r.title].join('-')"
            >
              <div class="mobile-record-heading">
                <button class="name link" @click="view(r)">
                  {{ show(r, cols[0]) }}</button
                ><StatusText v-if="r.state" :text="r.state" />
              </div>
              <p>
                <span>{{ subline(r) }}</span
                ><span
                  v-for="k in cols.slice(1).filter((k) => k !== 'state')"
                  :key="k"
                  >{{ human(k) }} {{ show(r, k) }}</span
                >
              </p>
              <div class="row-actions">
                <button class="link" @click="view(r)">详情</button
                ><button
                  v-for="a in permitted(r).slice(0, 2)"
                  :key="a"
                  class="link"
                  @click="edit(a, r)"
                >
                  {{ ["桌台", "商品", "营销"].includes(a) ? "编辑" : a }}
                </button>
              </div>
            </article>
          </div>
        </template>
        <div class="pager">
          共 {{ total }} 条
          <button :disabled="page === 1" @click="load(page - 1)">上一页</button
          >{{ page }} / {{ Math.max(1, Math.ceil(total / 10))
          }}<button :disabled="page * 10 >= total" @click="load(page + 1)">
            下一页
          </button>
        </div>
      </section>
      <footer class="app-footer">
        上海如静知华信息科技有限公司 ·
        <a href="https://www.zhuatech.cn/">知华科技</a>
      </footer>
    </main>
    <RecordDrawer
      v-if="detail"
      :title="title + ' · ' + show(detail, cols[0])"
      @close="detail = null"
      ><div class="detail-context">
        <strong
          >{{ subline(detail) }}
          {{ detail.ticket ? " · 账单 #" + detail.ticket : "" }}</strong
        ><StatusText v-if="detail.state" :text="detail.state" />
      </div>
      <div class="action-bar">
        <button
          v-for="(a, i) in permitted(detail)"
          :key="a"
          :class="{ primary: !i }"
          @click="edit(a, detail)"
        >
          {{ ["桌台", "商品", "营销"].includes(a) ? "编辑" : a }}
        </button>
        <button
          v-if="detail.ticket || ['bills', 'kitchen', 'ledger'].includes(kind)"
          @click="print"
        >
          {{ kind === "kitchen" ? "打印厨单" : "打印小票" }}
        </button>
      </div>
      <div class="slip">
        <h2>
          {{ detail.store }} ·
          {{
            kind === "kitchen"
              ? "出餐单"
              : kind === "ledger"
                ? "收银凭条"
                : "消费单"
          }}
        </h2>
        <p>#{{ detail.ticket || detail.id }}　{{ detail.state }}</p>
        <p
          v-for="(line, i) in detail.items?.filter((x) => x.state !== '已退菜')"
          :key="i"
        >
          {{ line.title }} × {{ line.qty }}　{{ money(line.qty * line.price) }}
        </p>
        <div v-for="k in receipt.filter((k) => detail[k] != null)" :key="k">
          <span>{{ human(k) }}</span
          ><span>{{ show(detail, k) }}</span>
        </div>
      </div>
      <div v-if="qr && detail.state === '计时中'" class="order-code">
        <img :src="qr" alt="本桌点单码" /><a
          :href="link"
          target="_blank"
          rel="noreferrer"
          >打开本桌菜单</a
        >
      </div>
      <div v-if="detail.items?.length" class="ticket">
        <div v-for="(item, index) in detail.items" :key="index" class="dish">
          <span>{{ item.title }} × {{ item.qty }}</span
          >{{ item.kitchen }} · {{ item.state }}
          <strong>{{ money(item.qty * item.price) }}</strong>
        </div>
      </div>
      <div class="segments">
        <p v-for="(l, i) in detail.lines" :key="i">
          {{ l.replaceAll("T", " ") }}
        </p>
      </div>
      <div class="details-grid">
        <template
          v-for="k in Object.keys(detail).filter(
            (k) =>
              human(k) && detail[k] != null && !(k === 'id' && detail.id < 0),
          )"
          :key="k"
          ><div>{{ human(k) }}</div>
          <div>{{ show(detail, k) }}</div></template
        >
      </div></RecordDrawer
    >
    <dialog
      ref="editor"
      class="editor"
      @close="
        op = '';
        error = '';
      "
    >
      <form @submit.prevent="submit">
        <h2>{{ op }} {{ form.id ? "#" + form.id : "" }}</h2>
        <div class="editor-body">
          <p v-if="subject.id">{{ subject.title }}　{{ subject.state }}</p>
          <p v-if="op === '结账'">
            台费 {{ money(subject.charge) }}　商品
            {{ money(subject.goods) }}　优惠 {{ money(subject.rebate) }}　应收
            <strong>{{ money(due) }}</strong>
          </p>
          <p v-if="op === '退单'">
            整单冲回
            {{ money(subject.total) }}，退回库存并还原会员权益。现金请另行退还。
          </p>
          <p v-if="op === '回款'">确认已收取现金 {{ money(subject.total) }}</p>
          <p v-if="op === '并台'">本台停止计时，台费和商品转入目标账单。</p>
          <p v-if="op === '停用'">停用后该员工的会话将失效。</p>
          <p v-if="op === '盘点'">请填写实盘数，确认后直接调整库存。</p>
          <p v-if="op === '桌台'">
            每日最多三段，按起始时间填写元 / 小时，如 00:00=30,18:00=48
          </p>
          <p v-if="op === '开台'">
            最低台费 {{ money(subject.minimum)
            }}<template v-if="subject.minutes"
              >　包时 {{ subject.minutes }} 分钟 /
              {{ money(subject.packagefee) }}</template
            >
          </p>
          <label v-if="camera && fields.includes('barcode')" class="button"
            >拍照识码<input
              type="file"
              hidden
              accept="image/*"
              capture="environment"
              @change="scan"
          /></label>
          <label v-if="['加购', '兑换'].includes(op)"
            ><span>选择商品</span
            ><select v-model="form.barcode">
              <option value="">选择或扫描条码</option>
              <option
                v-for="item in choices"
                :key="item.id"
                :value="item.barcode"
              >
                {{ item.title }} · {{ item.barcode }} · 余 {{ item.qty }}
              </option>
            </select></label
          >
          <label
            v-for="f in fields.filter((f) => f !== 'card?' || can('收银'))"
            :key="f"
            ><span>{{ human(f.replace("?", "")) }}</span>
            <select
              v-if="f === 'target'"
              v-model="form.target"
              name="target"
              required
            >
              <option value="">
                {{ choices.length ? "请选择桌台" : "没有可选桌台" }}
              </option>
              <option v-for="x in choices" :key="x.id" :value="x.id">
                {{ x.zone }} · {{ x.title }}
              </option>
            </select>
            <select v-else-if="options[f]" v-model="form[f]" :name="f" required>
              <option v-for="v in options[f]" :key="v">{{ v }}</option>
            </select>
            <input
              v-else
              :type="
                ['old', 'password'].includes(f)
                  ? 'password'
                  : f === 'expiry'
                    ? 'date'
                    : 'text'
              "
              :readonly="
                (f === 'store' && !admin) ||
                (kind === 'stock' && ['store', 'barcode'].includes(f))
              "
              v-model="form[f.replace('?', '')]"
              :name="f"
              :required="!f.endsWith('?')"
          /></label>
          <label v-if="op === '结账'"
            ><input v-model="voice" type="checkbox" />收款后语音播报</label
          >
        </div>
        <div class="bar">
          <p v-if="error" role="alert">{{ error }}</p>
          <button type="button" :disabled="busy" @click="editor.close()">
            取消</button
          ><button class="primary" :disabled="busy">确认</button>
        </div>
      </form>
    </dialog>
  </template>
</template>
