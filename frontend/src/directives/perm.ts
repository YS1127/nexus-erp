import type { App, DirectiveBinding } from 'vue'
import { useAuthStore } from '@/stores/auth'

function checkPermission(el: HTMLElement, binding: DirectiveBinding<string | string[]>) {
  const authStore = useAuthStore()
  const required = binding.value
  if (!authStore.hasPerm(required)) {
    el.parentNode?.removeChild(el)
  }
}

export function registerPermDirective(app: App) {
  app.directive('perm', {
    mounted(el: HTMLElement, binding: DirectiveBinding<string | string[]>) {
      checkPermission(el, binding)
    },
    updated(el: HTMLElement, binding: DirectiveBinding<string | string[]>) {
      checkPermission(el, binding)
    }
  })
}
