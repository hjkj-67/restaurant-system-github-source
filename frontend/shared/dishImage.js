export const defaultDishImage = '/api/restaurant/dish-image/default'
let dishImageVersion = 'v20260618'

function withCacheBust(path) {
  const separator = path.includes('?') ? '&' : '?'
  return `${path}${separator}${dishImageVersion}`
}

export function bumpDishImageVersion() {
  dishImageVersion = `v${Date.now()}`
}

export function dishImageUrl(item) {
  if (!item?.id) return withCacheBust(defaultDishImage)
  return withCacheBust(`/api/restaurant/dish-image/${item.id}`)
}

export function onDishImageError(event) {
  const img = event.target
  if (img.dataset.fallbackApplied === '1') return
  img.dataset.fallbackApplied = '1'
  img.src = withCacheBust(defaultDishImage)
}
