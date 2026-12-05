package tcp;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

public class TcpServer {

    private static final int DEFAULT_PORT = 8080;
    private static final int GAME_DURATION_SECONDS = 60;
    private static final int TARGET_CORRECT = 3;
    private static final String LEADERBOARD_FILE = "leaderboard.json";

    static class CharacterInfo {
        String name;
        List<String> aliases;
        String imageFile;
        List<String> quotes;

        CharacterInfo(String name, List<String> aliases, String imageFile, List<String> quotes) {
            this.name = name;
            this.aliases = aliases;
            this.imageFile = imageFile;
            this.quotes = quotes;
        }

        boolean matches(String guess) {
            String normalized = guess.trim().toLowerCase();
            if (name.toLowerCase().equals(normalized)) return true;
            for (String alias : aliases) {
                if (alias.toLowerCase().equals(normalized)) return true;
            }
            return false;
        }
    }

    private static List<CharacterInfo> createCharacters() {
        List<CharacterInfo> list = new ArrayList<>();
        list.add(new CharacterInfo(
                "Tony Stark",
                Arrays.asList("iron man", "ironman", "stark"),
                "ironman.jpg",
                Arrays.asList(
                        "Yo soy Iron Man.",
                        "Genio, millonario, playboy, filantropo.",
                        "A veces hay que correr antes de poder caminar.",
                        "Te quiero 3000."
                )
        ));
        list.add(new CharacterInfo(
                "Darth Vader",
                Arrays.asList("vader", "anakin", "anakin skywalker"),
                "vader.jpg",
                Arrays.asList(
                        "Yo soy tu padre.",
                        "Encuentro tu falta de fe perturbadora.",
                        "No conoces el poder del lado oscuro.",
                        "La Fuerza es intensa en este."
                )
        ));
        list.add(new CharacterInfo(
                "Spider-Man",
                Arrays.asList("spiderman", "peter parker", "peter"),
                "spiderman.jpg",
                Arrays.asList(
                        "Un gran poder conlleva una gran responsabilidad.",
                        "Hola a todos, soy su amigable vecino.",
                        "Senor Stark, no me siento muy bien.",
                        "Solo intento ser como tu."
                )
        ));
        list.add(new CharacterInfo(
                "Joker",
                Arrays.asList("el guason", "guason", "arthur fleck"),
                "joker.jpg",
                Arrays.asList(
                        "¿Por que tan serio?",
                        "Solia pensar que mi vida era una tragedia, ahora me doy cuenta de que es una comedia.",
                        "Si eres bueno en algo, nunca lo hagas gratis.",
                        "Introduzcamos un poco de anarquia."
                )
        ));
        list.add(new CharacterInfo(
                "Forrest Gump",
                Arrays.asList("forrest", "gump"),
                "forrest.jpg",
                Arrays.asList(
                        "La vida es como una caja de bombones, nunca sabes que te va a tocar.",
                        "¡Corre, Forrest, corre!",
                        "Tonto es el que hace tonterias.",
                        "Puede que no sea muy listo, pero se lo que es el amor."
                )
        ));
        return list;
    }

    private static String loadImageBase64(String fileName) {
        Path[] candidates = new Path[]{
                Paths.get("..", "img", fileName),
                Paths.get("img", fileName)
        };
        for (Path p : candidates) {
            if (Files.exists(p)) {
                try {
                    byte[] bytes = Files.readAllBytes(p);
                    return Base64.getEncoder().encodeToString(bytes);
                } catch (IOException e) {
                    System.err.println("Error leyendo imagen " + p + ": " + e.getMessage());
                }
            }
        }
        return "";
    }

    private static synchronized JSONArray loadLeaderboard() {
        Path path = Paths.get(LEADERBOARD_FILE);
        if (!Files.exists(path)) {
            return new JSONArray();
        }
        try {
            String content = Files.readString(path, StandardCharsets.UTF_8);
            return new JSONArray(content);
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private static synchronized JSONArray updateLeaderboard(String playerName, int score) {
        JSONArray board = loadLeaderboard();
        List<JSONObject> entries = new ArrayList<>();
        boolean updated = false;

        for (int i = 0; i < board.length(); i++) {
            JSONObject obj = board.getJSONObject(i);
            if (obj.getString("name").equalsIgnoreCase(playerName)) {
                if (score > obj.getInt("score")) {
                    obj.put("score", score);
                }
                updated = true;
            }
            entries.add(obj);
        }

        if (!updated) {
            JSONObject newEntry = new JSONObject();
            newEntry.put("name", playerName);
            newEntry.put("score", score);
            entries.add(newEntry);
        }

        entries.sort((a, b) -> Integer.compare(b.getInt("score"), a.getInt("score")));

        JSONArray sorted = new JSONArray();
        for (int i = 0; i < Math.min(entries.size(), 10); i++) {
            sorted.put(entries.get(i));
        }

        try {
            Files.writeString(Paths.get(LEADERBOARD_FILE), sorted.toString(2), StandardCharsets.UTF_8);
        } catch (IOException e) {
            System.err.println("No se pudo guardar el leaderboard: " + e.getMessage());
        }
        return sorted;
    }

    public static void main(String[] args) {
        int port = DEFAULT_PORT;
        if (args.length > 0) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                System.out.println("Puerto invalido, usando por defecto: " + DEFAULT_PORT);
            }
        }

        System.out.println("=== Servidor TCP iniciado en el puerto " + port + " ===");

        try (ServerSocket serverSocket = new ServerSocket(port)) {
            while (true) {
                System.out.println("Esperando conexion de un cliente...");
                try (Socket clientSocket = serverSocket.accept()) {
                    System.out.println("Cliente conectado desde: " + clientSocket.getInetAddress().getHostAddress());
                    handleClient(clientSocket);
                } catch (IOException e) {
                    System.err.println("Error en la sesion con el cliente: " + e.getMessage());
                }
                System.out.println("Sesion finalizada. Servidor libre para un nuevo cliente.\n");
            }
        } catch (IOException e) {
            System.err.println("No se pudo iniciar el servidor: " + e.getMessage());
        }
    }

    private static void handleClient(Socket socket) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        PrintWriter out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);

        List<CharacterInfo> allCharacters = createCharacters();
        List<CharacterInfo> remaining = new ArrayList<>();
        CharacterInfo currentChar = null;

        String playerName = "Jugador";
        boolean gameActive = false;
        boolean waitingContinue = false;
        long gameStartTime = 0;
        int score = 0;
        int correctCount = 0;
        int currentQuoteIndex = 0;
        int currentWrongAttempts = 0;

        String line;
        while ((line = in.readLine()) != null) {
            JSONObject req;
            try {
                req = new JSONObject(line);
            } catch (JSONException e) {
                out.println(errorResponse("Formato JSON invalido."));
                continue;
            }

            String type = req.optString("type", "").trim().toLowerCase();

            if (type.isEmpty()) {
                out.println(errorResponse("El mensaje debe incluir el campo 'type'."));
                continue;
            }

            if (type.equals("leaderboard")) {
                JSONObject res = new JSONObject();
                res.put("type", "leaderboard");
                res.put("leaderboard", loadLeaderboard());
                out.println(res.toString());
                continue;
            }

            if (type.equals("start")) {
                String name = req.optString("name", "").trim();
                if (!name.isEmpty()) {
                    playerName = name;
                }
                remaining = new ArrayList<>(allCharacters);
                Collections.shuffle(remaining);
                currentChar = remaining.remove(0);
                currentQuoteIndex = 0;
                currentWrongAttempts = 0;
                score = 0;
                correctCount = 0;
                gameStartTime = System.currentTimeMillis();
                gameActive = true;
                waitingContinue = false;

                out.println(buildQuestionResponse(
                        "¡Bienvenido " + playerName + "! Tienes 60 segundos para adivinar 3 personajes.",
                        currentChar, currentQuoteIndex, score, correctCount, GAME_DURATION_SECONDS
                ).toString());
                continue;
            }

            if (waitingContinue) {
                if (type.equals("continue")) {
                    String choice = req.optString("choice", "").trim().toLowerCase();
                    if (choice.equals("yes") || choice.equals("si") || choice.equals("s")) {
                        remaining = new ArrayList<>(allCharacters);
                        Collections.shuffle(remaining);
                        currentChar = remaining.remove(0);
                        currentQuoteIndex = 0;
                        currentWrongAttempts = 0;
                        score = 0;
                        correctCount = 0;
                        gameStartTime = System.currentTimeMillis();
                        gameActive = true;
                        waitingContinue = false;

                        out.println(buildQuestionResponse(
                                "¡Nueva partida iniciada, " + playerName + "! Tienes 60 segundos.",
                                currentChar, currentQuoteIndex, score, correctCount, GAME_DURATION_SECONDS
                        ).toString());
                    } else if (choice.equals("no") || choice.equals("n")) {
                        JSONObject bye = new JSONObject();
                        bye.put("type", "bye");
                        bye.put("message", "¡Gracias por jugar, " + playerName + "! Cerrando conexion.");
                        out.println(bye.toString());
                        break;
                    } else {
                        out.println(errorResponse("Responde 'yes' o 'no' en el campo 'choice'."));
                    }
                } else {
                    out.println(errorResponse("La partida termino. Envia 'continue' con 'yes' o 'no'."));
                }
                continue;
            }

            if (!gameActive) {
                out.println(errorResponse("No hay una partida activa. Envia 'start' primero."));
                continue;
            }

            long elapsedSec = (System.currentTimeMillis() - gameStartTime) / 1000;
            int timeLeft = (int) Math.max(0, GAME_DURATION_SECONDS - elapsedSec);

            if (timeLeft <= 0) {
                gameActive = false;
                waitingContinue = true;
                JSONArray board = updateLeaderboard(playerName, score);
                out.println(buildEndResponse("lose",
                        "¡Se acabo el tiempo! Adivinaste " + correctCount + "/3 personajes. Puntaje: " + score + ". ¿Deseas continuar jugando? (sí/no)",
                        "lose.jpg", score, board).toString());
                continue;
            }

            switch (type) {
                case "more": {
                    if (currentQuoteIndex < currentChar.quotes.size() - 1) {
                        currentQuoteIndex++;
                        out.println(buildQuestionResponse(
                                "Nueva pista (" + (currentQuoteIndex + 1) + "/4). (-15 pts al acertar)",
                                currentChar, currentQuoteIndex, score, correctCount, timeLeft
                        ).toString());
                    } else {
                        out.println(buildQuestionResponse(
                                "Ya viste las 4 pistas de este personaje. Intenta adivinar o pasa al siguiente personaje.",
                                currentChar, currentQuoteIndex, score, correctCount, timeLeft
                        ).toString());
                    }
                    break;
                }
                case "next": {
                    if (remaining.isEmpty()) {
                        remaining = new ArrayList<>(allCharacters);
                        Collections.shuffle(remaining);
                    }
                    currentChar = remaining.remove(0);
                    currentQuoteIndex = 0;
                    currentWrongAttempts = 0;
                    out.println(buildQuestionResponse(
                            "Cambiaste de personaje. ¡Intenta adivinar este!",
                            currentChar, currentQuoteIndex, score, correctCount, timeLeft
                    ).toString());
                    break;
                }
                case "guess": {
                    String answer = req.optString("answer", "").trim();
                    if (answer.isEmpty()) {
                        out.println(errorResponse("Debes escribir un nombre de personaje para adivinar."));
                        break;
                    }
                    if (currentChar.matches(answer)) {
                        int earned = Math.max(20, 100 - (currentQuoteIndex * 15) - (currentWrongAttempts * 10));
                        score += earned;
                        correctCount++;

                        if (correctCount >= TARGET_CORRECT) {
                            gameActive = false;
                            waitingContinue = true;
                            JSONArray board = updateLeaderboard(playerName, score);
                            out.println(buildEndResponse("win",
                                    "¡FELICITACIONES " + playerName + "! Adivinaste 3 personajes a tiempo. Puntaje final: " + score + ". ¿Deseas continuar jugando? (sí/no)",
                                    "win.jpg", score, board).toString());
                        } else {
                            if (remaining.isEmpty()) {
                                remaining = new ArrayList<>(allCharacters);
                                Collections.shuffle(remaining);
                            }
                            String guessedName = currentChar.name;
                            currentChar = remaining.remove(0);
                            currentQuoteIndex = 0;
                            currentWrongAttempts = 0;
                            out.println(buildQuestionResponse(
                                    "¡Correcto! Era " + guessedName + " (+" + earned + " pts). Llevas " + correctCount + "/3.",
                                    currentChar, currentQuoteIndex, score, correctCount, timeLeft
                            ).toString());
                        }
                    } else {
                        currentWrongAttempts++;
                        out.println(buildQuestionResponse(
                                "Incorrecto ('" + answer + "'). Intenta de nuevo, pide otra pista o pasa al siguiente.",
                                currentChar, currentQuoteIndex, score, correctCount, timeLeft
                        ).toString());
                    }
                    break;
                }
                default:
                    out.println(errorResponse("Comando desconocido: '" + type + "'. Usa: start, guess, more, next, continue."));
            }
        }
    }

    private static JSONObject buildQuestionResponse(String msg, CharacterInfo ch, int quoteIdx, int score, int correct, int timeLeft) {
        JSONObject res = new JSONObject();
        res.put("type", "question");
        res.put("message", msg);
        res.put("quote", ch.quotes.get(quoteIdx));
        res.put("clueNumber", quoteIdx + 1);
        res.put("totalClues", ch.quotes.size());
        res.put("image", loadImageBase64(ch.imageFile));
        res.put("score", score);
        res.put("correctCount", correct);
        res.put("timeLeft", timeLeft);
        res.put("leaderboard", loadLeaderboard());
        return res;
    }

    private static JSONObject buildEndResponse(String type, String msg, String imgFile, int score, JSONArray board) {
        JSONObject res = new JSONObject();
        res.put("type", type);
        res.put("message", msg);
        res.put("image", loadImageBase64(imgFile));
        res.put("score", score);
        res.put("leaderboard", board);
        res.put("askContinue", true);
        return res;
    }

    private static String errorResponse(String msg) {
        JSONObject err = new JSONObject();
        err.put("type", "error");
        err.put("message", msg);
        return err.toString();
    }
}
