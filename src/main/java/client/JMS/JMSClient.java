package client.JMS;

import javax.jms.*;
import org.apache.activemq.ActiveMQConnectionFactory;
import java.util.function.Consumer;

public class JMSClient {
    private Connection connection;
    private Session session;
    private MessageConsumer consumer;
    private Consumer<String> callback;

    public void start() {
        try {
            ConnectionFactory factory = new ActiveMQConnectionFactory("tcp://localhost:61616");
            connection = factory.createConnection();
            connection.start();
            session = connection.createSession(false, Session.AUTO_ACKNOWLEDGE);
            Topic topic = session.createTopic("NotificationsVictoire");
            consumer = session.createConsumer(topic);
            consumer.setMessageListener(msg -> {
                if (msg instanceof TextMessage && callback != null) {
                    try {
                        callback.accept(((TextMessage) msg).getText());
                    } catch (JMSException e) {
                        e.printStackTrace();
                    }
                }
            });
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void setOnMessage(Consumer<String> c) {
        callback = c;
    }

    public void shutdown() {
        try { if (consumer != null) consumer.close(); } catch (Exception ignored) {}
        try { if (session != null) session.close(); } catch (Exception ignored) {}
        try { if (connection != null) connection.close(); } catch (Exception ignored) {}
    }
}