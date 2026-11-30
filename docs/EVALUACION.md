# Evaluación de la app Android

## Firebase real

La app de evaluación simula el dispensador y usa **Firebase Authentication y Cloud Firestore reales** cuando se compila con la configuración de tu proyecto. El historial de la evaluación vive en `users/{uid}/evaluationFeedings/{id}`. El modo físico utiliza `users/{uid}/feedings/{id}`.

1. En Firebase Console abre **Configuración del proyecto → Tus apps**. Selecciona la app Android con paquete `cl.marea.app` o regístrala con ese paquete. Descarga `google-services.json` en `app/`.
2. En **Authentication → Sign-in method**, habilita **Email/Password**. Crea una cuenta de evaluación desde la consola o desde **Crear cuenta** en la app.
3. En **Firestore Database**, verifica que exista la base `(default)`. Revisa las reglas activas y conserva las reglas adicionales que pertenezcan a otras apps del proyecto. Incorpora el bloque de `evaluationFeedings` y sus funciones de [firestore.rules](../firestore.rules). Comprueba que ninguna regla comodín conceda acceso a historiales de otros usuarios. Si el proyecto es exclusivo del dispensador y las reglas coinciden con las del repositorio, publica el archivo completo desde la consola o con el CLI autenticado.

   ```bash
   firebase deploy --only firestore:rules --project ID_REAL_DEL_PROYECTO
   ```

4. Abre la raíz en **Android Studio Panda 1 (2025.3.1)** y sigue la [configuración del IDE](SOFTWARE.md#android-studio-panda-1-202531). Selecciona **Marea** y pulsa **Run** con el teléfono conectado. También puedes generar el APK de depuración con `./gradlew :app:assembleDebug`. En Windows usa `gradlew.bat :app:assembleDebug`. El archivo queda en `app/build/outputs/apk/debug/app-debug.apk`.
5. Deja apagado **Usar equipo físico** e inicia sesión. Verifica que aparezca **Firestore · sincronizado**. Si dice **datos en caché** o **cambios pendientes**, comprueba la conexión y espera confirmación del servidor. Un error de permisos al abrir Historial apunta a las reglas o al proyecto de Firebase configurado.

## Recorrido para mostrar

1. Inicia sesión, abre **Tolva** y muestra la telemetría virtual.
2. Pulsa **Dispensar** y deja terminar el ciclo. En aproximadamente nueve segundos el simulador finaliza y se muestra **Ciclo completado**. Cada apertura reduce el nivel virtual en cuatro puntos.
3. Abre **Historial** y espera **Firestore · sincronizado**. En Firebase Console, abre `users/{uid}/evaluationFeedings` y muestra el documento correspondiente con fecha, ciclos y resultado.
4. Si quieres mostrar **Detener**, espera diez segundos desde el pedido anterior, vuelve a pulsar **Dispensar** y detén durante la ejecución. El historial registra el resultado **Detenido**.
5. Cierra sesión y vuelve a entrar con la misma cuenta. El historial vuelve a cargarse desde Firestore. La pestaña **Cámara** muestra el estado de espera durante la evaluación. Para demostrar una foto nueva se necesita una cámara o un emisor MQTT compatible y el modo de equipo físico.

El límite del simulador es de tres aperturas por pedido y doce por día dentro de la sesión virtual. **Probar en simulación** abre el modo local, con historial guardado únicamente en el teléfono.

## Firebase Emulator Suite

Desde la raíz, con Firebase CLI, Node.js y Java:

```bash
firebase emulators:start --project demo-marea --only auth,firestore
```

Mantén el proceso abierto. Para un emulador Android usa `10.0.2.2` como dirección del computador:

```bash
./gradlew :app:installDebug -PmareaEmulatorHost=10.0.2.2
```

Para un teléfono con depuración USB, reenvía los puertos con ADB:

```bash
adb reverse tcp:9099 tcp:9099
adb reverse tcp:8080 tcp:8080
./gradlew :app:installDebug -PmareaEmulatorHost=127.0.0.1
```

Crea una cuenta de prueba y abre Historial cuando finalice el pedido. El indicador muestra **(emulador)** y el documento queda visible en [Emulator UI](http://localhost:4000). Usa datos de prueba en este entorno. El host del emulador se compila solo en variantes debug. Para volver al proyecto de Firebase, instala de nuevo la app compilada sin `-PmareaEmulatorHost`, con su `google-services.json`.

## Enlaces

- [Registrar una app Android en Firebase](https://firebase.google.com/docs/android/setup).
- [Configurar autenticación con correo y contraseña](https://firebase.google.com/docs/auth/android/password-auth).
- [Emulador de Firestore](https://firebase.google.com/docs/emulator-suite/connect_firestore).
