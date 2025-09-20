FROM openjdk:11-jre-slim

LABEL description="Ship Proxy Client for Ship Proxy System"

WORKDIR /app

COPY target/ship-proxy.jar app.jar

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]
CMD ["8080"]