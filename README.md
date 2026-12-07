# H3 PEQ — 10-band Parametric EQ & Control for SoundPEATS H3

[Русский](#русский) | [English](#english)

---

## Русский

Android-приложение (Kotlin + Jetpack Compose) для прямой настройки 10-полосного параметрического эквалайзера и управления функциями наушников **SoundPEATS H3** (чип Qualcomm QCC3091) по Bluetooth Classic RFCOMM (SPP).

### Возможности

- **10-полосный параметрический эквалайзер (PEQ):** прямая запись фильтров в DSP наушников — произвольная частота (`Fc`), усиление (`±12 дБ`), добротность (`Q`) и общий предусилитель (`преамп, он же Master Gain`). Поддерживаются только пиковые фильтры (`PK`).
- **График АЧХ в реальном времени:** логарифмическая шкала (20 Гц – 20 кГц), суммарная кривая фильтров, отображение кривой с учётом преампа, расчёт пикового усиления и запаса до клиппинга.
- **Пресеты и Equalizer APO:** встроенные и пользовательские пресеты, импорт и экспорт конфигураций в формате Equalizer APO (в т.ч. можно копипастить экв в и из squig.link).
- **Управление устройством:** переключение режимов шумоподавления (`ANC` / `Прозрачность` / `Выкл`), отображение заряда левого/правого наушника и кейса, чтение версии прошивки.
- **Настройки и диагностика:** управление игровым режимом, блокировкой сенсоров, `LDAC`, `Multipoint`, `LE Audio`, а также встроенный журнал обмена командами.

### Технические детали

- Транспорт: Bluetooth Classic RFCOMM / SPP (`UUID 00001101-0000-1000-8000-00805F9B34FB`).
- Протокол эквалайзера: GAIA v4, `Vendor 0x001D`, команда `0E01`.
- Протокол управления: `Vendor 0x000A`, команды `0x03` / `0x83`.
- Поддержка других TWS-наушников на базе QCC3091 теоретически возможна, но не тестировалась. Собственно, работоспособность только на моих наушниках и тестировалась, работает. Но, как говорится, your mileage may vary.

### Работа со squig.link (получение RAW DSP и настройка EQ)

Поскольку замеры **SoundPEATS H3** на `squig.link` сняты в заводском профиле **SoundPEATS Classic**, а приложение **H3 PEQ** применяет фильтры поверх чистого **RAW DSP (DSP Flat)**, перед настройкой собственного эквалайзера нужно вычесть фильтры профиля `Classic`:

1. Откройте замер **SoundPEATS H3** на `squig.link`.
2. Перейдите во вкладку **Equalizer**, выберите модель H3 в списке **Choose EQ model** и импортируйте **инвертированные** фильтры профиля `Classic` (блок ниже).
3. Нажмите кнопку **Save EQ** — на графике появится новая кривая (например, `Soundpeats H3 EQ Saved 1`), соответствующая истинной АЧХ **RAW DSP (DSP Flat)**.
4. Очистите фильтры во вкладке **Equalizer** и выберите сохранённую кривую в выпадающем списке **Choose EQ model** (исходную кривую H3 можно скрыть или удалить с графика).
5. Настройте свой эквалайзер поверх сохранённой кривой `RAW DSP` вручную или через **AutoEQ**. Используйте **не более 10 полос** и **только пиковые фильтры (`PK`)** — полочные фильтры (`LSQ` / `HSQ`) не поддерживаются из-за ограничения DSP наушников.
6. Экспортируйте полученный пресет в формате Equalizer APO и импортируйте его в **H3 PEQ**.

**Инвертированный профиль `SoundPEATS Classic` (для импорта в `squig.link` → получение `RAW DSP`):**

```text
Filter 1: ON PK Fc 50 Hz Gain -5.0 dB Q 0.50
Filter 2: ON PK Fc 160 Hz Gain 5.0 dB Q 1.60
Filter 3: ON PK Fc 350 Hz Gain 0.5 dB Q 0.70
Filter 4: ON PK Fc 800 Hz Gain -0.5 dB Q 1.00
Filter 5: ON PK Fc 1600 Hz Gain -4.0 dB Q 1.00
Filter 6: ON PK Fc 2800 Hz Gain 3.0 dB Q 2.80
Filter 7: ON PK Fc 5000 Hz Gain -4.0 dB Q 2.00
Filter 8: ON PK Fc 8000 Hz Gain 5.0 dB Q 6.00
Filter 9: ON PK Fc 12000 Hz Gain -2.5 dB Q 1.00
Filter 10: ON PK Fc 17000 Hz Gain 1.0 dB Q 1.00
```

<details>
<summary>Исходные значения фильтров заводского профиля SoundPEATS Classic (для справки)</summary>

```text
Preamp: -5.0 dB
Filter 1: ON PK Fc 50 Hz Gain 5.0 dB Q 0.50
Filter 2: ON PK Fc 160 Hz Gain -5.0 dB Q 1.60
Filter 3: ON PK Fc 350 Hz Gain -0.5 dB Q 0.70
Filter 4: ON PK Fc 800 Hz Gain 0.5 dB Q 1.00
Filter 5: ON PK Fc 1600 Hz Gain 4.0 dB Q 1.00
Filter 6: ON PK Fc 2800 Hz Gain -3.0 dB Q 2.80
Filter 7: ON PK Fc 5000 Hz Gain 4.0 dB Q 2.00
Filter 8: ON PK Fc 8000 Hz Gain -5.0 dB Q 6.00
Filter 9: ON PK Fc 12000 Hz Gain 2.5 dB Q 1.00
Filter 10: ON PK Fc 17000 Hz Gain -1.0 dB Q 1.00
```

</details>

### Установка и использование

1. Скачайте последний `.apk` из раздела **Releases** и установите на Android-устройство.
2. Предварительно сопрягите SoundPEATS H3 с телефоном через системные настройки Bluetooth или через родное приложение от производителя.
3. Откройте H3-PEQ, выдайте разрешения на работу с Bluetooth-устройствами поблизости и выберите наушники SoundPEATS H3 из списка сопряжённых.

**Отпечаток сертификата подписи APK (SHA-256):**
`6adfceae7581fe65abb766be074115b6c1b62a1b23dcc9538284247b27bde2a8`

### Благодарности

Отдельное спасибо:
- разработчикам проекта **OpenPeats** за исследование и открытую документацию протокола управления наушниками SoundPEATS.
- Gemini (ИИ от Google) за помощь в разработке и настройке проекта.

### Отказ от ответственности

Это неофициальное стороннее приложение, никак не связанное с SoundPEATS. Все изменения настроек DSP и параметров наушников выполняются на ваш страх и риск.

---

## English

Android application (Kotlin + Jetpack Compose) for direct 10-band Parametric EQ configuration and device control for **SoundPEATS H3** earbuds (Qualcomm QCC3091 DSP) over Bluetooth Classic RFCOMM (SPP).

### Features

- **10-Band Parametric EQ (PEQ):** writes filter parameters directly to the QCC3091 DSP — custom center frequency (`Fc`), gain (`±12 dB`), Q-factor (`Q`), and preamp (`Master Gain`). Only peaking filters (`PK`) are supported.
- **Real-Time Frequency Response Graph:** logarithmic scale (20 Hz – 20 kHz), combined EQ curve, dashed curve with `Master Gain` applied, peak boost calculation, and clipping headroom indicator.
- **Presets & Equalizer APO:** built-in and custom user presets with Equalizer APO format import/export (you can copy-paste to and from `squig.link`, using it's import/export EQ feature).
- **Interface:** English and Russian localization (follows system language).
- **Device Control:** ANC mode switching (`ANC` / `Transparency` / `Off`), battery levels (left, right, case), and firmware version readout.
- **Settings & Diagnostics:** toggles for Game Mode, Touch Lock, `LDAC`, `Multipoint`, `LE Audio`, and a built-in command log.

### Technical Notes

- Transport: Bluetooth Classic RFCOMM / SPP (`UUID 00001101-0000-1000-8000-00805F9B34FB`).
- EQ protocol: GAIA v4, `Vendor 0x001D`, command `0E01`.
- Control protocol: `Vendor 0x000A`, commands `0x03` / `0x83`.
- Other QCC3091-based TWS earbuds may be partially compatible, though none, except my own, have been tested.

### squig.link Workflow (Deriving RAW DSP & Tuning EQ)

Because most **SoundPEATS H3** measurements on `squig.link` are captured using the stock **SoundPEATS Classic** profile, whereas **H3 PEQ** writes filters on top of **RAW DSP (DSP Flat)**, you need to subtract the `Classic` EQ before designing your own preset:

1. Open a **SoundPEATS H3** measurement on `squig.link`.
2. Switch to the **Equalizer** tab, select the H3 in the **Choose EQ model** dropdown, and import the **inverted** `SoundPEATS Classic` filters below.
3. Click **Save EQ** — this saves a new curve (e.g., `Soundpeats H3 EQ Saved 1`), which represents the true **RAW DSP (DSP Flat)** frequency response.
4. Clear the filters in the **Equalizer** tab and select your newly saved curve in the **Choose EQ model** dropdown (you can hide or remove the original H3 curve).
5. Tune your custom EQ on top of this saved `RAW DSP` curve manually or via **AutoEQ**. Use **up to 10 bands** and **peaking (`PK`) filters only** — shelf filters (`LSQ` / `HSQ`) are not supported due to DSP limitation.
6. Export the resulting profile in Equalizer APO format and import it into **H3 PEQ**.

**Inverted `SoundPEATS Classic` profile (import into `squig.link` to derive `RAW DSP`):**

```text
Filter 1: ON PK Fc 50 Hz Gain -5.0 dB Q 0.50
Filter 2: ON PK Fc 160 Hz Gain 5.0 dB Q 1.60
Filter 3: ON PK Fc 350 Hz Gain 0.5 dB Q 0.70
Filter 4: ON PK Fc 800 Hz Gain -0.5 dB Q 1.00
Filter 5: ON PK Fc 1600 Hz Gain -4.0 dB Q 1.00
Filter 6: ON PK Fc 2800 Hz Gain 3.0 dB Q 2.80
Filter 7: ON PK Fc 5000 Hz Gain -4.0 dB Q 2.00
Filter 8: ON PK Fc 8000 Hz Gain 5.0 dB Q 6.00
Filter 9: ON PK Fc 12000 Hz Gain -2.5 dB Q 1.00
Filter 10: ON PK Fc 17000 Hz Gain 1.0 dB Q 1.00
```

<details>
<summary>Original stock SoundPEATS Classic filter values (for reference)</summary>

```text
Preamp: -5.0 dB
Filter 1: ON PK Fc 50 Hz Gain 5.0 dB Q 0.50
Filter 2: ON PK Fc 160 Hz Gain -5.0 dB Q 1.60
Filter 3: ON PK Fc 350 Hz Gain -0.5 dB Q 0.70
Filter 4: ON PK Fc 800 Hz Gain 0.5 dB Q 1.00
Filter 5: ON PK Fc 1600 Hz Gain 4.0 dB Q 1.00
Filter 6: ON PK Fc 2800 Hz Gain -3.0 dB Q 2.80
Filter 7: ON PK Fc 5000 Hz Gain 4.0 dB Q 2.00
Filter 8: ON PK Fc 8000 Hz Gain -5.0 dB Q 6.00
Filter 9: ON PK Fc 12000 Hz Gain 2.5 dB Q 1.00
Filter 10: ON PK Fc 17000 Hz Gain -1.0 dB Q 1.00
```

</details>

### Installation & Usage

1. Download the latest `.apk` from the **Releases** section and install it on your device (**Android 8.0+**).
2. Pair your SoundPEATS H3 with your phone via Android Bluetooth settings or the official app.
3. Open H3 PEQ, grant the **Nearby devices** (Bluetooth) permission, and select SoundPEATS H3 from the list of paired devices.

**APK Signing Certificate (SHA-256):**
`6adfceae7581fe65abb766be074115b6c1b62a1b23dcc9538284247b27bde2a8`

### Kudos:
- to the **OpenPeats** developers for reverse-engineering and documenting the SoundPEATS control protocol.
- to Gemini (Google AI) for assistance with development and project setup.

### Disclaimer

This is an unofficial third-party app not affiliated with SoundPEATS. Any changes to DSP parameters and device settings are made at your own risk.
