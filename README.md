# TCP Cliente-Servidor con Load Balancer Real

Aplicacion Java (Java 11+) con tres capas en localhost:

`Clientes -> LoadBalancer:9090 -> WorkerServer-1:9091 / WorkerServer-2:9092 / WorkerServer-3:9093`

Incluye:
- Balanceo Round Robin real con proxy TCP bidireccional.
- Cantidad variable de workers (N) configurable desde la GUI del servidor.
- Redireccion transparente cuando un worker cae durante sesion.
- Registro central de workers con estados `ACTIVO`, `CAIDO`, `REINICIANDO`.
- Watchdog daemon para reinicio automatico por worker con `RestartPolicy`.
- Clientes con reconexion automatica (`ReconnectionPolicy`).
- Dos GUIs Swing separadas (`ServerMain` y `ClientMain`) con tablas y logs en tiempo real.

## Estructura

```text
src/
├── ServerMain.java
├── ClientMain.java
├── balancer/
│   ├── LoadBalancer.java
│   ├── BalancerStrategy.java
│   ├── RoundRobinStrategy.java
│   └── ServerRegistry.java
├── server/
│   ├── WorkerServer.java
│   ├── RestartPolicy.java
│   └── ServerWatchdog.java
├── client/
│   ├── TCPClient.java
│   └── ReconnectionPolicy.java
└── common/
    ├── Config.java
    └── Logger.java
```

## Compilacion (Windows / PowerShell)

```powershell
Set-Location "C:\Users\rojua\IdeaProjects\TCP_CLIENTE_SERVIDOR"
javac -cp src src/common/*.java src/balancer/*.java src/server/*.java src/client/*.java src/*.java
```

Tambien puedes usar:

```powershell
Set-Location "C:\Users\rojua\IdeaProjects\TCP_CLIENTE_SERVIDOR"
.\compile.bat
```

## Ejecucion

### 1) Servidor (GUI de balanceador + workers + watchdog)

```powershell
Set-Location "C:\Users\rojua\IdeaProjects\TCP_CLIENTE_SERVIDOR"
java -cp src ServerMain
```

### 2) Clientes (GUI de N clientes)

```powershell
Set-Location "C:\Users\rojua\IdeaProjects\TCP_CLIENTE_SERVIDOR"
java -cp src ClientMain
```

## Flujo recomendado

1. Abrir `ServerMain` y pulsar **Iniciar Sistema**.
2. Ajustar el campo **Workers** (por ejemplo 3, 5, 10) antes de iniciar.
3. Abrir `ClientMain`, elegir numero de clientes y pulsar **Conectar Clientes**.
4. Ver en la tabla de clientes el worker que responde a cada ping (Round Robin).
5. En `ServerMain`, apagar un worker para forzar redireccion.
6. Activar/desactivar `Auto Restart` por fila para probar escenarios de timeout o recuperacion.

## Escenarios soportados

1. **Cae un worker y los demas absorben trafico**
   - El balanceador salta el worker caido y sigue enroutando a activos.
2. **Caen todos los workers sin auto restart**
   - El balanceador se queda sin destino y los clientes pasan a `REINTENTANDO` hasta `TIMEOUT`.
3. **Caen workers con auto restart**
   - El watchdog aplica cooldown, reinicia y el balanceador reincorpora workers al volver.

## Configuracion rapida

Archivo: `src/common/Config.java`
- `BALANCER_PORT = 9090`
- `WORKER_BASE_PORT = 9091` (los workers usan `9091..909N`)
- `DEFAULT_NUM_WORKERS` (valor inicial del spinner en GUI)
- `MAX_RETRIES`, `RETRY_INTERVAL_MS`, `TIMEOUT_MS`
- `MAX_SERVER_RESTARTS`, `RESTART_COOLDOWN_MS`

## Notas

- Sin dependencias externas (solo Java estandar: `java.net`, `java.util.concurrent`, `javax.swing`, `java.awt`).
- Todas las actualizaciones de GUI usan `SwingUtilities.invokeLater`.
- `ServerMain` y `ClientMain` se ejecutan en procesos separados.
