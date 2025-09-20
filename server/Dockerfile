FROM openjdk:11-jre-slim

LABEL description="Offshore Proxy Server for Ship Proxy System"

WORKDIR /app

COPY target/offshore-proxy.jar app.jar

EXPOSE 9999

ENTRYPOINT ["java", "-jar", "app.jar"]
CMD ["9999"]