package tcp;

import org.json.JSONArray;
import org.json.JSONObject;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

public class ClientGui extends JFrame {

    private final JLabel imageLabel = new JLabel("Esperando imagen...", SwingConstants.CENTER);
    private final JTextArea outputArea = new JTextArea();
    private final JTextField inputField = new JTextField();
    private final JLabel statusLabel = new JLabel("Puntaje: 0 | Aciertos: 0/3 | Tiempo: 60s");

    private final JButton guessBtn = new JButton("Adivinar");
    private final JButton moreBtn = new JButton("Otra pista");
    private final JButton nextBtn = new JButton("Siguiente");
    private final JButton boardBtn = new JButton("Marcador");

    private Socket socket;
    private BufferedReader in;
    private PrintWriter out;
    private Timer uiTimer;
    private int localTimeLeft = 60;

    public ClientGui(String host, int port) {
        super("Juego de Peliculas - Cliente TCP (" + host + ":" + port + ")");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(860, 560);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(10, 10));

        // Panel superior (estado y temporizador)
        JPanel topPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        statusLabel.setFont(new Font("SansSerif", Font.BOLD, 15));
        topPanel.add(statusLabel);
        add(topPanel, BorderLayout.NORTH);

        // Panel central: izquierda imagen, derecha consola/frases
        imageLabel.setPreferredSize(new Dimension(360, 380));
        imageLabel.setBorder(BorderFactory.createTitledBorder("Personaje / Resultado"));

        outputArea.setEditable(false);
        outputArea.setLineWrap(true);
        outputArea.setWrapStyleWord(true);
        outputArea.setFont(new Font("Monospaced", Font.PLAIN, 13));
        JScrollPane scrollPane = new JScrollPane(outputArea);
        scrollPane.setBorder(BorderFactory.createTitledBorder("Frases y Mensajes del Servidor"));

        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, imageLabel, scrollPane);
        splitPane.setDividerLocation(370);
        add(splitPane, BorderLayout.CENTER);

        // Panel inferior: entrada y botones
        JPanel bottomPanel = new JPanel(new BorderLayout(6, 6));
        bottomPanel.setBorder(BorderFactory.createEmptyBorder(0, 10, 10, 10));

        JPanel inputRow = new JPanel(new BorderLayout(6, 6));
        inputRow.add(new JLabel("Tu respuesta:"), BorderLayout.WEST);
        inputRow.add(inputField, BorderLayout.CENTER);
        inputRow.add(guessBtn, BorderLayout.EAST);

        JPanel actionRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 4));
        actionRow.add(moreBtn);
        actionRow.add(nextBtn);
        actionRow.add(boardBtn);

        bottomPanel.add(inputRow, BorderLayout.NORTH);
        bottomPanel.add(actionRow, BorderLayout.SOUTH);
        add(bottomPanel, BorderLayout.SOUTH);

        // Eventos de botones
        guessBtn.addActionListener(e -> sendGuess());
        inputField.addActionListener(e -> sendGuess());
        moreBtn.addActionListener(e -> sendSimpleCommand("more"));
        nextBtn.addActionListener(e -> sendSimpleCommand("next"));
        boardBtn.addActionListener(e -> sendSimpleCommand("leaderboard"));

        // Temporizador visual cada segundo
        uiTimer = new Timer(1000, e -> {
            if (localTimeLeft > 0) {
                localTimeLeft--;
                updateStatusTimeOnly();
            }
        });

        setVisible(true);
        connectToServer(host, port);
    }

    private void connectToServer(String host, int port) {
        String playerName = JOptionPane.showInputDialog(this, "Ingresa tu nombre de jugador:", "Inicio de Partida", JOptionPane.QUESTION_MESSAGE);
        if (playerName == null || playerName.trim().isEmpty()) {
            playerName = "Jugador";
        }

        try {
            socket = new Socket(host, port);
            in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);

            appendLog("Conectado al servidor " + host + ":" + port);

            JSONObject startMsg = new JSONObject();
            startMsg.put("type", "start");
            startMsg.put("name", playerName.trim());
            out.println(startMsg.toString());

            uiTimer.start();
            new Thread(this::listenServer).start();

        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "No se pudo conectar al servidor: " + e.getMessage(), "Error de Conexion", JOptionPane.ERROR_MESSAGE);
            System.exit(1);
        }
    }

    private void listenServer() {
        try {
            String line;
            while ((line = in.readLine()) != null) {
                JSONObject res = new JSONObject(line);
                SwingUtilities.invokeLater(() -> handleServerResponse(res));
            }
        } catch (Exception e) {
            SwingUtilities.invokeLater(() -> appendLog("Conexion cerrada: " + e.getMessage()));
        }
    }

    private void handleServerResponse(JSONObject res) {
        String type = res.optString("type", "");

        switch (type) {
            case "question": {
                String msg = res.optString("message", "");
                String quote = res.optString("quote", "");
                int clueNum = res.optInt("clueNumber", 1);
                int totalClues = res.optInt("totalClues", 4);
                int score = res.optInt("score", 0);
                int correct = res.optInt("correctCount", 0);
                localTimeLeft = res.optInt("timeLeft", 60);

                statusLabel.setText("Puntaje: " + score + " | Aciertos: " + correct + "/3 | Tiempo: " + localTimeLeft + "s");
                if (!uiTimer.isRunning()) uiTimer.start();

                appendLog("\n-----------------------------------------");
                appendLog(msg);
                appendLog("Pista " + clueNum + "/" + totalClues + ": \"" + quote + "\"");
                displayBase64Image(res.optString("image", ""));
                break;
            }
            case "win":
            case "lose": {
                uiTimer.stop();
                String msg = res.optString("message", "");
                int score = res.optInt("score", 0);
                statusLabel.setText("Partida finalizada | Puntaje final: " + score);

                appendLog("\n=========================================");
                appendLog(msg);
                displayBase64Image(res.optString("image", ""));
                printLeaderboard(res.optJSONArray("leaderboard"));

                if (res.optBoolean("askContinue", false)) {
                    int option = JOptionPane.showConfirmDialog(
                            this,
                            "¿Deseas jugar otra partida?",
                            type.equals("win") ? "¡Ganaste!" : "Fin de la partida",
                            JOptionPane.YES_NO_OPTION
                    );
                    JSONObject cont = new JSONObject();
                    cont.put("type", "continue");
                    cont.put("choice", option == JOptionPane.YES_OPTION ? "yes" : "no");
                    out.println(cont.toString());
                }
                break;
            }
            case "leaderboard": {
                printLeaderboard(res.optJSONArray("leaderboard"));
                break;
            }
            case "error": {
                appendLog("[ERROR] " + res.optString("message", "Error desconocido."));
                break;
            }
            case "bye": {
                uiTimer.stop();
                String msg = res.optString("message", "Sesion terminada.");
                appendLog("\n" + msg);
                JOptionPane.showMessageDialog(this, msg, "Hasta pronto", JOptionPane.INFORMATION_MESSAGE);
                closeAndExit();
                break;
            }
            default:
                appendLog("Respuesta del servidor: " + res.toString());
        }
    }

    private void sendGuess() {
        String text = inputField.getText().trim();
        if (text.isEmpty() || out == null) return;
        JSONObject req = new JSONObject();
        req.put("type", "guess");
        req.put("answer", text);
        out.println(req.toString());
        inputField.setText("");
    }

    private void sendSimpleCommand(String type) {
        if (out == null) return;
        JSONObject req = new JSONObject();
        req.put("type", type);
        out.println(req.toString());
    }

    private void displayBase64Image(String base64) {
        if (base64 == null || base64.isEmpty()) {
            imageLabel.setIcon(null);
            imageLabel.setText("Sin imagen disponible");
            return;
        }
        try {
            byte[] bytes = Base64.getDecoder().decode(base64);
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(bytes));
            if (img != null) {
                Image scaled = img.getScaledInstance(340, 340, Image.SCALE_SMOOTH);
                imageLabel.setText("");
                imageLabel.setIcon(new ImageIcon(scaled));
            }
        } catch (Exception e) {
            imageLabel.setIcon(null);
            imageLabel.setText("Error mostrando imagen");
        }
    }

    private void printLeaderboard(JSONArray board) {
        appendLog("\n--- MARCADOR DE PUNTAJES ---");
        if (board == null || board.isEmpty()) {
            appendLog("Aun no hay puntajes registrados.");
            return;
        }
        for (int i = 0; i < board.length(); i++) {
            JSONObject entry = board.getJSONObject(i);
            appendLog((i + 1) + ". " + entry.getString("name") + " - " + entry.getInt("score") + " pts");
        }
    }

    private void updateStatusTimeOnly() {
        String current = statusLabel.getText();
        int idx = current.indexOf("Tiempo:");
        if (idx != -1) {
            statusLabel.setText(current.substring(0, idx) + "Tiempo: " + localTimeLeft + "s");
        }
    }

    private void appendLog(String text) {
        outputArea.append(text + "\n");
        outputArea.setCaretPosition(outputArea.getDocument().getLength());
    }

    private void closeAndExit() {
        try {
            if (socket != null) socket.close();
        } catch (IOException ignored) {}
        dispose();
        System.exit(0);
    }

    public static void main(String[] args) {
        String host = args.length > 0 ? args[0] : "localhost";
        int port = 8080;
        if (args.length > 1) {
            try {
                port = Integer.parseInt(args[1]);
            } catch (NumberFormatException ignored) {}
        }
        int finalPort = port;
        SwingUtilities.invokeLater(() -> new ClientGui(host, finalPort));
    }
}
