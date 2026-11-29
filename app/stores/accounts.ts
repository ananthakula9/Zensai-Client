import { isTauri } from '@tauri-apps/api/core'
import { listen } from '@tauri-apps/api/event'
import { defineStore } from 'pinia'
import type { Account, DeviceCode } from '~/types'

export const useAccountsStore = defineStore('accounts', () => {
  const items = ref<Account[]>([])
  const loaded = ref(false)
  const active = computed(() => items.value.find((a) => a.active) ?? null)
  /** Aktives Konto ist ein Offline-Konto: Zensai-Dienste (Cloud, Freunde, Umhänge) bleiben aus. */
  const isOffline = computed(() => active.value?.accountType === 'offline')
  /** Mindestens ein Offline-Konto vorhanden (für Hinweise in den Einstellungen). */
  const hasOffline = computed(() => items.value.some((a) => a.accountType === 'offline'))
  let listening = false

  /** Accounts, die im Spiel (Zensai Client) hinzugefügt wurden, sofort zeigen. */
  async function listenChanges() {
    if (listening || !isTauri()) return
    listening = true
    await listen('accounts-changed', () => {
      void load().catch(() => {})
    })
  }

  async function load() {
    void listenChanges()
    items.value = await backend.listAccounts()
    loaded.value = true
  }

  async function loginBrowser() {
    await backend.loginBrowser()
    await load()
  }

  /** Offline-Konto anlegen und aktivieren (Name wird im Kern geprüft). */
  async function addOffline(name: string) {
    await backend.addOfflineAccount(name.trim())
    await load()
  }

  async function loginDeviceCode(onCode: (code: DeviceCode) => void) {
    await backend.loginDeviceCode(onCode)
    await load()
  }

  async function setActive(id: string) {
    await backend.setActiveAccount(id)
    await load()
  }

  async function remove(id: string) {
    await backend.removeAccount(id)
    await load()
  }

  return { items, loaded, active, isOffline, hasOffline, load, loginBrowser, addOffline, loginDeviceCode, setActive, remove }
})
