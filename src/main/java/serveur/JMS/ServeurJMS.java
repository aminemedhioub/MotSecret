package serveur.JMS;

import javax.jms.*;
import org.apache.activemq.ActiveMQConnectionFactory;

public class ServeurJMS {
    private Connection connection;
    private Session session;
    private MessageProducer producer;

    public void start() {
        try {
            ConnectionFactory factory = new ActiveMQConnectionFactory("tcp://localhost:61616");
            connection = factory.createConnection();
            connection.start();
            session = connection.createSession(false, Session.AUTO_ACKNOWLEDGE);
            Topic topic = session.createTopic("NotificationsVictoire");
            producer = session.createProducer(topic);
            producer.setDeliveryMode(DeliveryMode.PERSISTENT);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void envoyerNotification(String msg) {
        try {
            TextMessage message = session.createTextMessage(msg);
            producer.send(message);
            System.out.println("JMS notification envoyée : " + msg);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}