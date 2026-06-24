export const CUISINES = ['中餐', '西餐']

export const CATEGORIES_BY_CUISINE = {
  中餐: ['热菜', '凉菜', '主食'],
  西餐: ['主菜', '沙拉', '甜品', '饮品'],
}

export function categoriesForCuisine(cuisine) {
  return CATEGORIES_BY_CUISINE[cuisine] || CATEGORIES_BY_CUISINE['中餐']
}

export function groupMenuByCuisine(menu) {
  const tree = {}
  for (const cuisine of CUISINES) {
    tree[cuisine] = {}
    for (const category of CATEGORIES_BY_CUISINE[cuisine]) {
      tree[cuisine][category] = []
    }
  }
  for (const item of menu) {
    const cuisine = item.cuisine || '中餐'
    const category = item.category || '热菜'
    if (!tree[cuisine]) tree[cuisine] = {}
    if (!tree[cuisine][category]) tree[cuisine][category] = []
    tree[cuisine][category].push(item)
  }
  return tree
}

export function cuisineLabel(cuisine) {
  return cuisine === '西餐' ? '西餐 Western' : '中餐 Chinese'
}
