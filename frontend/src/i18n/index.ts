import i18n from 'i18next'
import { initReactI18next } from 'react-i18next'
import { en, te } from './resources'

const storedLanguage = typeof window === 'undefined' ? null : window.localStorage.getItem('locale')

void i18n.use(initReactI18next).init({
  resources: { en: { translation: en }, te: { translation: te } },
  lng: storedLanguage === 'te' ? 'te' : 'en',
  fallbackLng: 'en',
  interpolation: { escapeValue: false },
})

export async function changeLanguage(language: 'en' | 'te') {
  window.localStorage.setItem('locale', language)
  await i18n.changeLanguage(language)
  document.documentElement.lang = language
}

export default i18n
