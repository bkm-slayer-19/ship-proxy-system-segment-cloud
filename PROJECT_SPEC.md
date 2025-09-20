# Ship Proxy System - Segments Company Assignment

## Project Overview
Design and implement a proxy system for Royal Caribbean cruise ship that minimizes satellite internet costs by using a single TCP connection for all outbound HTTP/HTTPS requests.

## System Architecture
```
Browser/Client → Ship Proxy (Port 8080) → Offshore Proxy (TCP) → Internet
```

## Key Requirements

### 1. Ship Proxy (Client)
- **Port**: Listen on port 8080
- **Function**: HTTP proxy server that accepts connections from browsers/curl
- **Language**: Java (preferred) or Python
- **Processing**: Sequential processing - handle requests one by one
- **Connection**: Single persistent TCP connection to offshore proxy

### 2. Offshore Proxy (Server)  
- **Function**: Receives serialized requests over TCP, forwards to internet, sends responses back
- **Connection**: Accepts one persistent TCP connection from ship proxy
- **Support**: All HTTP methods (GET, POST, PUT, DELETE, etc.)
- **HTTPS**: Handle CONNECT method for tunneling

### 3. Communication Protocol
- **Framing**: Custom binary protocol over TCP
- **Message Format**: 
  - Header: 4 bytes (payload length as uint32) + 1 byte (type: 0=request, 1=response)
  - Payload: Serialized HTTP request/response (raw bytes)

### 4. Technical Specifications

#### Concurrency & Sequencing
- Accept multiple concurrent incoming requests
- Use FIFO queue to maintain order
- Process requests sequentially over the single TCP connection
- One request must complete before next begins

#### HTTP/HTTPS Support
- Support all HTTP methods
- For HTTPS: Handle CONNECT method by establishing tunnel
- Relay raw bytes bidirectionally for HTTPS

#### Error Handling
- Graceful handling of failures, timeouts, malformed requests
- Basic reconnection if TCP connection drops

### 5. Testing Requirements
- **Linux/Mac**: `curl -x http://localhost:8080 http://httpforever.com/` should work
- **Windows**: `curl.exe -x http://localhost:8080 http://httpforever.com/` should work
- Multiple concurrent curl calls should respond consistently
- Test all HTTP methods: GET, POST, PUT, DELETE
- Test HTTPS: `curl -x http://localhost:8080 https://example.com/`

### 6. Deployment Requirements

#### Docker
- Build Docker images for both client and server
- Publish to Docker Hub or container registry
- Provide commands to run via Docker

#### GitHub
- Upload source code to GitHub repository
- Structure: `/client/` and `/server/` directories
- Include Dockerfiles for each component
- README.md with setup and usage instructions

### 7. Expected Deliverables

1. **Source Code**
   - Ship proxy (client) implementation
   - Offshore proxy (server) implementation
   - Proper project structure

2. **Docker Setup**
   - Dockerfile for client (expose port 8080)
   - Dockerfile for server (expose port 9999)
   - Published Docker images
   - Docker run commands

3. **Documentation**
   - README with setup instructions
   - Docker commands to run client and server
   - Example curl commands for testing

### 8. Implementation Guidelines

#### Recommended Technologies (Java)
- Java Socket API for TCP connections
- HTTP libraries for request/response handling
- Concurrent utilities for queuing
- Standard Java libraries (avoid heavy frameworks initially)

#### Architecture Suggestions
- Use BlockingQueue for request queuing
- Single worker thread for TCP communication
- HTTP server to accept proxy connections
- Custom protocol implementation for TCP framing

#### Sample Commands Expected
```bash
# Run server
docker run -p 9999:9999 yourusername/offshore-proxy

# Run client  
docker run -p 8080:8080 -e OFFSHORE_HOST=server_host yourusername/ship-proxy

# Test
curl -x http://localhost:8080 http://httpforever.com/
curl -x http://localhost:8080 -X POST -d "test data" http://example.com/api
```

## Success Criteria
- Single TCP connection between ship and offshore proxy
- Sequential processing of all requests
- Support for HTTP and HTTPS
- Consistent responses for multiple concurrent requests
- Working Docker deployment
- Clean, documented code on GitHub

## Notes
- Focus on functionality over optimization initially
- Implement HTTP GET first, then add other methods
- Add HTTPS support after basic HTTP works
- Test thoroughly with curl before Docker deployment