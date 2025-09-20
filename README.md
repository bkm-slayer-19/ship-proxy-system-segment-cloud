# Ship Proxy System

A proxy system designed for Royal Caribbean cruise ships to minimize satellite internet costs by using a single TCP connection for all outbound HTTP/HTTPS requests.

## Architecture

```
Browser/Client → Ship Proxy (Port 8080) → Offshore Proxy (TCP) → Internet
```

The system consists of two components:
- **Ship Proxy (Client)**: HTTP proxy server running on the ship that accepts browser connections
- **Offshore Proxy (Server)**: TCP server running onshore that forwards requests to the internet

## Features

- ✅ Single persistent TCP connection between ship and shore
- ✅ Sequential request processing with FIFO queue
- ✅ Support for all HTTP methods (GET, POST, PUT, DELETE, etc.)
- ✅ HTTPS support via CONNECT method tunneling
- ✅ Concurrent client connections with sequential processing
- ✅ Custom binary protocol for TCP communication
- ✅ Automatic reconnection on connection loss
- ✅ Docker containerization for easy deployment

## Quick Start with Docker Compose

1. **Build and run the entire system:**
   ```bash
   docker-compose up --build
   ```

2. **Test the proxy:**
   ```bash
   # Test HTTP
   curl -x http://localhost:8080 http://httpforever.com/

   # Test HTTPS
   curl -x http://localhost:8080 https://example.com/

   # Test POST request
   curl -x http://localhost:8080 -X POST -d "test data" http://httpbin.org/post
   ```

## Manual Setup

### Prerequisites

- Java 11 or higher
- Maven 3.6 or higher
- Docker (optional, for containerized deployment)

### Building from Source

1. **Clone the repository:**
   ```bash
   git clone <repository-url>
   cd ship-proxy-system
   ```

2. **Build the project:**
   ```bash
   mvn clean package
   ```

3. **Run the offshore proxy server:**
   ```bash
   java -jar server/target/offshore-proxy.jar 9999
   ```

4. **Run the ship proxy client (in another terminal):**
   ```bash
   java -jar client/target/ship-proxy.jar 8080 localhost 9999
   ```

### Docker Deployment

#### Building Docker Images

1. **Build the offshore proxy image:**
   ```bash
   cd server
   mvn clean package
   docker build -t ship-proxy/offshore-proxy .
   cd ..
   ```

2. **Build the ship proxy image:**
   ```bash
   cd client
   mvn clean package
   docker build -t ship-proxy/ship-proxy .
   cd ..
   ```

#### Running with Docker

1. **Run the offshore proxy:**
   ```bash
   docker run -d -p 9999:9999 --name offshore-proxy ship-proxy/offshore-proxy
   ```

2. **Run the ship proxy:**
   ```bash
   docker run -d -p 8080:8080 --name ship-proxy \
     -e OFFSHORE_HOST=offshore-proxy \
     --link offshore-proxy \
     ship-proxy/ship-proxy
   ```

## Configuration

### Environment Variables

- `OFFSHORE_HOST`: Hostname/IP of the offshore proxy server (default: localhost)

### Command Line Arguments

#### Ship Proxy (Client)
```bash
java -jar ship-proxy.jar [proxy_port] [offshore_host] [offshore_port]
```
- `proxy_port`: Port to listen for HTTP connections (default: 8080)
- `offshore_host`: Offshore proxy hostname (default: localhost)
- `offshore_port`: Offshore proxy port (default: 9999)

#### Offshore Proxy (Server)
```bash
java -jar offshore-proxy.jar [port]
```
- `port`: Port to listen for TCP connections (default: 9999)

## Testing

### Basic HTTP Tests

```bash
# Simple GET request
curl -x http://localhost:8080 http://httpbin.org/get

# GET with headers
curl -x http://localhost:8080 -H "User-Agent: TestAgent" http://httpbin.org/headers

# POST request
curl -x http://localhost:8080 -X POST -d '{"key":"value"}' -H "Content-Type: application/json" http://httpbin.org/post

# PUT request
curl -x http://localhost:8080 -X PUT -d "update data" http://httpbin.org/put

# DELETE request
curl -x http://localhost:8080 -X DELETE http://httpbin.org/delete
```

### HTTPS Tests

```bash
# HTTPS GET request
curl -x http://localhost:8080 https://httpbin.org/get

# HTTPS with specific TLS version
curl -x http://localhost:8080 --tlsv1.2 https://example.com/
```

### Concurrent Request Testing

```bash
# Run multiple requests in parallel
for i in {1..5}; do
  curl -x http://localhost:8080 http://httpbin.org/delay/1 &
done
wait
```

## Protocol Specification

### TCP Communication Protocol

The system uses a custom binary protocol over TCP:

```
Message Format:
┌─────────────────┬──────────────┬─────────────────────┐
│ Length (4 bytes)│ Type (1 byte)│ Payload (N bytes)   │
│ uint32, big-end │ 0=req, 1=res │ Raw HTTP data       │
└─────────────────┴──────────────┴─────────────────────┘
```

- **Length**: 4-byte unsigned integer (big-endian) indicating payload size
- **Type**: 1-byte message type (0 = request, 1 = response)
- **Payload**: Raw HTTP request/response bytes (UTF-8 encoded)

### Request Flow

1. Browser sends HTTP request to ship proxy (port 8080)
2. Ship proxy queues the request in FIFO order
3. Ship proxy serializes request and sends over TCP to offshore proxy
4. Offshore proxy forwards request to target server on internet
5. Offshore proxy receives response and sends back over TCP
6. Ship proxy receives response and forwards to browser

## Project Structure

```
ship-proxy-system/
├── client/                    # Ship Proxy (Client) module
│   ├── src/main/java/com/segments/shipproxy/
│   │   ├── ShipProxyServer.java      # Main HTTP proxy server
│   │   └── ProxyRequest.java         # Request wrapper with synchronization
│   ├── Dockerfile             # Docker image for ship proxy
│   └── pom.xml               # Maven configuration
├── server/                    # Offshore Proxy (Server) module
│   ├── src/main/java/com/segments/offshoreproxy/
│   │   ├── OffshoreProxyServer.java  # Main TCP server
│   │   └── HttpRequestParser.java    # HTTP request parsing utility
│   ├── Dockerfile             # Docker image for offshore proxy
│   └── pom.xml               # Maven configuration
├── docker-compose.yml         # Multi-container Docker setup
├── pom.xml                   # Parent Maven configuration
└── README.md                 # This file
```

## Troubleshooting

### Common Issues

1. **Connection Refused**: Ensure offshore proxy is running before starting ship proxy
2. **Port Already in Use**: Check if ports 8080 or 9999 are already occupied
3. **DNS Resolution**: For Docker deployments, ensure proper container networking
4. **Firewall Issues**: Ensure ports 8080 and 9999 are open

### Logging

Both applications use Java's built-in logging. To enable debug logging:

```bash
java -Djava.util.logging.level=FINE -jar app.jar
```

### Performance Considerations

- The system processes requests sequentially over a single TCP connection
- Each HTTP client connection is handled concurrently, but forwarding is sequential
- Connection pooling is not implemented to maintain the single-connection requirement
- Timeout values are set to 30 seconds for HTTP connections and 60 seconds for proxy responses

## Security Considerations

- The system forwards all HTTP headers and body content as-is
- HTTPS traffic is tunneled without inspection (end-to-end encryption maintained)
- No authentication is implemented between ship and offshore proxies
- Consider implementing TLS for the TCP connection in production environments

## License

This project is developed for Royal Caribbean as part of the Segments Company assignment.

## Support

For issues and questions, please refer to the project documentation or contact the development team.