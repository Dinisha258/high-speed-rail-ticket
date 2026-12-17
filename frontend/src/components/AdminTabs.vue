<template>
  <div class="admin-tabs">
    <router-link to="/admin" class="tab" :class="{ on: $route.name === 'admin' }">运营看板</router-link>
    <router-link to="/admin/gantt" class="tab" :class="{ on: $route.name === 'adminGantt' }">座位占用甘特图</router-link>
    <router-link to="/admin/pricing" class="tab" :class="{ on: $route.name === 'adminPricing' }">动态定价规则</router-link>
    <router-link to="/admin/logs" class="tab" :class="{ on: $route.name === 'adminLogs' }">操作日志</router-link>
  </div>
</template>

<style scoped>
.admin-tabs {
  display: flex; gap: 6px; border-bottom: 1px solid var(--border);
  margin-bottom: 18px; overflow-x: auto;
}
.tab {
  padding: 9px 14px; font-size: 13.5px; color: var(--text-2); font-weight: 500;
  border-bottom: 2px solid transparent; white-space: nowrap; transition: all .15s;
}
.tab:hover { color: var(--brand); }
.tab.on { color: var(--brand); border-bottom-color: var(--brand); font-weight: 650; }
</style>