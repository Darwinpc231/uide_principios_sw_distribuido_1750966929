package udp;

import org.json.JSONObject;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

public class UdpClient {

    public static void main(String[] args) {
        String host = args.length > 0 ? args[0] : "localhost";
        int port = 8080;
        if (args.length > 1) {
            try {
                port = Integer.parseInt(args[1]);
            } catch (NumberFormatException ignored) {}
        }

        String name = JOptionPane.showInputDialog(null, "Ingresa tu nombre para enviar por UDP:", "Cliente UDP (" + host + ":" + port + ")", JOptionPane.QUESTION_MESSAGE);
        if (name == null || name.trim().isEmpty()) {
            System.out.println("Operación cancelada.");
            return;
        }

        try (DatagramSocket socket = new DatagramSocket()) {
            socket.setSoTimeout(5000);

            JSONObject req = new JSONObject();
            req.put("type", "hello");
            req.put("name", name.trim());

            byte[] sendData = req.toString().getBytes(StandardCharsets.UTF_8);
            InetAddress address = InetAddress.getByName(host);
            DatagramPacket sendPacket = new DatagramPacket(sendData, sendData.length, address, port);
            socket.send(sendPacket);
            System.out.println("Enviado por UDP a " + host + ":" + port + " -> " + req);

            byte[] receiveData = new byte[65507];
            DatagramPacket receivePacket = new DatagramPacket(receiveData, receiveData.length);
            socket.receive(receivePacket);

            String respStr = new String(receivePacket.getData(), 0, receivePacket.getLength(), StandardCharsets.UTF_8);
            JSONObject res = new JSONObject(respStr);

            if ("error".equals(res.optString("type"))) {
                JOptionPane.showMessageDialog(null, res.optString("message"), "Error UDP", JOptionPane.ERROR_MESSAGE);
                return;
            }

            String message = res.optString("message", "Imagen recibida");
            String base64 = res.optString("image", "");
            byte[] imgBytes = Base64.getDecoder().decode(base64);
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(imgBytes));

            SwingUtilities.invokeLater(() -> {
                JFrame frame = new JFrame("Cliente UDP - Respuesta del Servidor");
                frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
                frame.setSize(420, 460);
                frame.setLocationRelativeTo(null);
                frame.setLayout(new BorderLayout(10, 10));

                JLabel title = new JLabel(message, SwingConstants.CENTER);
                title.setBorder(BorderFactory.createEmptyBorder(10, 10, 0, 10));
                frame.add(title, BorderLayout.NORTH);

                if (img != null) {
                    Image scaled = img.getScaledInstance(340, 340, Image.SCALE_SMOOTH);
                    frame.add(new JLabel(new ImageIcon(scaled)), BorderLayout.CENTER);
                } else {
                    frame.add(new JLabel("No se pudo decodificar la imagen.", SwingConstants.CENTER), BorderLayout.CENTER);
                }

                frame.setVisible(true);
            });

        } catch (SocketTimeoutException e) {
            JOptionPane.showMessageDialog(null, "Tiempo de espera agotado. Verifica que el servidor UDP esté encendido.", "Timeout UDP", JOptionPane.ERROR_MESSAGE);
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, "Error en cliente UDP: " + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}