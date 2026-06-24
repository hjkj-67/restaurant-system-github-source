<script setup>
import { computed, onMounted, ref } from 'vue'
import { fetchJson, formatMoney, uploadDishImage } from '../shared/api.js'
import { bumpDishImageVersion, dishImageUrl, onDishImageError } from '../shared/dishImage.js'
import { categoriesForCuisine, CUISINES, groupMenuByCuisine } from '../shared/menuCatalog.js'
import PayMethodPicker from '../shared/PayMethodPicker.vue'
import { managerTheme, tabImage } from '../shared/themeImages.js'
import { useMemberPayment } from '../shared/useMemberPayment.js'

const ROLE = 'MANAGER'
const STORAGE_KEY = 'restaurantUser:manager'

const tables = ref([])
const menu = ref([])
const currentOrder = ref(null)
const selectedTableId = ref(null)
const loading = ref(false)
const error = ref('')
const tableForm = ref({ name: '', seats: 4 })
const dishForm = ref({ name: '', cuisine: '中餐', category: '热菜', price: 0 })
const editingDishId = ref(null)
const pendingDishImageFile = ref(null)
const pendingDishImagePreview = ref('')
const dishImageInputRef = ref(null)
const rowDishImageInputRef = ref(null)
const uploadingDishId = ref(null)
const activeTab = ref('business')
const overview = ref(null)
const payments = ref([])
const memberLibrary = ref(null)
const selectedMemberId = ref(null)
const rechargeForm = ref({ amount: 0, note: '' })
const paymentForm = ref({ method: '现金', memberPhone: '', usePoints: false })
const memberForm = ref({ name: '', phone: '', level: '普通会员', balance: 0 })
const today = new Date().toISOString().slice(0, 10)
const rangeForm = ref({ start: today, end: today })
const currentUser = ref(null)
const authMode = ref('login')
const authForm = ref({ username: '', password: '', displayName: '' })
const currentView = ref('home')
const avatarUrl = '/manager-avatar.svg'

const tabs = [
  { key: 'business', label: '营业', icon: '📊', desc: '营业收入、趋势图、菜品销售' },
  { key: 'payment', label: '收款', icon: '💰', desc: '桌位收款和收款记录' },
  { key: 'dishes', label: '菜品', icon: '🥘', desc: '菜品新增、下架、销售历史' },
  { key: 'member', label: '会员', icon: '👑', desc: '会员库、充值记录、余额消费、积分情况' },
  { key: 'tables', label: '桌位', icon: '🪑', desc: '桌位新增、删除、状态查看' },
]
const activeTabMeta = computed(() => tabs.find((tab) => tab.key === activeTab.value))

const selectedTable = computed(() => tables.value.find((table) => table.id === selectedTableId.value))
const menuTree = computed(() => groupMenuByCuisine(menu.value))
const dishCategoryOptions = computed(() => categoriesForCuisine(dishForm.value.cuisine))
const orderItems = computed(() => currentOrder.value?.items ?? [])
const totalAmount = computed(() => Number(currentOrder.value?.totalAmount ?? 0))
const {
  memberPreview,
  memberLookupError,
  isMemberCard,
  pointsRequired,
  canUsePoints,
  lookupMember,
} = useMemberPayment(paymentForm, totalAmount)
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
const memberStats = computed(() => {
  const lib = memberLibrary.value || {}
  return [
    { label: '会员数量', value: lib.memberCount ?? 0 },
    { label: '累计充值', value: formatMoney(lib.totalRechargeAmount) },
    { label: '总余额', value: formatMoney(lib.totalBalance) },
    { label: '总积分', value: lib.totalPoints ?? 0 },
  ]
})
const selectedMember = computed(() => (
  memberLibrary.value?.members?.find((member) => member.id === selectedMemberId.value) ?? null
))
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

const loadDashboard = async (tableId = selectedTableId.value) => {
  const query = tableId ? `?tableId=${tableId}` : ''
  const data = await fetchJson(`/api/restaurant/dashboard${query}`)
  applyDashboard(data)
}

const applyDashboard = (data) => {
  tables.value = data.tables
  menu.value = data.menu
  currentOrder.value = data.currentOrder
  selectedTableId.value = data.currentOrder?.tableId || selectedTableId.value || data.tables[0]?.id || null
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
    activeTab.value = 'business'
    await Promise.all([loadDashboard(), loadOverview(), loadPayments(), loadMemberLibrary()])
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

const loadOverview = async () => {
  const params = new URLSearchParams({ start: rangeForm.value.start, end: rangeForm.value.end })
  overview.value = await fetchJson(`/api/restaurant/overview?${params}`)
}
const loadPayments = async () => { payments.value = await fetchJson('/api/restaurant/payments') }
const loadMemberLibrary = async () => {
  memberLibrary.value = await fetchJson('/api/restaurant/members/library')
  const members = memberLibrary.value?.members ?? []
  if (!members.length) {
    selectedMemberId.value = null
    return
  }
  if (!members.some((member) => member.id === selectedMemberId.value)) {
    selectedMemberId.value = members[0].id
  }
}
const formatTime = (value) => value?.replace('T', ' ').slice(0, 16) ?? ''
const formatDuration = (minutes) => {
  const total = Number(minutes || 0)
  if (total <= 0) return '—'
  const hours = Math.floor(total / 60)
  const mins = total % 60
  if (hours > 0) return `${hours}小时${mins}分钟`
  return `${mins}分钟`
}
const paymentDetails = computed(() => overview.value?.paymentDetails ?? [])
const selectMember = (memberId) => { selectedMemberId.value = memberId }

const switchTab = async (tab) => {
  activeTab.value = tab
  error.value = ''
  loading.value = true
  try {
    if (tab === 'business') await loadOverview()
    if (tab === 'payment') await Promise.all([loadDashboard(), loadPayments()])
    if (tab === 'member') await loadMemberLibrary()
    if (tab === 'dishes') await Promise.all([loadDashboard(), loadOverview()])
    if (tab === 'tables') await loadDashboard()
  } catch (err) {
    error.value = err.message || '加载失败'
  } finally {
    loading.value = false
  }
}

const selectTable = async (tableId) => {
  selectedTableId.value = tableId
  await loadDashboard(tableId)
}

const createTable = async () => {
  loading.value = true
  error.value = ''
  try {
    applyDashboard(await fetchJson('/api/restaurant/tables', {
      method: 'POST',
      body: JSON.stringify({ name: tableForm.value.name, seats: Number(tableForm.value.seats || 1) }),
    }))
    tableForm.value = { name: '', seats: 4 }
  } catch (err) {
    error.value = err.message || '新增桌位失败'
  } finally {
    loading.value = false
  }
}

const deleteTable = async (table, event) => {
  event.stopPropagation()
  loading.value = true
  error.value = ''
  try {
    applyDashboard(await fetchJson(`/api/restaurant/tables/${table.id}`, { method: 'DELETE' }))
  } catch (err) {
    error.value = err.message || '删除桌位失败'
  } finally {
    loading.value = false
  }
}

const resetDishForm = () => {
  editingDishId.value = null
  dishForm.value = { name: '', cuisine: '中餐', category: '热菜', price: 0 }
  clearPendingDishImage()
}

const clearPendingDishImage = () => {
  if (pendingDishImagePreview.value) {
    URL.revokeObjectURL(pendingDishImagePreview.value)
  }
  pendingDishImageFile.value = null
  pendingDishImagePreview.value = ''
  if (dishImageInputRef.value) {
    dishImageInputRef.value.value = ''
  }
}

const editingDish = computed(() => menu.value.find((item) => item.id === editingDishId.value) || null)

const dishFormPreview = computed(() => {
  if (pendingDishImagePreview.value) return pendingDishImagePreview.value
  if (editingDish.value) return dishImageUrl(editingDish.value)
  return dishImageUrl(null)
})

const onDishImageSelected = (event) => {
  const file = event.target.files?.[0]
  if (!file) return
  if (!file.type.startsWith('image/')) {
    error.value = '请选择图片文件'
    event.target.value = ''
    return
  }
  if (file.size > 5 * 1024 * 1024) {
    error.value = '图片大小不能超过 5MB'
    event.target.value = ''
    return
  }
  if (pendingDishImagePreview.value) {
    URL.revokeObjectURL(pendingDishImagePreview.value)
  }
  pendingDishImageFile.value = file
  pendingDishImagePreview.value = URL.createObjectURL(file)
  error.value = ''
}

const pickDishImage = () => {
  dishImageInputRef.value?.click()
}

const pickRowDishImage = (itemId) => {
  uploadingDishId.value = itemId
  rowDishImageInputRef.value?.click()
}

const uploadDishImageFile = async (itemId, file) => {
  if (!itemId || !file) return
  loading.value = true
  error.value = ''
  try {
    applyDashboard(await uploadDishImage(itemId, file, selectedTableId.value))
    bumpDishImageVersion()
  } catch (err) {
    error.value = err.message || '上传菜品图片失败'
  } finally {
    loading.value = false
    uploadingDishId.value = null
    if (rowDishImageInputRef.value) {
      rowDishImageInputRef.value.value = ''
    }
  }
}

const onRowDishImageSelected = async (event) => {
  const file = event.target.files?.[0]
  const itemId = uploadingDishId.value
  if (!file || !itemId) return
  if (!file.type.startsWith('image/')) {
    error.value = '请选择图片文件'
    event.target.value = ''
    return
  }
  await uploadDishImageFile(itemId, file)
}

const uploadPendingDishImage = async (itemId) => {
  if (!pendingDishImageFile.value) return
  await uploadDishImageFile(itemId, pendingDishImageFile.value)
  clearPendingDishImage()
}

const onDishCuisineChange = () => {
  const options = categoriesForCuisine(dishForm.value.cuisine)
  if (!options.includes(dishForm.value.category)) {
    dishForm.value.category = options[0]
  }
}

const startEditDish = (item) => {
  editingDishId.value = item.id
  dishForm.value = {
    name: item.name,
    cuisine: item.cuisine || '中餐',
    category: item.category,
    price: Number(item.price),
  }
  clearPendingDishImage()
}

const saveDish = async () => {
  if (editingDishId.value) {
    await updateDish()
  } else {
    await createDish()
  }
}

const createDish = async () => {
  loading.value = true
  error.value = ''
  const dishName = dishForm.value.name
  const imageFile = pendingDishImageFile.value
  try {
    const query = selectedTableId.value ? `?tableId=${selectedTableId.value}` : ''
    applyDashboard(await fetchJson(`/api/restaurant/menu-items${query}`, {
      method: 'POST',
      body: JSON.stringify({
        name: dishForm.value.name,
        cuisine: dishForm.value.cuisine,
        category: dishForm.value.category,
        price: Number(dishForm.value.price || 0),
      }),
    }))
    if (imageFile) {
      const created = [...menu.value]
        .filter((item) => item.name === dishName)
        .sort((a, b) => b.id - a.id)[0]
      if (created) {
        await uploadDishImageFile(created.id, imageFile)
      }
    }
    resetDishForm()
    await loadOverview()
  } catch (err) {
    error.value = err.message || '新增菜品失败'
  } finally {
    loading.value = false
  }
}

const updateDish = async () => {
  if (!editingDishId.value) return
  loading.value = true
  error.value = ''
  const itemId = editingDishId.value
  const imageFile = pendingDishImageFile.value
  try {
    const query = selectedTableId.value ? `?tableId=${selectedTableId.value}` : ''
    applyDashboard(await fetchJson(`/api/restaurant/menu-items/${itemId}${query}`, {
      method: 'PUT',
      body: JSON.stringify({
        name: dishForm.value.name,
        cuisine: dishForm.value.cuisine,
        category: dishForm.value.category,
        price: Number(dishForm.value.price || 0),
      }),
    }))
    if (imageFile) {
      await uploadDishImageFile(itemId, imageFile)
    }
    resetDishForm()
    await loadOverview()
  } catch (err) {
    error.value = err.message || '修改菜品失败'
  } finally {
    loading.value = false
  }
}

const deleteDish = async (item) => {
  loading.value = true
  error.value = ''
  try {
    const query = selectedTableId.value ? `?tableId=${selectedTableId.value}` : ''
    applyDashboard(await fetchJson(`/api/restaurant/menu-items/${item.id}${query}`, { method: 'DELETE' }))
  } catch (err) {
    error.value = err.message || '下架菜品失败'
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
    await loadMemberLibrary()
  } catch (err) {
    error.value = err.message || '新增会员失败'
  } finally {
    loading.value = false
  }
}

const rechargeMember = async () => {
  if (!selectedMemberId.value) {
    error.value = '请先选择会员'
    return
  }
  loading.value = true
  error.value = ''
  try {
    await fetchJson('/api/restaurant/members/recharge', {
      method: 'POST',
      body: JSON.stringify({
        memberId: selectedMemberId.value,
        amount: Number(rechargeForm.value.amount || 0),
        note: rechargeForm.value.note,
      }),
    })
    rechargeForm.value = { amount: 0, note: '' }
    await loadMemberLibrary()
  } catch (err) {
    error.value = err.message || '会员充值失败'
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  const savedUser = window.localStorage.getItem(STORAGE_KEY)
  if (savedUser) {
    currentUser.value = JSON.parse(savedUser)
    currentView.value = 'home'
    Promise.all([loadDashboard(), loadOverview(), loadPayments(), loadMemberLibrary()])
  } else {
    currentView.value = 'auth'
  }
})
</script>

<template>
  <main v-if="!currentUser" class="auth-shell">
    <section class="auth-card">
      <div class="auth-photo manager-photo">
        <div>
          <span>臻膳管家</span>
          <strong>店长端</strong>
          <p>营业数据、菜品、会员、桌位管理</p>
        </div>
      </div>
      <div class="auth-content">
        <div class="login-avatar">
          <img :src="avatarUrl" alt="店长头像">
        </div>
        <p>店长登录</p>
        <h1>{{ authMode === 'login' ? '账号登录' : '注册店长' }}</h1>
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
        <a class="portal-link" href="/index.html">返回选择工作端</a>
        <p v-if="error" class="alert">{{ error }}</p>
      </div>
    </section>
  </main>

  <main v-else class="app-shell manager-app" :style="{ '--app-bg': `url(${managerTheme.shell})` }">
    <header class="topbar manager-topbar">
      <div class="topbar-brand">
        <span class="topbar-badge">店长端</span>
        <h1>{{ currentView === 'home' ? '管理中心' : activeTabMeta?.label }}</h1>
        <p v-if="currentView !== 'home'">{{ activeTabMeta?.desc }}</p>
      </div>
      <div class="top-actions">
        <button class="user-badge" type="button">
          <img :src="avatarUrl" alt="店长头像">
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
        class="welcome-banner manager-welcome"
        :style="{ '--banner-image': `url(${managerTheme.welcome})` }"
      >
        <div>
          <span>管理中心</span>
          <strong>{{ currentUser?.displayName }}，欢迎回来</strong>
          <p>营业数据、收款、菜品、会员与桌位一站管理</p>
        </div>
      </article>
      <section class="home-grid manager-home-grid">
        <button
          v-for="tab in tabs"
          :key="tab.key"
          type="button"
          class="home-card"
          :style="{ '--card-image': `url(${tabImage(managerTheme, tab.key)})` }"
          @click="openFeature(tab.key)"
        >
          <i>{{ tab.icon }}</i>
          <strong>{{ tab.label }}</strong>
          <span>{{ tab.desc }}</span>
        </button>
      </section>
    </section>

    <section v-else-if="activeTab === 'business'" class="feature-section">
      <article
        class="page-hero manager-hero"
        :style="{ '--hero-image': `url(${managerTheme.business})` }"
      >
        <div class="page-hero-icon">📊</div>
        <div>
          <h2>营业概览</h2>
          <p>收入趋势 · 菜品销售 · 收款详情</p>
        </div>
      </article>
      <section class="stacked-page">
      <form class="range-bar" @submit.prevent="loadOverview">
        <span>查询时间范围</span>
        <input v-model="rangeForm.start" type="date">
        <input v-model="rangeForm.end" type="date">
        <button type="submit" :disabled="loading">查询</button>
      </form>
      <article class="income-card manager-income-card">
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
          <h2>订单收款详情</h2>
          <span>{{ paymentDetails.length }} 笔</span>
        </div>
        <div class="payment-detail-table">
          <article class="payment-detail-head">
            <span>桌位 / 订单</span>
            <span>订单金额</span>
            <span>收款时间</span>
            <span>付款方式</span>
          </article>
          <article v-for="payment in paymentDetails" :key="payment.id" class="payment-detail-row">
            <div>
              <strong>{{ payment.tableName }} 桌</strong>
              <span>订单 {{ payment.orderId }}</span>
            </div>
            <b>{{ formatMoney(payment.amount) }}</b>
            <span>{{ formatTime(payment.paidAt) }}</span>
            <span>{{ payment.method }}</span>
          </article>
          <p v-if="!paymentDetails.length" class="member-empty">查询范围内暂无收款记录</p>
        </div>
      </section>
      </section>
    </section>

    <section v-else-if="activeTab === 'payment'" class="feature-section payment-feature">
      <article
        class="page-hero payment-hero manager-payment-hero"
        :style="{ '--hero-image': `url(${managerTheme.payment})` }"
      >
        <div class="page-hero-icon">💰</div>
        <div>
          <h2>收银台</h2>
          <p>桌位收款 · 多种支付方式 · 收款记录</p>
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

    <section v-else-if="activeTab === 'dishes'" class="feature-section">
      <article
        class="page-hero manager-hero"
        :style="{ '--hero-image': `url(${managerTheme.dishes})` }"
      >
        <div class="page-hero-icon">🥘</div>
        <div>
          <h2>菜品管理</h2>
          <p>新增下架 · 销售统计 · 菜单维护</p>
        </div>
      </article>
      <section class="panel full-panel themed-panel">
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
      <form class="dish-form dish-manage-form" @submit.prevent="saveDish">
        <div class="dish-image-panel">
          <img class="dish-form-preview" :src="dishFormPreview" alt="菜品图片预览" @error="onDishImageError">
          <div class="dish-image-actions">
            <input
              ref="dishImageInputRef"
              type="file"
              accept="image/jpeg,image/png,image/webp,image/gif"
              class="hidden-file-input"
              @change="onDishImageSelected"
            >
            <button type="button" class="plain" :disabled="loading" @click="pickDishImage">
              {{ pendingDishImageFile ? '重新选择图片' : '从本地上传图片' }}
            </button>
            <button
              v-if="pendingDishImageFile && editingDishId"
              type="button"
              :disabled="loading"
              @click="uploadPendingDishImage(editingDishId)"
            >
              立即更新图片
            </button>
            <button
              v-if="pendingDishImageFile"
              type="button"
              class="plain-danger"
              :disabled="loading"
              @click="clearPendingDishImage"
            >
              清除选择
            </button>
            <small>支持 JPG / PNG / WEBP / GIF，最大 5MB</small>
          </div>
        </div>
        <select v-model="dishForm.cuisine" @change="onDishCuisineChange">
          <option v-for="cuisine in CUISINES" :key="cuisine" :value="cuisine">{{ cuisine }}</option>
        </select>
        <select v-model="dishForm.category">
          <option v-for="category in dishCategoryOptions" :key="category" :value="category">{{ category }}</option>
        </select>
        <input v-model.trim="dishForm.name" required placeholder="菜品名称">
        <input v-model.number="dishForm.price" required type="number" min="0.01" step="0.01" placeholder="价格">
        <button type="submit" :disabled="loading">{{ editingDishId ? '保存修改' : '新增菜品' }}</button>
        <button v-if="editingDishId" type="button" class="plain-danger" @click="resetDishForm">取消编辑</button>
      </form>
      <input
        ref="rowDishImageInputRef"
        type="file"
        accept="image/jpeg,image/png,image/webp,image/gif"
        class="hidden-file-input"
        @change="onRowDishImageSelected"
      >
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
            <article
              v-for="item in items"
              :key="item.id"
              class="dish-row"
              :class="{ editing: editingDishId === item.id }"
            >
              <img class="dish-thumb" :src="dishImageUrl(item)" :alt="item.name" @error="onDishImageError">
              <div class="dish-info">
                <strong>{{ item.name }}</strong>
                <span>{{ formatMoney(item.price) }} · {{ item.cuisine }} / {{ item.category }}</span>
              </div>
              <div class="dish-actions">
                <button type="button" @click="startEditDish(item)" :disabled="loading">修改</button>
                <button type="button" class="plain" @click="pickRowDishImage(item.id)" :disabled="loading">换图</button>
                <button type="button" class="plain-danger" @click="deleteDish(item)" :disabled="loading">下架</button>
              </div>
            </article>
          </div>
        </section>
      </div>
      </section>
    </section>

    <section v-else-if="activeTab === 'member'" class="feature-section">
      <article
        class="page-hero manager-hero"
        :style="{ '--hero-image': `url(${managerTheme.member})` }"
      >
        <div class="page-hero-icon">👑</div>
        <div>
          <h2>会员库</h2>
          <p>充值记录 · 余额消费 · 积分管理</p>
        </div>
      </article>
      <section class="stacked-page member-library-page">
      <section class="metric-grid member-stats-grid">
        <article v-for="card in memberStats" :key="card.label" class="metric-card">
          <span>{{ card.label }}</span>
          <strong>{{ card.value }}</strong>
        </article>
      </section>

      <section class="workspace member-library-workspace">
        <aside class="panel member-side-panel">
          <div class="panel-title">
            <h2>新增会员</h2>
            <span>会员库</span>
          </div>
          <form class="member-form" @submit.prevent="createMember">
            <input v-model.trim="memberForm.name" required placeholder="会员姓名">
            <input v-model.trim="memberForm.phone" required placeholder="手机号">
            <select v-model="memberForm.level">
              <option>普通会员</option>
              <option>银卡会员</option>
              <option>金卡会员</option>
            </select>
            <input v-model.number="memberForm.balance" type="number" min="0" step="0.01" placeholder="开卡余额">
            <button type="submit" :disabled="loading">保存会员</button>
          </form>

          <div class="panel-title member-list-title">
            <h2>会员信息</h2>
            <span>{{ memberLibrary?.memberCount ?? 0 }} 人</span>
          </div>
          <div class="member-library-list">
            <button
              v-for="member in memberLibrary?.members || []"
              :key="member.id"
              type="button"
              class="member-library-item"
              :class="{ active: member.id === selectedMemberId }"
              @click="selectMember(member.id)"
            >
              <div>
                <strong>{{ member.name }}</strong>
                <span>{{ member.phone }} · {{ member.level }}</span>
              </div>
              <div>
                <b>{{ formatMoney(member.balance) }}</b>
                <small>{{ member.points }} 积分</small>
              </div>
            </button>
          </div>
        </aside>

        <section class="panel member-detail-panel" v-if="selectedMember">
          <div class="panel-title">
            <div>
              <h2>{{ selectedMember.name }}</h2>
              <p>{{ selectedMember.phone }} · {{ selectedMember.level }}</p>
            </div>
            <span>当前余额 {{ formatMoney(selectedMember.balance) }} · 积分 {{ selectedMember.points }}</span>
          </div>

          <section class="member-summary-grid">
            <article>
              <span>累计充值</span>
              <strong>{{ formatMoney(selectedMember.totalRechargeAmount) }}</strong>
            </article>
            <article>
              <span>余额消费</span>
              <strong>{{ formatMoney(selectedMember.totalBalanceConsumed) }}</strong>
            </article>
            <article>
              <span>获得积分</span>
              <strong>{{ selectedMember.totalPointsEarned }}</strong>
            </article>
            <article>
              <span>消耗积分</span>
              <strong>{{ selectedMember.totalPointsConsumed }}</strong>
            </article>
          </section>

          <form class="member-form member-recharge-form" @submit.prevent="rechargeMember">
            <input v-model.number="rechargeForm.amount" type="number" min="0.01" step="0.01" required placeholder="充值金额">
            <input v-model.trim="rechargeForm.note" placeholder="充值备注">
            <button type="submit" :disabled="loading">会员充值</button>
          </form>

          <section class="member-record-block">
            <div class="panel-title">
              <h2>充值记录</h2>
              <span>{{ selectedMember.rechargeRecords.length }} 笔</span>
            </div>
            <div class="member-record-list">
              <article v-for="record in selectedMember.rechargeRecords" :key="record.id">
                <div>
                  <strong>{{ formatMoney(record.amount) }}</strong>
                  <span>{{ record.note || '会员充值' }}</span>
                </div>
                <small>{{ formatTime(record.createdAt) }}</small>
              </article>
              <p v-if="!selectedMember.rechargeRecords.length" class="member-empty">暂无充值记录</p>
            </div>
          </section>

          <section class="member-record-block">
            <div class="panel-title">
              <h2>余额消费记录</h2>
              <span>{{ selectedMember.balanceLogs.length }} 笔</span>
            </div>
            <div class="member-record-list">
              <article v-for="record in selectedMember.balanceLogs" :key="record.id">
                <div>
                  <strong>{{ record.type }} {{ formatMoney(record.amount) }}</strong>
                  <span>{{ record.note || '余额变动' }} · 余额 {{ formatMoney(record.balanceAfter) }}</span>
                </div>
                <small>{{ formatTime(record.createdAt) }}</small>
              </article>
              <p v-if="!selectedMember.balanceLogs.length" class="member-empty">暂无余额记录</p>
            </div>
          </section>

          <section class="member-record-block">
            <div class="panel-title">
              <h2>积分情况</h2>
              <span>{{ selectedMember.pointsLogs.length }} 笔</span>
            </div>
            <div class="member-record-list">
              <article v-for="record in selectedMember.pointsLogs" :key="record.id">
                <div>
                  <strong>{{ record.type }} {{ record.points }} 分</strong>
                  <span>{{ record.note || '积分变动' }} · 当前 {{ record.pointsAfter }} 分</span>
                </div>
                <small>{{ formatTime(record.createdAt) }}</small>
              </article>
              <p v-if="!selectedMember.pointsLogs.length" class="member-empty">暂无积分记录</p>
            </div>
          </section>
        </section>

        <section v-else class="panel member-detail-panel">
          <div class="empty-order">
            <strong>会员库暂无数据</strong>
            <p>请先新增会员，查看充值、余额消费和积分记录。</p>
          </div>
        </section>
      </section>
      </section>
    </section>

    <section v-else-if="activeTab === 'tables'" class="feature-section">
      <article
        class="page-hero manager-hero"
        :style="{ '--hero-image': `url(${managerTheme.tables})` }"
      >
        <div class="page-hero-icon">🪑</div>
        <div>
          <h2>桌位管理</h2>
          <p>新增桌位 · 用餐时长 · 点单详情</p>
        </div>
      </article>
      <section class="stacked-page table-manage-page">
      <section class="panel full-panel">
        <div class="panel-title">
          <div>
            <h2>桌位管理</h2>
            <p>新增、删除桌位，查看用餐时长和当前点单详情</p>
          </div>
          <span>{{ tables.length }} 桌</span>
        </div>
        <form class="quick-form table-manage-form" @submit.prevent="createTable">
          <input v-model.trim="tableForm.name" required placeholder="桌号，如 A05">
          <input v-model.number="tableForm.seats" required type="number" min="1" max="99" placeholder="人数">
          <button type="submit" :disabled="loading">新增桌位</button>
        </form>
      </section>
      <div class="table-manage-list">
        <article
          v-for="table in tables"
          :key="table.id"
          class="table-manage-detail-card"
          :class="{ busy: table.status === '用餐中' }"
        >
          <header class="table-manage-detail-head">
            <div>
              <strong>{{ table.name }}</strong>
              <span>{{ table.area }} · {{ table.seats }}人桌 {{ table.guestCount ?? 0 }}/{{ table.seats }} · {{ table.status }}</span>
            </div>
            <div class="table-manage-meta">
              <span>用餐时长 {{ formatDuration(table.diningMinutes) }}</span>
              <button type="button" class="plain-danger" @click="deleteTable(table, $event)" :disabled="loading">删除</button>
            </div>
          </header>
          <section v-if="table.currentItems?.length" class="table-order-detail">
            <h3>当前点单菜品</h3>
            <div class="table-order-lines">
              <article v-for="line in table.currentItems" :key="line.id">
                <strong>{{ line.itemName }}</strong>
                <span>{{ formatMoney(line.price) }} x {{ line.quantity }}</span>
                <b>{{ formatMoney(line.subtotal) }}</b>
              </article>
            </div>
          </section>
          <p v-else class="table-order-empty">当前暂无点单菜品</p>
        </article>
      </div>
      </section>
    </section>
  </main>
</template>
