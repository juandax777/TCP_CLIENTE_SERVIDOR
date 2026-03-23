# TCP Cliente-Servidor con Balanceo de Carga

Proyecto Java completo que implementa una aplicación TCP cliente-servidor con soporte para balanceo de carga, políticas de reinicio automático y reconexión de clientes.

## Estructura del Proyecto

```
TCP_CLIENTE_SERVIDOR/
├── src/
│   ├── ServerMain.java          # Interfaz gráfica del servidor
│   ├── ClientMain.java          # Interfaz gráfica de los clientes
│   ├── server/
│   │   ├── TCPServer.java       # Servidor TCP con ThreadPool
│   │   ├── RestartPolicy.java   # Política de reinicio automático
│   │   └── ServerWatchdog.java  # Monitoreo y reinicio automático
│   ├── client/
│   │   ├── TCPClient.java       # Cliente TCP con reconexión
│   │   └── ReconnectionPolicy.java  # Política de reconexión
│   └── common/
│       ├── Config.java          # Constantes globales
│       └── Logger.java          # Utilidades de logging
└── README.md
```

## Características

- **Servidor TCP**: Escucha en puerto 9090 con soporte para múltiples clientes concurrentes
- **ThreadPool**: Manejo eficiente de conexiones con ExecutorService
- **Política de Reinicio**: Reinicio automático con cooldown configurable
- **Watchdog**: Monitoreo continuo del estado del servidor
- **Reconexión de Clientes**: Reintentos inteligentes con timeout
- **Interfaz Gráfica**: Dos aplicaciones Swing independientes para servidor y clientes
- **Logging en Tiempo Real**: Eventos con timestamp en las interfaces gráficas

## Requisitos

- Java 11 o superior
- No requiere dependencias externas

## Compilación

### 1. Abrir una terminal en la carpeta del proyecto

```bash
cd C:\Users\rojua\IdeaProjects\TCP_CLIENTE_SERVIDOR
```

### 2. Compilar todos los archivos

**Opción A: Usar el script batch (Windows)**

```bash
compile.bat
```

**Opción B: Compilar manualmente**

```bash
javac -cp src src/common/*.java src/server/*.java src/client/*.java src/*.java
```

## Ejecución

### 1. Iniciar el Servidor

**Opción A: Usar el script batch (Windows)**

```bash
run_server.bat
```

**Opción B: Ejecutar manualmente**

```bash
java -cp src ServerMain
```

Esto abrirá una ventana con la interfaz del servidor.

### 2. Iniciar los Clientes

**Opción A: Usar el script batch (Windows)**

```bash
run_client.bat
```

**Opción B: Ejecutar manualmente**

```bash
java -cp src ClientMain
```


## Uso de la Aplicación

### Interfaz del Servidor (ServerMain)

**Panel Superior:**
- Indicador de estado: Círculo verde (activo) o rojo (detenido)
- Puerto actual: 9090
- Checkbox "Auto Restart": Activa/desactiva reinicio automático
- Contador de reinicios: Muestra el número actual de reinicios

**Panel Central Izquierdo - Tabla de Clientes:**
- Muestra lista de clientes conectados
- Columnas: ID Cliente, IP, Hora de conexión, Estado
- Se actualiza en tiempo real

**Panel Central Derecho - Log del Servidor:**
- Muestra todos los eventos con timestamp
- Incluye: conexiones, desconexiones, pings, reinicios, errores

**Panel Inferior - Botones:**
- **Iniciar Servidor**: Arranca el servidor TCP
- **Apagar Servidor**: Apaga el servidor de forma ordenada
- **Limpiar Log**: Limpia el área de log

### Interfaz de Clientes (ClientMain)

**Panel Superior:**
- Campo para elegir número de clientes (default: 3)
- Host y puerto actuales

**Panel Central - Tabla de Clientes:**
- Columnas: ID, Estado, Intentos, Último Intento, Mensaje
- Código de colores:
  - Verde: CONECTADO
  - Amarillo: REINTENTANDO
  - Rojo: TIMEOUT
  - Gris: DESCONECTADO

**Panel Inferior Izquierdo - Log General:**
- Logs combinados de todos los clientes
- Incluye intentos de conexión, reconexión, desconexión

**Panel Inferior Derecho - Botones:**
- **Conectar Clientes**: Crea N clientes y los conecta al servidor
- **Desconectar Todos**: Desconecta todos los clientes activos
- **Limpiar Log**: Limpia el área de log

## Escenarios de Uso

### Escenario 1: Clientes sin Servidor

1. Ejecutar solo `ClientMain`
2. Especificar número de clientes (ej: 3)
3. Presionar "Conectar Clientes"
4. Los clientes intentarán reconectar (REINTENTANDO → TIMEOUT)
5. El log mostrará: "Timeout alcanzado, cliente abandonando"

### Escenario 2: Servidor sin Reinicio Automático

1. Ejecutar `ServerMain` con "Auto Restart" DESMARCADO
2. Presionar "Iniciar Servidor" (indicador → verde)
3. Ejecutar `ClientMain` en otra terminal
4. Conectar clientes (estado → CONECTADO)
5. En ServerMain, presionar "Apagar Servidor"
6. Los clientes pasarán a REINTENTANDO → TIMEOUT
7. Servidor NO se reinicia automáticamente

### Escenario 3: Servidor con Reinicio Automático

1. Ejecutar `ServerMain` con "Auto Restart" MARCADO
2. Presionar "Iniciar Servidor"
3. Ejecutar `ClientMain` y conectar clientes
4. En ServerMain, presionar "Apagar Servidor"
5. ServerWatchdog detecta la caída
6. El log muestra cooldown y reinicio automático
7. Indicador vuelve a verde
8. Contador "Reinicios: X / 3" se actualiza
9. Los clientes se reconectan automáticamente (REINTENTANDO → CONECTADO)

## Configuración

Editar `src/common/Config.java` para personalizar:

```java
public static final String HOST = "localhost";
public static final int PORT = 9090;
public static final int MAX_RETRIES = 5;
public static final long RETRY_INTERVAL_MS = 1000;
public static final long TIMEOUT_MS = 10000;
public static final int MAX_SERVER_RESTARTS = 3;
public static final long RESTART_COOLDOWN_MS = 2000;
```

## Detalles Técnicos

### Servidor
- Puerto: 9090 (configurable)
- ThreadPool: 10 hilos para manejo de conexiones
- Acepta múltiples clientes concurrentes
- Envía ACK para cada mensaje recibido

### Clientes
- Se conectan automáticamente al iniciar
- Envían PING cada 2 segundos
- Reintentan conexión al desconectarse
- Máximo de reintentos: 5
- Intervalo entre reintentos: 1 segundo
- Timeout total: 10 segundos

### Políticas
- **RestartPolicy**: Define máximo de reinicios y cooldown
- **ReconnectionPolicy**: Define máximo de intentos y timeouts

### Logging
- Todos los eventos incluyen timestamp HH:mm:ss
- Prefijo de identificación: [SERVER], [CLIENT-n], [WATCHDOG]
- Logs en consola y en interfaz gráfica (en tiempo real)

## Notas Importantes

- Ambas aplicaciones (ServerMain y ClientMain) deben ejecutarse por separado
- Las ventanas NO se cierran automáticamente; debe cerrarlas el usuario
- Toda actualización de GUI utiliza SwingUtilities.invokeLater
- El servidor puede reiniciarse múltiples veces (hasta MAX_SERVER_RESTARTS)
- Los clientes implementan reconexión automática
- Compatible con Java 11 y superiores

## Solución de Problemas

### Los clientes no se conectan
- Verificar que el servidor esté iniciado (indicador verde)
- Verificar que Puerto = 9090 en ambas aplicaciones
- Ver el log del cliente para mensajes de error

### El servidor no se reinicia automáticamente
- Verificar que "Auto Restart" esté marcado en ServerMain
- Ver el log para mensajes del Watchdog
- Verificar que no se haya alcanzado el máximo de reinicios (3/3)

### La interfaz gráfica se congela
- Utiliza SwingUtilities.invokeLater para evitar bloqueos
- Si se congela, es por una excepción no capturada
- Ver la consola para mensajes de error

## Autor

Proyecto realizado en Java 11+ con Swing para GUI.
