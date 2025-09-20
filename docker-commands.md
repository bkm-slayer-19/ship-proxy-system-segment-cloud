# Docker Commands for Ship Proxy System

## Quick Start with Docker Compose

The easiest way to run the complete system:

```bash
# Build and start both services
docker-compose up --build

# Start in background
docker-compose up -d --build

# Stop services
docker-compose down
```

## Manual Docker Commands

### 1. Build Images

```bash
# Build all images using the build script
./build-docker.sh

# Or build manually:
mvn clean package
cd server && docker build -t offshore-proxy . && cd ..
cd client && docker build -t ship-proxy . && cd ..
```

### 2. Run Offshore Proxy Server

```bash
# Run offshore proxy on port 9999
docker run -d -p 9999:9999 --name offshore-proxy offshore-proxy:latest

# With custom port
docker run -d -p 9999:9999 --name offshore-proxy offshore-proxy:latest 9999
```

### 3. Run Ship Proxy Client

```bash
# Run ship proxy on port 8080 (connecting to local offshore proxy)
docker run -d -p 8080:8080 --name ship-proxy \
  -e OFFSHORE_HOST=localhost \
  ship-proxy:latest

# Connect to remote offshore proxy
docker run -d -p 8080:8080 --name ship-proxy \
  -e OFFSHORE_HOST=your-offshore-server.com \
  ship-proxy:latest

# With custom ports
docker run -d -p 8080:8080 --name ship-proxy \
  -e OFFSHORE_HOST=localhost \
  ship-proxy:latest 8080 localhost 9999
```

### 4. Docker Network Setup (for local testing)

```bash
# Create a custom network
docker network create proxy-network

# Run offshore proxy in the network
docker run -d --name offshore-proxy \
  --network proxy-network \
  -p 9999:9999 \
  offshore-proxy:latest

# Run ship proxy in the same network
docker run -d --name ship-proxy \
  --network proxy-network \
  -p 8080:8080 \
  -e OFFSHORE_HOST=offshore-proxy \
  ship-proxy:latest
```

## Publishing to Docker Hub

### 1. Build and Push with Script

```bash
# Replace 'yourusername' with your Docker Hub username
./build-docker.sh -r docker.io -n yourusername -v 1.0.0 -p
```

### 2. Manual Push

```bash
# Tag images for Docker Hub
docker tag offshore-proxy:latest yourusername/offshore-proxy:1.0.0
docker tag ship-proxy:latest yourusername/ship-proxy:1.0.0

# Push to Docker Hub
docker push yourusername/offshore-proxy:1.0.0
docker push yourusername/ship-proxy:1.0.0
```

## Running Published Images

Once published to Docker Hub, anyone can run:

```bash
# Run offshore proxy from Docker Hub
docker run -d -p 9999:9999 --name offshore-proxy yourusername/offshore-proxy:1.0.0

# Run ship proxy from Docker Hub
docker run -d -p 8080:8080 --name ship-proxy \
  -e OFFSHORE_HOST=your-offshore-server.com \
  yourusername/ship-proxy:1.0.0
```

## Testing Commands

```bash
# Test HTTP
curl -x http://localhost:8080 http://httpforever.com/

# Test HTTPS
curl -x http://localhost:8080 https://example.com/

# Test different HTTP methods
curl -x http://localhost:8080 -X POST -d "test" http://httpbin.org/post
curl -x http://localhost:8080 -X PUT -d "update" http://httpbin.org/put
curl -x http://localhost:8080 -X DELETE http://httpbin.org/delete

# Multiple concurrent requests
for i in {1..5}; do curl -x http://localhost:8080 http://httpbin.org/delay/1 & done; wait
```

## Environment Variables

| Variable | Description | Default |
|----------|-------------|---------|
| `OFFSHORE_HOST` | Hostname/IP of offshore proxy server | `localhost` |

## Ports

| Service | Port | Description |
|---------|------|-------------|
| Ship Proxy | 8080 | HTTP proxy port for client connections |
| Offshore Proxy | 9999 | TCP port for ship proxy connections |

## Cleanup Commands

```bash
# Stop and remove containers
docker stop ship-proxy offshore-proxy
docker rm ship-proxy offshore-proxy

# Remove images
docker rmi ship-proxy:latest offshore-proxy:latest

# Clean up with docker-compose
docker-compose down --rmi all
```