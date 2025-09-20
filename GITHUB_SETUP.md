# GitHub Repository Setup Guide

This guide explains how to upload the Ship Proxy System source code to GitHub and set up continuous integration.

## Prerequisites

- Git installed on your system
- GitHub account
- Docker Hub account (for publishing images)

## Step 1: Initialize Local Git Repository

```bash
# Navigate to project directory
cd ship-proxy-system

# Initialize git repository
git init

# Add all files
git add .

# Create initial commit
git commit -m "Initial commit: Ship Proxy System implementation

- Ship proxy client with HTTP server on port 8080
- Offshore proxy server with TCP connection on port 9999
- Single persistent TCP connection between client and server
- Sequential request processing with FIFO queue
- Support for all HTTP methods and HTTPS tunneling
- Custom binary protocol for TCP communication
- Maven build configuration with executable JARs
- Docker containerization with compose setup
- Complete documentation and build scripts"
```

## Step 2: Create GitHub Repository

### Option A: Using GitHub CLI (Recommended)

```bash
# Install GitHub CLI if not already installed
# macOS: brew install gh
# Linux: See https://github.com/cli/cli#installation

# Login to GitHub
gh auth login

# Create repository
gh repo create ship-proxy-system --public --description "Proxy system for cruise ships to minimize satellite internet costs"

# Push to GitHub
git remote add origin https://github.com/YOUR_USERNAME/ship-proxy-system.git
git branch -M main
git push -u origin main
```

### Option B: Using GitHub Web Interface

1. Go to https://github.com/new
2. Repository name: `ship-proxy-system`
3. Description: "Proxy system for cruise ships to minimize satellite internet costs"
4. Make it Public
5. Don't initialize with README (we already have one)
6. Click "Create repository"

```bash
# Add remote and push
git remote add origin https://github.com/YOUR_USERNAME/ship-proxy-system.git
git branch -M main
git push -u origin main
```

## Step 3: Set Up GitHub Actions (CI/CD)

Create GitHub Actions workflow for automated building and testing:

```bash
# Create GitHub Actions directory
mkdir -p .github/workflows
```

Create `.github/workflows/ci.yml`:

```yaml
name: CI/CD Pipeline

on:
  push:
    branches: [ main, develop ]
  pull_request:
    branches: [ main ]

jobs:
  test:
    runs-on: ubuntu-latest

    steps:
    - uses: actions/checkout@v4

    - name: Set up JDK 11
      uses: actions/setup-java@v4
      with:
        java-version: '11'
        distribution: 'temurin'

    - name: Cache Maven packages
      uses: actions/cache@v4
      with:
        path: ~/.m2
        key: ${{ runner.os }}-m2-${{ hashFiles('**/pom.xml') }}
        restore-keys: ${{ runner.os }}-m2

    - name: Build with Maven
      run: mvn clean compile

    - name: Run tests
      run: mvn test

    - name: Package JARs
      run: mvn package

    - name: Upload artifacts
      uses: actions/upload-artifact@v4
      with:
        name: jar-artifacts
        path: |
          client/target/*.jar
          server/target/*.jar

  docker:
    needs: test
    runs-on: ubuntu-latest
    if: github.ref == 'refs/heads/main'

    steps:
    - uses: actions/checkout@v4

    - name: Set up JDK 11
      uses: actions/setup-java@v4
      with:
        java-version: '11'
        distribution: 'temurin'

    - name: Build with Maven
      run: mvn clean package

    - name: Set up Docker Buildx
      uses: docker/setup-buildx-action@v3

    - name: Login to Docker Hub
      uses: docker/login-action@v3
      with:
        username: ${{ secrets.DOCKER_USERNAME }}
        password: ${{ secrets.DOCKER_PASSWORD }}

    - name: Build and push offshore proxy
      uses: docker/build-push-action@v5
      with:
        context: ./server
        push: true
        tags: |
          ${{ secrets.DOCKER_USERNAME }}/offshore-proxy:latest
          ${{ secrets.DOCKER_USERNAME }}/offshore-proxy:${{ github.sha }}

    - name: Build and push ship proxy
      uses: docker/build-push-action@v5
      with:
        context: ./client
        push: true
        tags: |
          ${{ secrets.DOCKER_USERNAME }}/ship-proxy:latest
          ${{ secrets.DOCKER_USERNAME }}/ship-proxy:${{ github.sha }}
```

## Step 4: Configure Secrets

Add Docker Hub credentials to GitHub repository secrets:

1. Go to your repository on GitHub
2. Click "Settings" > "Secrets and variables" > "Actions"
3. Add these secrets:
   - `DOCKER_USERNAME`: Your Docker Hub username
   - `DOCKER_PASSWORD`: Your Docker Hub password or access token

## Step 5: Update README for GitHub

Update the main README.md to include GitHub-specific information:

```bash
# Add to README.md after the main content
echo "

## GitHub Repository

This project is hosted on GitHub: https://github.com/YOUR_USERNAME/ship-proxy-system

### Issues and Contributions

- Report bugs: [GitHub Issues](https://github.com/YOUR_USERNAME/ship-proxy-system/issues)
- Submit pull requests: [GitHub Pull Requests](https://github.com/YOUR_USERNAME/ship-proxy-system/pulls)

### CI/CD Status

![CI/CD Pipeline](https://github.com/YOUR_USERNAME/ship-proxy-system/workflows/CI/CD%20Pipeline/badge.svg)

" >> README.md
```

## Step 6: Create Release

```bash
# Tag the current version
git tag -a v1.0.0 -m "Release v1.0.0: Initial implementation of Ship Proxy System"

# Push the tag
git push origin v1.0.0

# Create GitHub release using CLI
gh release create v1.0.0 \
  --title "Ship Proxy System v1.0.0" \
  --notes "Initial release of the Ship Proxy System with full HTTP/HTTPS proxy functionality and Docker support."
```

## Step 7: Docker Hub Integration

### Manual Push to Docker Hub

```bash
# Build and push using the provided script
./build-docker.sh -r docker.io -n YOUR_DOCKER_USERNAME -v 1.0.0 -p
```

### Automated Push via GitHub Actions

The GitHub Actions workflow will automatically build and push Docker images to Docker Hub when code is pushed to the main branch.

## Repository Structure on GitHub

Your repository will have this structure:

```
ship-proxy-system/
├── .github/
│   └── workflows/
│       └── ci.yml                    # GitHub Actions CI/CD
├── client/                           # Ship Proxy module
├── server/                           # Offshore Proxy module
├── build-docker.sh                   # Docker build script
├── docker-compose.yml                # Multi-container setup
├── docker-commands.md                # Docker usage guide
├── GITHUB_SETUP.md                   # This file
├── PROJECT_SPEC.md                   # Original requirements
├── README.md                         # Main documentation
└── pom.xml                           # Maven parent configuration
```

## Usage Commands for Others

Once your repository is public, others can:

```bash
# Clone the repository
git clone https://github.com/YOUR_USERNAME/ship-proxy-system.git
cd ship-proxy-system

# Build and run locally
mvn clean package
java -jar server/target/offshore-proxy.jar &
java -jar client/target/ship-proxy.jar

# Or use Docker
docker-compose up --build

# Or use published Docker images
docker run -d -p 9999:9999 YOUR_USERNAME/offshore-proxy:latest
docker run -d -p 8080:8080 -e OFFSHORE_HOST=localhost YOUR_USERNAME/ship-proxy:latest
```

## Maintenance

### Regular Updates

```bash
# Pull latest changes
git pull origin main

# Make changes and commit
git add .
git commit -m "Description of changes"
git push origin main

# Create new release
git tag -a v1.1.0 -m "Release v1.1.0: Description of changes"
git push origin v1.1.0
gh release create v1.1.0 --title "Ship Proxy System v1.1.0" --notes "Changelog here"
```

### Docker Image Updates

The GitHub Actions workflow will automatically build and push new Docker images when you push to the main branch. Images will be tagged with both `latest` and the commit SHA.

## Security Considerations

- Keep secrets secure in GitHub repository settings
- Use Docker Hub access tokens instead of passwords
- Consider making the repository private if it contains sensitive information
- Regularly update dependencies and base Docker images

## Support

For questions about GitHub setup:
- [GitHub Docs](https://docs.github.com/)
- [GitHub Actions Documentation](https://docs.github.com/en/actions)
- [Docker Hub Documentation](https://docs.docker.com/docker-hub/)