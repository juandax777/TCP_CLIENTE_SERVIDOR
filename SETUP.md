# Configuración y Ejecución del Proyecto TCP Cliente-Servidor

## Resumen del Proyecto

Este proyecto implementa una aplicación TCP cliente-servidor completa en Java con:

- **Servidor TCP**: Escucha en puerto 9090 y acepta múltiples clientes concurrentes
- **Clientes TCP**: Se conectan al servidor con soporte para reconexión automática
- **Políticas de Reinicio**: Reinicio automático del servidor con cooldown
- **Watchdog**: Monitoreo continuo del estado del servidor
- **Interfaz Gráfica**: Dos aplicaciones Swing independientes para visualización en tiempo real

## Estructura de Archivos

```
TCP_CLIENTE_SERVIDOR/
├── src/
│   ├── ServerMain.java              # Interfaz gráfica del servidor
│   ├── ClientMain.java              # Interfaz gráfica de clientes
│   ├── server/
│   │   ├── TCPServer.java           # Servidor TCP
│   │   ├── RestartPolicy.java       # Política de reinicio
│   │   └── ServerWatchdog.java      # Monitor del servidor
│   ├── client/
│   │   ├── TCPClient.java           # Cliente TCP
│   │   └── ReconnectionPolicy.java  # Política de reconexión
│   └── common/
│       ├── Config.java              # Constantes globales
│       └── Logger.java              # Utilidades de logging
├── compile.bat                       # Script para compilar
├── run_server.bat                    # Script para ejecutar servidor
├── run_client.bat                    # Script para ejecutar clientes
├── README.md                         # Documentación completa
└── SETUP.md                          # Este archivo
```

## Requisitos Previos

- **Java 11 o superior** instalado y en la variable PATH
- Terminal de comandos (cmd.exe o PowerShell)
- No requiere dependencias externas

## Paso 1: Verificar Instalación de Java

Abra una terminal y ejecute:

```bash
java -version
```

Debe mostrar la versión de Java instalada (11 o superior).

## Paso 2: Compilar el Proyecto

Desde la carpeta raíz del proyecto:

### Opción A: Usar el script batch

```bash
compile.bat
```

### Opción B: Compilar manualmente

```bash
javac -cp src src/common/*.java src/server/*.java src/client/*.java src/*.java
```

**Resultado esperado**: No debe mostrar errores. Se generarán archivos `.class` en los mismos directorios que los `.java`.

## Paso 3: Ejecutar la Aplicación

### Abra DOS terminales separadas

**Terminal 1 - Ejecutar el Servidor:**

```bash
run_server.bat
```

O manualmente:

```bash
java -cp src ServerMain
```

Esto abrirá una ventana titulada "TCP Server" con:
- Indicador de estado (rojo = apagado, verde = activo)
- Tabla de clientes conectados
- Log de eventos del servidor

**Terminal 2 - Ejecutar los Clientes:**

```bash
run_client.bat
```

O manualmente:

```bash
java -cp src ClientMain
```

Esto abrirá una ventana titulada "TCP Clients" con:
- Spinner para elegir número de clientes
- Tabla con estado de cada cliente
- Log de eventos de clientes

## Paso 4: Pruebas

### Escenario 1: Clientes sin Servidor Activo

1. **Sin cerrar ClientMain**, presione "Conectar Clientes"
2. Verá que los clientes pasan a estado "REINTENTANDO"
3. Después de 5 intentos (aproximadamente 5 segundos), pasarán a "TIMEOUT"
4. El log mostrará: "Timeout alcanzado, cliente abandonando"

### Escenario 2: Servidor sin Reinicio Automático

1. En **ServerMain**: Asegúrese que "Auto Restart" esté DESMARCADO
2. Presione "Iniciar Servidor" (indicador → verde)
3. En **ClientMain**: Presione "Conectar Clientes"
4. Los clientes aparecerán en estado "CONECTADO"
5. En **ServerMain**: Presione "Apagar Servidor" (indicador → rojo)
6. Los clientes pasarán a "REINTENTANDO" → "TIMEOUT"
7. El servidor **NO se reinicia** automáticamente

### Escenario 3: Servidor con Reinicio Automático

1. En **ServerMain**: Marque "Auto Restart"
2. Presione "Iniciar Servidor"
3. En **ClientMain**: Presione "Conectar Clientes" (estado = "CONECTADO")
4. En **ServerMain**: Presione "Apagar Servidor"
5. Observar:
   - Log del servidor muestra intento de reinicio
   - Contador "Reinicios: 1 / 3" se actualiza
   - Indicador vuelve a verde
   - Clientes pasan de "REINTENTANDO" → "CONECTADO"

## Configuración

Editar `src/common/Config.java` para personalizar:

```java
public static final String HOST = "localhost";        // Host del servidor
public static final int PORT = 9090;                  // Puerto del servidor
public static final int MAX_RETRIES = 5;              // Máximo de reintentos del cliente
public static final long RETRY_INTERVAL_MS = 1000;    // Intervalo entre reintentos (ms)
public static final long TIMEOUT_MS = 10000;          // Timeout total (ms)
public static final int MAX_SERVER_RESTARTS = 3;      // Máximo de reinicios del servidor
public static final long RESTART_COOLDOWN_MS = 2000;  // Cooldown entre reinicios (ms)
```

## Características Detalladas

### Servidor (TCPServer.java)

- **Puerto**: 9090 (configurable en Config.java)
- **ThreadPool**: 10 hilos para conexiones concurrentes
- **Protocolo**: 
  - Bienvenida: "Welcome [ClientID]"
  - Respuesta: "ACK: [mensaje]"
- **Logging**: Todos los eventos con timestamp

### Clientes (TCPClient.java)

- **Conexión**: Automática al iniciar
- **Ping**: Cada 2 segundos
- **Reconexión**: Automática al perder conexión
- **Máximo reintentos**: 5 con intervalo de 1s
- **Timeout**: 10 segundos

### Políticas

**RestartPolicy**:
- Máximo de reinicios: 3
- Cooldown entre reinicios: 2 segundos
- Configurable: Auto Restart On/Off

**ReconnectionPolicy**:
- Máximo de reintentos: 5
- Intervalo de reintento: 1 segundo
- Timeout total: 10 segundos

### Interfaz Gráfica

**Actualización en Tiempo Real**:
- Todos los eventos se muestran con timestamp
- Uso de SwingUtilities.invokeLater para thread-safety
- Color coding para estados (verde, amarillo, rojo, gris)

**Logging**:
- Prefijos: [SERVER], [CLIENT-n], [WATCHDOG]
- Timestamp: HH:mm:ss
- Eventos: conexión, desconexión, reinicio, error

## Solución de Problemas

### Error "java: Command not found"

Java no está instalado o no está en PATH. Descargue Java 11+ de oracle.com.

### Los clientes no se conectan

1. Verificar que ServerMain esté iniciado (indicador verde)
2. Verificar que Puerto = 9090 en ambas aplicaciones
3. Revisar el log del cliente para mensajes de error

### El servidor no se reinicia automáticamente

1. Verificar que "Auto Restart" esté MARCADO
2. Verificar que no se alcanzó el máximo de reinicios (3/3)
3. Revisar el log del servidor para mensajes del Watchdog

### La GUI se congela

- Unlikely: Usa SwingUtilities.invokeLater para todas las actualizaciones
- Si ocurre: Ver la consola para excepciones no capturadas

### Puerto ya en uso

Si el puerto 9090 está ocupado:
1. Editar `src/common/Config.java`
2. Cambiar `PORT` a otro número (ej: 9091)
3. Recompilar

## Detalle Técnico de Clases

### ServerMain.java

- **GUI**: JFrame con BorderLayout
- **Panel Superior**: Estado, puerto, Auto Restart checkbox, contador
- **Panel Central**: Tabla de clientes + Log
- **Panel Inferior**: Botones de control
- **Thread-Safety**: SwingUtilities.invokeLater para todas las GUI updates

### ClientMain.java

- **GUI**: JFrame con BorderLayout
- **Panel Superior**: Spinner de número de clientes
- **Panel Central**: Tabla de estados con color coding
- **Panel Inferior**: Log + Botones
- **Color Coding**: Verde (conectado), Amarillo (reintentando), Rojo (timeout), Gris (desconectado)

### TCPServer.java

- **Aceptador**: Hilo que acepta conexiones
- **ClientHandler**: Inner class para manejo de cliente individual
- **ThreadPool**: ExecutorService con 10 hilos
- **Listener Pattern**: Para notificar cambios a la GUI

### TCPClient.java

- **Heartbeat**: Hilo que envía PING cada 2s
- **Reconexión**: Automática al detectar desconexión
- **Listener Pattern**: Para notificar cambios de estado

### ServerWatchdog.java

- **Monitoreo**: Cada segundo verifica estado del servidor
- **Reinicio Automático**: Basado en RestartPolicy
- **Cooldown**: Espera entre intentos de reinicio
- **Listener Pattern**: Para notificar eventos

## Información de Compilación

- **Archivos Java**: 9 clases
- **Clases Compiladas**: 21 (incluyendo inner classes)
- **Tamaño Total**: ~50 KB de código fuente

## Compatibilidad

- **Java**: 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21
- **OS**: Windows, Linux, macOS
- **IDE**: IntelliJ IDEA, Eclipse, Visual Studio Code (con extensiones)

## Desarrollo Futuro

Posibles mejoras:
- Balance de carga entre múltiples servidores
- Persistencia de estado
- Protocolo de comunicación más robusto
- Análisis de rendimiento
- Dashboard web
- Soporte SSL/TLS

## Notas Importantes

1. **Las ventanas NO se cierran automáticamente** - Cierre manualmente
2. **Dos instancias separadas** - ServerMain y ClientMain en diferentes terminales
3. **Sin dependencias externas** - Solo Java estándar
4. **Thread-safe** - Todas las GUI updates usa SwingUtilities.invokeLater
5. **Logging en consola** - Además del log en GUI

## Autor

Proyecto desarrollado con Java 11+ y Swing para demostración de:
- Programación concurrente
- Socket programming
- Swing GUI
- Parámetros de disponibilidad de servicios

---

Para más detalles, ver README.md

