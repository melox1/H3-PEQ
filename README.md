# H3 PEQ — 10-band Parametric EQ & Control for SoundPEATS H3

[Русский](#русский) | [English](#english)

---

## Русский

Android-приложение (Kotlin + Jetpack Compose) для прямой настройки 10-полосного параметрического эквалайзера и управления функциями наушников **SoundPEATS H3** (чип Qualcomm QCC3091) по Bluetooth Classic RFCOMM (SPP). Делали с Gemini. Ну как делали... Gemini делала, а я просто рядом стоял.

### Возможности

- **10-полосный параметрический эквалайзер (PEQ):** прямая запись фильтров в DSP наушников — произвольная частота (`Fc`), усиление (`±12 дБ`), добротность (`Q`) и общий предусилитель (`преамп, он же Master Gain`). Поддерживаются только пиковые фильтры (`PK`); полочные фильтры (`LSQ` / `HSQ`) не поддерживаются (ограничение DSP наушников).
- **График АЧХ в реальном времени:** логарифмическая шкала (20 Гц – 20 кГц), суммарная кривая фильтров, отображение кривой с учётом преампа, расчёт пикового усиления и запаса до клиппинга.
- **Пресеты и Equalizer APO:** встроенные и пользовательские пресеты, импорт и экспорт конфигураций в формате Equalizer APO (в т.ч. можно копипастить экв в и из squig.link).
- **Управление устройством:** переключение режимов шумоподавления (`ANC` / `Прозрачность` / `Выкл`), отображение заряда левого/правого наушника и кейса, чтение версии прошивки.
- **Настройки и диагностика:** управление игровым режимом, блокировкой сенсоров, `LDAC`, `Multipoint`, `LE Audio`, а также встроенный журнал обмена командами.

### Технические детали

- **Базовая кривая DSP:** все профили применяются к «DSP Flat» (все фильтры в `0 дБ`). Он не совпадает с заводским профилем `SoundPEATS Classic`, на котором сделана большая часть замеров на `squig.link` — фактически DSP Flat представляет собой `Classic` с вычтенными из него встроенными фильтрами.
- Транспорт: Bluetooth Classic RFCOMM / SPP (`UUID 00001101-0000-1000-8000-00805F9B34FB`).
- Протокол эквалайзера: GAIA v4, `Vendor 0x001D`, команда `0E01`.
- Протокол управления: `Vendor 0x000A`, команды `0x03` / `0x83`.
- Поддержка других TWS-наушников на базе QCC3091 теоретически возможна, но не тестировалась. Собственно, работоспособность только на моих наушниках и тестировалась, работает. Но, как говорится, your mileage may vary.

### Установка и использование

1. Скачайте последний `.apk` из раздела **Releases** и установите на Android-устройство.
2. Предварительно сопрягите SoundPEATS H3 с телефоном через системные настройки Bluetooth или через родное приложение от производителя. 
3. Откройте H3-PEQ, выдайте разрешения на работу с Bluetooth-устройствами поблизости и выберите наушники SoundPEATS H3 из списка сопряжённых.

**Отпечаток сертификата подписи APK (SHA-256):**
`6adfceae7581fe65abb766be074115b6c1b62a1b23dcc9538284247b27bde2a8`

### Благодарности

Отдельное спасибо разработчикам проекта **OpenPeats** за исследование и открытую документацию протокола управления наушниками SoundPEATS.

### Отказ от ответственности

Неофициальное стороннее приложение, не связанное с SoundPEATS. Все изменения настроек DSP и параметров наушников выполняются на ваш страх и риск.

---

## English

A native Android application (Kotlin + Jetpack Compose) for direct 10-band Parametric EQ configuration and device control for **SoundPEATS H3** earbuds (Qualcomm QCC3091 DSP) over Bluetooth Classic RFCOMM (SPP). Made by Gemini (with my humble guidance).

### Features

- **10-Band Parametric EQ (PEQ):** writes filter parameters directly to the QCC3091 DSP — custom center frequency (`Fc`), gain (`±12 dB`), Q-factor (`Q`), and preamp (`Master Gain`). Only peaking filters (`PK`) are supported; shelf filters (`LSQ` / `HSQ`) are not supported (H3's DSP limitation).
- **Real-Time Frequency Response Graph:** logarithmic scale (20 Hz – 20 kHz), combined EQ curve, dashed curve with `Master Gain` applied, peak boost calculation, and clipping headroom indicator.
- **Presets & Equalizer APO:** built-in and custom user presets with Equalizer APO format import/export (including direct copy-paste to and from `squig.link`).
- **Interface:** English and Russian localization (follows system language).
- **Device Control:** ANC mode switching (`ANC` / `Transparency` / `Off`), battery levels (left, right, case), and firmware version readout.
- **Settings & Diagnostics:** toggles for Game Mode, Touch Lock, `LDAC`, `Multipoint`, `LE Audio`, and a built-in command log.

### Technical Notes

- **DSP Baseline Curve:** all presets are applied on top of "DSP Flat" (all filters at `0 dB`). This does not match the stock `SoundPEATS Classic` profile used in most `squig.link` measurements — effectively, DSP Flat is the `Classic` profile with its built-in filters subtracted.
- Transport: Bluetooth Classic RFCOMM / SPP (`UUID 00001101-0000-1000-8000-00805F9B34FB`).
- EQ protocol: GAIA v4, `Vendor 0x001D`, command `0E01`.
- Control protocol: `Vendor 0x000A`, commands `0x03` / `0x83`.
- Other QCC3091-based TWS earbuds may be partially compatible, though none, except my own, have been tested.

### Installation & Usage

1. Download the latest `.apk` from the **Releases** section and install it on your device (**Android 8.0+**).
2. Pair your SoundPEATS H3 with your phone via Android Bluetooth settings or the official app.
3. Open H3 PEQ, grant the **Nearby devices** (Bluetooth) permission, and select SoundPEATS H3 from the list of paired devices.

**APK Signing Certificate (SHA-256):**
`6adfceae7581fe65abb766be074115b6c1b62a1b23dcc9538284247b27bde2a8`

### Acknowledgements

Kudos to the **OpenPeats** developers for reverse-engineering and documenting the SoundPEATS control protocol.

### Disclaimer

This is an unofficial third-party app not affiliated with SoundPEATS. Any changes to DSP parameters and device settings are made at your own risk.
