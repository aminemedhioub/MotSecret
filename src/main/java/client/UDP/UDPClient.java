package client.UDP;

import java.net.*;
import java.util.function.Consumer;

public class UDPClient {
    private final DatagramSocket socket;
    private final InetAddress serverAddr;
    private final int serverPort;
    private final Thread listener;
    private volatile boolean running = true;
    private Consumer<String> callback;

    public UDPClient(String host, int port) throws Exception {
        socket = new DatagramSocket();
        serverAddr = InetAddress.getByName(host);
        serverPort = port;

        listener = new Thread(() -> {
            byte[] buf = new byte[1024];
            while (running) {
                try {
                    DatagramPacket packet = new DatagramPacket(buf, buf.length);
                    socket.receive(packet);
                    String msg = new String(packet.getData(), 0, packet.getLength());
                    if (callback != null) callback.accept(msg);
                } catch (Exception e) {
                    if (running) e.printStackTrace();
                }
            }
        });
        listener.start();
    }

    public void sendMessage(String msg) throws Exception {
        byte[] data = msg.getBytes();
        DatagramPacket packet = new DatagramPacket(data, data.length, serverAddr, serverPort);
        socket.send(packet);
    }

    public void setOnMessage(Consumer<String> c) {
        this.callback = c;
    }

    public void close() {
        running = false;
        socket.close();
    }
}