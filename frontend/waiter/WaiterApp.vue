<script setup>
import { computed, onMounted, ref } from 'vue'
import { fetchJson, formatMoney } from '../shared/api.js'
import { dishImageUrl, onDishImageError } from '../shared/dishImage.js'
import { categoriesForCuisine, CUISINES, groupMenuByCuisine } from '../shared/menuCatalog.js'
import PayMethodPicker from '../shared/PayMethodPicker.vue'
import { tabImage, waiterTheme } from '../shared/themeImages.js'
import { useMemberPayment } from '../shared/useMemberPayment.js'

const ROLE = 'WAITER'
const STORAGE_KEY = 'restaurantUser:waiter'

const tables = ref([])
const menu = ref([])
const currentOrder = ref(null)
const selectedTableId = ref(null)
const loading = ref(false)
const error = ref('')
const quantityMap = ref({})
const activeTab = ref('front')
const payments = ref([])
const paymentForm = ref({ method: '现金', memberPhone: '', usePoints: false })
const currentUser = ref(null)
const authMode = ref('login')
const authForm = ref({ username: '', password: '', displayName: '' })
const currentView = ref('home')
const avatarUrl = '/waiter-avatar.svg'

const tabs = [
  { key: 'front', label: '前庭', icon: '🍽', desc: '桌位点单、加单、删菜、清台' },
  { key: 'payment', label: '收款', icon: '💰', desc: '桌位订单收款和收款记录' },
]
const activeTabMeta = computed(() => tabs.find((tab) => tab.key === activeTab.value))

const selectedTable = computed(() => tables.value.find((table) => table.id === selectedTableId.value))
const menuTree = computed(() => groupMenuByCuisine(menu.value))
const orderItems = computed(() => currentOrder.value?.items ?? [])
const totalAmount = computed(() => Number(currentOrder.value?.totalAmount ?? 0))
const tableAreaGroups = computed(() => {
  const hallTables = tables.value.filter((table) => table.area === '大厅')
  const roomTables = tables.value.filter((table) => table.area === '包间')
  return [
    { area: '大厅', tables: hallTables },
    { area: '包间', tables: roomTables },
  ].filter((group) => group.tables.length)
})
const tableSeatLabel = (table) => `${table.seats}人桌 ${table.guestCount ?? 0}/${table.seats}`
const {
  memberPreview,
  memberLookupError,
  isMemberCard,
  pointsRequired,
  canUsePoints,
  lookupMember,
} = useMemberPayment(paymentForm, totalAmount)

const loadDashboard = async (tableId = selectedTableId.value) => {
  loading.value = true
  error.value = ''
  try {
    const query = tableId ? `?tableId=${tableId}` : ''
    applyDashboard(await fetchJson(`/api/restaurant/dashboard${query}`))
  } catch (err) {
    error.value = err.message || '加载失败'
  } finally {
    loading.value = false
  }
}

const submitAuth = async () => {
  loading.value = true
  error.value = ''
  try {
    const user = await fetchJson(`/api/auth/${authMode.value}`, {
      method: 'POST',
      body: JSON.stringify({ ...authForm.value, role: ROLE }),
    })
    currentUser.value = user
    window.localStorage.setItem(STORAGE_KEY, JSON.stringify(user))
    currentView.value = 'home'
    activeTab.value = 'front'
    await Promise.all([loadDashboard(), loadPayments()])
  } catch (err) {
    error.value = err.message || '登录失败'
  } finally {
    loading.value = false
  }
}

const logout = () => {
  currentUser.value = null
  currentView.value = 'auth'
  window.localStorage.removeItem(STORAGE_KEY)
}

const openFeature = async (key) => {
  currentView.value = 'feature'
  await switchTab(key)
}
const backHome = () => { currentView.value = 'home' }

const loadPayments = async () => {
  payments.value = await fetchJson('/api/restaurant/payments')
}

const switchTab = async (tab) => {
  activeTab.value = tab
  error.value = ''
  try {
    if (tab === 'payment') await Promise.all([loadDashboard(), loadPayments()])
  } catch (err) {
    error.value = err.message || '加载失败'
  }
}

const selectTable = async (tableId) => {
  selectedTableId.value = tableId
  await loadDashboard(tableId)
}

const updateTableGuests = async (table, event) => {
  const guestCount = Number(event.target.value)
  if (Number.isNaN(guestCount)) return
  loading.value = true
  error.value = ''
  try {
    const data = await fetchJson(`/api/restaurant/tables/${table.id}/guests`, {
      method: 'PUT',
      body: JSON.stringify({ guestCount }),
    })
    applyDashboard(data)
  } catch (err) {
    error.value = err.message || '更新用餐人数失败'
    event.target.value = table.guestCount ?? 0
  } finally {
    loading.value = false
  }
}

const applyDashboard = (data) => {
  tables.value = data.tables
  menu.value = data.menu
  currentOrder.value = data.currentOrder
  selectedTableId.value = data.currentOrder?.tableId || selectedTableId.value || data.tables[0]?.id || null
}

const addItem = async (item) => {
  if (!selectedTableId.value) return
  loading.value = true
  error.value = ''
  try {
    await fetchJson('/api/restaurant/order-items', {
      method: 'POST',
      body: JSON.stringify({
        tableId: selectedTableId.value,
        menuItemId: item.id,
        quantity: Number(quantityMap.value[item.id] || 1),
      }),
    })
    await loadDashboard(selectedTableId.value)
  } catch (err) {
    error.value = err.message || '加菜失败'
  } finally {
    loading.value = false
  }
}

const deleteLine = async (line) => {
  if (!selectedTableId.value) return
  loading.value = true
  error.value = ''
  try {
    await fetchJson(`/api/restaurant/tables/${selectedTableId.value}/order-items/${line.id}`, { method: 'DELETE' })
    await loadDashboard(selectedTableId.value)
  } catch (err) {
    error.value = err.message || '删菜失败'
  } finally {
    loading.value = false
  }
}

const clearTable = async () => {
  if (!selectedTableId.value) return
  loading.value = true
  error.value = ''
  try {
    await fetchJson(`/api/restaurant/tables/${selectedTableId.value}/clear`, { method: 'POST' })
    await loadDashboard(selectedTableId.value)
  } catch (err) {
    error.value = err.message || '清台失败'
  } finally {
    loading.value = false
  }
}

const payOrder = async () => {
  if (!selectedTableId.value || !currentOrder.value?.id) return
  if (paymentForm.value.method === '会员卡' && !paymentForm.value.memberPhone.trim()) {
    error.value = '请输入会员手机号'
    return
  }
  if (paymentForm.value.method === '会员卡' && paymentForm.value.usePoints && !canUsePoints.value) {
    error.value = `积分不足，需要 ${pointsRequired.value} 积分`
    return
  }
  loading.value = true
  error.value = ''
  try {
    await fetchJson('/api/restaurant/payments', {
      method: 'POST',
      body: JSON.stringify({
        tableId: selectedTableId.value,
        amount: totalAmount.value,
        method: paymentForm.value.method,
        memberPhone: paymentForm.value.memberPhone,
        usePoints: paymentForm.value.usePoints,
      }),
    })
    paymentForm.value.memberPhone = ''
    paymentForm.value.usePoints = false
    memberPreview.value = null
    await Promise.all([loadDashboard(selectedTableId.value), loadPayments()])
  } catch (err) {
    error.value = err.message || '收款失败'
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  const savedUser = window.localStorage.getItem(STORAGE_KEY)
  if (savedUser) {
    currentUser.value = JSON.parse(savedUser)
    currentView.value = 'home'
    Promise.all([loadDashboard(), loadPayments()])
  } else {
    currentView.value = 'auth'
  }
})
</script>

<template>
  <main v-if="!currentUser" class="auth-shell">
    <section class="auth-card">
      <div class="auth-photo waiter-photo">
        <div>
          <span>臻膳管家</span>
          <strong>服务员端</strong>
          <p>桌位点单、加单、清台、收款</p>
        </div>
      </div>
      <div class="auth-content">
        <div class="login-avatar">
          <img :src="avatarUrl" alt="服务员头像">
        </div>
        <p>服务员登录</p>
        <h1>{{ authMode === 'login' ? '账号登录' : '注册服务员' }}</h1>
        <form class="auth-form" @submit.prevent="submitAuth">
          <label>
            <span>账号</span>
            <input v-model.trim="authForm.username" required placeholder="请输入账号">
          </label>
          <label>
            <span>密码</span>
            <input v-model="authForm.password" required type="password" placeholder="请输入密码">
          </label>
          <label v-if="authMode === 'register'">
            <span>显示名称</span>
            <input v-model.trim="authForm.displayName" placeholder="如 小王">
          </label>
          <button type="submit" :disabled="loading">
            {{ loading ? '处理中' : (authMode === 'login' ? '登录' : '注册') }}
          </button>
        </form>
        <button class="auth-switch" type="button" @click="authMode = authMode === 'login' ? 'register' : 'login'">
          {{ authMode === 'login' ? '没有账号，去注册' : '已有账号，去登录' }}
        </button>
        <a class="portal-link" href="/index.html">返回选择工作端</a>
        <p v-if="error" class="alert">{{ error }}</p>
      </div>
    </section>
  </main>

  <main v-else class="app-shell waiter-app" :style="{ '--app-bg': `url(${waiterTheme.shell})` }">
    <header class="topbar waiter-topbar">
      <div class="topbar-brand">
        <span class="topbar-badge">服务员端</span>
        <h1>{{ currentView === 'home' ? '工作台' : activeTabMeta?.label }}</h1>
        <p v-if="currentView !== 'home'">{{ activeTabMeta?.desc }}</p>
      </div>
      <div class="top-actions">
        <button class="user-badge" type="button">
          <img :src="avatarUrl" alt="服务员头像">
          <span>{{ currentUser?.displayName }}</span>
        </button>
        <a class="text-link" href="/index.html">切换端</a>
        <button v-if="currentView !== 'home'" type="button" @click="backHome">返回首页</button>
        <button type="button" @click="logout">退出</button>
      </div>
    </header>

    <p v-if="error" class="alert">{{ error }}</p>

    <section v-if="currentView === 'home'" class="home-section">
      <article
        class="welcome-banner waiter-welcome"
        :style="{ '--banner-image': `url(${waiterTheme.welcome})` }"
      >
        <div>
          <span>欢迎回来</span>
          <strong>{{ currentUser?.displayName }}，今天也要加油</strong>
          <p>前庭点单与收银收款，一站完成</p>
        </div>
      </article>
      <section class="home-grid waiter-home-grid">
        <button
          v-for="tab in tabs"
          :key="tab.key"
          type="button"
          class="home-card"
          :style="{ '--card-image': `url(${tabImage(waiterTheme, tab.key)})` }"
          @click="openFeature(tab.key)"
        >
          <i>{{ tab.icon }}</i>
          <strong>{{ tab.label }}</strong>
          <span>{{ tab.desc }}</span>
        </button>
      </section>
    </section>

    <section v-else-if="activeTab === 'front'" class="feature-section">
      <article
        class="page-hero waiter-hero"
        :style="{ '--hero-image': `url(${waiterTheme.front})` }"
      >
        <div class="page-hero-icon">🍽</div>
        <div>
          <h2>前庭点单</h2>
          <p>选择桌位 · 浏览菜单 · 实时更新订单</p>
        </div>
      </article>
      <section class="workspace">
      <aside class="panel table-panel">
        <div class="panel-title">
          <h2>桌位</h2>
          <span>{{ tables.length }} 桌</span>
        </div>
        <div class="table-area-groups">
          <section v-for="group in tableAreaGroups" :key="group.area" class="table-area-group">
            <h3>{{ group.area }}</h3>
            <div class="table-grid">
              <button
                v-for="table in group.tables"
                :key="table.id"
                type="button"
                class="table-card"
                :class="{ active: table.id === selectedTableId, busy: table.status === '用餐中' }"
                @click="selectTable(table.id)"
              >
                <strong>{{ table.name }}</strong>
                <span>{{ tableSeatLabel(table) }}</span>
                <small>{{ table.status }}</small>
                <label class="table-guest-input" @click.stop>
                  <span>用餐人数</span>
                  <input
                    type="number"
                    :value="table.guestCount ?? 0"
                    min="0"
                    :max="table.seats"
                    :disabled="loading"
                    @change="updateTableGuests(table, $event)"
                  >
                </label>
              </button>
            </div>
          </section>
        </div>
      </aside>

      <section class="panel menu-panel">
        <div class="panel-title">
          <div>
            <h2>点单 / 加单</h2>
            <p>{{ selectedTable ? `${selectedTable.name} 当前桌` : '请选择桌位' }}</p>
          </div>
        </div>
        <div class="menu-catalog">
          <section v-for="cuisine in CUISINES" :key="cuisine" class="cuisine-block">
            <header class="cuisine-head" :class="cuisine === '西餐' ? 'cuisine-western' : 'cuisine-chinese'">
              <h2>{{ cuisine }}</h2>
              <span>{{ cuisine === '西餐' ? 'Western Cuisine' : 'Chinese Cuisine' }}</span>
            </header>
            <div
              v-for="(items, category) in menuTree[cuisine]"
              v-show="items.length"
              :key="`${cuisine}-${category}`"
              class="menu-group"
            >
              <h3 v-if="items.length">{{ category }}</h3>
              <article v-for="item in items" :key="item.id" class="dish-row">
                <img class="dish-thumb" :src="dishImageUrl(item)" :alt="item.name" @error="onDishImageError">
                <div class="dish-info">
                  <strong>{{ item.name }}</strong>
                  <span>{{ formatMoney(item.price) }}</span>
                </div>
                <div class="dish-actions">
                  <input v-model.number="quantityMap[item.id]" type="number" min="1" max="99" placeholder="1">
                  <button type="button" @click="addItem(item)" :disabled="loading || !selectedTableId">加入</button>
                </div>
              </article>
            </div>
          </section>
        </div>
      </section>

      <aside class="panel order-panel">
        <div class="panel-title">
          <div>
            <h2>当前订单</h2>
            <p>{{ selectedTable ? `${selectedTable.name} 桌` : '未选桌位' }}</p>
          </div>
          <span class="order-status">{{ currentOrder?.status || '未开台' }}</span>
        </div>
        <div v-if="orderItems.length" class="order-list">
          <article v-for="line in orderItems" :key="line.id" class="order-line">
            <div>
              <strong>{{ line.itemName }}</strong>
              <span>{{ formatMoney(line.price) }} x {{ line.quantity }}</span>
            </div>
            <div>
              <b>{{ formatMoney(line.subtotal) }}</b>
              <button type="button" @click="deleteLine(line)" :disabled="loading">删除</button>
            </div>
          </article>
        </div>
        <div v-else class="empty-order">
          <strong>暂无菜品</strong>
          <p>从中间菜单点菜后，这里会实时显示订单。</p>
        </div>
        <footer class="checkout-bar">
          <span>合计</span>
          <strong>{{ formatMoney(totalAmount) }}</strong>
          <button type="button" @click="clearTable" :disabled="loading || !selectedTableId">清台</button>
        </footer>
      </aside>
      </section>
    </section>

    <section v-else-if="activeTab === 'payment'" class="feature-section payment-feature">
      <article
        class="page-hero payment-hero waiter-payment-hero"
        :style="{ '--hero-image': `url(${waiterTheme.payment})` }"
      >
        <div class="page-hero-icon">💰</div>
        <div>
          <h2>收银台</h2>
          <p>选择桌位 · 确认收款 · 查看收款记录</p>
        </div>
        <div class="payment-hero-total">
          <span>当前待收</span>
          <strong>{{ formatMoney(totalAmount) }}</strong>
        </div>
      </article>
      <section class="workspace payment-workspace">
      <aside class="panel table-panel">
        <div class="panel-title">
          <h2>选择桌位</h2>
          <span>{{ selectedTable?.name || '未选' }}</span>
        </div>
        <div class="table-area-groups">
          <section v-for="group in tableAreaGroups" :key="group.area" class="table-area-group">
            <h3>{{ group.area }}</h3>
            <div class="table-grid">
              <button
                v-for="table in group.tables"
                :key="table.id"
                type="button"
                class="table-card"
                :class="{ active: table.id === selectedTableId, busy: table.status === '用餐中' }"
                @click="selectTable(table.id)"
              >
                <strong>{{ table.name }}</strong>
                <span>{{ tableSeatLabel(table) }}</span>
                <small>{{ table.status }}</small>
              </button>
            </div>
          </section>
        </div>
      </aside>
      <section class="panel payment-panel">
        <div class="panel-title">
          <div>
            <h2>当前收款</h2>
            <p>{{ selectedTable ? `${selectedTable.name} 桌` : '请选择桌位' }}</p>
          </div>
          <strong class="payment-amount">{{ formatMoney(totalAmount) }}</strong>
        </div>
        <div class="order-list">
          <article v-for="line in orderItems" :key="line.id" class="order-line">
            <div>
              <strong>{{ line.itemName }}</strong>
              <span>{{ formatMoney(line.price) }} x {{ line.quantity }}</span>
            </div>
            <b>{{ formatMoney(line.subtotal) }}</b>
          </article>
        </div>
        <form class="pay-form" @submit.prevent="payOrder">
          <PayMethodPicker v-model="paymentForm.method" />
          <template v-if="isMemberCard">
            <label class="pay-member-field">
              <span>会员手机号</span>
              <input
                v-model.trim="paymentForm.memberPhone"
                required
                placeholder="请输入手机号"
                @blur="lookupMember"
              >
            </label>
            <label class="pay-member-check">
              <input
                v-model="paymentForm.usePoints"
                type="checkbox"
                :disabled="!canUsePoints"
              >
              <span>使用积分抵扣（需 {{ pointsRequired }} 积分，10积分=1元）</span>
            </label>
            <p v-if="memberPreview" class="member-preview">
              {{ memberPreview.name }} · 当前积分 {{ memberPreview.points }} · 余额 {{ formatMoney(memberPreview.balance) }}
            </p>
            <p v-else-if="memberLookupError" class="member-preview warn">{{ memberLookupError }}</p>
          </template>
          <button type="submit" class="pay-submit-btn" :disabled="loading || !orderItems.length">确认收款</button>
        </form>
      </section>
      <aside class="panel payment-history-panel">
        <div class="panel-title">
          <h2>收款记录</h2>
          <span>{{ payments.length }} 笔</span>
        </div>
        <div class="simple-list">
          <article v-for="payment in payments" :key="payment.id">
            <div>
              <strong>{{ payment.tableName }} 桌</strong>
              <span>{{ payment.method }} · 订单 {{ payment.orderId }}</span>
            </div>
            <b>{{ formatMoney(payment.amount) }}</b>
          </article>
        </div>
      </aside>
      </section>
    </section>
  </main>
</template>
