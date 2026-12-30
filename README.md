# RezkaFlow

Быстрый современный Android-клиент для HDRezka, написанный с нуля на **Kotlin**, **Jetpack Compose (Material 3)**, **AndroidX Media3 (ExoPlayer)**, **OkHttp/Jsoup**, **Room** и **WorkManager**.

*A fast, modern Android client for HDRezka built from scratch with Kotlin, Jetpack Compose (Material 3), AndroidX Media3 (ExoPlayer), OkHttp/Jsoup, Room, and WorkManager.*

## Возможности / Features

- **Cinematic Dark Material 3 UI** для телефонов и планшетов (`NavigationBar` / `NavigationRail`, адаптивная сетка 3/4/5 колонок, Shimmer-скелетоны, `PullToRefreshBox`, Edge-to-Edge).
- **Быстрый каталог и поиск** — фильтры по типу, сортировке и жанрам, «Продолжить просмотр», подсказки с debounce 350 мс и история запросов.
- **Единый нативный плеер (Media3 ExoPlayer)** — MP4, HLS (`.m3u8`), локальные офлайн-файлы, WebVTT/SRT субтитры, PiP, жесты (яркость, громкость, двойной тап ±10с, удержание 2×), выбор озвучки/качества/субтитров/скорости, автопереход к следующей серии и сохранение позиции.
- **Надёжные загрузки (Android 7–15)** — Scoped Storage (`MediaStore.Downloads` на API 29+, без блокирующего запроса `WRITE_EXTERNAL_STORAGE`), HTTP Range докачка, 1–4 потока, экспоненциальные повторы, загрузка HLS `.m3u8`, субтитры `.vtt`, пакетное скачивание всего сезона и передача прямой ссылки во внешние менеджеры (1DM/ADM).
- **Зеркала и сеть** — единый HTTP/2 `OkHttpClient` с кэшем 25 МБ, проверка доступности и задержки зеркал без перезапуска приложения, стандартный TLS, LRU-кэш страниц и устойчивый декодер потоков.
- **Библиотека** — локальная история просмотра (работает офлайн), «Смотрю позже», «Закладки» и «Обновления сериалов».

## Требования и стек / Tech Stack

- `minSdk = 24` (Android 7.0), `targetSdk = 35` (Android 15), `compileSdk = 35`
- Gradle `8.8`, AGP `8.6.1`, Kotlin `2.0.21`, KSP `2.0.21-1.0.27`
- Jetpack Compose BOM `2024.10.01`, Navigation Compose `2.8.3`, Lifecycle `2.8.7`
- Media3 `1.4.1`, OkHttp `4.12.0`, Jsoup `1.18.1`, Coil `2.7.0`, Room `2.6.1`, WorkManager `2.9.1`, DataStore `1.1.1`

## Сборка / Build

Требуются JDK 17, Gradle 8.8 и Android SDK (platform 35).

```bash
# Запустить юнит-тесты
gradle testDebugUnitTest --stacktrace

# Собрать релизный APK (с R8 минификацией)
gradle assembleRelease --stacktrace
```

Готовый APK появится по пути: `app/build/outputs/apk/release/app-release.apk`.

Релизные сборки автоматически создаются и публикуются в GitHub Releases через workflow [`.github/workflows/release.yml`](.github/workflows/release.yml) при пуше тега `v*` или ручном запуске (`workflow_dispatch`).

> **Примечание о подписи:** релизный билд по умолчанию подписывается debug-ключом для удобной прямой установки. Для публикации в магазинах или долгосрочных обновлений настройте собственный release keystore.
