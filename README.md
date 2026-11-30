# Dispensador IoT · Android y ESP32

Proyecto para Android Studio Panda 1. Abre esta carpeta, donde están settings.gradle.kts y gradlew. El teléfono controla el dispensador a través de EMQX y guarda el historial por usuario en Firebase. El modo evaluación usa un dispensador virtual y guarda el historial en Firebase. La simulación local también está disponible.

El sensor frontal detecta la llegada al plato y dispara una foto. En la pantalla Tolva, pulsa **Dispensar** para iniciar y **Detener** para cerrar. El segundo sensor mide el nivel de alimento.

1. [Preparar y presentar la app con Firebase](docs/EVALUACION.md).
2. [Configurar Android, Firebase, EMQX y MQTTX](docs/SOFTWARE.md).
3. [Programar las dos placas, cablear componente por componente y verificar el montaje](docs/HARDWARE.md).
4. [Firmware del controlador](firmware/Control/Control.ino) y [firmware de la cámara](firmware/Camara/Camara.ino).
5. [Auditoría técnica y verificaciones](docs/AUDITORIA.md).

Los módulos app, domain, data y hardware forman la aplicación. El directorio firmware contiene dos proyectos independientes de Arduino IDE. En mecanica están los STL seleccionados de torre, tolva, dosificador, comedero y alojamientos. Comprueba las medidas antes de imprimir. El montaje definitivo del MG996R requiere comprobar su fijación y recorrido con el disco real.

El repositorio contiene las plantillas de configuración. Cada integrante coloca su google-services.json en app/ y las credenciales locales en firmware/Control/secrets.h y firmware/Camara/secrets.h.
