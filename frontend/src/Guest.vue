<script setup>
import { ref, onMounted } from "vue";
import { money } from "./model";
const data = ref(),
  error = ref(""),
  busy = ref(false),
  qty = ref({}),
  key = location.hash.slice(7),
  notice = ref("");
let token = crypto.randomUUID();
async function refresh(row) {
  if (busy.value) return;
  busy.value = true;
  error.value = notice.value = "";
  try {
    const response = await fetch("/api/guest", {
      method: "POST",
      headers: { "X-TimerDesk": "1", "Content-Type": "application/json" },
      body: JSON.stringify({
        key,
        ...(row
          ? { barcode: row.barcode, qty: qty.value[row.barcode] || 1, token }
          : {}),
      }),
    });
    const result = await response.json();
    if (!response.ok)
      throw Error(
        response.status === 404 ? "桌台码已失效，请联系前台" : result.message,
      );
    data.value = result;
    token = crypto.randomUUID();
    if (row) {
      notice.value = row.title + " 已下单";
      qty.value = {};
    }
  } catch (e) {
    error.value = e.message + "，请刷新核对";
  } finally {
    busy.value = false;
  }
}
onMounted(() => refresh());
</script>
<template>
  <main class="guest">
    <div class="heading">
      <h1>{{ data?.store }} · {{ data?.title || "桌台点单" }}</h1>
      <button :disabled="busy" @click="refresh()">刷新</button>
    </div>
    <p v-if="error" role="alert">{{ error }}</p>
    <p v-if="notice" role="status">{{ notice }}</p>
    <template v-if="data">
      <h2>本桌已点</h2>
      <p v-if="!data.orders.length">暂无商品</p>
      <div v-for="(r, i) in data.orders" :key="i" class="dish">
        <span>{{ r.title }} × {{ r.qty }}</span
        ><span>{{ money(r.price * r.qty) }}</span
        >{{ r.state }}
      </div>
      <h2>加购商品</h2>
      <p v-if="data.state !== '计时中'">{{ data.state }}，暂不可加购</p>
      <p v-if="!data.menu.length">暂无可售商品</p>
      <form
        v-for="r in data.menu"
        :key="r.barcode"
        class="dish"
        @submit.prevent="refresh(r)"
      >
        <span
          >{{ r.title
          }}<small class="code-line"
            >{{ r.category }} · {{ money(r.price) }}</small
          ></span
        >
        <input
          v-model="qty[r.barcode]"
          :aria-label="r.title + '数量'"
          type="number"
          placeholder="1"
          min="1"
          :max="Math.min(99, r.qty)"
        />
        <button
          class="primary"
          :disabled="busy || data.state !== '计时中' || !!error"
        >
          下单
        </button>
      </form>
    </template>
  </main>
</template>
