#!/bin/bash

# Ship Proxy System - Docker Build and Push Script
# This script builds and optionally pushes Docker images to a registry

set -e

# Default values
REGISTRY="your-registry.com"  # Change this to your registry (e.g., docker.io, gcr.io, etc.)
NAMESPACE="your-username"     # Change this to your Docker Hub username or namespace
VERSION="1.0.0"
PUSH=false

# Parse command line arguments
while [[ $# -gt 0 ]]; do
  case $1 in
    -r|--registry)
      REGISTRY="$2"
      shift 2
      ;;
    -n|--namespace)
      NAMESPACE="$2"
      shift 2
      ;;
    -v|--version)
      VERSION="$2"
      shift 2
      ;;
    -p|--push)
      PUSH=true
      shift
      ;;
    -h|--help)
      echo "Usage: $0 [OPTIONS]"
      echo "Options:"
      echo "  -r, --registry    Docker registry (default: your-registry.com)"
      echo "  -n, --namespace   Docker namespace/username (default: your-username)"
      echo "  -v, --version     Image version tag (default: 1.0.0)"
      echo "  -p, --push        Push images to registry after building"
      echo "  -h, --help        Show this help message"
      echo ""
      echo "Examples:"
      echo "  $0 -n myusername -p                    # Build and push with username 'myusername'"
      echo "  $0 -r docker.io -n myuser -v 2.0.0 -p  # Build and push to Docker Hub"
      exit 0
      ;;
    *)
      echo "Unknown option: $1"
      exit 1
      ;;
  esac
done

# Image names
OFFSHORE_IMAGE="${REGISTRY}/${NAMESPACE}/offshore-proxy"
SHIP_IMAGE="${REGISTRY}/${NAMESPACE}/ship-proxy"

echo "==========================================="
echo "Ship Proxy System - Docker Build Script"
echo "==========================================="
echo "Registry:        $REGISTRY"
echo "Namespace:       $NAMESPACE"
echo "Version:         $VERSION"
echo "Push to registry: $PUSH"
echo "==========================================="

# Build the Maven project first
echo "Building Maven project..."
mvn clean package -q

# Build offshore proxy image
echo "Building offshore proxy Docker image..."
cd server
docker build -t "${OFFSHORE_IMAGE}:${VERSION}" -t "${OFFSHORE_IMAGE}:latest" .
cd ..

# Build ship proxy image
echo "Building ship proxy Docker image..."
cd client
docker build -t "${SHIP_IMAGE}:${VERSION}" -t "${SHIP_IMAGE}:latest" .
cd ..

echo "Docker images built successfully!"
docker images | grep -E "(offshore-proxy|ship-proxy)"

# Push images if requested
if [ "$PUSH" = true ]; then
    echo "Pushing images to registry..."

    echo "Pushing offshore proxy..."
    docker push "${OFFSHORE_IMAGE}:${VERSION}"
    docker push "${OFFSHORE_IMAGE}:latest"

    echo "Pushing ship proxy..."
    docker push "${SHIP_IMAGE}:${VERSION}"
    docker push "${SHIP_IMAGE}:latest"

    echo "Images pushed successfully!"
    echo ""
    echo "Run commands:"
    echo "============="
    echo "# Run offshore proxy server:"
    echo "docker run -d -p 9999:9999 --name offshore-proxy ${OFFSHORE_IMAGE}:${VERSION}"
    echo ""
    echo "# Run ship proxy client:"
    echo "docker run -d -p 8080:8080 --name ship-proxy -e OFFSHORE_HOST=<offshore-host> ${SHIP_IMAGE}:${VERSION}"
    echo ""
    echo "# Test the proxy:"
    echo "curl -x http://localhost:8080 http://httpforever.com/"

else
    echo ""
    echo "Images built but not pushed. To push, run:"
    echo "$0 -n $NAMESPACE -p"
    echo ""
    echo "Local run commands:"
    echo "==================="
    echo "# Run offshore proxy server:"
    echo "docker run -d -p 9999:9999 --name offshore-proxy ${OFFSHORE_IMAGE}:${VERSION}"
    echo ""
    echo "# Run ship proxy client:"
    echo "docker run -d -p 8080:8080 --name ship-proxy -e OFFSHORE_HOST=localhost ${SHIP_IMAGE}:${VERSION}"
    echo ""
    echo "# Test the proxy:"
    echo "curl -x http://localhost:8080 http://httpforever.com/"
fi