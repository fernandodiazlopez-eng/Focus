# Focus para Android

Focus limita el scroll infinito en Instagram, TikTok y YouTube y conserva el acceso a mensajes y búsqueda en las pantallas compatibles. También permite bloquear apps completas y sitios web por temporizador, por horario semanal o con contraseña.

**Android · Anti-scroll en pruebas · Español e inglés**

La versión 0.1.39 añade sitios web al bloqueo por temporizador, horario o contraseña. La pantalla de Hábitos incluye las rachas de Focus activo, Buen horario y Dar una vuelta. La versión web comparte la interfaz. El bloqueo y la lectura de actividad del dispositivo requieren Android.

[Cómo funciona](#cómo-funciona) · [Compilar la APK](#compilar-la-apk-de-prueba) · [Reportar un fallo](https://github.com/fernandodiazlopez-eng/Focus/issues/new)

**English.** Focus is an Android screen-time tool with automatic feed limits, a no-scroll mode, per-app blocking and habit streaks. Feed detection is experimental and has been tested on a Pixel 8a. Testing on other Android devices is welcome.

## Cómo funciona

- **Hasta 30 minutos de scroll al día** permite dos bloques de 15 minutos con una pausa de dos horas entre ellos. El límite se reinicia a medianoche.
- **Sin scroll** bloquea los feeds compatibles desde el primer segundo.
- En ambos casos eliges si para desactivar Focus prefieres esperar 15 minutos o introducir un PIN.
- **Bloquear apps y webs** aplica la misma regla a las apps y los dominios que añadas. Puedes pegar un enlace completo o usar los dominios verificados que sugiere Android. Focus detecta el dominio y sus subdominios en la barra de direcciones de los navegadores compatibles, como Chrome. Las vistas integradas y los navegadores que no muestran el dominio a Accesibilidad pueden quedar fuera del bloqueo.
- **Hábitos** muestra tus rachas y te avisa si pierdes una. Tras dos días, Focus puede recordarte que la retomes si sigue pendiente. Los avisos requieren permiso de notificaciones.

El anti-scroll está en pruebas. Focus usa el servicio de Accesibilidad de Android, con autorización, para identificar la aplicación abierta y reconocer los controles de las pantallas compatibles. La detección puede variar según la versión de cada red y el dispositivo. La versión actual se ha probado en un Pixel 8a.

## Compilar la APK de prueba

Requisitos: Node.js 24, pnpm 11, JDK 21 y Android SDK con la plataforma Android 17 (API 37). Configura la ubicación del SDK en Android Studio o mediante la variable ANDROID_HOME.

```text
pnpm install --frozen-lockfile
pnpm run lint
pnpm run build
cd android
```

Desde la carpeta android, ejecuta `gradlew.bat :app:assembleDebug` en Windows o `./gradlew :app:assembleDebug` en macOS y Linux. La APK de prueba queda en `android/app/build/outputs/apk/debug/app-debug.apk`.

Para probar tu propia compilación en un móvil, puedes usar Android Studio o ADB con depuración USB autorizada. Al abrir Focus, sigue el aviso para activar su servicio de Accesibilidad. La APK de depuración sirve para pruebas. Para distribuir actualizaciones públicas, genera una APK de publicación con una clave de firma que puedas conservar.

## Colaborar

Las pruebas en otras marcas de Android y versiones de Instagram, TikTok y YouTube son bienvenidas. Si encuentras un fallo, indica el modelo, la versión de Android, la versión de la app afectada y los pasos para reproducirlo.
<img width="442" height="817" alt="image" src="https://github.com/user-attachments/assets/cec54c57-a32a-4629-a2f7-3ea63cf6fba5" />
<img width="457" height="812" alt="image" src="https://github.com/user-attachments/assets/8da9ec86-5c1d-4be8-92a9-e2f1e8b30584" />


