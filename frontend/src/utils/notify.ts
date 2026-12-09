export interface Notification {
  kind: 'ok' | 'error'
  text: string
}

type Listener = (notification: Notification) => void
const listeners = new Set<Listener>()
// Se guarda hasta que haya listener: un efecto puede correr antes de que el Toast se suscriba.
let pending: Notification | null = null

function emit(notification: Notification) {
  if (listeners.size === 0) {
    pending = notification
    return
  }
  listeners.forEach((l) => l(notification))
}

/** Bus de eventos mínimo para que código fuera de React (interceptor axios) muestre avisos. */
export const notify = {
  ok: (text: string) => emit({ kind: 'ok', text }),
  error: (text: string) => emit({ kind: 'error', text }),
  subscribe(listener: Listener) {
    listeners.add(listener)
    if (pending) {
      listener(pending)
      pending = null
    }
    return () => {
      listeners.delete(listener)
    }
  },
}
