# syntax=docker/dockerfile:1
FROM eclipse-temurin:21-jre
WORKDIR /app

# Public AWS RDS CA certificates, not credentials.
ADD --chmod=0444 https://truststore.pki.rds.amazonaws.com/global/global-bundle.pem /app/rds-ca.pem

# Build this JAR with Maven before building the image.
COPY target/application.jar app.jar

ENV SERVER_PORT=8080
EXPOSE 8080
USER 10001:10001
ENTRYPOINT ["java", "-jar", "app.jar"]
