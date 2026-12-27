cat <<'EOF' > alertas-pos-android/README.md

# Alertas POS (Android — Kotlin + Jetpack Compose)

Aplicación Android nativa separada de la PWA (`alertas-pago-pwa`) y del POS (`pos-tablet`), diseñada para recibir alertas de pagos digitales en tiempo real desde Supabase Realtime + caché local en Room + vinculación por cajero en DataStore + notificaciones nativas de alta prioridad, sin depender de Web Push de navegador ni de `PushManager`/FCM de Chrome.

## Contexto del backend existente (no romper)

- **Proyecto Supabase:** `https://mnsncsstrryozvgtjoll.supabase.co`
- **Tabla de alertas:** `public.pagos_digitales_alertas` (`id`, `evento_key` unique, `billetera`, `monto`, `remitente`, `texto_raw`, `creado_en`)
- **Tabla de usuarios:** `public.usuarios_pos` (`id`, `nombre`, `email`, `rol`, `activo`), filtrando cajeros con `rol = 'cajero'` y `activo = true`
- **Edge Function activa:** `bright-function` (valida `x-macro-secret`, deduplica por `evento_key` e inserta en `pagos_digitales_alertas`; MacroDroid envía los POST ahí)

## Requisitos previos (instalación limpia)

- **JDK:** 17 (Temurin JDK 17 recomendado)
- **Android Studio** con SDK Platform 35 (`compileSdk = 35`, `targetSdk = 35`, `minSdk = 26`) y Build-Tools compatibles
- **Gradle / AGP:** configurados en el proyecto (`gradle/libs.versions.toml`, AGP `8.7.3`, Kotlin `2.0.21`, KSP `2.0.21-1.0.28`)
- **Git** y acceso al repositorio en GitHub
- Credenciales del proyecto Supabase (`SUPABASE_URL` y `SUPABASE_ANON_KEY`)[cite: 1]

## 1. Clonar desde GitHub

```bash
git clone <URL_DEL_REPO_ALERTAS_POS_ANDROID>.git alertas-pos-android
cd alertas-pos-android
```
