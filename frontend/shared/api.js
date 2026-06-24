const money = new Intl.NumberFormat('zh-CN', {
  style: 'currency',
  currency: 'CNY',
})

export const formatMoney = (value) => money.format(Number(value || 0))

const parseErrorMessage = async (response) => {
  let message = `请求失败：${response.status}`
  try {
    const data = await response.json()
    if (data?.message) message = data.message
  } catch {
    // ignore parse errors
  }
  return message
}

export const fetchJson = async (url, options = {}) => {
  const response = await fetch(url, {
    headers: { 'Content-Type': 'application/json' },
    ...options,
  })
  if (!response.ok) {
    throw new Error(await parseErrorMessage(response))
  }
  return response.json()
}

export const uploadDishImage = async (itemId, file, tableId) => {
  const formData = new FormData()
  formData.append('file', file)
  const query = tableId ? `?tableId=${tableId}` : ''
  const response = await fetch(`/api/restaurant/menu-items/${itemId}/image${query}`, {
    method: 'POST',
    body: formData,
  })
  if (!response.ok) {
    throw new Error(await parseErrorMessage(response))
  }
  return response.json()
}
