import { computed, ref, watch } from 'vue'
import { fetchJson } from './api.js'

export const POINTS_PER_YUAN = 10

export function useMemberPayment(paymentForm, totalAmount) {
  const memberPreview = ref(null)
  const memberLookupError = ref('')

  const isMemberCard = computed(() => paymentForm.value.method === '会员卡')
  const pointsRequired = computed(() => Math.ceil(Number(totalAmount.value || 0) * POINTS_PER_YUAN))
  const canUsePoints = computed(() => (
    memberPreview.value && memberPreview.value.points >= pointsRequired.value
  ))

  const lookupMember = async () => {
    const phone = paymentForm.value.memberPhone?.trim()
    memberPreview.value = null
    memberLookupError.value = ''
    if (!phone) return
    try {
      memberPreview.value = await fetchJson(`/api/restaurant/members/by-phone?phone=${encodeURIComponent(phone)}`)
    } catch (err) {
      memberLookupError.value = err.message || '未找到该手机号会员'
    }
  }

  watch(() => paymentForm.value.method, (method) => {
    if (method !== '会员卡') {
      paymentForm.value.memberPhone = ''
      paymentForm.value.usePoints = false
      memberPreview.value = null
      memberLookupError.value = ''
    }
  })

  watch(() => paymentForm.value.usePoints, (usePoints) => {
    if (usePoints && !canUsePoints.value) {
      paymentForm.value.usePoints = false
    }
  })

  return {
    memberPreview,
    memberLookupError,
    isMemberCard,
    pointsRequired,
    canUsePoints,
    lookupMember,
  }
}
