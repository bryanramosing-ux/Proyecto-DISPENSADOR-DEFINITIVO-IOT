# Auditoría técnica del dispensador IoT

**Base revisada** `main`, commit `58bc049`. **Rama de entrega** `codex/evaluacion-app-firebase`. La revisión cubre los módulos Android, los dos sketches con sus cabeceras, configuración y reglas, pruebas, documentación y las 18 mallas STL. La prioridad de esta rama es la evaluación de la app Android.

## Mapa del sistema

| Componente | Responsabilidad |
|---|---|
| `app` | Interfaz Compose, autenticación, elección de modo, seguimiento del pedido y presentación de fotos e historial |
| `domain` | Contrato de telemetría, pedidos e historial mediante `Device`, `Signal` y `Journal` |
| `data` | Firebase Auth, Firestore por usuario y almacenamiento local para la simulación sin cuenta |
| `hardware` | Cliente MQTT Paho y simulador local |
| `firmware/Control` | Sensores, servo, validez del nonce, cupo diario y confirmación de la orden |
| `firmware/Camara` | Captura de JPEG por solicitud y publicación MQTT |
| `infra/emqx` | Configuración reproducible de EMQX para comprobar TLS y permisos desde MQTTX |
| `mecanica` | Mallas binarias STL para imprimir el prototipo |

## Hallazgos de prioridad alta

| Hallazgo | Consecuencia | Resolución o criterio de cierre |
|---|---|---|
| La simulación anterior solo guardaba datos en las preferencias de Android. | Una demostración sin placas no podía acreditar una escritura en Firestore. | La evaluación autentica con Firebase y usa `evaluationFeedings`, mientras presenta un dispensador virtual. Tras completar el ciclo debe aparecer **Firestore · sincronizado** y el documento en la consola. |
| El repositorio excluye deliberadamente `app/google-services.json`. | Una compilación del repositorio sin configuración puede abrir la simulación local, pero su inicio de sesión de nube queda sin proyecto. | Añadir localmente el archivo de la app `cl.marea.app`, habilitar correo/contraseña y publicar el bloque de reglas de evaluación en la base `(default)`. La rama incluye un perfil de emulador para pruebas. |
| Las reglas originales solo autorizaban `feedings`. | El historial nuevo devolvería un error de permisos aunque Authentication funcione. | Se añadió autorización basada en el UID para leer y crear resultados de evaluación válidos. El emulador comprobó acceso del propietario, denegación a terceros y compatibilidad con filas físicas anteriores. |
| La actualización de Firestore podía aparecer en pantalla antes de ser confirmada. | Una fila local podía confundirse con persistencia en el servidor. | Se observan los metadatos de Firestore y se distinguen caché, escrituras pendientes, sincronización y error. |
| Firebase Auth y EMQX autorizan de forma independiente. | Cualquier usuario que tenga la cuenta MQTT del equipo puede actuar según esa cuenta, al margen de su UID de Firebase. | Proteger las credenciales y aplicar permisos de MQTT exactos por rol. El laboratorio valida denegación por defecto. Queda pendiente verificar los permisos del despliegue Cloud existente. La vinculación de identidad entre ambas plataformas requeriría un backend o credenciales MQTT individuales. |
| Inicio y parada podían competir en el hilo de I/O en Android. | Al pulsar ambos con rapidez, la parada podía salir antes del inicio. | La app serializa publicaciones de comandos por cliente. Los comandos siguen usando QoS 0, sin retención ni reenvío automático. |
| El controlador consume `cmd` sin recibir del cliente PubSubClient el indicador de mensaje retenido. | La seguridad al reconectar depende de impedir publicaciones retenidas y mantener limpios esos tópicos en el broker. El inicio también exige un nonce reciente. | La ACL local rechaza publicaciones retenidas para ese rol. En EMQX Cloud, revisar que `cmd` tenga la misma política y comprobar la ausencia de retained messages en ese tópico. |

## Aplicación, almacenamiento y red

- **Pedido.** Android habilita Dispensar con telemetría reciente y nivel desde 4 %. Crea un UUID, envía `start` con el nonce recibido y correlaciona ese UUID con el ACK. La parada publica `stop`. Sin ACK a los 16 segundos registra **Sin confirmación**. El historial físico mantiene el documento pendiente del comportamiento anterior y lo actualiza con el mismo UUID. Cerrar el proceso en medio de una orden puede dejar un registro físico en **Pendiente**. No existe reconciliación posterior de ACK perdidos.
- **Seguimiento.** La pantalla distingue modo local, evaluación y equipo real. El simulador diferencia parada manual de finalización. En equipo real se conserva la compatibilidad con el ACK existente, que devuelve `ok` y ciclos, pero carece de motivo de cierre. La app muestra el ID físico seleccionable para cotejarlo con MQTTX y Firestore.
- **Telemetría.** Paho valida el hostname sobre TLS y se suscribe a `state`, `ack` y `jpeg`. La app avisa si el broker devuelve un rechazo de suscripción y descarta telemetría retenida o vencida. Tras una pérdida de conexión la app informa del fallo y requiere reconexión en Ajustes. El firmware tiene su propia reconexión y vuelve a suscribirse.
- **Fotografías.** Paho acota el tamaño del mensaje y el visor valida las dimensiones antes de decodificar. La foto más reciente queda en memoria y puede exportarse mediante el selector de archivos de Android. Las fotos son efímeras en el broker y no se escriben en Firestore. La validación de imagen real requiere una placa o una fuente MQTT autorizada.
- **Firestore.** La consulta usa `time` descendente y un máximo de 100 registros. Las reglas de esta rama limitan a tres ciclos por documento y acotan los estados permitidos. Se preservan las actualizaciones de registros físicos antiguos. En ambos modos los registros son escritos por el cliente y sirven como historial de uso. Para una bitácora que certifique la telemetría haría falta un escritor de confianza que verifique los ACK del equipo.
- **Credenciales.** Las rutas sensibles previstas por el proyecto están en `.gitignore`. En los nombres de archivo de las cuatro revisiones de la rama base solo aparecieron las plantillas de secretos. Los ejemplos de ambos sketches contienen valores de reemplazo. La auditoría del repositorio no da visibilidad sobre valores históricos en servicios externos.
- **Compilación.** Wrapper Gradle 8.9, AGP 8.7.3, Kotlin 2.0.21, SDK 35 y Android mínimo 26. El checksum del Wrapper coincide con el publicado por Gradle. La rama fija también el SHA-256 de la distribución. La configuración del emulador de Firebase solo afecta a APKs de depuración compilados con su propiedad explícita.

## Firmware y montaje

- **Controlador.** El controlador comprueba nivel antes de cada apertura, exige nonce reciente, limita a tres aperturas por pedido y doce por día UTC y guarda el contador en NVS antes de mover el servo. Aplica diez segundos de espera entre pedidos. El sensor frontal usa histéresis y rachas para solicitar una foto por visita. Al detectar pérdida de Wi‑Fi o MQTT durante un pedido intenta cerrar la compuerta. El tiempo real de cierre depende del lazo, las llamadas de red, los sensores y el servo.
- **Semántica del ACK.** Los ciclos cuentan aperturas iniciadas. Una apertura interrumpida puede contar y el mensaje no verifica gramos entregados. El cierre automático, la pérdida de conectividad y la orden manual comparten formato de confirmación. Se requiere una prueba física de recorrido, caída de alimento y comportamiento al perder red.
- **Cámara.** El código configura AI Thinker ESP32‑CAM con OV2640 y genera una imagen QVGA. Descarta un cuadro anterior y limita el JPEG publicado a 60.000 bytes. La captura requiere confirmar el modelo, la alimentación y el acceso al broker. Con QoS 0 puede perderse una solicitud o una foto transitoria.
- **Red de placas.** Ambos firmwares usan Wi‑Fi, hora NTP para TLS, CA del despliegue y credenciales de rol. Un fallo de NTP impide conectar. Revisar diagnósticos de conexión en el banco y probar reinicio del hotspot antes de validar un montaje.
- **Cableado.** El manual coincide con los GPIO del código. El montaje requiere comprobar modelo de placa y servo, tensión regulada, masa común, adaptación de ECHO a 3,3 V y fijación mecánica. La calibración de nivel y apertura necesita medición sobre la unidad.

## Mecánica

Se leyeron las 18 mallas binarias y se comprobó el tamaño de archivo frente a su conteo de triángulos. Una revisión de aristas con coordenadas redondeadas a cinco decimales detectó incidencias en cuatro piezas. Antes de imprimirlas, abrirlas en un laminador, inspeccionar la reparación propuesta y revisar encastres a escala 1:1.

| Pieza | Observación |
|---|---|
| `02_Cuerpo_Principal.stl` | 14 triángulos con vértices coincidentes a la tolerancia de la comprobación |
| `07_Tolva.stl` | 14 triángulos con vértices coincidentes a la tolerancia de la comprobación |
| `08a_Carcasa_Dosificador.stl` | 14 triángulos con vértices coincidentes a la tolerancia de la comprobación |
| `09_Conducto_Alimento.stl` | 12 aristas con un número de caras incidentes distinto de dos |

La base mide aproximadamente 190 × 190 unidades STL, el cuerpo tiene 226 de altura y el conducto ocupa unos 221 en su eje largo. Confirma que el laminador usa milímetros y comprueba la capacidad útil de tu impresora. La inspección de aristas no valida tolerancias, orientación de caras ni montaje.

## Verificación

| Prueba | Resultado |
|---|---|
| Android | Compilación de los APK de depuración estándar y para Firebase Emulator Suite con Gradle 8.9, JDK 21 y SDK 35. Android Lint sin errores. La ejecución de pantalla en un dispositivo queda pendiente. |
| Simulador Android | En la JVM, con reloj de prueba, se comprobó telemetría inicial, rechazo de nonce anterior, parada y final automático de tres ciclos. |
| Firebase Auth y reglas | Registro, login, escritura, lectura y consulta de evaluación con cuenta propietaria en Firebase Emulator Suite. Se probaron rechazos a cuentas ajenas, anónimas, escrituras fuera de rango y cambios a resultados ya creados. También se probó un registro físico anterior. |
| EMQX y MQTTX | EMQX 5.8.8 local con MQTTX CLI sobre TLS validado. Se observó `state`, una orden en `cmd` con cuenta app y el `ack` con el mismo ID. Se verificaron rechazos por contraseña incorrecta y por intento de publicar en `cmd` con la cuenta observadora. |
| Política del controlador | `g++ -std=c++17 -Wall -Wextra -Werror tests/policy.cpp`. Pasaron las aserciones de detección, rearme y límite de ciclos. |
| Hardware | Pendientes la compilación completa de los sketches con Arduino y las mediciones del montaje con las placas físicas. |
| Servicios de nube | Pendientes el acceso al proyecto Firebase de destino y la comprobación del despliegue EMQX Cloud existente. |

[Guía de evaluación con Firebase](EVALUACION.md) · [EMQX y MQTTX](SOFTWARE.md) · [Montaje físico](HARDWARE.md)
