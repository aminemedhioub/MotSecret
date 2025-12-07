package serveur.UDP;

import java.net.*;
import java.util.*;

public class ServeurUDP {
    private final int port;
    private final DatagramSocket socket;
    private final List<InetSocketAddress> clients = new ArrayList<>();

    public ServeurUDP(int port) throws Exception {
        this.port = port;
        socket = new DatagramSocket(port);
    }

    public void start() {
        new Thread(() -> {
            byte[] buffer = new byte[1024];
            while (true) {
                try {
                    DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                    socket.receive(packet);

                    InetSocketAddress addr = new InetSocketAddress(packet.getAddress(), packet.getPort());
                    if (!clients.contains(addr)) {
                        clients.add(addr);
                        System.out.println("Nouveau client UDP : " + addr);
                    }

                    String msg = new String(packet.getData(), 0, packet.getLength());

                    // Diffuser à tous les clients
                    for (InetSocketAddress client : clients) {
                        DatagramPacket send = new DatagramPacket(msg.getBytes(), msg.length(),
                                client.getAddress(), client.getPort());
                        socket.send(send);
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }).start();
    }
}