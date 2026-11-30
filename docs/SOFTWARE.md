# Configuración de la app y la red

## Android Studio Panda 1 (2025.3.1)

1. Clona la rama `codex/evaluacion-app-firebase` y elige **File → Open** sobre la carpeta que contiene `settings.gradle.kts`. En **Settings → Build, Execution, Deployment → Build Tools → Gradle**, selecciona el **Gradle Wrapper** y el **JBR 21** incluido en Panda 1 como Gradle JDK. En **Tools → SDK Manager**, instala **Android SDK Platform 35**, **Android SDK Build-Tools 34.0.0** y **Android SDK Platform-Tools**. Ejecuta **File → Sync Project with Gradle Files**, elige **Marea** en la barra superior y pulsa **Run** con un emulador o teléfono Android 8.0 (API 26) o posterior. El proyecto usa AGP 8.7.3 y Gradle 8.9, compatibles con Panda 1.
2. Para el equipo real, usa el proyecto Firebase existente. En Project settings → General → Your apps selecciona la app Android con applicationId cl.marea.app. Descarga google-services.json y colócalo junto a app/build.gradle.kts. Sincroniza y vuelve a instalar la app en el teléfono.
3. En Firebase Console comprueba Authentication → Sign-in method → Email/Password y la base Firestore (default). Las reglas móviles están en firestore.rules. Si las reglas ya están desplegadas, verifica su contenido antes de cambiar nada. En el teléfono inicia sesión con el usuario del dispensador.
4. Para la evaluación de la app con Firebase, sigue [la guía de evaluación](EVALUACION.md). Para una prueba física, activa **Usar equipo físico** antes de iniciar sesión y abre Ajustes.

## EMQX Cloud y MQTTX

Usa el despliegue existente dispensador-instituto. En Deployment Overview copia Address y descarga CA Certificate. El firmware configura el puerto 8883 y valida TLS. Usa el mismo identificador de equipo en las placas y en la app.

| Cliente | Publica | Recibe |
|---|---|---|
| App Android | cmd | state, ack, jpeg |
| ESP32 principal | state, ack, camera/request | cmd |
| ESP32-CAM | jpeg | camera/request |
| MQTTX para observar | — | state, ack; jpeg si se concede |

Anteponer dispensador/equipo01/ a cada sufijo de la tabla. En Access Control → Authentication verifica las cuentas y en Authorization sus permisos. Configura denegación por defecto y bloquea publicaciones retenidas en cmd. Usa una contraseña privada por cliente. Si una contraseña ya fue compartida en una captura o chat, cámbiala antes de grabarla.

1. Activa los datos móviles y la zona Wi-Fi del celular en 2,4 GHz y WPA2 Personal. Anota el SSID exacto y la clave de esa red. El firmware necesita acceso a DNS, NTP y al broker por internet.
2. En MQTTX crea o abre la conexión TLS con Address, puerto 8883, usuario observador y validación del certificado activa. Usa un Client ID exclusivo. Suscríbete a dispensador/equipo01/state y dispensador/equipo01/ack con QoS 0.
3. En Ajustes de Android introduce Address sin protocolo ni puerto, equipo01 y la cuenta MQTT de la app. Pulsa Conectar equipo. Enciende el controlador y comprueba la aparición de lecturas nuevas.
4. Abre Cámara y acerca un blanco al sensor del plato. Al detectar una entrada, el ESP32 solicita una foto por camera/request y la cámara entrega un JPEG. La app conectada muestra la última imagen y permite guardarla. El broker transmite las fotos durante la sesión; las fotos de visitas anteriores no se descargan al reconectar.
5. En Tolva pulsa Dispensar. El botón pasa a Detener. Púlsalo mientras el equipo dispensa y observa que el servo cierra y no inicia otro ciclo. Abre Historial y compara el ID seleccionable con el campo id del ack y con el documento users/{uid}/feedings/{id} en Firestore. El botón funciona con o sin presencia en el plato.
6. Para actualizar un montaje existente instala la app nueva y graba ambos sketches. En Firestore Database → Rules publica las reglas actualizadas de firestore.rules en el proyecto del dispensador. Admiten Detenido y cero ciclos para pedidos rechazados o sin confirmación, y conservan la lectura del historial antiguo. Las credenciales, los pines y el puerto del broker siguen vigentes.

### Protocolo manual

Todos los tópicos llevan el prefijo dispensador/equipo01/. En cmd la app envía action=start, id y el nonce reciente; el segundo toque envía action=stop. Publica comandos sin retención. state incluye active y present. Al finalizar, ack incluye el id de inicio, ok y cycles (aperturas iniciadas, incluida una apertura interrumpida). El controlador conserva la cuota diaria al reiniciar. Si el teléfono pierde conexión, el límite autónomo de tres aperturas por activación sigue vigente. Un pedido sin ACK se registra después de 16 segundos como Sin confirmación. La app envía la orden una sola vez. Durante el pedido, la app indica la operación en curso y registra Pendiente en el historial físico. Al terminar, actualiza el documento con el ID original del pedido.

### EMQX local y perfil de MQTTX

Este laboratorio permite verificar TLS, cuentas y permisos con MQTTX aunque falte acceso a EMQX Cloud. Necesitas Docker y OpenSSL.

```bash
bash infra/emqx/start-lab.sh
```

En MQTTX crea una conexión con estos valores:

| Campo | Valor |
|---|---|
| Nombre | Marea laboratorio |
| Protocolo | mqtts |
| Host y puerto | localhost, 8883 |
| MQTT | 3.1.1 o 5.0 |
| Username | marea-observer |
| Password | Valor de marea-observer en `infra/emqx/local/users.csv` |
| SSL/TLS | Validación de certificado activa |
| CA | `infra/emqx/local/server.pem` |

Usa ID de cliente único y suscríbete a `dispensador/equipo01/state` y `dispensador/equipo01/ack`. Para generar telemetría de prueba, abre otra conexión con la cuenta `marea-control` y publica en `dispensador/equipo01/state` este ejemplo con **Retain desactivado**:

```json
{"level":78,"cm":24,"nonce":"lab","active":false,"present":true}
```

El observador debe recibir el estado. Publicar en `cmd` desde el observador debe ser rechazado. Para el broker de nube usa el host y CA de tu despliegue, más tus cuentas existentes. El perfil local publica el puerto solo en el computador y usa un certificado para localhost. El modo físico de Android espera un host accesible por el teléfono con certificado que Android pueda validar.

Cierra el laboratorio con `docker stop marea-emqx-lab`. El siguiente inicio reutiliza el certificado y las cuentas locales. Estos archivos quedan fuera de Git.
