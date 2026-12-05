# Aprendizaje Autónomo 2: Juego Cliente–Servidor con TCP/UDP y Protocolo JSON

Aplicación distribuida cliente–servidor desarrollada en Java con Gradle. Implementa un juego interactivo de adivinar personajes de películas mediante **TCP + JSON** con interfaz gráfica en Java Swing, y una versión reducida mediante **UDP + JSON** para el intercambio de nombre e imagen.

## Checklist de Requisitos
- [x] Estructura del proyecto separada en `tcp/`, `udp/` e `img/`.
- [x] Ejecución automatizada mediante Gradle con `localhost` y puerto `8080` por defecto (y soporte para IP/puerto personalizados).
- [x] Servidor TCP con 5 personajes de películas y 4 pistas (frases) por personaje.
- [x] Temporizador de 60 segundos para adivinar 3 personajes distintos.
- [x] Comandos del juego: `start`, `guess`, `more`, `next`, `leaderboard`, `continue`.
- [x] Sistema de puntaje dinámico y marcador persistente en `leaderboard.json`.
- [x] Envío de imágenes en Base64 (personajes, victoria `win.jpg` y derrota `lose.jpg`).
- [x] Manejo explícito de errores JSON y cierre limpio de sesión para aceptar nuevos clientes.
- [x] Versión reducida en UDP (envío de nombre y recepción de imagen en Base64).
- [x] Pruebas en red local (Servidor en Windows ↔ Cliente en Ubuntu).

## Ejecución con Gradle

### Versión TCP (Juego completo)
En la máquina servidor (dentro de `Autonomo2/tcp`):
```bash
gradle runServer
```
En la máquina cliente (dentro de `Autonomo2/tcp`):
```bash
gradle runClient
```
Para conectar a otro equipo en la red local:
```bash
gradle runClient -Phost=IP_DEL_SERVIDOR -Pport=8080
```

### Versión UDP (Nombre → Imagen)
En la máquina servidor (dentro de `Autonomo2/udp`):
```bash
gradle runServer
```
En la máquina cliente (dentro de `Autonomo2/udp`):
```bash
gradle runClient -Phost=IP_DEL_SERVIDOR -Pport=8080
```

## Protocolo JSON

### Peticiones del Cliente (TCP)
- Iniciar partida: `{"type":"start","name":"Darwin"}`
- Adivinar personaje: `{"type":"guess","answer":"Darth Vader"}`
- Pedir otra pista: `{"type":"more"}`
- Cambiar de personaje: `{"type":"next"}`
- Consultar marcador: `{"type":"leaderboard"}`
- Continuar o salir al finalizar: `{"type":"continue","choice":"yes"}` (o `"no"`)

### Respuestas del Servidor (TCP)
- Pregunta / Pista:
```json
{
  "type": "question",
  "message": "¡Bienvenido Darwin! Tienes 60 segundos para adivinar 3 personajes.",
  "quote": "Yo soy tu padre.",
  "clueNumber": 1,
  "totalClues": 4,
  "image": "<base64>",
  "score": 0,
  "correctCount": 0,
  "timeLeft": 60,
  "leaderboard": []
}
```
- Victoria / Derrota (`"type": "win"` o `"lose"`): incluye `message`, `image` (`win.jpg` / `lose.jpg`), `score`, `leaderboard` y `"askContinue": true`.
- Error:
```json
{
  "type": "error",
  "message": "Comando desconocido: 'xyz'. Usa: start, guess, more, next, continue."
}
```

### Protocolo UDP
- Cliente: `{"type":"hello","name":"Darwin"}`
- Servidor: `{"type":"image_response","message":"¡Hola Darwin! Aquí tienes tu imagen asignada (vader.jpg).","imageName":"vader.jpg","image":"<base64>"}`
- Error: `{"type":"error","message":"Formato JSON inválido."}`

## Diagrama de Secuencia UML (TCP)

```mermaid
sequenceDiagram
    participant C as ClientGui (Ubuntu/Cliente)
    participant S as TcpServer (Windows/Servidor)
    participant L as leaderboard.json

    C->>S: Conexión TCP (puerto 8080)
    C->>S: {"type":"start","name":"Darwin"}
    S-->>C: {"type":"question","quote":"...","image":"<base64>","timeLeft":60}
    C->>S: {"type":"more"}
    S-->>C: {"type":"question","clueNumber":2,"quote":"..."}
    C->>S: {"type":"guess","answer":"Darth Vader"}
    S-->>C: {"type":"question","message":"¡Correcto!","correctCount":1}
    Note over C,S: Al completar 3 aciertos o agotar 60s
    S->>L: Guardar puntaje persistente
    S-->>C: {"type":"win/lose","image":"<base64>","leaderboard":[...]}
    C->>S: {"type":"continue","choice":"no"}
    S-->>C: {"type":"bye","message":"Cerrando conexion."}
```