package jms;

import com.ibm.msg.client.jms.JmsConnectionFactory;
import com.ibm.msg.client.jms.JmsFactoryFactory;
import com.ibm.msg.client.wmq.WMQConstants;

import javax.jms.*;
import java.io.File;

public class RunSimpleSender {
    
    private static final String DEFAULT_QUEUE_NAME = "DEV.QUEUE.1";
    private static final int DEFAULT_MESSAGE_COUNT = 10;
    private static final String DEFAULT_QUEUE_MANAGER = "*DEMO";
    private static final int DEFAULT_RECONNECT_TIMEOUT = 300000; // 5 minutes in milliseconds
    private static Connection connectWithRetry(JmsConnectionFactory cf, String username, String password, int timeoutMs) {
        long startTime = System.currentTimeMillis();
        int attemptCount = 0;
        
        System.out.println("Attempting to connect to IBM MQ...");
        System.out.println("Will retry for up to " + (timeoutMs / 1000) + " seconds...");
        
        while (System.currentTimeMillis() - startTime < timeoutMs) {
            attemptCount++;
            try {
                System.out.println("Connection attempt " + attemptCount + "...");
                
                Connection conn;
                if (username != null && password != null) {
                    conn = cf.createConnection(username, password);
                } else {
                    conn = cf.createConnection();
                }
                
                System.out.println("Connected successfully on attempt " + attemptCount + "!");
                return conn;
                
            } catch (JMSException e) {
                long elapsed = System.currentTimeMillis() - startTime;
                long remaining = timeoutMs - elapsed;
                
                if (remaining > 0) {
                    System.err.println("Connection attempt " + attemptCount + " failed: " + e.getMessage());
                    System.err.println("Retrying in " + (RECONNECT_DELAY / 1000) + " seconds... (" + (remaining / 1000) + " seconds remaining)");
                    
                    try {
                        Thread.sleep(Math.min(RECONNECT_DELAY, remaining));
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        System.err.println("Connection retry interrupted");
                        return null;
                    }
                } else {
                    System.err.println("Connection attempt " + attemptCount + " failed: " + e.getMessage());
                    System.err.println("Timeout reached after " + (timeoutMs / 1000) + " seconds");
                }
            }
        }
        
        return null;
    }
    
    private static final int RECONNECT_DELAY = 5000; // 5 seconds between retry attempts
    
    public static void main(String[] args) {
        int messageCount = DEFAULT_MESSAGE_COUNT;
        String queueName = DEFAULT_QUEUE_NAME;
        String queueManager = DEFAULT_QUEUE_MANAGER;
        String ccdtFile = "ccdt-nha-crr.json";
        String username = null;
        String password = null;
        int reconnectTimeout = DEFAULT_RECONNECT_TIMEOUT;
        
        // Parse command line arguments
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("-n") && i + 1 < args.length) {
                messageCount = Integer.parseInt(args[i + 1]);
                i++;
            } else if (args[i].equals("-q") && i + 1 < args.length) {
                queueName = args[i + 1];
                i++;
            } else if (args[i].equals("-qm") && i + 1 < args.length) {
                queueManager = args[i + 1];
                i++;
            } else if (args[i].equals("-ccdt") && i + 1 < args.length) {
                ccdtFile = args[i + 1];
                i++;
            } else if (args[i].equals("-u") && i + 1 < args.length) {
                username = args[i + 1];
                i++;
            } else if (args[i].equals("-p") && i + 1 < args.length) {
                password = args[i + 1];
                i++;
            } else if (args[i].equals("-r") && i + 1 < args.length) {
                reconnectTimeout = Integer.parseInt(args[i + 1]) * 1000; // Convert seconds to milliseconds
                i++;
            }
        }
        
        System.out.println("=== IBM MQ JMS Simple Sender ===");
        System.out.println("Queue Manager: " + queueManager);
        System.out.println("Queue: " + queueName);
        System.out.println("Message Count: " + messageCount);
        System.out.println("CCDT File: " + ccdtFile);
        System.out.println("Reconnect Timeout: " + (reconnectTimeout / 1000) + " seconds");
        System.out.println();
        
        Connection connection = null;
        Session session = null;
        MessageProducer producer = null;
        
        try {
            // Verify CCDT file exists
            File ccdt = new File(ccdtFile);
            if (!ccdt.exists()) {
                System.err.println("ERROR: CCDT file not found: " + ccdt.getAbsolutePath());
                System.exit(1);
            }
            
            // Set system properties for debugging and configuration
            System.setProperty("com.ibm.mq.cfg.useIBMCipherMappings", "false");
            
            // Enable MQ tracing for debugging (comment out in production)
            // System.setProperty("com.ibm.msg.client.commonservices.trace.status", "ON");
            
            // Create JMS connection factory
            JmsFactoryFactory ff = JmsFactoryFactory.getInstance(WMQConstants.WMQ_PROVIDER);
            JmsConnectionFactory cf = ff.createConnectionFactory();
            
            // Configure connection factory to use CCDT
            cf.setStringProperty(WMQConstants.WMQ_CCDTURL, ccdt.toURI().toString());
            cf.setIntProperty(WMQConstants.WMQ_CONNECTION_MODE, WMQConstants.WMQ_CM_CLIENT);
            cf.setStringProperty(WMQConstants.WMQ_QUEUE_MANAGER, queueManager);
            cf.setStringProperty(WMQConstants.WMQ_APPLICATIONNAME, "RunSimpleSender");
            
            // Set user authentication if provided
            if (username != null && !username.isEmpty()) {
                cf.setStringProperty(WMQConstants.USERID, username);
                System.out.println("Using username: " + username);
            }
            
            System.out.println("CCDT URL: " + ccdt.toURI().toString());
            
            // Attempt connection with retry logic
            connection = connectWithRetry(cf, username, password, reconnectTimeout);
            
            if (connection == null) {
                System.err.println("ERROR: Failed to connect after " + (reconnectTimeout / 1000) + " seconds");
                System.exit(1);
            }
            
            // Create session
            session = connection.createSession(false, Session.AUTO_ACKNOWLEDGE);
            
            // Create destination (queue)
            Destination destination = session.createQueue(queueName);
            
            // Create producer
            producer = session.createProducer(destination);
            producer.setDeliveryMode(DeliveryMode.PERSISTENT);
            
            // Start connection
            connection.start();
            
            System.out.println();
            
            // Send messages with retry on connection failure
            long startTime = System.currentTimeMillis();
            
            for (int i = 1; i <= messageCount; i++) {
                boolean messageSent = false;
                int retryCount = 0;
                
                while (!messageSent) {
                    try {
                        String messageText = "Message " + i + " sent at " + new java.util.Date();
                        TextMessage message = session.createTextMessage(messageText);
                        
                        // Set message properties
                        message.setIntProperty("MessageNumber", i);
                        message.setLongProperty("Timestamp", System.currentTimeMillis());
                        
                        producer.send(message);
                        
                        System.out.println("Sent message " + i + "/" + messageCount + ": " + messageText);
                        messageSent = true;
                        
                        // Small delay between messages
                        if (i < messageCount) {
                            Thread.sleep(100);
                        }
                        
                    } catch (JMSException e) {
                        retryCount++;
                        
                        // Check if it's a connection-related error that requires reconnection
                        boolean isConnectionError = false;
                        String errorMsg = e.toString();
                        
                        // Check main exception and all linked exceptions
                        Throwable cause = e;
                        while (cause != null) {
                            String causeMsg = cause.toString();
                            // Check for various connection-related errors:
                            // 2009 = MQRC_CONNECTION_BROKEN
                            // 2161 = MQRC_Q_MGR_QUIESCING (queue manager shutting down)
                            // 2162 = MQRC_Q_MGR_STOPPING (queue manager stopping)
                            // 2059 = MQRC_Q_MGR_NOT_AVAILABLE
                            // JMSWMQ2007 = connection lost
                            // JMSWMQ2002 = failed to get message (often due to connection issues)
                            if (causeMsg.contains("2009") || causeMsg.contains("CONNECTION_BROKEN") ||
                                causeMsg.contains("2161") || causeMsg.contains("Q_MGR_QUIESCING") ||
                                causeMsg.contains("2162") || causeMsg.contains("Q_MGR_STOPPING") ||
                                causeMsg.contains("2059") || causeMsg.contains("Q_MGR_NOT_AVAILABLE") ||
                                causeMsg.contains("JMSWMQ2007") || causeMsg.contains("JMSWMQ2002") ||
                                causeMsg.contains("MQRC_CONNECTION_BROKEN") || causeMsg.contains("MQRC_Q_MGR_QUIESCING") ||
                                causeMsg.contains("compcode '2'")) {  // Completion code 2 = MQCC_FAILED
                                isConnectionError = true;
                                break;
                            }
                            cause = cause.getCause();
                        }
                        
                        if (isConnectionError) {
                            System.err.println("Connection broken while sending message " + i + ". Attempting to reconnect...");
                            System.err.println("Error: " + e.getMessage());
                            
                            // Close existing resources
                            try {
                                if (producer != null) producer.close();
                                if (session != null) session.close();
                                if (connection != null) connection.close();
                            } catch (Exception ex) {
                                // Ignore cleanup errors
                            }
                            
                            // Attempt to reconnect
                            connection = connectWithRetry(cf, username, password, reconnectTimeout);
                            
                            if (connection == null) {
                                System.err.println("ERROR: Failed to reconnect after " + (reconnectTimeout / 1000) + " seconds");
                                throw e;
                            }
                            
                            // Recreate session and producer
                            session = connection.createSession(false, Session.AUTO_ACKNOWLEDGE);
                            Destination dest = session.createQueue(queueName);
                            producer = session.createProducer(dest);
                            producer.setDeliveryMode(DeliveryMode.PERSISTENT);
                            connection.start();
                            
                            System.out.println("Reconnected successfully. Retrying message " + i + "...");
                            
                        } else {
                            // Not a connection error, rethrow
                            throw e;
                        }
                    }
                }
            }
            
            long endTime = System.currentTimeMillis();
            long duration = endTime - startTime;
            
            System.out.println();
            System.out.println("=== Summary ===");
            System.out.println("Total messages sent: " + messageCount);
            System.out.println("Total time: " + duration + " ms");
            System.out.println("Average time per message: " + (duration / messageCount) + " ms");
            System.out.println();
            System.out.println("SUCCESS: All messages sent successfully!");
            
        } catch (JMSException e) {
            System.err.println("JMS Exception occurred:");
            System.err.println("Error Code: " + e.getErrorCode());
            System.err.println("Message: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        } catch (Exception e) {
            System.err.println("Exception occurred:");
            e.printStackTrace();
            System.exit(1);
        } finally {
            // Clean up resources
            try {
                if (producer != null) {
                    producer.close();
                }
                if (session != null) {
                    session.close();
                }
                if (connection != null) {
                    connection.close();
                }
                System.out.println("Connection closed.");
            } catch (JMSException e) {
                System.err.println("Error closing connection: " + e.getMessage());
            }
        }
    }
}

// Made with Bob
