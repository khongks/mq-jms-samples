package jms;

import com.ibm.msg.client.jms.JmsConnectionFactory;
import com.ibm.msg.client.jms.JmsFactoryFactory;
import com.ibm.msg.client.wmq.WMQConstants;

import javax.jms.*;
import java.io.File;

public class RunSimpleReceiver {
    
    private static final String DEFAULT_QUEUE_NAME = "DEV.QUEUE.1";
    private static final String DEFAULT_QUEUE_MANAGER = "*DEMO";
    private static final int DEFAULT_WAIT_TIME = 5000; // 5 seconds
    private static final int DEFAULT_RECONNECT_TIMEOUT = 300000; // 5 minutes in milliseconds
    private static final int RECONNECT_DELAY = 5000; // 5 seconds between retry attempts
    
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
    
    public static void main(String[] args) {
        String queueName = DEFAULT_QUEUE_NAME;
        String queueManager = DEFAULT_QUEUE_MANAGER;
        String ccdtFile = "ccdt-nha-crr.json";
        String username = null;
        String password = null;
        int waitTime = DEFAULT_WAIT_TIME;
        int reconnectTimeout = DEFAULT_RECONNECT_TIMEOUT;
        
        // Parse command line arguments
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("-q") && i + 1 < args.length) {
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
            } else if (args[i].equals("-w") && i + 1 < args.length) {
                waitTime = Integer.parseInt(args[i + 1]);
                i++;
            } else if (args[i].equals("-r") && i + 1 < args.length) {
                reconnectTimeout = Integer.parseInt(args[i + 1]) * 1000; // Convert seconds to milliseconds
                i++;
            }
        }
        
        System.out.println("=== IBM MQ JMS Simple Receiver ===");
        System.out.println("Queue Manager: " + queueManager);
        System.out.println("Queue: " + queueName);
        System.out.println("Mode: Continuous (Ctrl+C to stop)");
        System.out.println("Wait Time: " + waitTime + " ms");
        System.out.println("CCDT File: " + ccdtFile);
        System.out.println("Reconnect Timeout: " + (reconnectTimeout / 1000) + " seconds");
        System.out.println();
        
        Connection connection = null;
        Session session = null;
        MessageConsumer consumer = null;
        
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
            cf.setStringProperty(WMQConstants.WMQ_APPLICATIONNAME, "RunSimpleReceiver");
            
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
            
            // Create consumer
            consumer = session.createConsumer(destination);
            
            // Start connection
            connection.start();
            
            System.out.println();
            System.out.println("Waiting for messages... (Press Ctrl+C to stop)");
            System.out.println();
            
            // Receive messages indefinitely
            long startTime = System.currentTimeMillis();
            int receivedCount = 0;
            
            while (true) {
                try {
                    Message message = consumer.receive(waitTime);
                    
                    if (message == null) {
                        System.out.println("No message received (timeout after " + waitTime + " ms). Waiting for next message...");
                        continue;
                    }
                    
                    receivedCount++;
                    
                    if (message instanceof TextMessage) {
                        TextMessage textMessage = (TextMessage) message;
                        String text = textMessage.getText();
                        
                        // Get message properties
                        int msgNumber = -1;
                        long timestamp = -1;
                        
                        try {
                            msgNumber = textMessage.getIntProperty("MessageNumber");
                        } catch (Exception e) {
                            // Property might not exist
                        }
                        
                        try {
                            timestamp = textMessage.getLongProperty("Timestamp");
                        } catch (Exception e) {
                            // Property might not exist
                        }
                        
                        System.out.println("Received message " + receivedCount + ":");
                        System.out.println("  Text: " + text);
                        if (msgNumber != -1) {
                            System.out.println("  MessageNumber: " + msgNumber);
                        }
                        if (timestamp != -1) {
                            System.out.println("  Timestamp: " + timestamp + " (" + new java.util.Date(timestamp) + ")");
                        }
                        System.out.println("  JMS Message ID: " + message.getJMSMessageID());
                        System.out.println("  JMS Correlation ID: " + message.getJMSCorrelationID());
                        System.out.println();
                        
                    } else {
                        System.out.println("Received message " + receivedCount + ": Non-text message (type: " +
                                         message.getClass().getSimpleName() + ")");
                        System.out.println();
                    }
                    
                } catch (JMSException e) {
                    // Check if it's a connection-related error that requires reconnection
                    boolean isConnectionError = false;
                    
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
                        System.err.println("Connection broken while receiving messages. Attempting to reconnect...");
                        System.err.println("Error: " + e.getMessage());
                        
                        // Close existing resources
                        try {
                            if (consumer != null) consumer.close();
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
                        
                        // Recreate session and consumer
                        session = connection.createSession(false, Session.AUTO_ACKNOWLEDGE);
                        Destination dest = session.createQueue(queueName);
                        consumer = session.createConsumer(dest);
                        connection.start();
                        
                        System.out.println("Reconnected successfully. Continuing to receive messages...");
                        
                    } else {
                        // Not a connection error, rethrow
                        throw e;
                    }
                }
            }
            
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
                if (consumer != null) {
                    consumer.close();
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
