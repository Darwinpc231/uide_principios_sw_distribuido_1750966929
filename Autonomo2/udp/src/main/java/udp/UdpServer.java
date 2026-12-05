package udp;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Base64;

public class UdpServer {

    private static final int DEFAULT_PORT = 8080;
    private static final String[] UDP_IMAGES = {"spiderman.jpg", "vader.jpg", "forrest.jpg"};

    private static String loadImageBase64(String fileName) {
        Path[] candidates = new Path[]{
                Paths.get("..", "img", fileName),
                Paths.get("img", fileName)
        };
        for (Path p : candidates) {
            if (Files.exists(p)) {
                try {
                    return Base64.getEncoder().encodeToString(Files.readAllBytes(p));
                } catch (IOException e) {
                    System.err.println("Error leyendo imagen: " + e.getMessage());
                }
            }
        }
        return "";
    }

    public static void main(String[] args) {
        int port = DEFAULT_PORT;
        if (args.length > 0) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException ignored) {}
        }

        System.out.println("=== Servidor UDP iniciado en el puerto " + port + " ===");

        try (DatagramSocket socket = new DatagramSocket(port)) {
            byte[] buffer = new byte[4096];

            while (true) {
                DatagramPacket requestPacket = new DatagramPacket(buffer, buffer.length);
                socket.receive(requestPacket);

                String received = new String(requestPacket.getData(), 0, requestPacket.getLength(), StandardCharsets.UTF_8);
                System.out.println("Datagrama recibido de " + requestPacket.getAddress().getHostAddress() + ": " + received);

                JSONObject response = new JSONObject();
                try {
                    JSONObject req = new JSONObject(received);
                    String name = req.optString("name", "").trim();

                    if (name.isEmpty()) {
                        response.put("type", "error");
                        response.put("message", "Debes enviar tu nombre en el campo 'name'.");
                    } else {
                        int idx = Math.abs(name.hashCode()) % UDP_IMAGES.length;
                        String chosenImg = UDP_IMAGES[idx];

                        response.put("type", "image_response");
                        response.put("message", "¡Hola " + name + "! Aquí tienes tu imagen asignada (" + chosenImg + ").");
                        response.put("imageName", chosenImg);
                        response.put("image", loadImageBase64(chosenImg));
                    }
                } catch (JSONException e) {
                    response.put("type", "error");
                    response.put("message", "Formato JSON inválido.");
                }

                byte[] respBytes = response.toString().getBytes(StandardCharsets.UTF_8);
                DatagramPacket responsePacket = new DatagramPacket(
                        respBytes,
                        respBytes.length,
                        requestPacket.getAddress(),
                        requestPacket.getPort()
                );
                socket.send(responsePacket);
                System.out.println("Respuesta UDP enviada (" + respBytes.length + " bytes).\n");
            }
        } catch (IOException e) {
            System.err.println("Error en el servidor UDP: " + e.getMessage());
        }
    }
}