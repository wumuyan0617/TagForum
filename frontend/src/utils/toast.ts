import { reactive } from 'vue'

export type ToastType = 'success' | 'error' | 'info'

export interface ToastItem {
  id: number
  type: ToastType
  text: string
}

export const toasts = reactive<ToastItem[]>([])

let seq = 0

export function toast(text: string, type: ToastType = 'info'): void {
  const id = ++seq
  toasts.push({ id, type, text })
  window.setTimeout(() => {
    const index = toasts.findIndex((item) => item.id === id)
    if (index >= 0) toasts.splice(index, 1)
  }, 2800)
}
