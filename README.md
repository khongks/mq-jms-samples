# IBM MQ JMS Demo

Java applications for sending and receiving messages to/from IBM MQ using JMS with CCDT (Client Channel Definition Table) configuration.

## Overview

This package contains two applications:

### RunSimpleSender
- **Main Class**: `jms.RunSimpleSender`
- **Purpose**: Send messages to an MQ queue
- **Default Messages**: 10 messages

### RunSimpleReceiver
- **Main Class**: `jms.RunSimpleReceiver`
- **Purpose**: Receive messages from an MQ queue continuously
- **Mode**: Runs indefinitely until stopped (Ctrl+C)
- **Default Wait Time**: 5000 ms (5 seconds)

### Common Configuration
- **JAR File**: `jms-demo.jar`
- **CCDT File**: `ccdt-nha-crr.json`
- **Default Queue**: `DEV.QUEUE.1`
- **Default Queue Manager**: `*DEMO`

## Prerequisites

- Java 8 or higher
- IBM MQ Queue Manager accessible via the CCDT configuration
- CCDT file (`ccdt-nha-crr.json`) in the same directory as the JAR file

## CCDT Configuration

The application uses the `ccdt-nha-crr.json` file which contains:
- **Queue Manager**: DEMO
- **Channel**: DEV.APP.SVRCONN
- **Multiple Hosts**: Configured for high availability across RTP and SVL locations

## Usage

### Sending Messages (RunSimpleSender)

#### Basic Usage (send 10 messages to default queue)

```bash
java -cp jms-demo.jar jms.RunSimpleSender
```

#### Send specific number of messages

```bash
java -cp jms-demo.jar jms.RunSimpleSender -n 20
```

#### Send to specific queue

```bash
java -cp jms-demo.jar jms.RunSimpleSender -q MY.QUEUE.NAME
```

#### With authentication

```bash
java -cp jms-demo.jar jms.RunSimpleSender -u username -p password
```

#### Combined options

```bash
java -cp jms-demo.jar jms.RunSimpleSender -n 50 -q TEST.QUEUE -qm DEMO -u username -p password
```

### Receiving Messages (RunSimpleReceiver)

#### Basic Usage (receive messages continuously from default queue)

```bash
java -cp jms-demo.jar jms.RunSimpleReceiver
```

**Note:** The receiver runs indefinitely. Press Ctrl+C to stop.

#### Receive from specific queue

```bash
java -cp jms-demo.jar jms.RunSimpleReceiver -q MY.QUEUE.NAME
```

#### With custom wait time (in milliseconds)

```bash
java -cp jms-demo.jar jms.RunSimpleReceiver -w 10000
```

#### With authentication

```bash
java -cp jms-demo.jar jms.RunSimpleReceiver -u username -p password
```

#### Combined options

```bash
java -cp jms-demo.jar jms.RunSimpleReceiver -q TEST.QUEUE -qm DEMO -w 10000 -u username -p password
```

## Command Line Options

### Sender Options

| Option | Description | Default |
|--------|-------------|---------|
| `-n <number>` | Number of messages to send | 10 |
| `-q <queue>` | Queue name | DEV.QUEUE.1 |
| `-qm <qmgr>` | Queue manager name | *DEMO |
| `-ccdt <file>` | Path to CCDT file | ccdt-nha-crr.json |
| `-u <username>` | MQ username (optional) | none |
| `-p <password>` | MQ password (optional) | none |
| `-r <seconds>` | Connection retry timeout in seconds | 300 (5 minutes) |

### Receiver Options

| Option | Description | Default |
|--------|-------------|---------|
| `-q <queue>` | Queue name | DEV.QUEUE.1 |
| `-qm <qmgr>` | Queue manager name | *DEMO |
| `-ccdt <file>` | Path to CCDT file | ccdt-nha-crr.json |
| `-u <username>` | MQ username (optional) | none |
| `-p <password>` | MQ password (optional) | none |
| `-w <milliseconds>` | Wait time for each message | 5000 (5 seconds) |
| `-r <seconds>` | Connection retry timeout in seconds | 300 (5 minutes) |

## Output Examples

### Sender Output

The sender application provides detailed output including:
- Connection status
- Each message sent with timestamp
- Summary statistics (total messages, time taken, average time per message)
- Success/failure status

Example sender output:
```
=== IBM MQ JMS Simple Sender ===
Queue Manager: *DEMO
Queue: DEV.QUEUE.1
Message Count: 10
CCDT File: ccdt-nha-crr.json

CCDT URL: file:/Users/kskhong/Dev/mqtest/ccdt-nha-crr.json
Attempting to connect to IBM MQ...
This will try all hosts defined in CCDT...
Connected successfully!

Sent message 1/10: Message 1 sent at Tue May 12 11:11:30 AEST 2026
Sent message 2/10: Message 2 sent at Tue May 12 11:11:30 AEST 2026
...

=== Summary ===
Total messages sent: 10
Total time: 1234 ms
Average time per message: 123 ms

SUCCESS: All messages sent successfully!
Connection closed.
```

### Receiver Output

The receiver application runs continuously and provides detailed output for each message:
- Connection status
- Each message received with full details
- Message properties (MessageNumber, Timestamp, JMS IDs)
- Timeout notifications when no messages are available

Example receiver output:
```
=== IBM MQ JMS Simple Receiver ===
Queue Manager: *DEMO
Queue: DEV.QUEUE.1
Mode: Continuous (Ctrl+C to stop)
Wait Time: 5000 ms
CCDT File: ccdt-nha-crr.json

CCDT URL: file:/Users/kskhong/Dev/mqtest/ccdt-nha-crr.json
Attempting to connect to IBM MQ...
This will try all hosts defined in CCDT...
Connected successfully!

Waiting for messages... (Press Ctrl+C to stop)

Received message 1:
  Text: Message 1 sent at Tue May 12 11:11:30 AEST 2026
  MessageNumber: 1
  Timestamp: 1715479890123 (Tue May 12 11:11:30 AEST 2026)
  JMS Message ID: ID:414d5120444...
  JMS Correlation ID: null

Received message 2:
  Text: Message 2 sent at Tue May 12 11:11:30 AEST 2026
  MessageNumber: 2
  Timestamp: 1715479890223 (Tue May 12 11:11:30 AEST 2026)
  JMS Message ID: ID:414d5120444...
  JMS Correlation ID: null

No message received (timeout after 5000 ms). Waiting for next message...

Received message 3:
  Text: Message 3 sent at Tue May 12 11:12:00 AEST 2026
  ...

(Continues until Ctrl+C is pressed)
```

## Connection Recovery

Both Sender and Receiver applications include automatic connection recovery:

- **Default Timeout**: 5 minutes (300 seconds)
- **Retry Interval**: 5 seconds between connection attempts
- **Configurable**: Use `-r <seconds>` to set custom timeout

### How It Works

1. When the application starts, it attempts to connect to MQ
2. If the connection fails, it automatically retries every 5 seconds
3. Continues retrying until either:
   - Connection succeeds
   - Timeout is reached (default 5 minutes)
4. Shows progress with attempt count and remaining time
5. If timeout is reached, the application exits with an error

### Example with Custom Timeout

```bash
# Retry for 10 minutes (600 seconds)
java -cp jms-demo.jar jms.RunSimpleSender -n 10 -r 600

# Retry for 2 minutes (120 seconds)
java -cp jms-demo.jar jms.RunSimpleReceiver -r 120
```

### Connection Recovery Output

```
=== IBM MQ JMS Simple Sender ===
Queue Manager: *DEMO
Queue: DEV.QUEUE.1
Message Count: 10
CCDT File: ccdt-nha-crr.json
Reconnect Timeout: 300 seconds

CCDT URL: file:/Users/kskhong/Dev/mqtest/ccdt-nha-crr.json
Attempting to connect to IBM MQ...
Will retry for up to 300 seconds...
Connection attempt 1...
Connection attempt 1 failed: JMSWMQ2020: Failed to connect to queue manager
Retrying in 5 seconds... (295 seconds remaining)
Connection attempt 2...
Connection attempt 2 failed: JMSWMQ2020: Failed to connect to queue manager
Retrying in 5 seconds... (290 seconds remaining)
Connection attempt 3...
Connected successfully on attempt 3!
```


## Building from Source

If you need to rebuild the application:

```bash
mvn clean package
```

The JAR file will be created in the `target` directory and copied to the root directory.

## Project Structure

```
mqtest/
├── ccdt-nha-crr.json           # CCDT configuration file
├── jms-demo.jar                # Executable JAR file
├── pom.xml                     # Maven project file
├── README.md                   # This file
└── src/
    └── main/
        └── java/
            └── jms/
                ├── RunSimpleSender.java  # Sender application
                └── RunSimpleReceiver.java  # Receiver application
```

## Dependencies

- IBM MQ All Client 9.4.5.0
- JMS API 2.0.1
- JSON 20231013

## Error Handling

The application includes comprehensive error handling:
- Validates CCDT file existence before connecting
- Provides detailed JMS error codes and messages
- Properly closes all resources in case of errors
- Returns appropriate exit codes (0 for success, 1 for failure)

## Message Properties

Each message includes:
- **MessageNumber**: Sequential number of the message
- **Timestamp**: Unix timestamp when the message was created
- **Message Text**: "Message X sent at [date/time]"

## Troubleshooting

### Connection Refused (MQRC_CLIENT_CONN_ERROR - 2278)

This error indicates the client cannot connect to the MQ server. Possible causes:

1. **MQ Queue Manager not running**: Verify the queue manager is active
2. **Listener not running**: Check if the MQ listener is running on port 1414
3. **Network/Firewall issues**: Ensure port 1414 is accessible from your machine
4. **Wrong host/port**: Verify the CCDT file has correct connection details

**Test connectivity:**
```bash
# Test if port is reachable
nc -zv mq-rtp-svr1.dev.fyre.ibm.com 1414

# Or use telnet
telnet mq-rtp-svr1.dev.fyre.ibm.com 1414
```

### Authentication Required (MQRC_NOT_AUTHORIZED - 2035)

If you get authorization errors, you need to provide credentials:
```bash
java -jar jms-demo.jar -u your_username -p your_password
```

### CCDT File Not Found

Ensure the CCDT file is in the same directory as the JAR or provide the full path:
```bash
java -jar jms-demo.jar -ccdt /full/path/to/ccdt-nha-crr.json
```

### Queue Manager Name

The default queue manager is set to `*DEMO`. The `*` prefix allows the CCDT to provide the actual queue manager name. If you need to specify a different queue manager:
```bash
java -jar jms-demo.jar -qm YOUR_QMGR_NAME
```

### Enable MQ Tracing

For detailed debugging, uncomment the tracing line in the code:
```java
System.setProperty("com.ibm.msg.client.commonservices.trace.status", "ON");
```

## Notes

- Messages are sent with PERSISTENT delivery mode
- Auto-acknowledge session mode is used
- Small delay (100ms) between messages for better observability
- Connection uses IBM MQ client mode with CCDT URL configuration
- The application will try all hosts defined in the CCDT file until one succeeds
- Queue manager name defaults to `*DEMO` to allow CCDT to provide the actual name