<script setup>
defineProps({ text: { type: String, required: true } });
</script>
<template>
  <span
    class="record-status"
    :class="{
      'record-status--success': /正常|成功|空闲|已结账|已出餐|已签收|启用/.test(
        text,
      ),
      'record-status--pending': /临期|待|暂停|挂单|低库存/.test(text),
      'record-status--error': /已过期|退单|赊账|失败|拒绝/.test(text),
      'record-status--working': /计时中|在途/.test(text),
    }"
    ><i class="record-status-dot" aria-hidden="true"></i>{{ text }}</span
  >
</template>
