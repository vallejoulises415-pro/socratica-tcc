# Socrática TCC

Aplicación Android de diálogo socrático para reestructuración cognitivo-conductual en 4 debates, con registro de acción concreta y diván alternativo de Sigmund Freud con relevo a terapeuta TCC de autocontrol e impulsos.

## Qué hace

- **Debate socrático en 4 pasos**: la app guía el cuestionamiento de un pensamiento automático hasta formular una acción concreta.
- **Personas**: diálogo con el avatar socrático, con Elena y con el diván de Freud, con relevo a un terapeuta TCC enfocado en autocontrol e impulsos.
- **Historial**: registro de sesiones y acciones para dar seguimiento.
- **IA clínica**: respuestas generadas con Gemini (`gemini-3.8-flash` con respaldo `gemini-3.5-flash-lite`), usando una API key gratuita de Google AI Studio guardada en local (sin bloqueo de Firebase App Check) o, de forma opcional, Firebase AI Logic con App Check.
- **Módulo privado de autocontrol e impulsos sexuales (v1.6)**: 100 % local en el dispositivo (sin subida a Firebase), con modo discreto y bloqueo por PIN opcional. Incluye identificación de raíces (tensión, presión, necesidad no expresada, preocupación), reestructuración TCC offline (con profundización opcional de Gemini), 3 vías adaptativas (sustitución, postergación con respiración y grounding 5–4–3–2–1, y sublimación), economía de fichas con calendario y recompensas, y registro de pensamientos automáticos en 10 campos.
- **Cuenta y datos**: acceso local inmediato por nickname (guardado privado en el dispositivo) u opcionalmente autenticación con Google y respaldo en Cloud Firestore.

## Tecnología

- Kotlin + Jetpack Compose (Material 3)
- Gemini Developer API v1beta (modo directo local con API key del usuario) + Firebase (opcional): Authentication, Cloud Firestore, AI Logic, App Check
- minSdk 24 · targetSdk 37 · versionName 1.6

## Compilar

Cada push a `main` compila automáticamente el APK de depuración con GitHub Actions (pestaña **Actions** → artefacto `socratica-tcc-debug`).

Para compilar localmente:

1. Abre el proyecto en [Android Studio](https://developer.android.com/studio).
2. Deja que sincronice Gradle (Gradle 9.3.1, AGP 9.1.1).
3. Ejecuta la app en un emulador o dispositivo.

La configuración de Firebase vive en `app/google-services.json`. La firma de depuración usa `debug.keystore` en la raíz (no se versiona; en CI se genera al compilar). La firma de release lee `KEYSTORE_PATH`, `STORE_PASSWORD` y `KEY_PASSWORD` de variables de entorno.

## Imágenes y fuentes

Las imágenes (drawable, mipmaps) y las fuentes viajan codificadas en base64 dentro de `assets-base64/`, en la misma ruta que su destino con extensión `.b64`. La compilación automática las restaura antes de compilar. Si compilas localmente y te faltan, decodifícalas con `base64 -d` a su ruta original, o sube los archivos originales a su carpeta y borra su `.b64`.

## Origen

Proyecto creado en [AI Studio](https://ai.studio/apps/15b20363-5b97-4b98-aeb5-59bb8dd0043f) y versionado aquí para mantenerlo actualizable.
