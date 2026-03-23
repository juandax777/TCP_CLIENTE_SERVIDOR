# GUÍA RÁPIDA - TCP CLIENTE-SERVIDOR

## 🚀 Inicio Rápido (3 Pasos)

### Paso 1: Compilar
```bash
cd C:\Users\rojua\IdeaProjects\TCP_CLIENTE_SERVIDOR
compile.bat
```

### Paso 2: Ejecutar Servidor (Terminal 1)
```bash
run_server.bat
```

### Paso 3: Ejecutar Clientes (Terminal 2)
```bash
run_client.bat
```

---

## 📋 Pruebas Rápidas

### Prueba 1: Clientes sin Servidor (30 segundos)
1. Ejecutar solo `run_client.bat`
2. Botón "Conectar Clientes"
3. Observar: REINTENTANDO → TIMEOUT
4. Log: "Timeout alcanzado, cliente abandonando"

### Prueba 2: Servidor sin Auto Restart (1 minuto)
1. `run_server.bat` (Auto Restart DESMARCADO)
2. Botón "Iniciar Servidor"
3. `run_client.bat` → "Conectar Clientes"
4. En servidor: "Apagar Servidor"
5. Clientes: TIMEOUT (sin reinicio)

### Prueba 3: Servidor con Auto Restart (1 minuto)
1. `run_server.bat` (Auto Restart MARCADO)
2. Botón "Iniciar Servidor"
3. `run_client.bat` → "Conectar Clientes"
4. En servidor: "Apagar Servidor"
5. Watchdog reinicia servidor automáticamente
6. Clientes se reconectan: REINTENTANDO → CONECTADO

---

## 📁 Estructura Final

```
TCP_CLIENTE_SERVIDOR/
├── src/
│   ├── ServerMain.java
│   ├── ClientMain.java
│   ├── server/        (TCPServer, RestartPolicy, ServerWatchdog)
│   ├── client/        (TCPClient, ReconnectionPolicy)
│   └── common/        (Config, Logger)
├── compile.bat
├── run_server.bat
├── run_client.bat
├── README.md
├── SETUP.md
└── PROYECTO_COMPLETADO.md
```

---

## ⚙️ Configuración (si necesitas cambiar)

Archivo: `src/common/Config.java`

```java
HOST = "localhost"           // Cambiar si es necesario
PORT = 9090                  // Puerto del servidor
MAX_RETRIES = 5              // Reintentos del cliente
RETRY_INTERVAL_MS = 1000     // Espera entre reintentos
TIMEOUT_MS = 10000           // Timeout total
MAX_SERVER_RESTARTS = 3      // Max reinicios del servidor
RESTART_COOLDOWN_MS = 2000   // Espera entre reinicios
```

Después de cambios: compilar nuevamente con `compile.bat`

---

## ✅ Verificación

- [x] 9 archivos Java
- [x] Compilación sin errores
- [x] 21 .class generados
- [x] Dos GUIs independientes
- [x] 3 escenarios soportados
- [x] Listo para usar

---

## 📞 Troubleshooting

| Problema | Solución |
|----------|----------|
| Puerto 9090 en uso | Editar Config.java cambiar PORT |
| GUI congelada | Cerrar y reintentar |
| Clientes no conectan | Verificar servidor esté iniciado |
| No compila | Asegurar Java 11+ instalado |

---

## 📚 Documentación Completa

Ver:
- `README.md` - Documentación completa
- `SETUP.md` - Guía detallada
- `PROYECTO_COMPLETADO.md` - Resumen técnico

---

**Proyecto completado**: ✅ LISTO PARA USAR
**Última actualización**: 23 Marzo 2026

