<script setup>
import { computed, onMounted, ref } from 'vue'

const tables = ref([])
const menu = ref([])
const currentOrder = ref(null)
const selectedTableId = ref(null)
const loading = ref(false)
const error = ref('')
const quantityMap = ref({})
const tableForm = ref({ name: '', seats: 4 })
const dishForm = ref({ name: '', category: '', price: 0 })
const activeTab = ref('front')
const overview = ref(null)
const payments = ref([])
const members = ref([])
const paymentForm = ref({ method: '现金' })
const memberForm = ref({ name: '', phone: '', level: '普通会员', balance: 0 })
const today = new Date().toISOString().slice(0, 10)
const rangeForm = ref({ start: today, end: today })
const currentUser = ref(null)
const authMode = ref('login')
const authForm = ref({ username: '', password: '', displayName: '' })
const currentView = ref('home')
const defaultAvatarUrl = '/cashier-avatar.svg'
const avatarUrl = ref(defaultAvatarUrl)
const avatarInput = ref(null)

const tabs = [
  { key: 'front', label: '前庭', icon: '桌', desc: '桌位点单、加单、删菜、清台' },
  { key: 'business', label: '营业', icon: '营', desc: '营业收入、时间查询、趋势图、菜品销售' },
  { key: 'payment', label: '收款', icon: '收', desc: '桌位订单收款和收款记录' },
  { key: 'dishes', label: '菜品', icon: '菜', desc: '菜品新增、下架、销售历史' },
  { key: 'member', label: '会员', icon: '会', desc: '会员注册、余额、积分、等级' },
]

const money = new Intl.NumberFormat('zh-CN', {
  style: 'currency',
  currency: 'CNY',
})

const selectedTable = computed(() => tables.value.find((table) => table.id === selectedTableId.value))
const menuGroups = computed(() => {
  return menu.value.reduce((groups, item) => {
    groups[item.category] = groups[item.category] || []
    groups[item.category].push(item)
    return groups
  }, {})
})
const orderItems = computed(() => currentOrder.value?.items ?? [])
const totalAmount = computed(() => Number(currentOrder.value?.totalAmount ?? 0))
const trendPoints = computed(() => overview.value?.revenueTrend ?? [])
const dishSales = computed(() => overview.value?.dishSales ?? [])
const maxTrendRevenue = computed(() => Math.max(1, ...trendPoints.value.map((item) => Number(item.revenue || 0))))
const trendPolyline = computed(() => {
  if (!trendPoints.value.length) return ''
  if (trendPoints.value.length === 1) {
    const y = 110 - (Number(trendPoints.value[0].revenue || 0) / maxTrendRevenue.value) * 90
    return `10,${y} 290,${y}`
  }
  return trendPoints.value.map((item, index) => {
    const x = 10 + (index / (trendPoints.value.length - 1)) * 280
    const y = 110 - (Number(item.revenue || 0) / maxTrendRevenue.value) * 90
    return `${x},${y}`
  }).join(' ')
})
const businessCards = computed(() => {
  const data = overview.value || {}
  return [
    { label: '营业收入', value: formatMoney(data.revenue) },
    { label: '订单金额', value: formatMoney(data.orderAmount) },
    { label: '已收金额', value: formatMoney(data.paidAmount) },
    { label: '待收金额', value: formatMoney(data.unpaidAmount) },
    { label: '订单量', value: data.orderCount ?? 0 },
    { label: '未结订单', value: data.openOrderCount ?? 0 },
    { label: '桌位数量', value: data.tableCount ?? 0 },
    { label: '用餐中', value: data.busyTableCount ?? 0 },
    { label: '菜品数量', value: data.dishCount ?? 0 },
    { label: '会员数量', value: data.memberCount ?? 0 },
  ]
})

const formatMoney = (value) => money.format(Number(value || 0))

const fetchJson = async (url, options = {}) => {
  const response = await fetch(url, {
    headers: { 'Content-Type': 'application/json' },
    ...options,
  })
  if (!response.ok) {
    throw new Error(`请求失败：${response.status}`)
  }
  return response.json()
}

const loadDashboard = async (tableId = selectedTableId.value) => {
  loading.value = true
  error.value = ''
  try {
    const query = tableId ? `?tableId=${tableId}` : ''
    const data = await fetchJson(`/api/restaurant/dashboard${query}`)
    applyDashboard(data)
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
      body: JSON.stringify(authForm.value),
    })
    currentUser.value = user
    window.localStorage.setItem('restaurantUser', JSON.stringify(user))
    loadAvatar(user.username)
    currentView.value = 'home'
    activeTab.value = 'front'
    await Promise.all([loadDashboard(), loadOverview(), loadPayments(), loadMembers()])
  } catch (err) {
    error.value = err.message || '登录失败'
  } finally {
    loading.value = false
  }
}

const logout = () => {
  currentUser.value = null
  currentView.value = 'auth'
  avatarUrl.value = defaultAvatarUrl
  window.localStorage.removeItem('restaurantUser')
}

const avatarKey = (username) => `restaurantAvatar:${username}`

const loadAvatar = (username) => {
  avatarUrl.value = window.localStorage.getItem(avatarKey(username)) || defaultAvatarUrl
}

const chooseAvatar = () => {
  avatarInput.value?.click()
}

const updateAvatar = (event) => {
  const file = event.target.files?.[0]
  if (!file || !currentUser.value) return
  if (!file.type.startsWith('image/')) {
    error.value = '请选择 jpg、png、webp、gif 等图片文件'
    return
  }
  const reader = new FileReader()
  reader.onload = () => {
    avatarUrl.value = reader.result
    window.localStorage.setItem(avatarKey(currentUser.value.username), reader.result)
    event.target.value = ''
  }
  reader.readAsDataURL(file)
}

const openFeature = async (key) => {
  currentView.value = 'feature'
  await switchTab(key)
}

const backHome = () => {
  currentView.value = 'home'
}

const loadOverview = async () => {
  const params = new URLSearchParams({
    start: rangeForm.value.start,
    end: rangeForm.value.end,
  })
  overview.value = await fetchJson(`/api/restaurant/overview?${params}`)
}

const loadPayments = async () => {
  payments.value = await fetchJson('/api/restaurant/payments')
}

const loadMembers = async () => {
  members.value = await fetchJson('/api/restaurant/members')
}

const switchTab = async (tab) => {
  activeTab.value = tab
  error.value = ''
  try {
    if (tab === 'business') await loadOverview()
    if (tab === 'payment') await Promise.all([loadDashboard(), loadPayments()])
    if (tab === 'member') await loadMembers()
    if (tab === 'dishes') await Promise.all([loadDashboard(), loadOverview()])
  } catch (err) {
    error.value = err.message || '加载失败'
  }
}

const selectTable = async (tableId) => {
  selectedTableId.value = tableId
  await loadDashboard(tableId)
}

const applyDashboard = (data) => {
  tables.value = data.tables
  menu.value = data.menu
  currentOrder.value = data.currentOrder
  selectedTableId.value = data.currentOrder?.tableId || selectedTableId.value || data.tables[0]?.id || null
}

const createTable = async () => {
  loading.value = true
  error.value = ''
  try {
    const data = await fetchJson('/api/restaurant/tables', {
      method: 'POST',
      body: JSON.stringify({
        name: tableForm.value.name,
        seats: Number(tableForm.value.seats || 1),
      }),
    })
    applyDashboard(data)
    tableForm.value = { name: '', seats: 4 }
  } catch (err) {
    error.value = err.message || '新增桌位失败'
  } finally {
    loading.value = false
  }
}

const createDish = async () => {
  loading.value = true
  error.value = ''
  try {
    const query = selectedTableId.value ? `?tableId=${selectedTableId.value}` : ''
    const data = await fetchJson(`/api/restaurant/menu-items${query}`, {
      method: 'POST',
      body: JSON.stringify({
        name: dishForm.value.name,
        category: dishForm.value.category,
        price: Number(dishForm.value.price || 0),
      }),
    })
    applyDashboard(data)
    dishForm.value = { name: '', category: '', price: 0 }
  } catch (err) {
    error.value = err.message || '新增菜品失败'
  } finally {
    loading.value = false
  }
}

const deleteTable = async (table, event) => {
  event.stopPropagation()
  loading.value = true
  error.value = ''
  try {
    const data = await fetchJson(`/api/restaurant/tables/${table.id}`, {
      method: 'DELETE',
    })
    applyDashboard(data)
  } catch (err) {
    error.value = err.message || '删除桌位失败'
  } finally {
    loading.value = false
  }
}

const deleteDish = async (item) => {
  loading.value = true
  error.value = ''
  try {
    const query = selectedTableId.value ? `?tableId=${selectedTableId.value}` : ''
    const data = await fetchJson(`/api/restaurant/menu-items/${item.id}${query}`, {
      method: 'DELETE',
    })
    applyDashboard(data)
  } catch (err) {
    error.value = err.message || '下架菜品失败'
  } finally {
    loading.value = false
  }
}

const addItem = async (item) => {
  if (!selectedTableId.value) return
  const quantity = Number(quantityMap.value[item.id] || 1)
  loading.value = true
  error.value = ''
  try {
    currentOrder.value = await fetchJson('/api/restaurant/order-items', {
      method: 'POST',
      body: JSON.stringify({
        tableId: selectedTableId.value,
        menuItemId: item.id,
        quantity,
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
    currentOrder.value = await fetchJson(`/api/restaurant/tables/${selectedTableId.value}/order-items/${line.id}`, {
      method: 'DELETE',
    })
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
    currentOrder.value = await fetchJson(`/api/restaurant/tables/${selectedTableId.value}/clear`, {
      method: 'POST',
    })
    await loadDashboard(selectedTableId.value)
  } catch (err) {
    error.value = err.message || '清台失败'
  } finally {
    loading.value = false
  }
}

const payOrder = async () => {
  if (!selectedTableId.value || !currentOrder.value?.id) return
  loading.value = true
  error.value = ''
  try {
    await fetchJson('/api/restaurant/payments', {
      method: 'POST',
      body: JSON.stringify({
        tableId: selectedTableId.value,
        amount: totalAmount.value,
        method: paymentForm.value.method,
      }),
    })
    await Promise.all([loadDashboard(selectedTableId.value), loadPayments(), loadOverview()])
  } catch (err) {
    error.value = err.message || '收款失败'
  } finally {
    loading.value = false
  }
}

const createMember = async () => {
  loading.value = true
  error.value = ''
  try {
    await fetchJson('/api/restaurant/members', {
      method: 'POST',
      body: JSON.stringify({
        name: memberForm.value.name,
        phone: memberForm.value.phone,
        level: memberForm.value.level,
        balance: Number(memberForm.value.balance || 0),
      }),
    })
    memberForm.value = { name: '', phone: '', level: '普通会员', balance: 0 }
    await loadMembers()
  } catch (err) {
    error.value = err.message || '新增会员失败'
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  const savedUser = window.localStorage.getItem('restaurantUser')
  if (savedUser) {
    currentUser.value = JSON.parse(savedUser)
    loadAvatar(currentUser.value.username)
    currentView.value = 'home'
    Promise.all([loadDashboard(), loadOverview(), loadPayments(), loadMembers()])
  } else {
    currentView.value = 'auth'
  }
})
</script>

<template>
  <main v-if="!currentUser" class="auth-shell">
    <section class="auth-card">
      <div class="auth-photo">
        <div>
          <span>臻膳管家</span>
          <strong>Restaurant POS</strong>
          <p>前庭、营业、收款、菜品、会员一站管理</p>
        </div>
      </div>
      <div class="auth-content">
        <div class="login-avatar">
          <img :src="avatarUrl" alt="前台收银头像">
        </div>
        <p>欢迎使用</p>
        <h1>{{ authMode === 'login' ? '账号登录' : '注册账号' }}</h1>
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
            <input v-model.trim="authForm.displayName" placeholder="如 店长">
          </label>
          <button type="submit" :disabled="loading">
            {{ loading ? '处理中' : (authMode === 'login' ? '登录' : '注册') }}
          </button>
        </form>
        <button class="auth-switch" type="button" @click="authMode = authMode === 'login' ? 'register' : 'login'">
          {{ authMode === 'login' ? '没有账号，去注册' : '已有账号，去登录' }}
        </button>
        <p v-if="error" class="alert">{{ error }}</p>
      </div>
    </section>
  </main>

  <main v-else class="app-shell">
    <header class="topbar">
      <div>
        <p>餐厅管理系统</p>
        <h1>{{ currentView === 'home' ? '首页' : tabs.find((tab) => tab.key === activeTab)?.label }}</h1>
      </div>
      <div class="top-actions">
        <button class="user-badge" type="button" title="点击更换头像" @click="chooseAvatar">
          <img :src="avatarUrl" alt="账号头像">
          <span>{{ currentUser?.displayName }}</span>
        </button>
        <input ref="avatarInput" class="avatar-input" type="file" accept="image/*" @change="updateAvatar">
        <button v-if="currentView !== 'home'" type="button" @click="backHome">返回首页</button>
        <button type="button" @click="logout">退出</button>
      </div>
    </header>

    <p v-if="error" class="alert">{{ error }}</p>

    <section v-if="currentView === 'home'" class="home-grid">
      <button v-for="tab in tabs" :key="tab.key" type="button" class="home-card" @click="openFeature(tab.key)">
        <i>{{ tab.icon }}</i>
        <strong>{{ tab.label }}</strong>
        <span>{{ tab.desc }}</span>
      </button>
    </section>

    <section v-else-if="activeTab === 'front'" class="workspace">
      <aside class="panel table-panel">
        <div class="panel-title">
          <h2>桌位</h2>
          <span>{{ tables.length }} 桌</span>
        </div>
        <form class="quick-form" @submit.prevent="createTable">
          <input v-model.trim="tableForm.name" required placeholder="桌号，如 A05">
          <input v-model.number="tableForm.seats" required type="number" min="1" max="99" placeholder="人数">
          <button type="submit" :disabled="loading">新增桌位</button>
        </form>
        <div class="table-grid">
          <button
            v-for="table in tables"
            :key="table.id"
            type="button"
            class="table-card"
            :class="{ active: table.id === selectedTableId, busy: table.status === '用餐中' }"
            @click="selectTable(table.id)"
          >
            <strong>{{ table.name }}</strong>
            <span>{{ table.seats }} 人桌</span>
            <small>{{ table.status }}</small>
            <em @click="deleteTable(table, $event)">删除</em>
          </button>
        </div>
      </aside>

      <section class="panel menu-panel">
        <div class="panel-title">
          <div>
            <h2>点单 / 加单</h2>
            <p>{{ selectedTable ? `${selectedTable.name} 当前桌` : '请选择桌位' }}</p>
          </div>
        </div>
        <form class="dish-form" @submit.prevent="createDish">
          <input v-model.trim="dishForm.name" required placeholder="菜品名称">
          <input v-model.trim="dishForm.category" required placeholder="分类，如 热菜">
          <input v-model.number="dishForm.price" required type="number" min="0.01" step="0.01" placeholder="价格">
          <button type="submit" :disabled="loading">新增菜品</button>
        </form>

        <div class="menu-groups">
          <section v-for="(items, category) in menuGroups" :key="category" class="menu-group">
            <h3>{{ category }}</h3>
            <article v-for="item in items" :key="item.id" class="dish-row">
              <div>
                <strong>{{ item.name }}</strong>
                <span>{{ formatMoney(item.price) }}</span>
              </div>
              <div class="dish-actions">
                <input v-model.number="quantityMap[item.id]" type="number" min="1" max="99" placeholder="1">
                <button type="button" @click="addItem(item)" :disabled="loading || !selectedTableId">加入</button>
                <button type="button" class="plain-danger" @click="deleteDish(item)" :disabled="loading">下架</button>
              </div>
            </article>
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
          <button type="button" @click="clearTable" :disabled="loading || !selectedTableId">
            清台
          </button>
        </footer>
      </aside>
    </section>

    <section v-else-if="activeTab === 'business'" class="stacked-page">
      <form class="range-bar" @submit.prevent="loadOverview">
        <span>查询时间范围</span>
        <input v-model="rangeForm.start" type="date">
        <input v-model="rangeForm.end" type="date">
        <button type="submit" :disabled="loading">查询</button>
      </form>
      <article class="income-card">
        <div>
          <span>营业收入（元）</span>
          <strong>{{ formatMoney(overview?.revenue) }}</strong>
        </div>
        <p>查询范围：{{ overview?.startAt?.replace('T', ' ') }} - {{ overview?.endAt?.replace('T', ' ') }}</p>
        <p>订单 {{ overview?.orderCount ?? 0 }} 单，未结 {{ overview?.openOrderCount ?? 0 }} 单</p>
      </article>
      <section class="metric-grid">
        <article v-for="card in businessCards" :key="card.label" class="metric-card">
          <span>{{ card.label }}</span>
          <strong>{{ card.value }}</strong>
        </article>
      </section>
      <section class="panel chart-panel">
        <div class="panel-title">
          <h2>营业额趋势</h2>
          <span>{{ trendPoints.length }} 天</span>
        </div>
        <div v-if="trendPoints.length" class="trend-chart">
          <svg viewBox="0 0 300 130" role="img" aria-label="营业额趋势图">
            <line x1="10" y1="110" x2="290" y2="110" />
            <line x1="10" y1="20" x2="10" y2="110" />
            <polyline :points="trendPolyline" />
            <circle
              v-for="(point, index) in trendPoints"
              :key="point.label"
              :cx="trendPoints.length === 1 ? 150 : 10 + (index / (trendPoints.length - 1)) * 280"
              :cy="110 - (Number(point.revenue || 0) / maxTrendRevenue) * 90"
              r="4"
            />
          </svg>
          <div class="trend-labels">
            <span v-for="point in trendPoints" :key="point.label">
              {{ point.label }} {{ formatMoney(point.revenue) }}
            </span>
          </div>
        </div>
        <div v-else class="empty-order">
          <strong>暂无趋势数据</strong>
          <p>查询范围内有收款后会显示营业额走势。</p>
        </div>
      </section>
      <section class="panel">
        <div class="panel-title">
          <h2>菜品销售情况</h2>
          <span>{{ dishSales.length }} 个菜品</span>
        </div>
        <div class="sales-table">
          <article v-for="item in dishSales" :key="item.menuItemId">
            <strong>{{ item.itemName }}</strong>
            <span>{{ item.quantity }} 份</span>
            <b>{{ formatMoney(item.amount) }}</b>
          </article>
        </div>
      </section>
      <section class="panel">
        <div class="panel-title">
          <h2>最近收款</h2>
          <span>{{ overview?.recentPayments?.length ?? 0 }} 笔</span>
        </div>
        <div class="simple-list">
          <article v-for="payment in overview?.recentPayments || []" :key="payment.id">
            <div>
              <strong>{{ payment.tableName }} 桌</strong>
              <span>{{ payment.method }} · 订单 {{ payment.orderId }}</span>
            </div>
            <b>{{ formatMoney(payment.amount) }}</b>
          </article>
        </div>
      </section>
    </section>

    <section v-else-if="activeTab === 'payment'" class="workspace payment-workspace">
      <aside class="panel table-panel">
        <div class="panel-title">
          <h2>选择桌位</h2>
          <span>{{ selectedTable?.name || '未选' }}</span>
        </div>
        <div class="table-grid">
          <button
            v-for="table in tables"
            :key="table.id"
            type="button"
            class="table-card"
            :class="{ active: table.id === selectedTableId, busy: table.status === '用餐中' }"
            @click="selectTable(table.id)"
          >
            <strong>{{ table.name }}</strong>
            <span>{{ table.seats }} 人桌</span>
            <small>{{ table.status }}</small>
          </button>
        </div>
      </aside>
      <section class="panel">
        <div class="panel-title">
          <div>
            <h2>当前收款</h2>
            <p>{{ selectedTable ? `${selectedTable.name} 桌` : '请选择桌位' }}</p>
          </div>
          <strong>{{ formatMoney(totalAmount) }}</strong>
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
          <select v-model="paymentForm.method">
            <option>现金</option>
            <option>微信</option>
            <option>支付宝</option>
            <option>银行卡</option>
            <option>会员卡</option>
          </select>
          <button type="submit" :disabled="loading || !orderItems.length">确认收款</button>
        </form>
      </section>
      <aside class="panel">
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

    <section v-else-if="activeTab === 'dishes'" class="panel full-panel">
      <div class="panel-title">
        <div>
          <h2>菜品管理</h2>
          <p>新增、下架、查看当前可售菜品和历史销售情况</p>
        </div>
        <span>{{ menu.length }} 个</span>
      </div>
      <form class="range-bar compact" @submit.prevent="loadOverview">
        <span>销售时间</span>
        <input v-model="rangeForm.start" type="date">
        <input v-model="rangeForm.end" type="date">
        <button type="submit" :disabled="loading">查询</button>
      </form>
      <section class="sales-table dish-history">
        <article v-for="item in dishSales" :key="item.menuItemId">
          <strong>{{ item.itemName }}</strong>
          <span>{{ item.quantity }} 份</span>
          <b>{{ formatMoney(item.amount) }}</b>
        </article>
      </section>
      <form class="dish-form" @submit.prevent="createDish">
        <input v-model.trim="dishForm.name" required placeholder="菜品名称">
        <input v-model.trim="dishForm.category" required placeholder="分类，如 热菜">
        <input v-model.number="dishForm.price" required type="number" min="0.01" step="0.01" placeholder="价格">
        <button type="submit" :disabled="loading">新增菜品</button>
      </form>
      <div class="menu-groups">
        <section v-for="(items, category) in menuGroups" :key="category" class="menu-group">
          <h3>{{ category }}</h3>
          <article v-for="item in items" :key="item.id" class="dish-row">
            <div>
              <strong>{{ item.name }}</strong>
              <span>{{ formatMoney(item.price) }}</span>
            </div>
            <div class="dish-actions">
              <button type="button" class="plain-danger" @click="deleteDish(item)" :disabled="loading">下架</button>
            </div>
          </article>
        </section>
      </div>
    </section>

    <section v-else-if="activeTab === 'member'" class="workspace member-workspace">
      <section class="panel">
        <div class="panel-title">
          <h2>新增会员</h2>
          <span>{{ members.length }} 人</span>
        </div>
        <form class="member-form" @submit.prevent="createMember">
          <input v-model.trim="memberForm.name" required placeholder="会员姓名">
          <input v-model.trim="memberForm.phone" required placeholder="手机号">
          <select v-model="memberForm.level">
            <option>普通会员</option>
            <option>银卡会员</option>
            <option>金卡会员</option>
          </select>
          <input v-model.number="memberForm.balance" type="number" min="0" step="0.01" placeholder="余额">
          <button type="submit" :disabled="loading">保存会员</button>
        </form>
      </section>
      <section class="panel">
        <div class="panel-title">
          <h2>会员列表</h2>
          <span>{{ members.length }} 人</span>
        </div>
        <div class="member-list">
          <article v-for="member in members" :key="member.id">
            <div>
              <strong>{{ member.name }}</strong>
              <span>{{ member.phone }} · {{ member.level }}</span>
            </div>
            <div>
              <b>{{ formatMoney(member.balance) }}</b>
              <small>{{ member.points }} 积分</small>
            </div>
          </article>
        </div>
      </section>
    </section>
  </main>
</template>
