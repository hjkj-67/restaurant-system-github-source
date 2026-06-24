<script setup>
import { paymentMethods } from './themeImages.js'

defineProps({
  modelValue: { type: String, required: true },
})
defineEmits(['update:modelValue'])
</script>

<template>
  <div class="pay-method-grid">
    <button
      v-for="method in paymentMethods"
      :key="method.value"
      type="button"
      class="pay-method-chip"
      :class="{ active: modelValue === method.value }"
      @click="$emit('update:modelValue', method.value)"
    >
      <span class="pay-method-icon">{{ method.icon }}</span>
      <span>{{ method.label }}</span>
    </button>
  </div>
</template>
