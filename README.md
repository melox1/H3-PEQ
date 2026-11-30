# H3 PEQ — 10-band Parametric EQ for SoundPEATS H3

Нативное Android-приложение (Kotlin + Jetpack Compose) для прямой записи 10-полосного параметрического эквалайзера (произвольные `Fc`, `Gain ±12 дБ`, `Q`, `Master Gain`) в DSP QCC3091 наушников SoundPEATS H3 по Bluetooth Classic RFCOMM (протокол GAIA v4, Vendor `0x001D`, команда `0E01`).

## Сборка APK без Android Studio (через GitHub Actions)

1. Создайте пустой репозиторий на GitHub (можно приватный).
2. Загрузите содержимое архива в корень репозитория (включая скрытую папку `.github/workflows/build.yml`).
3. Откройте вкладку **Actions** — сборка запустится автоматически, прогонит unit-тесты протокола и через ~2 минуты соберёт APK.
4. Откройте завершённый запуск → блок **Artifacts** → скачайте **`H3-PEQ-debug-apk`**, распакуйте `app-debug.apk` и установите на смартфон.
